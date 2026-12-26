from __future__ import annotations

import json
import hashlib
import os
import re
import tempfile
from contextlib import contextmanager
from dataclasses import asdict
from pathlib import Path

from . import SCHEMA_VERSION


def file_digest(path: Path) -> tuple[str, int]:
    """SHA-256 and size of a file, read in pieces so a large one is never held whole."""
    with path.open("rb") as file:
        digest = hashlib.file_digest(file, "sha256")
        return digest.hexdigest(), file.tell()


def scratch(prefix: str) -> tempfile.TemporaryDirectory:
    """A working directory whose removal cannot fail the work that was done in it."""
    return tempfile.TemporaryDirectory(prefix=prefix, ignore_cleanup_errors=True)


class Store:
    """A new, task-owned artifact directory with an integrity inventory."""

    def __init__(self, parent: Path, run_id: str):
        if not re.fullmatch(r"run-[a-f0-9]{16}", run_id):
            raise ValueError("Generated run identity required")
        self.directory = parent.expanduser().resolve() / run_id
        self.directory.mkdir(parents=True, mode=0o700)
        self.serial = 0

    def bytes(self, relative: str, value: bytes) -> Path:
        if not relative or Path(relative).is_absolute() or ".." in Path(relative).parts:
            raise ValueError("Artifact path escapes run directory")
        target = self.directory / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        descriptor = os.open(target, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
        with os.fdopen(descriptor, "wb") as file:
            file.write(value)
        return target

    def json(self, relative: str, value) -> Path:
        if hasattr(value, "__dataclass_fields__"):
            value = asdict(value)
        text = json.dumps(value, sort_keys=True, indent=2, ensure_ascii=True)
        return self.bytes(relative, (text + "\n").encode())

    def body(self, content: bytes, kind: str = "") -> dict:
        self.serial += 1
        digest = hashlib.sha256(content).hexdigest()
        extension = (
            "js"
            if "javascript" in kind
            else "html"
            if "html" in kind
            else "json"
            if "json" in kind
            else "bin"
        )
        relative = f"bodies/{self.serial:04}-{digest[:16]}.{extension}"
        self.bytes(relative, content)
        return {"path": relative, "sha256": digest, "bytes": len(content)}

    def fail(self, manifest: dict, failure: BaseException) -> None:
        """Seal what there is as a failed run, so it cannot be taken for a capture."""
        if (self.directory / "manifest.json").exists():
            return
        reason = {"type": type(failure).__name__, "message": str(failure)[:500]}
        try:
            failure.run_directory = str(self.directory)
        except AttributeError:
            pass
        try:
            self.finish({**manifest, "status": "failed", "failure": reason})
        except OSError:
            pass  # The failure being reported matters more than not being able to record it.

    @contextmanager
    def failing_as(self, manifest: dict):
        """Seal the run as failed if the work inside does not get as far as finish()."""
        try:
            yield
        except BaseException as failure:
            self.fail(manifest, failure)
            raise

    def finish(self, manifest: dict) -> None:
        self.json("manifest.json", {"schema_version": SCHEMA_VERSION, **manifest})
        files = []
        for path in sorted(self.directory.rglob("*")):
            if not path.is_symlink() and path.is_file() and path.name != "artifacts.json":
                content = path.read_bytes()
                files.append(
                    {
                        "path": path.relative_to(self.directory).as_posix(),
                        "sha256": hashlib.sha256(content).hexdigest(),
                        "bytes": len(content),
                    }
                )
        self.json("artifacts.json", files)
