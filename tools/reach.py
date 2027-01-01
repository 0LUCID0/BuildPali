"""Classes in the GUI module that nothing reaches from the mod's entry points.

Run: python tools/reach.py  (from anywhere; it finds the repo from its own path)
A single reference is not enough to call a class live — clusters reference only each other — so this walks
from the client initializer, both mixin configs, and every GUI class the core module names. Mentions inside
comments do not count (a package-info that {@link}s a class does not keep it alive).
"""

import os, re, json, sys, collections

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))).replace("\\", "/")
SRC_DIRS = [("gui/common/src/main/java", "main"), ("gui/mod-fabric-1_21_1/src/main/java", "main"),
            ("gui/mod-fabric-1_21_1/src/client/java", "main"),
            ("gui/common/src/test/java", "test"), ("gui/mod-fabric-1_21_1/src/test/java", "test")]

files = {}   # path -> (kind, text)
for d, kind in SRC_DIRS:
    for base, _, names in os.walk(os.path.join(ROOT, d)):
        for n in names:
            if n.endswith(".java"):
                p = os.path.join(base, n).replace("\\", "/")
                with open(p, encoding="utf-8", errors="replace") as fh:
                    files[p] = (kind, fh.read())

# top-level class per file (by file name), main sources only
owner = {}
for p, (kind, t) in files.items():
    name = os.path.basename(p)[:-5]
    if name == "package-info": continue
    owner.setdefault(name, []).append((p, kind))

names = set(n for n in owner)
word = re.compile(r"\b([A-Z][A-Za-z0-9_]*)\b")

refs = {}   # file -> set of class names it mentions (other than its own)
for p, (kind, t) in files.items():
    me = os.path.basename(p)[:-5]
    body = re.sub(r"(?s)/\*.*?\*/|//[^\n]*", "", t)   # strip comments: a name in prose isn't a use
    found = set(w for w in word.findall(body) if w in names and w != me)
    refs[p] = found

# entry points: the mod's initializer, mixins, and anything a non-gui module names
entries = set()
for jn in ["gui/mod-fabric-1_21_1/src/client/resources/buildpali-gui.accessors.mixins.json",
           "gui/mod-fabric-1_21_1/src/client/resources/buildpali-gui.client.mixins.json"]:
    j = json.loads(re.sub(r"(?m)//.*$", "", open(os.path.join(ROOT, jn), encoding="utf-8").read()))
    pkg = j.get("package", "")
    for key in ("mixins", "client", "server"):
        for m in j.get(key, []):
            entries.add(m.split(".")[-1])
entries.add("GuiClientInitializer")

# also: gui classes named from core or api sources (cross-module use)
for d in ("api", "core"):
    for base, _, ns in os.walk(os.path.join(ROOT, d)):
        if "/build/" in base.replace("\\", "/") or "\build\\" in base: continue
        for n in ns:
            if not n.endswith(".java"): continue
            t = open(os.path.join(base, n), encoding="utf-8", errors="replace").read()
            for w in set(word.findall(t)):
                if w in names: entries.add(w)

# BFS over main sources
reach = set()
queue = collections.deque(e for e in entries if e in owner)
while queue:
    c = queue.popleft()
    if c in reach: continue
    reach.add(c)
    for p, kind in owner.get(c, []):
        if kind != "main": continue
        for r in refs.get(p, ()):
            if r not in reach: queue.append(r)

main_classes = sorted(c for c, v in owner.items() if any(k == "main" for _, k in v))
dead = [c for c in main_classes if c not in reach]
# which of the dead are named by tests only
test_named = set()
for p, (kind, t) in files.items():
    if kind != "test": continue
    for w in refs[p]: test_named.add(w)
print("main classes: %d, reachable: %d, unreachable: %d" % (len(main_classes), len(reach & set(main_classes)), len(dead)))
for c in dead:
    where = [p for p, k in owner[c] if k == "main"]
    print(("  TEST-ONLY " if c in test_named else "  UNUSED    ") + c + "  " + where[0].replace(ROOT + "/", ""))
