"""Conservative parser for VisibleV8 raw text traces.

The official raw format uses:
  ~<isolate-pointer>
  @<origin>:<security-token>   (or @?)
  $<script-id>:<parent-id-or-name>:<source>
  !<script-id>                 (or !?)
  g/s/c/n<call-site>:<fields>

Script IDs are scoped by isolate and trace file. Source hashes are computed
from the bytes recovered from the trace, not claimed as upstream values.
"""

from __future__ import annotations

import hashlib
import re
from dataclasses import dataclass, field
from pathlib import Path

from .errors import AnalysisError


@dataclass(slots=True)
class Operation:
    """One g/s/c/n record. Reads like the dict it used to be, at a quarter of the size."""

    kind: str
    line: int
    trace_file: str
    isolate_id: str
    origin: str
    script_id: int
    fields: tuple[str, ...]

    def __getitem__(self, name: str):
        try:
            return getattr(self, name)
        except AttributeError:
            raise KeyError(name) from None

    def get(self, name: str, default=None):
        return getattr(self, name, default)


@dataclass
class Script:
    script_id: int
    url: str
    parent_id: int | None
    source_sha256: str
    source_complete: bool
    source_size: int
    trace_file: str = ""
    isolate_id: str = ""
    origin: str = ""
    parent_chain: list[int] = field(default_factory=list)
    active_lines: list[int] = field(default_factory=list)
    observed_properties: list[str] = field(default_factory=list)
    operations: list[Operation] = field(default_factory=list)
    # Which of the reader's marks the source contains. The source itself is not kept.
    marks: tuple[str, ...] = ()


class TraceReader:
    def __init__(self, marks: tuple[str, ...] = (), folded: tuple[str, ...] = ()):
        # Text to note the presence of in each script's source: marks as written, and
        # folded ones in any mix of capitals.
        self.marks = marks
        self.folded = folded
        self.scripts: dict[tuple[str, str, int], Script] = {}
        self.active_key: tuple[str, str, int] | None = None
        self.active_id: int | None = None
        self.current_isolate = ""
        self.current_origin = ""
        self.trace_file = ""
        self.isolates: list[str] = []
        self.origins: list[str] = []
        self.warnings: list[dict] = []
        self.total_source_bytes = 0
        # Records already seen in this trace. A page repeats the same few thousand
        # operations, so each distinct one is split and stored once.
        self._records: dict[str, tuple[str, tuple[str, ...]]] = {}

    def read(self, path: Path):
        # As large as a scan's trace budget may be set: a commercial page's trace runs to
        # tens of megabytes, and a reader that refused them could only read the lab's.
        if path.stat().st_size > TRACE_LIMIT:
            raise AnalysisError("Native trace exceeds 256 MiB")
        self.trace_file = path.name
        with path.open(encoding="utf-8", errors="replace") as stream:
            for number, raw in enumerate(stream, 1):
                line = raw.rstrip("\n")
                if len(line) > 16_777_216:
                    # One oversized record is skipped and noted; the rest is still evidence.
                    self.warnings.append({"kind": "record-too-long", "line": number})
                    continue
                if not line:
                    continue
                tag = line[0]
                if tag == "~":
                    self.current_isolate = line[1:].strip()[:256]
                    self.current_origin = ""
                    self.active_key = None
                    self.active_id = None
                    if self.current_isolate and self.current_isolate not in self.isolates:
                        self.isolates.append(self.current_isolate)
                    elif not self.current_isolate:
                        self.warnings.append({"kind": "missing-isolate-id", "line": number})
                elif tag == "@":
                    self.current_origin = _parse_origin(line[1:])
                    if self.current_origin and self.current_origin not in self.origins:
                        self.origins.append(self.current_origin)
                elif tag == "$":
                    self._script(number, line[1:])
                elif line.startswith("!"):
                    self._set_active(line[1:].strip(), number)
                elif tag in {"g", "s", "c", "n"}:
                    script = self.scripts.get(self.active_key) if self.active_key else None
                    if script is None:
                        self.warnings.append(
                            {"kind": "operation-without-active-script", "line": number}
                        )
                        continue
                    record = line[1:]
                    seen = self._records.get(record)
                    if seen is None:
                        fields = tuple(part[:4096] for part in _split(record)[:32])
                        seen = (record[:4095], fields)
                        if len(self._records) < RECORD_CACHE:
                            self._records[record] = seen
                    script.active_lines.append(number)
                    script.observed_properties.append(seen[0])
                    script.operations.append(
                        Operation(
                            tag,
                            number,
                            self.trace_file,
                            self.current_isolate or "unknown",
                            self.current_origin or "unknown",
                            script.script_id,
                            seen[1],
                        )
                    )
                else:
                    self.warnings.append({"kind": "native-format-unhandled", "line": number})
        self._link()
        return list(self.scripts.values())

    def _script(self, line_no, record):
        # Two cuts: the id, the name, and the source left whole rather than cut at every
        # colon in it and joined back together.
        fields = _split(record, 2)
        if len(fields) < 3:
            self.warnings.append({"kind": "missing-script-source", "line": line_no})
            return
        try:
            script_id = int(fields[0])
        except ValueError:
            self.warnings.append({"kind": "invalid-script-id", "line": line_no})
            return
        name_field = _decode_token(fields[1])
        if name_field.isdigit():
            parent = int(name_field)
            name = ""
        elif name_field in {"#?", "?"}:
            parent = None
            name = ""
        else:
            parent = None
            name = name_field
        source = _unescape(fields[2])
        if source.startswith("[VV8"):
            self.warnings.append({"kind": "source-truncated", "script_id": script_id})
            complete = False
        else:
            complete = True
        try:
            encoded = source.encode()
        except UnicodeEncodeError:
            # The engine writes text as UTF-16 units, so a character outside the basic
            # plane, an emoji say, arrives as two escapes. Put the halves back together;
            # a half with no partner becomes the replacement character.
            source = source.encode("utf-16", "surrogatepass").decode("utf-16", "replace")
            encoded = source.encode()
        self.total_source_bytes += len(encoded)
        if self.total_source_bytes > TRACE_LIMIT:
            raise AnalysisError("Native script source exceeds 256 MiB")
        key = (self.trace_file, self.current_isolate, script_id)
        self.scripts[key] = Script(
            script_id=script_id,
            url="" if name.startswith("#") else name,
            parent_id=parent,
            source_sha256=hashlib.sha256(encoded).hexdigest(),
            source_complete=complete,
            source_size=len(encoded),
            trace_file=self.trace_file,
            isolate_id=self.current_isolate,
            origin=self.current_origin,
            marks=tuple(mark for mark in self.marks if mark in source)
            + (tuple(mark for mark in self.folded if mark in source.lower()) if self.folded else ()),
        )
        if self.active_id == script_id:
            self.active_key = key

    def _set_active(self, field, line):
        if field in {"?", ""}:
            self.active_key = None
            self.active_id = None
            return
        # Official VV8 emits !<id>. Accept !s<id> only for older test fixtures.
        if field.startswith("s"):
            field = field[1:]
        try:
            script_id = int(field)
        except ValueError:
            self.active_key = None
            self.active_id = None
            self.warnings.append({"kind": "unattributed-active-record", "line": line})
            return
        self.active_id = script_id
        key = (self.trace_file, self.current_isolate, script_id)
        self.active_key = key if key in self.scripts else None
        if self.active_key is None:
            self.warnings.append(
                {"kind": "active-script-not-yet-seen", "line": line, "script_id": script_id}
            )

    def _link(self):
        for script in self.scripts.values():
            parent = script.parent_id
            seen: set[int] = set()
            while parent is not None and parent not in seen and parent != script.script_id:
                seen.add(parent)
                parent_script = self.scripts.get((script.trace_file, script.isolate_id, parent))
                if parent_script is None:
                    break
                script.parent_chain.append(parent)
                parent = parent_script.parent_id

    def serialize(self):
        from dataclasses import asdict

        result = [asdict(script) for script in self.scripts.values()]
        for record in result:
            chain = record.pop("parent_chain")
            if chain:
                record["loader_script_id"] = chain[0]
                loader = self.scripts.get((record["trace_file"], record["isolate_id"], chain[-1]))
                record["loader_url"] = loader.url if loader else ""
        return result


