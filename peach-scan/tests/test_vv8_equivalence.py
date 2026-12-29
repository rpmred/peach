"""The trace parser's fast paths must give exactly what the plain loops they replaced gave."""

import random

from peach.vv8 import _split, _unescape


def split_reference(line, max_parts=None):
    parts, current, escaped = [], [], False
    for char in line:
        if char == ":" and not escaped and (max_parts is None or len(parts) < max_parts):
            parts.append("".join(current))
            current = []
        else:
            current.append(char)
        escaped = char == "\\" and not escaped
    parts.append("".join(current))
    return parts


def unescape_reference(value):
    index, result = 0, []
    while index < len(value):
        if value[index] != "\\" or index + 1 >= len(value):
            result.append(value[index])
            index += 1
            continue
        following = value[index + 1]
        if following == "x" and index + 4 <= len(value):
            try:
                result.append(chr(int(value[index + 2 : index + 4], 16)))
                index += 4
                continue
            except ValueError:
                pass
        if following == "u" and index + 6 <= len(value):
            try:
                result.append(chr(int(value[index + 2 : index + 6], 16)))
                index += 6
                continue
            except ValueError:
                pass
        result.append(
            {"n": "\n", "r": "\r", "t": "\t", ":": ":", "\\": "\\"}.get(following, following)
        )
        index += 2
    return "".join(result)


def samples():
    random.seed(20261226)
    alphabet = ["\\", ":", "x", "u", "n", "4", "1", "f", "g", "+", " ", "_", '"', "\n", "é"]
    yield from ["", ":", "\\", "\\\\:", "a\\:b:c", "\\x4", "\\x41", "\\u00e9", "\\x\\n1", "a:b:c:"]
    for _ in range(4000):
        yield "".join(random.choices(alphabet, k=random.randint(0, 24)))


def test_split_matches_the_plain_loop():
    for line in samples():
        for limit in (None, 0, 1, 2, 5):
            assert _split(line, limit) == split_reference(line, limit), (line, limit)


def test_unescape_matches_the_plain_loop():
    for value in samples():
        assert _unescape(value) == unescape_reference(value), value
