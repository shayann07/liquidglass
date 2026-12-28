"""mkdocs hooks. Serves the web component (ports/npm) and the tab bar's motion (ports/skia) at /glass/, for the home page."""

import posixpath
import re
import shutil
from pathlib import Path
from urllib.parse import quote, unquote

FILES = [
    "index.mjs", "element.mjs", "engine.mjs", "material.mjs", "optics.mjs",
    "canvas-engine.mjs", "canvaskit.mjs", "LICENSE", "NOTICE",
]

# Long records of raw figures. They are half of the search index, which every visitor downloads, and bury the guides.
UNSEARCHED = {"research/ios27-measurements-raw.md", "research/the-record.md", "development-status.md"}


def on_page_markdown(markdown, page, **_):
    if page.file.src_uri in UNSEARCHED:
        page.meta["search"] = {"exclude": True}


def on_page_context(context, page, **_):
    """The front page draws its own sections, so the menu must not list the headings of the text it replaces."""
    if page.is_homepage:
        page.toc.items = []
    return context


def on_page_content(html, page, config, **_):
    """Pictures written as <img src="assets/..."> in a guide work on GitHub; on the site the page sits one folder deeper, so the link is rewritten."""

    def relink(match):
        written = match.group(2)
        if re.match(r"[a-z]+:|/|#", written):
            return match.group(0)
        # What follows the path (?v=1, #icon) is no part of the file's name.
        name, suffix = re.match(r"([^?#]*)(.*)", written, re.S).groups()
        source = unquote(name)
        docs = Path(config["docs_dir"])
        target = posixpath.normpath(posixpath.join(posixpath.dirname(page.file.src_uri), source))
        if (docs / target).is_file():
            return match.group(1) + quote(posixpath.relpath(target, page.url.rstrip("/") or ".")) + suffix + '"'
        built = posixpath.normpath(posixpath.join(page.url, source))
        if (docs / built).is_file():
            return match.group(0)
        raise SystemExit(f"{page.file.src_uri}: no picture at {source}")

    return re.sub(r'(<img\b[^>]*?\bsrc=")([^"]+)"', relink, html)


def on_post_build(config, **_):
    source = Path(config["config_file_path"]).parent / "ports" / "npm"
    target = Path(config["site_dir"]) / "glass"
    (target / "vendor" / "skia").mkdir(parents=True, exist_ok=True)
    for name in FILES:
        shutil.copyfile(source / name, target / name)
    for module in (source / "vendor" / "skia").glob("*.mjs"):
        shutil.copyfile(module, target / "vendor" / "skia" / module.name)
    shutil.copyfile(source.parent / "skia" / "selector.mjs", target / "selector.mjs")
