"""A conservative parser for visibleV8 native logs.

Upstream's common raw grammar emits $script-id:script-name:source, !sID active
script switches, and operation lines for host-boundary API reads/calls. Build
the provenance graph from recovered bytes. Text-log source hashes are computed
independently and are never confused with upstream-assigned script hashes.
"""

from __future__ import annotations

import hashlib
from dataclasses import dataclass, field
from pathlib import Path

from .errors import AnalysisError


@dataclass
class Script:
    script_id: int
    url: str
    parent_id: int | None
    source_sha256: str
    source_complete: bool
    source_size: int
    parent_chain: list[int] = field(default_factory=list)
    active_lines: list[int] = field(default_factory=list)
    observed_properties: list[str] = field(default_factory=list)


class TraceReader:
    def __init__(self):
        self.scripts = {}
        self.active_id = None
        self.origin = ""
        self.warnings = []
        self.total_source_bytes = 0

    def read(self, path: Path):
        if path.stat().st_size > 67_108_864:
            raise AnalysisError("Native trace exceeds 64 MiB")
        with path.open(encoding="utf-8", errors="replace") as stream:
            for number, raw in enumerate(stream, 1):
                line = raw.rstrip("\n")
                if len(line) > 4_194_304:
                    raise AnalysisError("Native event line exceeds 4 MiB")
                if not line:
                    continue
                tag = line[0]
                if tag == "$":
                    self._script(number, line[1:])
                elif line.startswith("!s"):
                    self._set_active(line[2:].strip(), number)
                elif line == "!":
                    self.active_id = None
                elif tag == "@":
                    self.origin = line[1:][:2048]
                elif tag in {"g", "s", "c", "n"} and self.active_id in self.scripts:
                    script = self.scripts[self.active_id]
                    script.active_lines.append(number)
                    script.observed_properties.append(line[1:4096])
                else:
                    self.warnings.append({"kind": "native-format-unhandled", "line": number})
        self._link()
        return list(self.scripts.values())

    def _script(self, line_no, record):
        fields = _split(record)
        if len(fields) < 3:
            self.warnings.append({"kind": "missing-script-source", "line": line_no})
            return
        try:
            script_id = int(fields[0])
        except ValueError:
            self.warnings.append({"kind": "invalid-script-id", "line": line_no})
            return
        name = _unescape(fields[1])
        parent = int(name) if name.isdigit() else None
        anonymous = name.startswith("#") or not name
        source = _unescape(":".join(fields[2:]))
        if source.startswith("[VV8"):
            self.warnings.append({"kind": "source-truncated", "script_id": script_id})
            complete = False
        else:
            complete = True
        self.total_source_bytes += len(source.encode())
        if self.total_source_bytes > 4_194_304:
            raise AnalysisError("Native script source exceeds 4 MiB")
        self.scripts[script_id] = Script(
            script_id,
            url="" if anonymous else name,
            parent_id=parent,
            source_sha256=hashlib.sha256(source.encode()).hexdigest(),
            source_complete=complete,
            source_size=len(source.encode()),
        )

    def _set_active(self, field, line):
        try:
            self.active_id = int(field)
        except ValueError:
            self.active_id = None
            self.warnings.append({"kind": "unattributed-active-record", "line": line})

    def _link(self):
        for script in self.scripts.values():
            parent = script.parent_id
            while (
                parent in self.scripts
                and parent != script.script_id
                and parent not in script.parent_chain
            ):
                script.parent_chain.append(parent)
                parent = self.scripts[parent].parent_id

    def serialize(self):
        from dataclasses import asdict

        result = [asdict(script) for script in self.scripts.values()]
        for record in result:
            chain = record.pop("parent_chain")
            if chain:
                record["loader_script_id"] = chain[0]
                record["loader_url"] = self.scripts[chain[-1]].url
        return result


def _split(line):
    parts = []
    current = []
    escaped = False
    for char in line:
        if char == ":" and not escaped:
            parts.append("".join(current))
            current = []
        else:
            current.append(char)
        escaped = char == "\\" and not escaped
    parts.append("".join(current))
    return parts


def _unescape(value):
    index = 0
    result = []
    while index < len(value):
        if value[index] == "\\" and index + 1 < len(value):
            char = value[index + 1]
            result.append({"n": "\n", "r": "\r", "t": "\t", ":": ":", "\\": "\\"}.get(char, char))
            index += 2
        else:
            result.append(value[index])
            index += 1
    return "".join(result)
