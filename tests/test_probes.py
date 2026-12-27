"""Scripts the engine sees reading automation-only properties, and whose they are.

The records have the shape a real VisibleV8 build wrote when it scanned commercial sites:
a sensor served from an unguessable first-party address that posts back to that address,
an advertiser's verification script, and a page's own inline code with an eval child.
"""

import json

from peach.analysis import analyze
from peach.models import new_run_id
from peach.storage import Store

TRACE = """~0x1abc
@?
$1:"https\\://shop.test/":inline
$2:1:made by eval
$3:"https\\://shop.test/x9/sensor":sensor
$4:"https\\://cdn.dv.tech/dvbm.js":verification
$5:"https\\://shop.test/app.js":application
!1
g10:{206698,Navigator}:"webdriver"
!2
g11:{376176,Window}:"callPhantom"
!3
g12:{376176,Window}:"__webdriver_evaluate"
g13:{376176,Window}:"$cdc_asdjflasutopfhvcZLmcfl_"
g13:{376176,Window}:"$cdc_asdjflasutopfhvcZLmcfl_"
!4
g14:{206698,Navigator}:"webdriver"
!5
g15:{206698,Navigator}:"userAgent"
s16:{376176,Window}:"webdriver":true
"""


def record(url, method="GET", kind="Script", status=200, **extra):
    return {"url": url, "method": method, "resource_type": kind, "status": status, **extra}


def report(tmp_path):
    store = Store(tmp_path, new_run_id())
    store.json(
        "network.json",
        [
            record("https://shop.test/", kind="Document", main_document=True),
            record("https://shop.test/x9/sensor"),
            record("https://shop.test/x9/sensor?n=1", "POST", "XHR", 201, cookies_set=["_abck"]),
            record("https://cdn.dv.tech/dvbm.js"),
            # A cookie on an ordinary download says nothing about the script downloaded.
            record("https://shop.test/app.js", cookies_set=["ak_bmsc"]),
        ],
    )
    store.bytes("traces/vv8.log", TRACE.encode())
    store.finish({"mode": "scan", "status": "captured", "engine": {"family": "chromium"}})
    return analyze(store.directory, tmp_path / "report")


def test_each_probing_script_is_reported_with_what_it_read(tmp_path):
    probes = {item["script"]: item for item in report(tmp_path)["automation_probes"]}
    assert set(probes) == {
        "https://shop.test/",
        "https://shop.test/x9/sensor",
        "https://cdn.dv.tech/dvbm.js",
    }
    page = probes["https://shop.test/"]
    # The eval child is counted with the inline script that made it.
    assert (page["scripts"], page["reads"]) == (2, 2)
    assert page["properties"] == ["callPhantom", "webdriver"]
    assert (page["detector"], page["attributed_by"]) == (None, None)
    sensor = probes["https://shop.test/x9/sensor"]
    assert sensor["properties"] == ["$cdc_asdjflasutopfhvcZLmcfl_", "__webdriver_evaluate"]
    assert sensor["reads"] == 3


def test_a_sensor_is_named_by_the_cookie_its_own_address_answers_with(tmp_path):
    result = report(tmp_path)
    probes = {item["script"]: item for item in result["automation_probes"]}
    sensor = probes["https://shop.test/x9/sensor"]
    assert (sensor["detector"], sensor["attributed_by"]) == ("Akamai", "cookie")
    verification = probes["https://cdn.dv.tech/dvbm.js"]
    assert (verification["detector"], verification["attributed_by"]) == ("DoubleVerify", "address")


def test_findings_say_what_was_seen_and_what_kind_of_product_it_is(tmp_path):
    findings = {item["detector"]: item for item in report(tmp_path)["findings"]}
    assert set(findings) == {"Akamai", "DoubleVerify", "Unnamed script at https://shop.test/"}
    akamai = findings["Akamai"]
    assert (akamai["status"], akamai["kind"]) == ("executed", "access defence")
    assert akamai["evidence"] == ["https://shop.test/x9/sensor"]
    assert akamai["cookies"] == ["_abck", "ak_bmsc"]
    assert akamai["automation_probes"] == ["$cdc_asdjflasutopfhvcZLmcfl_", "__webdriver_evaluate"]
    assert findings["DoubleVerify"]["kind"] == "ad traffic verification"
    assert findings["DoubleVerify"]["automation_probes"] == ["webdriver"]
    unnamed = findings["Unnamed script at https://shop.test/"]
    assert (unnamed["status"], unnamed["kind"]) == ("probing", "unnamed")
    assert unnamed["vendor_verdict_known"] is False


def test_reading_an_ordinary_property_or_writing_a_probed_one_is_not_a_probe(tmp_path):
    result = report(tmp_path)
    assert not any("app.js" in item["script"] for item in result["automation_probes"])
    assert "Read: callPhantom, webdriver" in (tmp_path / "report" / "analysis.html").read_text()


def test_a_capture_with_no_trace_has_no_probes(tmp_path):
    store = Store(tmp_path, new_run_id())
    store.json("network.json", [record("https://shop.test/", cookies_set=["_px3"])])
    store.finish({"mode": "client", "status": "captured", "engine": {"family": "chromium"}})
    result = analyze(store.directory)
    assert result["automation_probes"] == []
    (finding,) = result["findings"]
    assert (finding["status"], finding["automation_probes"]) == ("present", [])
    assert json.dumps(result)
