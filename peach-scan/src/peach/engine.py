"""Strict native Linux/amd64 engine verification and isolated Docker command."""

from __future__ import annotations

import json
import os
import platform
import re
import subprocess
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from .errors import EngineUnavailable

# A registry may carry a port: registry.example:5000/name@sha256:...
IMAGE_RE = re.compile(r"^[a-z0-9._-]+(?::[0-9]{1,5})?(?:/[a-z0-9._-]+)*@sha256:[0-9a-f]{64}$")


def validate_architecture(host: str, daemon: str, image: str, os_name: str):
    if not {host.lower(), daemon.lower(), image.lower()} <= {"amd64", "x86_64"}:
        raise EngineUnavailable("Scanning is native-x86_64 only; no Rosetta/QEMU fallback")
    if os_name.lower() != "linux":
        raise EngineUnavailable("Scanning requires a native Linux Docker engine")


class NativeDocker:
    def __init__(self, image: str, context: str = ""):
        if not IMAGE_RE.fullmatch(image):
            raise EngineUnavailable(
                "Require image-reference@sha256:<64-hex-characters>, not a mutable tag"
            )
        if context and (
            context.startswith("-") or any(character.isspace() for character in context)
        ):
            raise EngineUnavailable("Docker context must be one literal valid name")
        self.image = image
        self.context = context

    def docker(self, *extra):
        return ["docker", *(["--context", self.context] if self.context else []), *extra]

    def preflight(self):
        try:
            # Two questions to the same daemon, asked at once: with a remote context each
            # is a round trip to another machine.
            with ThreadPoolExecutor(max_workers=2) as pool:
                asked = pool.submit(self.docker_result, "info", "--format", "{{json .}}")
                inspected = pool.submit(self.docker_result, "image", "inspect", self.image)
                info = json.loads(asked.result())
                image_info = json.loads(inspected.result())[0]
            if self.image not in image_info["RepoDigests"]:
                raise EngineUnavailable(
                    "The locally installed engine image does not match requested immutable digest"
                )
            validate_architecture(
                platform.machine(), info["Architecture"], image_info["Architecture"], info["OSType"]
            )
            return {
                "family": "chromium",
                "visiblev8": True,
                "image_digest": self.image,
                "host_machine": platform.machine(),
                "daemon_architecture": info["Architecture"],
                "container_architecture": image_info["Architecture"],
                "os": info["OSType"],
                "emulation": False,
                "remote_docker_context": self.context,
            }
        except (
            FileNotFoundError,
            subprocess.SubprocessError,
            KeyError,
            IndexError,
            json.JSONDecodeError,
        ) as exc:
            raise EngineUnavailable(f"Native VV8 preflight failed: {type(exc).__name__}") from exc

    def user(self) -> str:
        """Who the browser runs as. Never root.

        With a local daemon it is whoever runs peach, so that what the container writes
        into the job directory can be read back and removed afterwards.
        """
        if self.context or not hasattr(os, "getuid") or os.getuid() == 0:
            return "65534:65534"
        return f"{os.getuid()}:{os.getgid()}"

    def docker_result(self, *args):
        result = subprocess.run(
            self.docker(*args), capture_output=True, text=True, timeout=20, check=True
        )
        return result.stdout

    def arguments(self, job: Path, gateway: bool = False):
        if gateway and self.context:
            raise EngineUnavailable("Local host-gateway exception not available via remote Docker")
        source = str(Path(__file__).resolve().parent)
        args = self.docker(
            "run",
            "--rm",
            "--platform=linux/amd64",
            "--network=bridge",
            "--shm-size=2g",
            "--memory=2g",
            "--cpus=1.5",
            # Chrome's threads count against this, and it starts a few hundred.
            "--pids-limit=1024",
            "--read-only",
            # The root filesystem is read-only, and the X server and the browser both
            # need somewhere to put sockets and scratch files.
            "--tmpfs=/tmp:rw,nosuid,nodev,exec,size=1g,mode=1777",
            "--cap-drop=ALL",
            "--security-opt=no-new-privileges",
            f"--user={self.user()}",
            "--workdir=/work/output",
            "-v",
            f"{job.resolve()}:/work",
            "-v",
            f"{source}:/opt/peach-runner/peach:ro",
            "-e",
            f"PEACH_IMAGE_DIGEST={self.image}",
            "-e",
            "PYTHONPATH=/opt/peach-runner",
            "-e",
            "HOME=/tmp",
        )
        if gateway:
            args += [
                "--add-host=host.docker.internal:host-gateway",
                "-e",
                "PEACH_ALLOW_CONTAINER_LOCAL=1",
            ]
        return args + [self.image, "/opt/peach/entrypoint.sh"]
