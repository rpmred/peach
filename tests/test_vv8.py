import hashlib

from peach.vv8 import TraceReader


def test_native_id_parent_chain_and_hash(tmp_path):
    log = tmp_path / "native.log"
    log.write_text('''$1:http\\://lab.test/loader.js:navigator.userAgent
!s1
g0:navigator:webdriver
$2:1:eval('document.cookie')
!s2
c0:fetch:window
$3:2:new Function(navigator.userAgent)
!s3
g0:navigator:userAgent
''')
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
