import hashlib

from peach.vv8 import TraceReader


def test_native_id_parent_chain_and_hash(tmp_path):
    log = tmp_path / "native.log"
    log.write_text("""$1:http\\://lab.test/loader.js:navigator.userAgent
!s1
g0:navigator:webdriver
$2:1:eval('document.cookie')
!s2
c0:fetch:window
$3:2:new Function(navigator.userAgent)
!s3
g0:navigator:userAgent
""")
    scripts = TraceReader().read(log)
    assert len(scripts) == 3
    assert scripts[0].url == "http://lab.test/loader.js"
    assert scripts[2].parent_chain == [2, 1]
    assert scripts[0].source_sha256 == hashlib.sha256(b"navigator.userAgent").hexdigest()
    assert scripts[2].active_lines


def test_missing_src_records_have_explicit_warning(tmp_path):
    path = tmp_path / "native.log"
    path.write_text("$broken\n")
    reader = TraceReader()
    assert reader.read(path) == []
    assert reader.warnings


def test_official_isolate_origin_records_keep_same_script_id_separate(tmp_path):
    log = tmp_path / "native.log"
    log.write_text(
        "~0xaaa\n"
        '@"http\\://lab.test/":tokenA\n'
        '$1:"http\\://lab.test/main.js":navigator.userAgent\n'
        "!1\n"
        "g0:Navigator:userAgent\n"
        "~0xbbb\n"
        '@"blob\\:http\\://lab.test/worker":tokenB\n'
        '$1:"blob\\:http\\://lab.test/worker":self.navigator.platform\n'
        "!1\n"
        "g0:WorkerNavigator:hardwareConcurrency\n"
    )
    reader = TraceReader()
    scripts = reader.read(log)
    assert len(scripts) == 2
    assert reader.isolates == ["0xaaa", "0xbbb"]
    assert {script.isolate_id for script in scripts} == {"0xaaa", "0xbbb"}
    assert {script.url for script in scripts} == {
        "http://lab.test/main.js",
        "blob:http://lab.test/worker",
    }
    assert all(script.source_sha256 for script in scripts)
    origins = {script.origin for script in scripts}
    assert "http://lab.test/" in origins
    assert "blob:http://lab.test/worker" in origins
    operations = [op for s in scripts for op in s.operations]
    assert len(operations) == 2
    assert {op["isolate_id"] for op in operations} == {"0xaaa", "0xbbb"}


def test_origin_question_mark_is_explicit_not_fabricated(tmp_path):
    log = tmp_path / "native.log"
    log.write_text('~0x1\n@?\n$1:"/a.js":navigator.userAgent\n!1\ng1:navigator:userAgent\n')
    reader = TraceReader()
    scripts = reader.read(log)
    assert scripts[0].origin == "?"
    assert scripts[0].operations[0]["origin"] == "?"


def test_operations_read_as_before_and_repeats_share_their_text(tmp_path):
    log = tmp_path / "native.log"
    log.write_text(
        '~0x1\n@"http\\://lab.test/":tok\n$1:"http\\://lab.test/a.js":x\n!1\n'
        + 'g7:{Navigator}:"userAgent"\n' * 3
        + 'c9:{Canvas}:"toDataURL"\n'
    )
    reader = TraceReader()
    (script,) = reader.read(log)
    first, second, third, last = script.operations
    assert first["kind"] == "g" and first["line"] == 5 and first.get("origin") == "http://lab.test/"
    assert list(first["fields"]) == ["7", "{Navigator}", '"userAgent"']
    assert first.get("missing", "default") == "default"
    assert second["fields"] is first["fields"] is third["fields"]
    assert script.observed_properties[0] is script.observed_properties[2]
    assert [op["line"] for op in script.operations] == [5, 6, 7, 8]
    assert list(last["fields"]) == ["9", "{Canvas}", '"toDataURL"']
    serialized = reader.serialize()[0]["operations"][0]
    assert serialized["isolate_id"] == "0x1" and list(serialized["fields"])[1] == "{Navigator}"


def test_characters_written_as_two_utf16_escapes_are_put_back_together(tmp_path):
    log = tmp_path / "native.log"
    log.write_text(
        '~0x1\n@?\n$1:"https\\://shop.test/a.js":var face = "\\ud83d\\ude00"\n'
        '$2:"https\\://shop.test/b.js":var half = "\\ud83d"\n'
    )
    whole, half = TraceReader().read(log)
    assert whole.source_sha256 == hashlib.sha256('var face = "😀"'.encode()).hexdigest()
    assert half.source_sha256 == hashlib.sha256('var half = "\ufffd"'.encode()).hexdigest()
