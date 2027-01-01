"""MkDocs hook: pictures load when they come into view, so the one hidden in the current light or dark mode never loads."""
import posixpath
import re
import struct
from pathlib import Path

IMG = re.compile(r'<img\b(?![^>]*\bloading=)([^>]*?)\bsrc="([^":#?]+)([^"]*)"', re.S)


def picture_size(path):
    """Width and height of a PNG or SVG: the page keeps its place for a picture that has not loaded yet."""
    try:
        with open(path, "rb") as f:
            head = f.read(1024)
    except OSError:
        return None
    if head[:8] == b"\x89PNG\r\n\x1a\n":
        return struct.unpack(">II", head[16:24])
    box = re.search(rb'viewBox="0 0 (\d+) (\d+)"', head)
    return (int(box[1]), int(box[2])) if box else None


def on_page_content(html, page, config, files):
    docs = Path(config["docs_dir"])

    def fix(match):
        before, src, rest = match.groups()
        size = picture_size(docs / posixpath.normpath(posixpath.join(page.url, src)))
        dims = f'width="{size[0]}" height="{size[1]}" ' if size and "width=" not in match.group(0) else ""
        return f'<img loading="lazy" {dims}{before}src="{src}{rest}"'

    return IMG.sub(fix, html)
