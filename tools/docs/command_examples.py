"""Example values for every command argument: what the guides write there, else a value the command accepts."""
import re
from html.parser import HTMLParser

LONGEST = 26  # longer values do not fit beside each other on the star map

# Arguments with a grammar of their own; the page shows one example of each kind and links the grammar's page.
PATTERNS = {"pattern", "inner", "outer", "flat", "steep", "left", "right"}
# Here the guides' values would mislead: several words long, or only right for one of many cases.
FIXED = {
    "point": ["aim", "me", "pos1"],
    "command": ["bp edit set stone"],
    "step add command": ["edit set stone"],
    "step insert command": ["edit set stone"],
    "step set command": ["edit set stone"],
    "run command": ["say hello"],
    "commands": ["say hello"],
    "targets": ["@e[distance=..5]", "@e[type=armor_stand]"],
    "system calculate expression": ['"sin(deg(30))*20"', "2+3*4"],
    "mask texture blocks": ["#wool", "#terracotta", "none"],
    "mask transform transform": ["offset 0 1 0", "rotate 90", "none"],
    "pairs": ["stone andesite dirt gravel"],
    "system job id": ["all"],
    "system configuration key": ["output.result"],
    "system configuration value": ["verbose", "summary", "off"],
}
# Values inside the ranges the commands accept, for arguments the guides never fill in.
# A key is an argument's name, or the end of a command and the name.
DEFAULTS = {
    "action": ["size", "range", "target"], "amount": ["2", "4"], "angle": ["90", "180"], "args": ["12"],
    "axes": ["x", "z", "xz"], "axis": ["x", "y", "z"], "biome": ["forest", "desert", "swamp"],
    "block": ["stone", "gold_block"], "blocks": ["#wool", "#terracotta", "none"], "brush": ["sphere stone 5"],
    "clearance": ["0", "2"], "count": ["2", "4"], "crack": ["1", "2"], "crop": ["wheat", "carrots", "potatoes"],
    "data": ["my_pack"], "alias import data": ["wall"], "step on name": ["tower"], "density": ["0.1", "0.3"], "depth": ["5", "9"], "dilate_faces": ["3"],
    "dilate_iterations": ["1"], "dir": ["north", "up"], "distance": ["10", "20"], "dx": ["5", "0"], "dy": ["0", "2"],
    "dz": ["0", "5"], "erode_faces": ["3"], "erode_iterations": ["1"], "expansion": ["mask=!air"],
    "expression": ['"y+=sin(x/5)*3"'], "edit generate expression": ['"x**2+y**2+z**2<1"'],
    "factor": ["2", "0.5"], "file": ["sunset", "logo"],
    "first": ["oak_planks"], "folder": ["pine_trees"], "from": ["3"], "edit remap from": ["stone_bricks"],
    "remap form from": ["slab"], "remap material from": ["oak", "cobblestone"], "alias rename from": ["wall"],
    "height": ["6", "12"], "id": ["minecraft:fancy_oak"], "structure id": ["minecraft:village_plains"],
    "object use id": ["tree"], "image": ["mountain.png"], "index": ["1", "2"], "item": ["diamond_sword", "golden_sword"],
    "iterations": ["1", "2"], "key": ["output.result"], "letter": ["k", "m"], "level": ["15", "8"], "levels": ["1", "2"],
    "light": ["up", "south"], "limit": ["500", "2000"], "line1": ['"BuildPali"'], "line2": ['"2"'], "line3": ['"3"'],
    "line4": ['"4"'], "major_radius": ["10", "20"], "max_y": ["80"], "min_y": ["60"], "minor_radius": ["2", "5"],
    "mode": ["block", "face", "point"], "multiplier": ["2", "0.5"], "name": ["wall"], "names": ["wall"],
    "macro root delete name": ["tower"], "region delete name": ["courtyard"], "number": ["2"], "offset": ["1", "3"],
    "pack": ["my_pack"], "page": ["1", "2"], "palette": ["deepslate,stone,calcite"], "part": ["select"],
    "path": ["edit", "tool"], "pieces": ["8", "16"], "player": ["Steve", "Alex"], "points": ["4", "8"],
    "property": ["facing", "half", "waterlogged"], "query": ["stone", "deepslate"], "radius": ["4", "8", "16"],
    "range": ["128", "512"], "room": ["3", "5"], "rx": ["10"], "ry": ["5"], "rz": ["8"], "scale": ["1", "2"],
    "screen": ["editor"], "second": ["birch_planks"], "seed": ["42"], "sides": ["all", "horizontal", "vertical"],
    "size": ["8", "16"], "slack": ["1.5", "2"], "slope": ["0.5"], "spacing": ["4", "8"],
    "species": ["cherry", "spruce"], "strength": ["5", "10"], "tag": ["12"], "target": ["Steve", "Alex"],
    "tension": ["0.5"], "text": ['"BUILDPALI"'], "thickness": ["1", "2"], "threshold": ["0.5"],
    "time": ["2026-12-01T18:00"], "to": ["1"], "remap form to": ["stairs", "full"], "alias rename to": ["gate"],
    "macro rename to": ["keep"], "transform": ["none", "offset 0 1 0", "rotate 90"], "type": ["oak", "cherry"],
    "edit noise type": ["simplex", "perlin", "ridged"], "brush noise type": ["simplex", "perlin", "ridged"],
    "path surface type": ["smart"], "remove entity type": ["item"], "object delete type": ["tree"],
    "object keep type": ["tree"], "wand mode type": ["sphere"], "types": ["all"], "value": ["stone_bricks"],
    "width": ["5", "9"], "x": ["1.5", "2"], "y": ["1.5", "2"], "z": ["1.5", "2"], "edit flatten y": ["64", "80"],
    "zone": ["Asia/Seoul"],
}


