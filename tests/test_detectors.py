from peach.analysis import analyze, extract_evidence
from peach.models import new_run_id
from peach.storage import Store


def record(url, **extra):
    return {"url": url, "method": "GET", "status": 200, "resource_type": "Script", **extra}


def by_detector(network):
    return {item["detector"]: item for item in extract_evidence(network, [])}


def test_a_products_cookie_shows_it_is_present_without_its_script():
    found = by_detector(
        [
            record("https://shop.test/", cookies_set=["_abck", "bm_sz", "session"]),
            record("https://shop.test/api", cookies_sent=["_abck"]),
        ]
    )
    assert set(found) == {"Akamai"}
    akamai = found["Akamai"]
    assert (akamai["status"], akamai["confidence"]) == ("present", "medium")
    assert akamai["cookies"] == ["_abck", "bm_sz"] and akamai["headers"] == []
    assert akamai["evidence"] == ["https://shop.test/", "https://shop.test/api"]
    assert akamai["vendor_verdict_known"] is False and akamai["inferred_block"] is False


def test_prefixes_headers_and_cookies_set_on_a_redirect_hop_count():
    hop = {"url": "https://shop.test/", "status": 302, "cookies_set": ["visid_incap_12345"]}
    found = by_detector(
        [
            record("https://shop.test/home", redirects=[hop]),
            record("https://shop.test/a", request_headers={"x-kpsdk-ct": "t"}),
            record("https://shop.test/b", response_headers={"cf-mitigated": "challenge"}),
            record("https://shop.test/c", cookies_set=["__cf_bm"]),
        ]
    )
    assert found["Imperva"]["cookies"] == ["visid_incap_12345"]
    assert found["Kasada"]["headers"] == ["x-kpsdk-ct"]
    cloudflare = found["Cloudflare Bot Management"]
    assert (cloudflare["cookies"], cloudflare["headers"]) == (["__cf_bm"], ["cf-mitigated"])


def test_a_script_url_outranks_a_cookie_and_keeps_the_cookie_as_evidence():
    found = by_detector(
        [
            record("https://js.datadome.co/tags.js"),
            record("https://shop.test/", cookies_set=["datadome"]),
        ]
    )
    assert found["DataDome"]["status"] == "loaded"
    assert found["DataDome"]["evidence"] == ["https://js.datadome.co/tags.js"]
    assert found["DataDome"]["cookies"] == ["datadome"]


def test_lookalike_names_are_not_evidence():
    assert by_detector(
        [
            record("https://shop.test/static/add.js", cookies_set=["datadome_backup", "my_px3"]),
            record("https://shop.test/x", response_headers={"x-datadome-like": "1"}),
        ]
    ) == {}


def test_new_products_are_found_by_url():
    found = by_detector(
        [
            record("https://js.hcaptcha.com/1/api.js"),
            record("https://client-api.arkoselabs.com/v2/api.js"),
            record("https://shop.test/_Incapsula_Resource?SWJIYLWA=1"),
        ]
    )
    assert set(found) == {"hCaptcha", "Arkose Labs", "Imperva"}


def test_analysis_of_a_capture_reports_cookie_evidence(tmp_path):
    store = Store(tmp_path, new_run_id())
    store.json("network.json", [record("https://shop.test/", cookies_set=["_px3"])])
    store.finish({"mode": "client", "status": "captured", "engine": {"family": "chromium"}})
    (finding,) = analyze(store.directory)["findings"]
    assert (finding["detector"], finding["status"]) == ("HUMAN / PerimeterX", "present")
