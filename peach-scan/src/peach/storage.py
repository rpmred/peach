from __future__ import annotations

import hashlib
import json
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
        # What bytes() wrote, hashed as it went, so sealing does not read it all back.
        self.written: dict[str, tuple[str, int]] = {}

    def bytes(self, relative: str, value: bytes, digest: str = "") -> Path:
        if not relative or Path(relative).is_absolute() or ".." in Path(relative).parts:
            raise ValueError("Artifact path escapes run directory")
        target = self.directory / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        descriptor = os.open(target, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
        with os.fdopen(descriptor, "wb") as file:
            file.write(value)
        digest = digest or hashlib.sha256(value).hexdigest()
        self.written[Path(relative).as_posix()] = (digest, len(value))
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
        self.bytes(relative, content, digest)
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
                relative = path.relative_to(self.directory).as_posix()
                known = self.written.get(relative)
                # A file put here some other way, or changed in size since, is read.
                if known is None or known[1] != path.stat().st_size:
                    known = file_digest(path)
                files.append({"path": relative, "sha256": known[0], "bytes": known[1]})
        self.json("artifacts.json", files)


def body_path(root, artifact):
    """Only direct body files in a capture already checked by load_capture."""
    from .errors import AnalysisError

    name = artifact.get("path") if isinstance(artifact, dict) else None
    if not isinstance(name, str) or not re.fullmatch(r"bodies/[a-zA-Z0-9_-]+\.[a-zA-Z0-9]+", name):
        raise AnalysisError("Invalid body reference")
    path = root / name
    if path.parent.is_symlink() or path.is_symlink() or not path.is_file():
        raise AnalysisError("Missing or linked body")
    return path
