#!/usr/bin/env python3
"""Fail if README/docs reference repository files or images that git does not track.

mkdocs --strict checks relative links, but the site also links to research material by absolute
GitHub/raw URLs. Check main, the development branch and pinned SHA links, plus relative images,
against `git ls-files`: the target must be tracked or contain tracked files. This is an offline
path check; rendered-page verification separately confirms pinned remote images actually load.

Run from anywhere inside the repository:  python .github/scripts/check_repo_links.py
"""

import re
import subprocess
import sys
from pathlib import Path
from urllib.parse import unquote

LINK = re.compile(
    r"https://(?:github\.com/shayann07/liquidglass/(?:blob|tree|raw)/|"
    r"raw\.githubusercontent\.com/shayann07/liquidglass/)"
    r"(?:main|codex/atlas-stabilization|[0-9a-f]{7,40})/([^\s)\]>\"'`]+)"
)
# An unquoted "a: b" value is not YAML: mkdocs then prints the whole front matter on the page.
BROKEN_FRONT_MATTER = re.compile(r"^[a-z_]+: (?![\"'>|\[{]).*: ")
IMAGE = re.compile(r"!\[[^\]]*\]\(([^\s)]+)")


def main() -> int:
    root = Path(
        subprocess.run(
            ["git", "rev-parse", "--show-toplevel"],
            check=True, capture_output=True, text=True,
        ).stdout.strip()
    )
    tracked = set(
        subprocess.run(
            ["git", "ls-files", "-z"],
            cwd=root, check=True, capture_output=True, text=True,
        ).stdout.split("\0")
    )
    tracked.discard("")
    dirs = {str(Path(p).parent.as_posix()) for p in tracked}
    for d in list(dirs):
        parts = d.split("/")
        for i in range(1, len(parts)):
            dirs.add("/".join(parts[:i]))

    dead = []
    checked = 0
    for md in [root / "README.md", *sorted((root / "docs").rglob("*.md"))]:
        rel = md.relative_to(root).as_posix()
        in_front_matter = False
        for lineno, line in enumerate(md.read_text(encoding="utf-8").splitlines(), 1):
            if line == "---" and (lineno == 1 or in_front_matter):
                in_front_matter = lineno == 1
            elif in_front_matter and BROKEN_FRONT_MATTER.match(line):
                dead.append(f"{rel}:{lineno}: quote this front matter value, it contains a colon")
            for match in LINK.finditer(line):
                path = match.group(1).split("#", 1)[0].split("?", 1)[0]
                path = unquote(path).rstrip("/")
                checked += 1
                if path in tracked or path in dirs:
                    continue
                dead.append(f"{rel}:{lineno}: {path}")
            for match in IMAGE.finditer(line):
                target = match.group(1)
                if "://" in target or target.startswith("data:"):
                    continue
                checked += 1
                try:
                    path = (md.parent / unquote(target.split("#", 1)[0])).resolve().relative_to(root).as_posix()
                except ValueError:
                    dead.append(f"{rel}:{lineno}: image outside repository: {target}")
                    continue
                if path not in tracked:
                    dead.append(f"{rel}:{lineno}: untracked image: {path}")

    if dead:
        print(f"{len(dead)} broken reference(s) or front matter:")
        for entry in dead:
            print(f"  {entry}")
        return 1
    print(f"OK: {checked} repository links and visual references in README/docs point at tracked paths.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
