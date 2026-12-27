from __future__ import annotations

import ipaddress
import json
import secrets
from dataclasses import dataclass, field
from pathlib import Path
from urllib.parse import urlsplit

import yaml

from .errors import ConfigurationError


@dataclass(slots=True)
class Budget:
    dwell_seconds: float = 8.0
    command_seconds: float = 20.0
    max_requests: int = 150
    max_body_bytes: int = 1_048_576
    max_total_bytes: int = 16_777_216
    max_trace_bytes: int = 67_108_864

    def __post_init__(self):
        limits = (
            ("dwell_seconds", 0.05, 60, (float, int)),
            ("command_seconds", 0.05, 60, (float, int)),
            ("max_requests", 1, 500, int),
            ("max_body_bytes", 1024, 4_194_304, int),
            ("max_total_bytes", 65_536, 67_108_864, int),
            ("max_trace_bytes", 1024, 268_435_456, int),
        )
        for name, low, high, types in limits:
            value = getattr(self, name)
            if isinstance(value, bool) or not isinstance(value, types) or not low <= value <= high:
                raise ConfigurationError(f"{name} must be within {low}..{high}")


def host_name(url: str) -> str:
    parts = urlsplit(url)
    try:
        port = parts.port
        if port is not None and not 1 <= port <= 65_535:
            raise ConfigurationError("Endpoint port is outside valid range")
    except ValueError as exc:
        raise ConfigurationError("Invalid URL port") from exc
    if (
        parts.scheme not in {"http", "https"}
        or not parts.hostname
        or parts.username
        or parts.password
    ):
        raise ConfigurationError("Only absolute HTTP(S) URLs without credentials are allowed")
    return parts.hostname.lower().rstrip(".")


def local_host(host: str) -> bool:
    if host in {"localhost", "127.0.0.1", "::1"} or host.endswith((".local", ".localhost")):
        return True
    try:
        # A browser also takes an address written as one number: 2130706433 is 127.0.0.1.
        number = int(host, 0)
    except ValueError:
        number = None
    try:
        ip = ipaddress.ip_address(number if number is not None and 0 <= number < 2**32 else host)
        return ip.is_loopback or ip.is_private or ip.is_link_local or ip.is_unspecified
    except ValueError:
        return False


def navigation_allowed(url: str, hosts: list[str], allow_local: bool) -> bool:
    try:
        host = host_name(url)
    except ConfigurationError:
        return False
    host_matches = host in {h.lower().rstrip(".") for h in hosts}
    return host_matches and (allow_local or not local_host(host))


@dataclass(slots=True)
class CaptureOptions:
    target: str
    output: Path
    authorized: bool
    allow_hosts: list[str]
    dwell_seconds: float = 8.0
    allow_local: bool = False
    screenshot: bool = False
    budget: Budget = field(default_factory=Budget)

    def validate(self):
        if not self.authorized:
            raise ConfigurationError("--authorized is required for live navigation")
        host = host_name(self.target)
        if (
            host not in {h.lower().rstrip(".") for h in self.allow_hosts}
            and host != "host.docker.internal"
        ):
            raise ConfigurationError("Target must be allowlisted")
        if local_host(host) and not self.allow_local:
            raise ConfigurationError("--allow-local is necessary for a local lab")
        if any(not h or "/" in h or "*" in h or h.startswith(".") for h in self.allow_hosts):
            raise ConfigurationError("Allowed hosts must be literal host names")


@dataclass(slots=True)
class ClientRecipe:
    version: int
    authorized: bool
    target: str
    allow_hosts: list[str]
    visits: list[str] = field(default_factory=list)
    engine_family: str = "chromium"
    browser_executable: str = ""
    allow_local: bool = False
    screenshot: bool = False
    output: str = "captures"
    budget: Budget = field(default_factory=Budget)
    # Read each target's robots.txt first, and do not visit what it disallows.
    robots: bool = False


def load_recipe(path: Path) -> ClientRecipe:
    if not path.is_file() or path.is_symlink() or path.stat().st_size > 1_048_576:
        raise ConfigurationError("Recipe requires a nonempty file below 1 MiB")
    kind = "JSON" if path.suffix.lower() == ".json" else "YAML"
    try:
        text = path.read_text(encoding="utf-8")
        data = json.loads(text) if kind == "JSON" else yaml.safe_load(text)
    except (ValueError, yaml.YAMLError) as error:
        detail = " ".join(str(error).split())[:300]
        raise ConfigurationError(f"Recipe is not valid {kind}: {detail}") from error
    expected = set(ClientRecipe.__dataclass_fields__)
    if (
        not isinstance(data, dict)
        or set(data) - expected
        or not {"version", "authorized", "target", "allow_hosts"} <= set(data)
    ):
        raise ConfigurationError("Invalid or unknown recipe fields")
    for name in ("target", "browser_executable", "output"):
        if name in data and not isinstance(data[name], str):
            raise ConfigurationError(f"{name} must be a string")
    for name in ("authorized", "allow_local", "screenshot", "robots"):
        if not isinstance(data.get(name, False), bool):
            raise ConfigurationError(f"{name} must be a boolean")
    allowed_types = isinstance(data.get("visits", []), list) and all(
        isinstance(url, str) for url in data.get("visits", [])
    )
    if not allowed_types:
        raise ConfigurationError("Visits are explicit string URLs")
    if not isinstance(data["allow_hosts"], list) or not all(
        isinstance(host, str) for host in data["allow_hosts"]
    ):
        raise ConfigurationError("allow_hosts must be a string list")
    if (
        isinstance(data.get("version"), bool)
        or not isinstance(data.get("version"), int)
        or data["version"] != 1
    ):
        raise ConfigurationError("The recipe must use version 1")
    if "budget" in data and not isinstance(data["budget"], dict):
        raise ConfigurationError("budget must be an object")
    fields = dict(data)
    unknown = sorted(set(map(str, fields.get("budget", {}))) - set(Budget.__dataclass_fields__))
    if unknown:
        raise ConfigurationError(f"Unknown budget field: {', '.join(unknown)}")
    budget = Budget(**fields.get("budget", {}))
    fields["budget"] = budget

    if data.get("engine_family", "chromium") not in ("chromium", "firefox"):
        raise ConfigurationError("Chromium or Firefox only")
    if not data.get("authorized"):
        raise ConfigurationError("Set authorized: true only for explicitly authorized targets")
    hostlist = data["allow_hosts"]
    visits = data.get("visits", []) or [data["target"]]
    if len(visits) > 20:
        raise ConfigurationError("At most 20 explicit visits")
    for url in visits:
        if not navigation_allowed(url, hostlist, data.get("allow_local", False)):
            raise ConfigurationError(f"Target not permitted: {url}")
    return ClientRecipe(**fields)


def new_run_id() -> str:
    return f"run-{secrets.token_hex(8)}"
