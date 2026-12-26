import importlib.util
import json
import subprocess
import sys
from pathlib import Path

import pytest

from peach.thumbnail import BAR, HEIGHT


@pytest.fixture(scope="module")
def seen():
    """What happened when the real overlay was opened and each control was worked."""
    if importlib.util.find_spec("_tkinter") is None:
        pytest.skip("This Python has no tkinter")
    driver = Path(__file__).with_name("overlay_driver.py")
    run = subprocess.run([sys.executable, str(driver)], capture_output=True, text=True, timeout=60)
    if run.returncode and "display" in run.stderr:
        pytest.skip("No display")
    assert run.returncode == 0, run.stderr
    return json.loads(run.stdout)


def test_the_desktop_gives_it_no_title_bar_and_it_stays_on_top(seen):
    assert seen["undecorated"] is True
    assert seen["topmost"] is True


def test_buttons_sit_where_each_desktop_keeps_them(seen):
    close, collapse, pause = (seen["buttons"][name][0] for name in ("close", "collapse", "pause"))
    if seen["system"] == "aqua":
        assert close < collapse < pause < seen["width"] / 2
    else:
        assert seen["width"] / 2 < pause < collapse < close


def test_a_frame_is_painted(seen):
    assert seen["first_frame"] == {"shown": 1, "pictured": True}


def test_pointing_at_a_button_lights_it_and_moving_off_puts_it_out(seen):
    assert seen["hover"]["over"] == "pause" and seen["hover"]["cursor"]
    assert seen["hover_off"] == {"over": None, "cursor": ""}


def test_pause_holds_the_picture_and_resuming_shows_the_newest_frame(seen):
    assert seen["paused"] == {"paused": True, "shown": 1, "held": True}
    assert seen["resumed"] == {"paused": False, "shown": 2, "changed": True}


def test_collapse_leaves_only_the_strip_and_expanding_brings_the_page_back(seen):
    assert seen["open_height"] - seen["collapsed"]["height"] == HEIGHT
    assert seen["collapsed"]["height"] < 2 * BAR
    collapsed = {key: seen["collapsed"][key] for key in ("collapsed", "shown", "pictured")}
    assert collapsed == {"collapsed": True, "shown": 2, "pictured": False}
    assert seen["expanded"] == {
        "collapsed": False,
        "height": seen["open_height"],
        "shown": 3,
        "pictured": True,
    }


def test_letting_go_away_from_a_button_does_not_press_it(seen):
    assert seen["released_elsewhere"] == {"paused": False}


def test_it_can_be_dragged_by_its_strip(seen):
    (from_x, from_y), (to_x, to_y) = seen["dragged"]["from"], seen["dragged"]["to"]
    assert (to_x - from_x, to_y - from_y) == (-60, -40)


def test_close_closes_it_and_reports_the_frames_it_painted(seen):
    assert seen["closed"] is True
    assert seen["shown_at_close"] == 3
