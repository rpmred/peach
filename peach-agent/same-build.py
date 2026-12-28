"""Fail if the agent committed into the extension is not what this source builds.

Kotlin writes the same JavaScript in a different order from one build to the next, so the
files are compared by the words they hold and how often, not byte for byte.
"""

import re
import sys
from collections import Counter
from pathlib import Path

built, shipped = Path(sys.argv[1]), Path(sys.argv[2])
names = sorted(path.name for path in built.glob("*.mjs"))
if names != sorted(path.name for path in shipped.glob("*.mjs")):
    sys.exit(f"Different files: built {names}")
for name in names:
    words = [
        Counter(re.findall(r"\w+|[^\w\s]", (folder / name).read_text()))
        for folder in (built, shipped)
    ]
    if words[0] != words[1]:
        changed = (words[0] - words[1]) + (words[1] - words[0])
        sys.exit(
            f"{name} differs from the source's build. Run: gradle extensionAgent. {changed.most_common(8)}"
        )
print(f"{len(names)} files hold the same code as the source's build")
