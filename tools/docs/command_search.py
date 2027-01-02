"""MkDocs hook: writes the command search's data from the command tree, its examples, the in-game help and the guides, and gives every command a link target."""
import html as htmllib
import json
import logging
import math
import re
from html.parser import HTMLParser
from pathlib import Path

from mkdocs.exceptions import PluginError
from mkdocs.utils import get_relative_url

ROOT = Path(__file__).resolve().parents[2]
TREE = ROOT / "docs/spec/command-tree.txt"
EXAMPLES = ROOT / "docs/spec/command-examples.json"  # GivenCommandsTest puts each one through the command tree
LANG = ROOT / "core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang"
DATA = "assets/commands.json"
PLACE = '<div class="bp-commands"></div>'
log = logging.getLogger("mkdocs.hooks.command_search")

# Pages that are not about one group of commands, so they are never "the guide" of a command.
NOT_GUIDES = {"COMMAND_GUIDE", "EDITOR_GUI_GUIDE", "FROM_WORLDEDIT", "FROM_AXIOM", "DEVELOPER_API_GUIDE", "CONTRIBUTING_GUIDE"}
# What an argument is written in -> the page that explains it.
ARGUMENT_PAGES = {
    "pattern": "PATTERNS_REFERENCE", "mask": "MASKS_REFERENCE", "expression": "EXPRESSIONS_REFERENCE", "opts": "GETTING_STARTED",
}

commands = {}  # path without "bp" -> its argument forms
sections = []  # (url, title, {path: times used}) of every guide section
pages = {}  # page name -> url
rows = set()  # commands that have a row in the command reference


class Sections(HTMLParser):
    """Splits a page into (heading id, heading, text) at h1 to h3."""

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.found, self.id, self.title, self.text = [], "", "", ""
        self.in_heading = self.in_permalink = False

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag in ("h1", "h2", "h3"):
            self.flush()
            self.id, self.title, self.in_heading = attrs.get("id", ""), "", True
        elif tag == "a" and "headerlink" in (attrs.get("class") or ""):
            self.in_permalink = True

    def handle_endtag(self, tag):
        if tag in ("h1", "h2", "h3"):
            self.in_heading = False
        elif tag == "a":
            self.in_permalink = False

    def handle_data(self, data):
        if self.in_heading and not self.in_permalink:
            self.title += data
        self.text += data

    def flush(self):
        if self.id:
            self.found.append((self.id, self.title.strip(), self.text))
        self.text = ""


def read_tree():
    lines = [line.strip() for line in TREE.read_text(encoding="utf-8").splitlines()]
    lines = [line for line in lines if line and not line.endswith("-> (redirect)")]
    prefixes = {" ".join(words[:i]) for words in map(str.split, lines) for i in range(1, len(words))}
    found = {}
    for line in lines:
        path, _, form = line.partition(" <")
        if line in prefixes or not path.startswith("bp "):
            continue
        forms = found.setdefault(path[3:], [])
        if form:
            forms.append("<" + form)
    return found


def anchor(path):
    return "bp-" + path.replace(" ", "-")


def uses(text):
    """How often each command is written in the text, each time counted for the longest command that fits."""
    count = {}
    for match in re.finditer(r"/bp((?: [\w-]+)+)", text):
        words = match[1].split()
        for end in range(len(words), 0, -1):
            path = " ".join(words[:end])
            if path in commands:
                count[path] = count.get(path, 0) + 1
                break
    return count


def on_pre_build(config):
    commands.clear()
    commands.update(read_tree())
    sections.clear()
    pages.clear()
    rows.clear()
    if not commands:
        raise PluginError(f"command_search: no commands in {TREE}")


def on_page_content(html, page, config, files):
    name = Path(page.file.src_uri).stem
    pages[name] = page.url
    if name.endswith("_GUIDE") and name not in NOT_GUIDES or name == "GETTING_STARTED":
        parser = Sections()
        parser.feed(html)
        parser.flush()
        for target, title, text in parser.found:
            sections.append((name, f"{page.url}#{target}", title, uses(text)))
    if name == "COMMANDS":
        def target_row(match):
            path = htmllib.unescape(match[1])
            if path not in commands or path in rows:
                return match[0]
            rows.add(path)
            return match[0].replace("<tr>", f'<tr id="{anchor(path)}">', 1)

        html = re.sub(r"<tr>\s*<td><code>/bp ([^<]+)</code>", target_row, html)
        html = html.replace("</h1>", "</h1>\n" + PLACE, 1)
    source = get_relative_url(DATA, page.url)
    return html.replace(PLACE, f'<div class="bp-commands" data-src="{source}"></div>')


def on_post_build(config):
    english = config["theme"]["language"] == "en"
    files = ["en_us", "ko_kr"] if english else ["ko_kr", "en_us"]
    texts, other = (json.loads((LANG / f"{f}.json").read_text(encoding="utf-8")) for f in files)

    def help_text(lang, path):
        key = path.replace(" ", ".")
        return re.sub("§.", "", lang.get(f"help.cmd.{key}") or lang.get(f"help.category.{key}.desc", ""))

    examples = json.loads(EXAMPLES.read_text(encoding="utf-8"))
    listed = []
    for path in sorted(commands):
        found = [(s[3][path], s) for s in sections if path in s[3] and s[0] != "GETTING_STARTED"]
        # The group's own guide comes first (EDIT_GUIDE for /bp edit), then the section that writes the command most.
        own = path.split()[0].upper()
        best = max(found, key=lambda f: (own in f[1][0].split("_"), f[0]))[1] if found else None
        weight = round(math.log1p(sum(n for n, _ in found)), 2)
        values = examples["commands"].get(path, {})
        shortest = min(commands[path], key=len, default="").replace("<opts>", "").split()
        if [f"<{a}>" for a in values] != shortest:
            log.warning("command_search: the examples of '%s' are not for %s", path, shortest)
        listed.append([path, commands[path], help_text(texts, path), help_text(other, path),
                       [best[1], best[2]] if best else None, weight, values, examples["words"].get(path, [])])
    groups = {" ".join(p.split()[:i]) for p in commands for i in range(1, len(p.split()))}

    links = {argument: pages[name] for argument, name in ARGUMENT_PAGES.items() if name in pages}
    options = [s[1] for s in sections if s[0] == "GETTING_STARTED" and re.search("옵션|Options", s[2])]
    if options:
        links["opts"] = options[0]
    for argument in ARGUMENT_PAGES.keys() - links.keys():
        log.warning("command_search: no page explains '%s'", argument)
    for path in sorted(commands.keys() - rows):
        log.warning("command_search: '%s' has no row in COMMANDS.md", path)

    data = {"reference": pages.get("COMMANDS", ""), "arguments": links, "kinds": examples["kinds"], "functions": examples["functions"],
            "groups": {g: help_text(texts, g) for g in sorted(groups)}, "commands": listed}
    target = Path(config["site_dir"]) / DATA
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