class Code(HTMLParser):
    """The text of every code element of a page."""

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.depth, self.text, self.found = 0, "", []

    def handle_starttag(self, tag, attrs):
        if tag == "code":
            self.depth, self.text = self.depth + 1, ""

    def handle_endtag(self, tag):
        if tag == "code" and self.depth:
            self.depth -= 1
            self.found.append(self.text)

    def handle_data(self, data):
        if self.depth:
            self.text += data


def needed(forms):
    """The argument names of a command's shortest form, without the options."""
    return [a.strip("<>") for a in min(forms, key=len, default="").split() if a != "<opts>"]


def split(line):
    """Words of a command line; quotes and brackets keep their spaces."""
    return re.findall(r"""(?:"[^"]*"|'[^']*'|\([^()]*\)|\[[^\]]*\]|[^\s"'(\[]|[(\[])+""", line)


def collect(html, commands, found):
    """Adds the values that a page's commands give to each argument: found[(path, name)] = {value: times}."""
    parser = Code()
    parser.feed(html)
    for line in "\n".join(parser.found).splitlines():
        match = re.match(r"\s*/bp (.+)", line)
        if not match:
            continue
        given = split(re.split(r"\s+#(?:\s|$)", match[1])[0])
        for end in range(len(given), 0, -1):
            path = " ".join(given[:end])
            if path in commands:
                for name, value in zip(needed(commands[path]), given[end:]):
                    if re.match(r"[a-z_]+=", value) or re.search(r"^\[.*]$|[<>…|$]|\.\.\.", value):
                        break  # an option, or a placeholder such as [name]
                    if len(value) <= LONGEST:
                        times = found.setdefault((path, name), {})
                        times[value] = times.get(value, 0) + 1
                break


def lookup(table, path, name):
    """The entry for the longest end of "path name" that the table has."""
    words = f"{path} {name}".split()
    for start in range(len(words)):
        if " ".join(words[start:]) in table:
            return table[" ".join(words[start:])]
    return next((v for k, v in table.items() if k.endswith(" " + name) and f"{path} {name}".startswith(k[: -len(name)])), None)


def grammar(path, name):
    """Which grammar an argument is written in: "pattern", "mask", "expression", or "" for a plain value."""
    replace = path.endswith("replace")
    if name in PATTERNS or replace and name == "to":
        return "pattern"
    if name == "mask" or replace and name == "from":
        return "mask"
    return "expression" if name == "expression" else ""


def examples(path, name, found):
    """[grammar, value, ...] for one argument; patterns and masks have no values, as the page shows one of each kind."""
    kind = grammar(path, name)
    if kind in ("pattern", "mask"):
        return [kind]
    written = found.get((path, name), {})
    values = lookup(FIXED, path, name) or sorted(written, key=lambda v: -written[v])[:4] or lookup(DEFAULTS, path, name)
    return [kind, *(values or [])]