def _parse_origin(raw: str) -> str:
    value = raw.strip()
    if not value or value == "?":
        return "?"
    if value.startswith('"'):
        index = 1
        escaped = False
        while index < len(value):
            char = value[index]
            if char == '"' and not escaped:
                return _unescape(value[1:index])[:2048]
            escaped = char == "\\" and not escaped
            if char != "\\":
                escaped = False
            index += 1
    first = _split(value, max_parts=1)[0]
    return _unescape(first)[:2048]


TRACE_LIMIT = 268_435_456
# Distinct operation records remembered per trace.
RECORD_CACHE = 200_000
_ESCAPES = {"n": "\n", "r": "\r", "t": "\t", ":": ":", "\\": "\\"}
# A backslash and the character it escapes, or a separator.
_TOKEN = re.compile(r"\\.|:", re.DOTALL)


def _split(line: str, max_parts: int | None = None) -> list[str]:
    """Split at colons that are not escaped, into at most max_parts + 1 pieces."""
    if "\\" not in line:
        # Nothing is escaped, which is every operation record: let str.split do it.
        return line.split(":") if max_parts is None else line.split(":", max_parts)
    parts: list[str] = []
    start = 0
    for token in _TOKEN.finditer(line):
        if token.group() == ":":
            if max_parts is not None and len(parts) >= max_parts:
                break
            parts.append(line[start : token.start()])
            start = token.end()
    parts.append(line[start:])
    return parts


def _decode_token(value: str) -> str:
    if len(value) >= 2 and value.startswith('"') and value.endswith('"'):
        value = value[1:-1]
    return _unescape(value)


def _unescape(value: str) -> str:
    index = value.find("\\")
    if index < 0:
        return value
    result: list[str] = []
    start = 0
    size = len(value)
    while index >= 0:
        # Everything up to the next backslash is copied in one piece.
        result.append(value[start:index])
        start = _escape(value, index, size, result)
        index = value.find("\\", start)
    result.append(value[start:])
    return "".join(result)


def _escape(value: str, index: int, size: int, result: list[str]) -> int:
    """Decode the escape at index into result; return where reading goes on."""
    if index + 1 >= size:
        result.append("\\")
        return index + 1
    following = value[index + 1]
    if following == "x" and index + 4 <= size:
        try:
            result.append(chr(int(value[index + 2 : index + 4], 16)))
            return index + 4
        except ValueError:
            pass
    if following == "u" and index + 6 <= size:
        try:
            result.append(chr(int(value[index + 2 : index + 6], 16)))
            return index + 6
        except ValueError:
            pass
    result.append(_ESCAPES.get(following, following))
    return index + 2
