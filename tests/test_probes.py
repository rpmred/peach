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


def analyzed(tmp_path, traces, network=()):
    store = Store(tmp_path, new_run_id())
    store.json("network.json", [record("https://shop.test/", kind="Document"), *network])
    for name, text in traces.items():
        store.bytes(f"traces/{name}", text.encode())
    store.finish({"mode": "scan", "status": "captured", "engine": {"family": "chromium"}})
    return analyze(store.directory)


def test_asking_the_page_for_a_selenium_attribute_is_a_probe_and_setting_one_is_not(tmp_path):
    result = analyzed(
        tmp_path,
        {
            "vv8.log": '~0x1\n@?\n$1:"https\\://cdn.shop.test/check.js":x\n'
            '$2:"https\\://cdn.shop.test/tool.js":y\n!1\n'
            'c20:%getAttribute:{54437,HTMLHtmlElement}:"webdriver"\n'
            'c21:%hasAttribute:{54437,HTMLHtmlElement}:"__webdriver_script_fn"\n'
            '!2\nc22:%setAttribute:{54437,HTMLHtmlElement}:"webdriver":"true"\n'
            'c23:%postMessage:{376176,Window}:"webdriver"\n'
        },
    )
    (probe,) = result["automation_probes"]
    assert probe["script"] == "https://cdn.shop.test/check.js"
    assert probe["properties"] == ["__webdriver_script_fn", "webdriver"]


def test_two_inline_scripts_in_one_page_are_two_scripts(tmp_path):
    result = analyzed(
        tmp_path,
        {
            "vv8.log": '~0x1\n@?\n$1:"https\\://shop.test/":first inline\n'
            '$2:"https\\://shop.test/":second inline\n'
            '!1\ng1:{1,Navigator}:"webdriver"\n!2\ng2:{2,Window}:"callPhantom"\n'
        },
    )
    read = sorted(item["properties"] for item in result["automation_probes"])
    assert read == [["callPhantom"], ["webdriver"]]
    names = sorted(item["detector"] for item in result["findings"])
    assert len(names) == 2 and all(
        name.startswith("Unnamed script at https://shop.test/ (") for name in names
    )


def test_the_same_file_running_in_two_frames_is_one_script(tmp_path):
    frame = (
        '~0x{0}\n@?\n$7:"https\\://www.gstatic.com/recaptcha/releases/r1/recaptcha__en.js":same'
        '\n!7\ng1:{{1,Navigator}}:"webdriver"\n'
    )
    result = analyzed(tmp_path, {"page.log": frame.format(1), "frame.log": frame.format(2)})
    (probe,) = result["automation_probes"]
    assert (probe["detector"], probe["scripts"], probe["reads"]) == ("reCAPTCHA", 2, 2)


def test_a_script_is_named_by_text_only_that_products_script_carries(tmp_path):
    result = analyzed(
        tmp_path,
        {
            "vv8.log": '~0x1\n@?\n'
            '$1:"https\\://shop.test/a1/b2":var s = window.bmak["x"]\n'
            '$2:"https\\://cdn.shop.test/bundle.js":// BEGIN ASSET FWCIMAssets - 4.0\n'
            '$3:"https\\://shop.test/":window.ue_csm = window\n'
            # Names a product in its source, and never looks for automation.
            '$4:"https\\://shop.test/app.js":if (window.bmak) track()\n'
            '!1\ng1:{1,Navigator}:"webdriver"\n!2\ng2:{1,Navigator}:"webdriver"\n'
            '!3\ng3:{1,Navigator}:"webdriver"\n!4\ng4:{1,Navigator}:"userAgent"\n'
        },
    )
    named = {item["script"]: item for item in result["automation_probes"]}
    assert {address: item["detector"] for address, item in named.items()} == {
        "https://shop.test/a1/b2": "Akamai",
        "https://cdn.shop.test/bundle.js": "Amazon FWCIM",
        "https://shop.test/": "Amazon CSM",
    }
    assert all(item["attributed_by"] == "source" for item in named.values())
    kinds = {item["detector"]: item["kind"] for item in result["findings"]}
    assert kinds == {
        "Akamai": "access defence",
        "Amazon FWCIM": "the site's own",
        "Amazon CSM": "the site's own",
    }


def test_a_script_that_only_names_automation_tools_is_reported_as_naming_them(tmp_path):
    result = analyzed(
        tmp_path,
        {
            "vv8.log": '~0x1\n@?\n'
            '$1:"https\\://shop.test/chunks/filter.js":'
            "let known = /bot|crawler|HeadlessChrome|PhantomJS/i.test(navigator.userAgent)\n"
            # MathML's mphantom element is not PhantomJS.
            '$2:"https\\://shop.test/chunks/sanitize.js":["mpadded","mphantom","mroot"]\n'
            '$3:"https\\://shop.test/rum.js":dtrum.init(); root.hasAttribute("webdriver")\n'
            '$4:"https\\://cdn.dv.tech/dvbm.js":if (navigator.webdriver) report("Selenium")\n'
            '!1\ng1:{1,Navigator}:"userAgent"\n!4\ng2:{1,Navigator}:"webdriver"\n'
        },
    )
    mentions = {item["script"]: item for item in result["automation_mentions"]}
    # The one seen looking is a probe, not a mention.
    assert set(mentions) == {"https://shop.test/chunks/filter.js", "https://shop.test/rum.js"}
    assert mentions["https://shop.test/chunks/filter.js"]["names"] == [
        "headlesschrome",
        "phantomjs",
    ]
    assert mentions["https://shop.test/rum.js"]["detector"] == "Dynatrace"
    findings = {item["detector"]: item for item in result["findings"]}
    unnamed = findings["Unnamed script at https://shop.test/chunks/filter.js"]
    assert (unnamed["status"], unnamed["confidence"]) == ("mentions", "low")
    assert unnamed["automation_probes"] == []
    dynatrace = findings["Dynatrace"]
    assert (dynatrace["status"], dynatrace["kind"]) == ("mentions", "performance monitoring")
    assert dynatrace["names_in_source"] == ["webdriver"]
    assert findings["DoubleVerify"]["status"] == "executed"


def test_a_flag_the_server_wrote_into_the_page_is_reported_with_its_value(tmp_path):
    store = Store(tmp_path, new_run_id())
    served = (
        '<script>self.__next_f.push([1,"{\\"isBot\\":false,\\"isBotFlag\\":true}"])</script>'
        '<script type="application/json">{"context":{"isBot":"false","isBottom":true}}</script>'
    )
    body = store.body(served.encode(), "text/html")
    page = record("https://shop.test/", kind="Document", main_document=True, body=body)
    store.json("network.json", [page])
    store.bytes("page.html", b'<html>{"isBot":true}</html>')
    store.finish({"mode": "client", "status": "captured", "engine": {"family": "chromium"}})
    result = analyze(store.directory)
    # Read from the page as the server sent it, not from the DOM afterwards.
    assert result["page_flags"] == [
        {"name": "isBot", "value": "false", "count": 2, "page": "https://shop.test/"}
    ]
    (finding,) = result["findings"]
    assert finding["detector"] == "Flag in the page: isBot"
    assert (finding["status"], finding["verdict"]) == ("flagged", "isBot=false")
    assert finding["kind"] == "the site's own" and finding["vendor_verdict_known"] is True
