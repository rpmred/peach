"""Scan each address with the real engine and print one line of findings per site.

Usage: scan-sites.py IMAGE DWELL_SECONDS URL... Run by scan-sites.yml on a native x86_64
Linux Docker daemon. Whoever starts it attests that they may test these sites: each is
loaded once, like a visit, and robots.txt is honoured. Cookie values are never stored.
"""

import json
import subprocess
import sys
from collections import Counter
from pathlib import Path
from urllib.parse import urlsplit

PEACH = [sys.executable, "-m", "peach.cli"]


def scan(image, dwell, url):
    host = urlsplit(url).hostname
    command = [*PEACH, "scan", url, "--engine-image", image, "--authorized"]
    command += ["--dwell-seconds", dwell, "--output", "captures"]
    # A commercial page makes several hundred requests and megabytes of trace.
    command += ["--max-requests", "500", "--max-body-bytes", "4194304"]
    command += ["--max-total-bytes", "67108864", "--max-trace-bytes", "268435456"]
    for allowed in sorted({host, host.removeprefix("www.")}):
        command += ["--allow-host", allowed]
    run = subprocess.run(command, capture_output=True, text=True)
    summary = {"site": url, "exit": run.returncode}
    if run.returncode:
        summary["error"] = [line[:400] for line in run.stderr.strip().splitlines()[-12:]]
        return summary
    summary.update(summarize(Path(json.loads(run.stdout)["capture"]), host))
    return summary


def summarize(capture, host):
    summary = {}
    network = json.loads((capture / "network.json").read_text())
    manifest = json.loads((capture / "manifest.json").read_text())
    cookies, headers = set(), Counter()
    for record in network:
        cookies |= set(record.get("cookies_set") or []) | set(record.get("cookies_sent") or [])
        for hop in record.get("redirects") or []:
            cookies |= set(hop.get("cookies_set") or [])
        headers.update((record.get("response_headers") or {}).keys())
    documents = [item for item in network if item.get("resource_type") == "Document"]
    summary.update(
        status=manifest.get("status"),
        robots=(manifest.get("native_engine") or {}).get("robots"),
        title=json.loads((capture / "page.json").read_text()).get("title"),
        requests=len(network),
        statuses=dict(Counter(str(item.get("status")) for item in network)),
        documents=[
            {"url": item["url"][:120], "status": item["status"], "hops": len(item["redirects"])}
            for item in documents[:8]
        ],
        hosts=Counter(urlsplit(item["url"]).hostname for item in network).most_common(40),
        cookies=sorted(cookies),
        headers=sorted(headers),
        # Without their query strings: enough to see whose script it is.
        scripts=sorted(
            {
                item["url"].split("?", 1)[0][:110]
                for item in network
                if item.get("resource_type") == "Script"
            }
        )[:80],
        result=manifest.get("capture_result"),
        trace_bytes=sum(log.stat().st_size for log in (capture / "traces").iterdir()),
    )
    report = subprocess.run(
        [*PEACH, "analyze", str(capture), "--output", f"reports/{host}"],
        capture_output=True,
        text=True,
    )
    if report.returncode:
        summary["analyze_error"] = report.stderr.strip()[-600:]
        return summary
    analysis = json.loads(report.stdout)
    summary.update(
        findings=[
            {
                "detector": item["detector"],
                "kind": item["kind"],
                "status": item["status"],
                "automation_probes": item["automation_probes"],
                "evidence": [url[:140] for url in item["evidence"][:3]],
                "cookies": item["cookies"],
                "headers": item["headers"],
            }
            for item in analysis["findings"]
        ],
        native_trace_records=analysis["native_trace_records"],
        host_operations=analysis["host_operation_count"],
        warnings=dict(Counter(item.get("kind", "other") for item in analysis["warnings"])),
        capture_warnings=len(json.loads((capture / "capture-warnings.json").read_text())),
    )
    return summary


def main(image, dwell, *urls):
    for url in urls:
        try:
            summary = scan(image, dwell, url)
        except Exception as error:  # noqa: BLE001 - one site's failure must not hide the others
            summary = {"site": url, "exit": None, "error": [f"{type(error).__name__}: {error}"]}
        print("SITE-RESULT " + json.dumps(summary), flush=True)


if __name__ == "__main__":
    main(*sys.argv[1:])
