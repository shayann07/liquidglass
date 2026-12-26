"""mkdocs hooks. Serves the web component (ports/npm) and the tab bar's motion (ports/skia) at /glass/, for the home page."""

import shutil
from pathlib import Path

FILES = [
    "index.mjs", "element.mjs", "engine.mjs", "material.mjs", "optics.mjs",
    "canvas-engine.mjs", "canvaskit.mjs", "LICENSE", "NOTICE",
]

# Long records of raw figures. They are half of the search index, which every visitor downloads, and bury the guides.
UNSEARCHED = {"research/ios27-measurements-raw.md", "research/the-record.md", "development-status.md"}


def on_page_markdown(markdown, page, **_):
    if page.file.src_uri in UNSEARCHED:
        page.meta["search"] = {"exclude": True}


def on_post_build(config, **_):
    source = Path(config["config_file_path"]).parent / "ports" / "npm"
    target = Path(config["site_dir"]) / "glass"
    (target / "vendor" / "skia").mkdir(parents=True, exist_ok=True)
    for name in FILES:
        shutil.copyfile(source / name, target / name)
    for module in (source / "vendor" / "skia").glob("*.mjs"):
        shutil.copyfile(module, target / "vendor" / "skia" / module.name)
    shutil.copyfile(source.parent / "skia" / "selector.mjs", target / "selector.mjs")
