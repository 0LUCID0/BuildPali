"""MkDocs hook: links from a site page to a repository file the site leaves out open that file on GitHub instead of a 404."""
import posixpath
import re
from pathlib import Path

LINK = re.compile(r"(?<!!)(\[[^\]\n]*\]\()([^)\s#:]+)(#[^)\s]*)?(\))")


def on_page_markdown(markdown, page, config, files):
    root = Path(__file__).resolve().parents[2]
    docs = Path(config["docs_dir"]).resolve().relative_to(root).as_posix()
    repo = config["repo_url"].rstrip("/")

    def fix(match):
        head, target, anchor, tail = match.groups()
        inside = posixpath.normpath(posixpath.join(posixpath.dirname(page.file.src_uri), target))
        known = files.get_file_from_path(inside)
        if known is not None and not known.inclusion.is_excluded():
            return match.group(0)
        path = posixpath.normpath(posixpath.join(docs, inside))
        if path.startswith("..") or not (root / path).exists():
            return match.group(0)
        kind = "tree" if (root / path).is_dir() else "blob"
        return f"{head}{repo}/{kind}/develop/{path}{anchor or ''}{tail}"

    return LINK.sub(fix, markdown)
