"""Checks with the real permission and claim mods on a dedicated server of our own: LuckPerms, Flan, Open Parties and Claims.

Parts:
- the mods' jars come from a folder given on the command line (nothing is downloaded) and go into a server made for this run
- program: an outside program over MCP when its owner loses a right, and under the limits of the owner's group
- luckperms: every node denied and granted, the limits of a group, a change while the player is in the game
- flan, opac: another player's claim against blocks, biomes, entities, paste, brush, undo and navigate up, also when the
  player has left before the edit begins
- left_limit: the block limit of a group for an edit whose player has left
- together: all mods at once, then the server without them
"""
import argparse
import glob
import json
import os
import re
import shutil
import struct
import sys
import time
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import server_safety as base  # noqa: E402
from server_safety import check, pack_string, select, texts  # noqa: E402

JARS = {
    "luckperms": ["LuckPerms-*.jar"],
    "flan": ["flan-*.jar"],
    "ai": [],
    "opac": ["open-parties-and-claims-*.jar", "ForgeConfigAPIPort-*.jar"],
}
# one command for each node that no other node is asked for
NODE_COMMANDS = {
    "buildpali.selection": "selection pos1 0 100 0",
    "buildpali.edit": "edit set stone",
    "buildpali.navigate": "navigate up 2",
    "buildpali.generate": "generate sphere stone 2 at=4,140,4",
    "buildpali.clipboard": "clipboard info",
    "buildpali.schematic": "schematic list",
    "buildpali.brush": "tool brush sphere stone 3",
    "buildpali.history": "history list",
    "buildpali.config": "system report",
    "buildpali.alias.manage": "custom alias delete anns",
    "buildpali.args.global": "custom arguments global list",
}
# nodes inside /bp custom, which asks for its own first
INSIDE_CUSTOM = ("buildpali.alias.manage", "buildpali.args.global")
# Flan asks for a newer Fabric API than the one the mod is built with
FABRIC_API = "fabric-api-0.116.18+1.21.1.jar"


def put_mods(folder, mods_from, names):
    """The jars of {@code names} in the server's mods folder, and none of the others."""
    for patterns in JARS.values():
        for pattern in patterns:
            for old in glob.glob(os.path.join(folder, "mods", pattern)):
                os.remove(old)
    newer = glob.glob(os.path.join(os.path.expanduser("~"), ".gradle", "caches", "modules-2", "files-2.1", "**", FABRIC_API), recursive=True)
    if not newer:
        sys.exit(f"{FABRIC_API} is not in the Gradle cache")
    for old in glob.glob(os.path.join(folder, "mods", "fabric-api-*.jar")):
        os.remove(old)
    shutil.copy2(newer[0], os.path.join(folder, "mods"))
    for old in glob.glob(os.path.join(folder, "mods", "buildpali-ai-*.jar")):
        os.remove(old)
    if "ai" in names:
        ours = [j for j in glob.glob(os.path.join(base.bench.REPO_ROOT, "ai", "mod-fabric-1_21_1", "build", "libs", "buildpali-ai-*.jar"))
                if not j.endswith(("-dev.jar", "-sources.jar", "-all.jar"))]
        if len(ours) != 1:
            sys.exit(f"{len(ours)} AI jars built; run :ai:mod-fabric-1_21_1:remapJar")
        shutil.copy2(ours[0], os.path.join(folder, "mods"))
    for name in names:
        for pattern in JARS[name]:
            found = glob.glob(os.path.join(mods_from, pattern))
            if len(found) != 1:
                sys.exit(f"{pattern}: {len(found)} jars in {mods_from}, one needed")
            shutil.copy2(found[0], os.path.join(folder, "mods"))


def said(p, line, seconds=1.0):
    """What the player is told after one /bp line."""
    before = len(p.messages())
    p.bp(line)
    time.sleep(seconds)
    return texts(p)[before:]


def refused(answers):
    """The game hides a command its player may not use: it is unknown to them, in survival with the reason. Somebody else's
    alias is no alias to a player without the right over it."""
    return any("command.unknown" in a or "buildpali.survival" in a or "No alias named" in a or "Unknown or incomplete command" in a for a in answers)


def lp(s, line):
    s.rc.cmd("lp " + line)
    time.sleep(0.4)


def luckperms(s):
    p, ann = s.player("Nora", op=False), s.player("Ann", op=True)
    wrong = []
    for node, line in NODE_COMMANDS.items():
        theirs = node == "buildpali.alias.manage"   # the right over an alias of someone else
        if theirs:
            said(ann, "custom alias add anns edit set stone")
        lp(s, f"user Nora permission set buildpali.custom {str(node in INSIDE_CUSTOM).lower()}")
        time.sleep(2.2)
        if not refused(said(p, line)):
            wrong.append(f"{node} open to anyone: {texts(p)[-3:]}")
        lp(s, f"user Nora permission set {node} true")
        time.sleep(2.2)   # an answer is kept for two seconds
        got = said(p, line)
        if refused(got):
            wrong.append(f"{node} granted but {got}")
        lp(s, f"user Nora permission set {node} false")
        if theirs:
            said(ann, "custom alias add anns edit set stone")
        s.rc.cmd("op Nora")
        time.sleep(2.2)
        if not refused(said(p, line)):
            wrong.append(f"{node} denied to an operator but allowed")
        s.rc.cmd("deop Nora")
        lp(s, f"user Nora permission unset {node}")
        time.sleep(2.2)
    ann.close()
    check("luckperms.nodes_deny_and_grant_while_online", not wrong, wrong or f"{len(NODE_COMMANDS)} nodes")

    # survival: only the node opens the tools
    lp(s, "user Nora permission set buildpali.edit true")
    s.rc.cmd("gamemode survival Nora")
    time.sleep(2.2)
    shut = refused(said(p, "edit set stone"))
    lp(s, "user Nora permission set buildpali.survival true")
    time.sleep(2.2)
    check("luckperms.survival", shut and not refused(said(p, "edit set stone")))
    s.rc.cmd("gamemode creative Nora")
    limits(s, p)
    p.close()
    time.sleep(1)


def limits(s, p):
    lp(s, "creategroup small")
    lp(s, "creategroup big")
    for node in ("selection", "edit", "generate", "history", "brush", "navigate", "limits.small"):
        lp(s, f"group small permission set buildpali.{node} true")
    lp(s, "group big permission set buildpali.limits.big true")
    lp(s, "user Nora parent add small")
    time.sleep(2.2)
    s.rc.cmd("fill 0 100 0 20 103 20 air")
    select(p, (0, 100, 0), (9, 100, 9))
    told = said(p, "edit set gold_block")
    over = not s.has((0, 100, 0), "gold_block") and any("maxBlocksPerEdit" in t for t in told)
    told2 = said(p, "system job confirm")
    over &= not s.has((0, 100, 0), "gold_block")
    check("limits.blocks_of_one_edit", over, told + told2)
    select(p, (0, 100, 0), (6, 100, 6))
    said(p, "edit set gold_block")
    check("limits.an_edit_under_it_runs", s.has((6, 100, 6), "gold_block"))
    told = said(p, "tool brush sphere stone 5")
    check("limits.radius", any("limit (3)" in t for t in told), told)
    for block in ("stone", "dirt", "glass", "sand", "gold_block"):
        said(p, "edit set " + block, 0.5)
    for _ in range(5):
        said(p, "history undo", 0.5)
    # three steps are kept: back from gold through sand and glass to dirt
    check("limits.undo_steps", s.has((0, 100, 0), "dirt"), texts(p)[-2:])
    lp(s, "user Nora parent add big")
    time.sleep(2.2)
    select(p, (0, 100, 0), (9, 100, 9))
    said(p, "edit set gold_block")
    check("limits.the_largest_of_two_groups_while_online", s.has((9, 100, 9), "gold_block"), texts(p)[-2:])
    lp(s, "user Nora parent remove big")
    lp(s, "user Nora parent remove small")


def every_edit(s):
    """A player whose group may change 50 blocks at once: whatever the edit is, all of it or nothing is written."""
    p = s.player("Nora", op=True)
    s.rc.cmd("gamemode creative Nora")
    s.rc.cmd("fill 0 99 0 31 99 31 dirt")
    s.rc.cmd("fill 0 100 0 31 115 31 air")
    lo, hi = (0, 100, 0), (9, 100, 9)

    def untouched(y0=100, y1=115):
        """Whether those layers are as they were copied."""
        return "passed" in s.rc.cmd(f"execute if blocks 0 {y0} 0 31 {y1} 31 0 {y0 + 100} 0 all").lower()

    def copy_of_now():   # what the boxes are compared with
        s.rc.cmd("clone 0 84 0 31 99 31 0 184 0")
        s.rc.cmd("clone 0 100 0 31 115 31 0 200 0")

    s.rc.cmd("fill 22 104 22 26 108 26 emerald_block")   # 125 blocks in the air: an object
    copy_of_now()
    # without a group the same edits run: the check means something only then
    lp(s, "creategroup small")
    lp(s, "group small permission set buildpali.limits.small true")
    lp(s, "creategroup one")
    lp(s, "group one permission set buildpali.limits.one true")
    # a schematic and a clipboard of 100 blocks, made before the limit
    s.rc.cmd("fill 0 120 0 9 120 9 emerald_block")
    select(p, (0, 120, 0), (9, 120, 9))
    said(p, "clipboard copy")
    said(p, "schematic save limited")
    said(p, "history snapshot save limited", 2)
    s.rc.cmd("fill 0 120 0 9 120 9 stone")
    select(p, (0, 99, 0), (9, 99, 9))

    def dab():
        before = len(p.messages())
        editor_dab(p, "brush", "gold_block", (12, 104, 12))
        time.sleep(2)
        return texts(p)[before:]

    def moved():
        select(p, (22, 104, 22), (26, 108, 26))
        told = said(p, "object scan", 3) + said(p, "object use 1") + said(p, "object move 0 3 0", 3)
        select(p, (0, 99, 0), (9, 99, 9))
        return told
    edits = {
        "paste": "clipboard paste at=2,102,2",
        "schematic": "schematic paste limited",
        "stack": "edit stack 3 up",
        "near": "near replace dirt gold_block 12 at=12,99,12",
        "forest": "edit forest oak 1 box=0,99,0..31,115,31",
        "scatter": "edit scatter stone 1",
        "brush": dab,
        "object": moved,
        "regenerate": "edit regenerate box=0,90,0..9,99,9",
        "shape": "generate sphere stone 6 at=12,108,12",
        "snapshot": "history snapshot restore limited",
    }
    s.rc.cmd("execute in overworld run tp Nora 12.5 101 12.5")
    for limited in (False, True):
        if limited:
            lp(s, "user Nora parent add small")
            time.sleep(2.2)
        for name, line in edits.items():
            told = line() if callable(line) else said(p, line, 4 if name == "regenerate" else 2)
            same = untouched() and untouched(84, 99)
            if name == "snapshot":
                same = s.has((0, 120, 0), "stone")
            if limited:
                named = any("maxBlocksPerEdit" in t for t in told)
                check(f"every_edit.{name}", same and named, told)
            elif same:
                check(f"every_edit.{name}_runs_without_a_group", False, told)
            said(p, "history undo block", 1.5)   # not the selections made on the way
            if name == "snapshot":
                s.rc.cmd("fill 0 120 0 9 120 9 stone")
            elif not limited and not (untouched() and untouched(84, 99)):   # not what is checked here: put it back
                print(f"     {name}: undo left something: {texts(p)[-2:]}", flush=True)
                s.rc.cmd("clone 0 184 0 31 199 31 0 84 0")
                s.rc.cmd("clone 0 200 0 31 215 31 0 100 0")
    # taking an edit back stays free: a big one from before the group
    lp(s, "user Nora parent remove small")
    time.sleep(2.2)
    select(p, lo, hi)
    said(p, "edit set gold_block")
    lp(s, "user Nora parent add small")
    time.sleep(2.2)
    big = s.has((9, 100, 9), "gold_block")
    told = said(p, "history undo")
    check("every_edit.undo_is_free", big and s.has((9, 100, 9), "air"), told)
    told = said(p, "history redo")
    check("every_edit.redo_is_free", s.has((9, 100, 9), "gold_block"), told)
    said(p, "history undo")
    # two edits at once, one allowed
    lp(s, "user Nora parent remove small")
    lp(s, "user Nora parent add one")
    time.sleep(2.2)
    select(p, (0, 120, 0), (99, 159, 99))
    before = len(p.messages())
    p.bp("edit set stone")
    p.bp("edit set gold_block")
    p.bp("near replace stone dirt 3 at=5,125,5")
    time.sleep(8)
    told = texts(p)[before:]
    check("every_edit.second_at_once_refused", sum("maxJobs" in t for t in told) == 2 and s.has((9, 150, 9), "stone")
          and s.has((5, 125, 5), "stone"), told)
    told = said(p, "edit set gold_block", 6)
    check("every_edit.next_one_runs_after", s.has((9, 150, 9), "gold_block"), told)
    before = len(p.messages())
    p.bp("edit set stone")
    p.bp("history undo")
    time.sleep(8)
    check("every_edit.undo_while_one_runs", not any("maxJobs" in t for t in texts(p)[before:]), texts(p)[before:])
    lp(s, "user Nora parent remove one")   # the next part has limits of its own
    p.close()
    time.sleep(1)


def packed(x, y, z):
    return struct.pack(">Q", (x & 0x3FFFFFF) << 38 | (z & 0x3FFFFFF) << 12 | y & 0xFFF)


def editor_dab(p, tool, block, at):
    """One dab of the editor's brush or shape tool: the packets its window sends (EditorActionPayload)."""
    for act in ("configure", "apply") if tool == "brush" else ("apply",):
        p.payload(base.WIRE + "editor_action", b"".join(map(pack_string, (tool, act, "sphere", block)))
                  + struct.pack(">ii", 3, 3) + packed(*at) + pack_string(""))
        time.sleep(0.3)


def sculpt_dab(p, at):
    """One dab of the sculpting brush (SculptActionPayload)."""
    p.payload(base.WIRE + "sculpt_action", pack_string("RAISE") + pack_string("COSINE") + packed(*at)
              + struct.pack(">if", 6, 4.0) + pack_string("gold_block") + pack_string("sphere") + pack_string(""))


def more_ways(s, bea, name):
    """The other ways a block gets into the world, each over the border at x 32: hers stays, the free side changes."""
    there = lambda p, block: s.has(p, block)

    def clean():   # higher than any of these builds: the sculpting brush takes the highest block as the ground
        s.rc.cmd("fill 24 101 32 55 140 47 air")
        s.rc.cmd("fill 24 100 32 55 100 47 stone")

    def stands(z):   # what is there when a check fails: written into the claim, or nothing done at all
        letter = lambda p: next((b[0] for b in ("air", "stone", "gold_block", "emerald_block") if there(p, b)), "?")
        return " ".join("".join(letter((x, y, z)) for x in range(27, 38)) for y in range(106, 98, -1))

    def way(what, run, hers, free):   # (place, the block it must hold) on each side
        clean()
        told = run()
        ok = all(there(*h) for h in hers) and all(there(*f) for f in free)
        check(f"{name}.{what}_skips_it", ok, told[-2:] if ok else told[-6:] + ["x 27..37, y 106 down: " + stands(hers[0][0][2])])
        said(bea, "history undo", 1.5)
        clean()

    s.rc.cmd("execute in overworld run tp Bea 30.5 104 40.5")
    time.sleep(0.5)

    def dab(send):
        before = len(bea.messages())
        send()
        time.sleep(2)
        return texts(bea)[before:]
    for tool in ("brush", "shape"):
        way(tool, lambda tool=tool: dab(lambda: editor_dab(bea, tool, "gold_block", (32, 100, 40))),
            [((33, 100, 40), "stone")], [((30, 100, 40), "gold_block")])
    way("sculpt", lambda: dab(lambda: sculpt_dab(bea, (32, 100, 40))), [((33, 101, 40), "air")], [((31, 101, 40), "gold_block")])

    def schematic():
        s.rc.cmd("fill 24 105 32 55 105 47 emerald_block")
        select(bea, (24, 105, 32), (55, 105, 47))
        said(bea, "clipboard copy")
        said(bea, "schematic save " + name)
        s.rc.cmd("fill 24 105 32 55 105 47 air")
        return said(bea, f"schematic paste {name} -o", 3)
    way("schematic", schematic, [((40, 105, 40), "air")], [((30, 105, 40), "emerald_block")])
    way("regenerate", lambda: said(bea, "edit regenerate box=24,100,32..55,100,47", 5), [((40, 100, 40), "stone")], [((30, 100, 40), "air")])

    def moved():
        s.rc.cmd("fill 28 103 38 30 105 40 gold_block")
        select(bea, (28, 103, 38), (30, 105, 40))
        return said(bea, "object scan", 3) + said(bea, "object use 1") + said(bea, "object move 3 0 0", 3)
    way("object", moved, [((33, 104, 39), "air"), ((32, 104, 39), "air")], [((31, 104, 39), "gold_block"), ((28, 104, 39), "air")])

    def outside_program():
        s.rc.cmd(f"bp ai mcp start {MCP_PORT}")
        time.sleep(1)
        key = re.search(r"bp_[0-9a-f]{16,}", " ".join(said(bea, "ai mcp key add helper owner")))
        if not key:
            return ["no key: " + str(texts(bea)[-3:])]
        at = lambda x, y, z: {"x": x, "y": y, "z": z}
        got = [call(key.group(0), "selection.set", {"pos1": at(24, 100, 32), "pos2": at(55, 100, 47)}),
               call(key.group(0), "command.run", {"name": "bp edit set", "arguments": {"pattern": "gold_block"}})]
        time.sleep(2)
        said(bea, "ai mcp key remove helper")
        return got
    way("program", outside_program, [((40, 100, 40), "stone")], [((30, 100, 40), "gold_block")])
    s.rc.cmd("bp ai mcp stop")
    s.rc.cmd("fill 24 100 32 55 100 47 stone")


def longest_wait(s, done, seconds):
    """The longest the server thread left a command waiting, in ms, until {@code done}. The game's own tick times leave
    out what runs between two ticks, and edits and packets run there."""
    worst, end = 0.0, time.time() + seconds
    while time.time() < end:
        start = time.perf_counter()
        s.rc.cmd("list")
        worst = max(worst, (time.perf_counter() - start) * 1000)
        if done():
            break
    return round(worst, 1)


def cost(s, name, claim=None):
    """How long edits of 100,000 and 4 million blocks take, and the longest tick; then the editor's look at 64 cubed."""
    s.rc.cmd("gamerule doMobSpawning false")
    s.rc.cmd("gamerule randomTickSpeed 0")
    s.rc.cmd("forceload add 0 0 207 207")
    s.wait(60, lambda: "passed" in s.rc.cmd("execute if loaded 200 100 200").lower())
    bea = s.player("Bea", op=True)
    s.rc.cmd("gamemode creative Bea")
    told_of_claim = ["no claim"]
    if claim:
        ann = s.player("Ann", op=True)
        told_of_claim = claim(ann)
    time.sleep(6)
    print(f"     {name}: {told_of_claim[-2:]}, resting: longest wait {longest_wait(s, lambda: False, 5)} ms", flush=True)
    for blocks, hi in ((100_000, (49, 159, 49)), (4_000_000, (199, 219, 199))):
        select(bea, (0, 120, 0), hi)
        for block in ("stone", "dirt", "stone"):   # the first warms up
            before, start = len(bea.messages()), time.time()
            bea.bp("edit set " + block)
            worst = longest_wait(s, lambda: any("blocks in" in m for m in texts(bea)[before:]), 60)
            took = time.time() - start
            time.sleep(0.5)
            skipped = any("Skipped" in m for m in texts(bea)[before:])
            print(f"     {name}: {blocks} {block}: {took:.2f} s, longest wait {worst} ms{', skipped' if skipped else ''}", flush=True)
            time.sleep(1)
    for side in (16, 32, 64):
        for look in range(4):   # the first warms up
            before = len(bea.mod_messages)
            bea.payload(base.WIRE + "editor_action", b"".join(map(pack_string, ("protection", "query", "", f"{side},{side},{side}")))
                        + struct.pack(">ii", 3, 3) + packed(0, 130, 0) + pack_string(""))
            worst = longest_wait(s, lambda: len(bea.mod_messages) > before, 5)
            answer = [size for name_, size in bea.mod_messages[before:] if name_.endswith("protection_preview")]
            print(f"     {name}: look at {side} cubed: longest wait {worst} ms, answer {answer} bytes", flush=True)
            time.sleep(0.3)
    time.sleep(1)
    before = len(bea.mod_messages)
    for _ in range(40):   # a changed client: the largest box, forty times in two seconds
        bea.payload(base.WIRE + "editor_action", b"".join(map(pack_string, ("protection", "query", "", "64,64,64")))
                    + struct.pack(">ii", 3, 3) + packed(0, 130, 0) + pack_string(""))
        time.sleep(0.05)
    time.sleep(1)
    answers = [size for name_, size in bea.mod_messages[before:] if name_.endswith("protection_preview")]
    check(f"{name}.a_flood_of_looks_is_held", 2 <= len(answers) <= 11 and max(answers) <= 48 ** 3 // 8 + 20, answers)
    bea.close()
    time.sleep(1)


def cost_without(s):
    cost(s, "cost_without")


def cost_flan(s):   # Ann's land is far from the edit: every block is asked all the same
    cost(s, "cost_flan_outside", lambda ann: typed(ann, "/flan add 224 64 224 239 64 239"))


def cost_flan_inside(s):
    s.rc.cmd("flan giveClaimBlocks Ann 100000")
    cost(s, "cost_flan_inside", lambda ann: typed(ann, "/flan giveClaimBlocks Ann 100000") + typed(ann, "/flan add 0 64 0 199 64 199"))


def biomes(s, name, claim, unclaim):
    """Bea paints biomes over x 24..55 and into the land of Ann (x 32..47): hers keeps its own, also in an undo and a redo."""
    s.rc.cmd("fill 24 100 32 55 103 47 stone")
    ann, bea = s.player("Ann", op=True), s.player("Bea", op=True)
    lo, hi = (24, 100, 32), (55, 103, 47)
    # blocks inside: where two biomes meet the game mixes them
    at = lambda x, biome: "passed" in s.rc.cmd(f"execute if biome {x} 102 40 {biome}").lower()

    def now(what, hers, free, told):
        found = {x: next((b for b in ("plains", "desert", "jungle", "savanna", "mushroom_fields") if at(x, b)), "?") for x in (26, 40, 53)}
        check(f"{name}.biome_{what}", found == {26: free, 40: hers, 53: free}, [found] + told[-2:])

    select(bea, lo, hi)
    now("before_the_claim", "plains", "plains", said(bea, "edit biome set plains", 2))
    said(bea, "edit biome set desert", 2)
    claimed = claim(ann)
    print(f"     {name}: claimed: {claimed}", flush=True)
    now("undo_over_a_later_claim", "desert", "plains", said(bea, "history undo block", 2))
    now("redo_over_a_later_claim", "desert", "desert", said(bea, "history redo block", 2))
    told = said(bea, "edit biome set jungle", 2)
    now("set_skips_it", "desert", "jungle", told)
    check(f"{name}.biome_says_what_it_left", any("rotected" in t for t in told), told[-3:])
    now("near_skips_it", "desert", "savanna", said(bea, "near biome savanna 20 at=40,102,40", 2))
    now("pattern_skips_it", "desert", "mushroom_fields", said(bea, "edit replace stone biome(mushroom_fields)", 2))
    select(ann, (32, 100, 32), (47, 103, 47))
    now("the_owner_may", "plains", "mushroom_fields", said(ann, "edit biome set plains", 2))
    # a paste takes its own way to the biomes: a copy of savanna laid over the border, by Bea and then by the owner
    s.rc.cmd("fill 0 100 0 31 103 15 emerald_block")
    for p in (bea, ann):
        select(p, (0, 100, 0), (31, 103, 15))
        said(p, "edit biome set savanna", 2)
        said(p, "clipboard copy biomes=true", 2)
    told = said(bea, "clipboard paste biomes=true at=24,100,32", 2)
    now("paste_skips_it", "plains", "savanna", told)
    check(f"{name}.biome_paste_says_what_it_left", any("biome cell" in t for t in told), told[-3:])
    now("paste_of_the_owner", "savanna", "savanna", said(ann, "clipboard paste biomes=true at=24,100,32", 2))
    s.rc.cmd("fill 0 100 0 31 103 15 air")
    s.rc.cmd("fill 24 100 32 55 103 47 air")
    unclaim(ann)
    ann.close()
    bea.close()
    time.sleep(1)


def cost_opac(s):   # Ann's land is one chunk inside the edit and the look
    cost(s, "cost_opac", lambda ann: stand_and(s, ann, "/oclaims claim"))


def editor_asks(p, tool, action, block):
    """One editor action without a place (EditorActionPayload)."""
    p.payload(base.WIRE + "editor_action", b"".join(map(pack_string, (tool, action, "sphere", block)))
              + struct.pack(">ii", 1, 1) + packed(0, 0, 0) + pack_string(""))


def cost_drag(s):
    """The preview of a dragged selection that is mostly empty: how long it holds the server, and whether it makes land."""
    s.rc.cmd("gamerule doMobSpawning false")
    s.rc.cmd("gamerule randomTickSpeed 0")
    s.rc.sock.settimeout(600)   # a preview may hold the server for minutes
    for x in range(0, 720, 240):
        for z in range(0, 720, 240):
            s.rc.cmd(f"forceload add {x} {z} {min(x + 239, 719)} {min(z + 239, 719)}")
    s.wait(300, lambda: all("passed" in s.rc.cmd(f"execute if loaded {x} 100 {z}").lower()
                            for x in range(8, 720, 120) for z in range(8, 720, 120)))
    bea = s.player("Bea", op=True)
    time.sleep(3)
    print(f"     drag: resting: longest wait {longest_wait(s, lambda: False, 5)} ms", flush=True)
    s.rc.cmd("fill 190 210 190 195 215 195 gold_block")   # 216 blocks far from the lowest corner
    s.rc.cmd("fill 690 210 690 695 215 695 gold_block")
    for name, lo, hi, want in (("4M", (0, 120, 0), (199, 219, 199), 216),
                               ("100M", (0, 120, 0), (706, 319, 706), 432),
                               ("4M_not_loaded", (8000, 120, 0), (8199, 219, 199), 0),
                               ("100M_not_loaded", (4096, 120, 0), (4802, 319, 706), 0)):
        select(bea, lo, hi)
        for look in range(1 if want == 0 else 3):
            before = len(bea.mod_messages)
            editor_asks(bea, "builder", "snapshot", "stone")
            worst = longest_wait(s, lambda: any(n.endswith("visualizer_ghost") for n, _ in bea.mod_messages[before:]), 120)
            got = [(size - 5) // 12 for n, size in bea.mod_messages[before:] if n.endswith("visualizer_ghost")]
            print(f"     drag: {name}: longest wait {worst} ms, blocks shown {got}", flush=True)
            time.sleep(1)
        check(f"drag.{name}_shows_its_blocks", got == [want], got)
        check(f"drag.{name}_holds_the_server_under_a_tick", worst < 50, worst)
    s.rc.cmd("save-all flush")
    time.sleep(3)
    region = os.path.join(s.folder, "bench", "region")
    made = [f for f in os.listdir(region) if re.match(r"r\.(8|9|15|16)\.", f)]
    check("drag.makes_no_land", not made, made)
    bea.close()
    time.sleep(1)


def cost_filter(s):
    """The editor's filter of an 8 million selection by a mask: asked once, and ten times a second by two players."""
    s.rc.cmd("gamerule doMobSpawning false")
    s.rc.cmd("gamerule randomTickSpeed 0")
    s.rc.sock.settimeout(600)
    lo, hi = (0, 120, 0), (199, 319, 199)
    s.rc.cmd("forceload add 0 0 215 215")
    s.wait(300, lambda: all("passed" in s.rc.cmd(f"execute if loaded {x} 100 {z}").lower() for x in (0, 100, 199) for z in (0, 100, 199)))
    players = [s.player(name, op=True) for name in ("Ann", "Bea")]
    time.sleep(3)
    for y in range(0, 20, 4):   # 20 layers of stone: 400,000 cells' worth when gold is asked for with them
        s.rc.cmd(f"fill 0 {200 + y} 0 99 {202 + y} 99 stone")
    s.rc.cmd("fill 190 210 190 195 215 195 gold_block")
    time.sleep(3)
    idle = longest_wait(s, lambda: False, 5)
    print(f"     filter: resting: longest wait {idle} ms", flush=True)
    ann, bea = players
    answers = lambda p, since: [m for m in texts(p)[since:] if "filter" in m.lower() or "match" in m.lower()]
    for mask, want in (("gold_block", "216"), ("stone", "150000"), ("above(stone)&!stone", "50000"), ("diamond_block", "No selected")):
        select(bea, lo, hi)
        since, start, told = len(texts(bea)), time.time(), []
        editor_asks(bea, "op", "sel_filter", mask)
        def answered():
            if answers(bea, since) and not told:
                told.append(round(time.time() - start, 2))
            return False
        worst = longest_wait(s, answered, 5)
        said = answers(bea, since)
        check(f"filter.once_{mask}", len(said) == 1 and want in said[0].replace(",", "") and worst < 50, f"longest wait {worst} ms, answered after {told} s: {said}")
        for p in players:
            select(p, lo, hi)
        since = [len(texts(p)) for p in players]
        asked, start = [0], time.time()
        def asks():
            while asked[0] < 100 and time.time() - start >= asked[0] / 10:
                for p in players:
                    editor_asks(p, "op", "sel_filter", mask)
                asked[0] += 1
            return False
        worst = longest_wait(s, asks, 10)
        after = longest_wait(s, lambda: False, 5)
        said = [answers(p, n) for p, n in zip(players, since)]
        check(f"filter.ten_a_second_{mask}", worst < 50 and after < 50 and all(a and want in a[-1].replace(",", "") for a in said),
              f"asked {asked[0]} times each, longest wait {worst} ms, after it {after} ms; {[len(a) for a in said]} answers, the last {[a[-1:] for a in said]}")
    select(bea, (8000, 120, 0), (8199, 319, 199))
    since = len(texts(bea))
    editor_asks(bea, "op", "sel_filter", "air")
    worst = longest_wait(s, lambda: False, 5)
    s.rc.cmd("save-all flush")
    time.sleep(3)
    made = [f for f in os.listdir(os.path.join(s.folder, "bench", "region")) if re.match(r"r\.(15|16)\.", f)]
    check("filter.what_is_not_loaded_stays_so", not made and worst < 50, f"longest wait {worst} ms {made} {texts(bea)[since:][-2:]}")
    for p in players:
        p.close()
    time.sleep(1)


class Held:
    """Large edits of Olga's over x 24..223, one after the other for many seconds: the edits behind them wait. They change
    only far blocks. (Pausing one is no use here: a pause takes hold only after a moment, and a quick edit is over by then.)"""

    ENDS = ("white_wool", "red_wool", "blue_wool", "lime_wool", "pink_wool", "gray_wool")

    def __init__(self, s, edits=30):
        self.edits = edits
        self.s, self.olga, self.now, self.ends = s, s.player("Olga", op=True), "sandstone", list(self.ENDS)
        s.rc.cmd("gamemode creative Olga")
        s.rc.cmd("forceload add 64 0 223 159")
        select(self.olga, (64, 140, 0), (223, 259, 159))
        self.olga.bp("edit set sandstone")
        s.wait(60, lambda: s.has((223, 259, 159), "sandstone"))
        select(self.olga, (24, 100, 0), (223, 259, 159))

    def hold(self):
        end = self.ends.pop(0)
        for i in range(self.edits):
            to = end if i == self.edits - 1 else "glass" if i % 2 == 0 else "sandstone"
            self.olga.bp(f"edit replace {self.now} {to}")
            self.now = to

    def holds(self):
        """Its last edit has not ended, nor those behind it begun."""
        return not self.s.has((223, 259, 159), self.now)

    def over(self):
        self.s.wait(180, lambda: not self.holds())

    def close(self):
        self.olga.close()


def leaving(s, name, claim, unclaim):
    """Edits still waiting behind a long one when their player leaves: they write what they would with the player there, and
    leave other land alone. Likewise when the player is back before they begin, and for an undo."""
    s.rc.cmd("fill 24 100 32 55 103 47 stone")
    far = Held(s)
    ann, bea = s.player("Ann", op=True), s.player("Bea", op=True)
    lo, hi = (24, 100, 32), (55, 103, 47)
    free, hers = (26, 101, 40), (40, 101, 40)
    biome = lambda x: next((b for b in ("plains", "desert") if "passed" in s.rc.cmd(f"execute if biome {x} 102 40 {b}").lower()), "?")

    def leaves(p, name_, line, untouched):
        """line behind a held edit, then its player leaves; whether it had not begun when they were gone."""
        far.hold()
        select(p, lo, hi)
        p.bp(line)
        time.sleep(0.5)
        p.close()
        return s.wait(5, lambda: name_ not in s.rc.cmd("list")) and untouched() and far.holds()

    def now(what, waited, want, ended):
        far.over()
        s.wait(60, ended)
        time.sleep(1)
        found = [next((b for b in ("stone", "dirt", "gold_block", "sand") if s.has(at, b)), "?") for at in (free, hers)] + [biome(26), biome(40)]
        check(f"{name}.{what}", waited and found == want, ["waited" if waited else "had begun already", found])

    select(bea, lo, hi)
    said(bea, "edit biome set plains", 2)
    said(bea, "edit biome set desert", 2)
    print(f"     {name}: claimed: {claim(ann)}", flush=True)
    waited = leaves(bea, "Bea", "edit set dirt", lambda: s.has(free, "stone"))
    now("edit_of_one_who_left", waited, ["dirt", "stone", "desert", "desert"], lambda: s.has(free, "dirt"))

    bea = s.player("Bea", op=True)
    waited = leaves(bea, "Bea", "edit set sand", lambda: s.has(free, "dirt"))
    bea = s.player("Bea", op=True)
    waited &= s.has(free, "dirt") and far.holds()
    now("edit_of_one_who_is_back", waited, ["sand", "stone", "desert", "desert"], lambda: s.has(free, "sand"))

    # the sand, the dirt and the desert
    waited = leaves(bea, "Bea", "history undo block 3", lambda: s.has(free, "sand"))
    now("undo_of_one_who_left", waited, ["stone", "stone", "plains", "desert"], lambda: biome(26) == "plains")

    bea = s.player("Bea", op=True)
    waited = leaves(bea, "Bea", "edit regenerate", lambda: s.has(free, "stone"))
    now("regenerate_of_one_who_left", waited, ["?", "stone", "plains", "desert"], lambda: not s.has(free, "stone"))

    lo, hi = (32, 100, 32), (47, 103, 47)
    waited = leaves(ann, "Ann", "edit set gold_block", lambda: s.has(hers, "stone"))
    now("own_land_of_one_who_left", waited, ["?", "gold_block", "plains", "desert"], lambda: s.has(hers, "gold_block"))
    ann = s.player("Ann", op=True)
    s.rc.cmd("fill 24 100 32 55 103 47 air")
    unclaim(ann)
    ann.close()
    far.close()
    time.sleep(1)


def left_limit(s):
    """A group's 50 blocks at once hold for an edit whose size is known only when it runs, also once its player has left."""
    p, far = s.player("Nora", op=True), Held(s, 90)   # changing the group takes seconds too
    s.rc.cmd("gamemode creative Nora")
    s.rc.cmd("fill 0 99 0 31 99 31 dirt")
    lp(s, "creategroup fifty")
    lp(s, "group fifty permission set buildpali.limits.fifty true")
    line, at = "near replace dirt gold_block 12 at=12,99,12", (12, 99, 12)
    gold = lambda: s.has(at, "gold_block")

    said(p, line, 2)
    check("left.without_a_group_it_writes", gold(), texts(p)[-2:])
    for back in (None, False, True):
        said(p, "history undo block", 2)
        if back is not None:
            far.hold()
        lp(s, "user Nora parent add fifty")
        time.sleep(2.5)
        before = len(texts(p))
        p.bp(line)
        time.sleep(0.5)
        if back is None:
            time.sleep(1.5)
            told = texts(p)[before:]
            check("left.limit_of_one_who_is_there", not gold() and any("maxBlocksPerEdit" in t or "50" in t for t in told), told)
            told = said(p, "near biome desert 3 at=12,99,12", 2)
            check("left.near_biome_is_held_too", any("maxBlocksPerEdit" in t for t in told), told)
        else:
            p.close()
            s.wait(5, lambda: "Nora" not in s.rc.cmd("list"))
            waited = far.holds()
            if back:
                p = s.player("Nora", op=True)
                waited = waited and far.holds()
            far.over()
            time.sleep(4)
            check("left.limit_of_one_who_" + ("is_back" if back else "left"), waited and not gold(),
                  ["waited" if waited else "had begun already", "gold" if gold() else "dirt"])
            if not back:
                p = s.player("Nora", op=True)
        lp(s, "user Nora parent remove fifty")
        time.sleep(2.5)
        s.rc.cmd("fill 0 99 0 31 99 31 dirt")
    p.close()
    far.close()


def claims(s, name, claim, unclaim):
    """Edits of Bea, an operator without the bypass, into the land of Ann: x 32..47, z 32..47, an edit over x 24..55."""
    s.rc.cmd("fill 24 100 32 55 104 47 air")
    s.rc.cmd("fill 24 100 32 55 100 47 stone")
    s.rc.cmd("kill @e[type=armor_stand]")
    s.rc.cmd('summon armor_stand 40 101 40 {NoGravity:1b,Tags:["hers"]}')
    s.rc.cmd('summon armor_stand 28 101 40 {NoGravity:1b,Tags:["free"]}')
    ann, bea = s.player("Ann", op=True), s.player("Bea", op=True)
    s.rc.cmd("gamemode creative Bea")
    inside = [(32, 100, 32), (47, 100, 47), (40, 100, 40)]
    outside = [(31, 100, 40), (48, 100, 40), (24, 100, 32)]
    lo, hi = (24, 100, 32), (55, 100, 47)

    # an edit from before there was a claim
    select(bea, lo, hi)
    said(bea, "edit set gold_block")
    before = all(s.has(p, "gold_block") for p in inside + outside)
    said(bea, "edit set diamond_block")
    said(bea, "history undo")
    claimed = claim(ann)
    print(f"     {name}: claimed: {claimed}", flush=True)
    told = said(bea, "history redo", 2)
    check(f"{name}.redo_over_a_later_claim", before and all(s.has(p, "gold_block") for p in inside)
          and all(s.has(p, "diamond_block") for p in outside), told)
    said(bea, "history undo")
    said(bea, "history undo", 2)
    check(f"{name}.undo_over_a_later_claim", before and all(s.has(p, "gold_block") for p in inside)
          and all(s.has(p, "stone") for p in outside), texts(bea)[-2:])
    s.rc.cmd("fill 24 100 32 55 100 47 stone")
    told = said(bea, "edit set diamond_block", 2)
    check(f"{name}.edit_skips_it", all(s.has(p, "stone") for p in inside) and all(s.has(p, "diamond_block") for p in outside), told)
    said(bea, "history undo")
    said(bea, "edit replace stone dirt", 2)
    check(f"{name}.replace_skips_it", all(s.has(p, "stone") for p in inside) and all(s.has(p, "dirt") for p in outside))
    said(bea, "history undo")
    # paste: a copy of free land laid over the border
    s.rc.cmd("fill 24 110 32 55 110 47 emerald_block")
    select(bea, (24, 110, 32), (55, 110, 47))
    said(bea, "clipboard copy")
    told = said(bea, "clipboard paste at=24,100,32", 2)
    check(f"{name}.paste_skips_it", all(s.has(p, "stone") for p in inside) and any(s.has(p, "emerald_block") for p in outside), told)
    said(bea, "history undo")
    told = said(bea, "generate sphere gold_block 6 at=32,100,40", 2)
    check(f"{name}.shape_skips_it", s.has((34, 100, 40), "stone") and s.has((30, 100, 40), "gold_block"), told)
    said(bea, "history undo")
    more_ways(s, bea, name)
    bea.bp("entity delete @e[tag=hers]")
    bea.bp("entity delete @e[tag=free]")
    time.sleep(1)
    there = lambda tag: "passed" in s.rc.cmd(f"execute if entity @e[tag={tag}]").lower()
    check(f"{name}.entities", there("hers") and not there("free"), texts(bea)[-2:])
    s.rc.cmd("execute in overworld run tp Bea 40.5 101 40.5")
    time.sleep(0.5)
    told = said(bea, "navigate up 10")
    check(f"{name}.navigate_up_leaves_no_glass", any("protected" in m for m in told) and all(
        s.has((40, y, 40), "air") for y in range(109, 113)), told)
    # its owner builds there
    select(ann, (32, 100, 32), (47, 100, 47))
    told = said(ann, "edit set bricks", 2)
    check(f"{name}.the_owner_may", all(s.has(p, "bricks") for p in inside), told)
    s.rc.cmd("fill 24 100 32 55 100 47 stone")
    unclaim(ann)
    ann.close()
    bea.close()
    time.sleep(1)


MCP_PORT = 25587


def call(key, tool, arguments):
    """The answer to one tool call: an error code, or "ok"."""
    body = {"jsonrpc": "2.0", "id": 1, "method": "tools/call", "params": {"name": tool, "arguments": arguments}}
    request = urllib.request.Request(f"http://127.0.0.1:{MCP_PORT}/mcp", json.dumps(body).encode(),
                                     {"Content-Type": "application/json", "Authorization": "Bearer " + key})
    with urllib.request.urlopen(request, timeout=30) as answer:
        got = json.load(answer)
    return got["error"]["data"]["errorCode"] if "error" in got else "ok"


def program(s):
    nora = s.player("Nora", op=False)
    for node in ("ai", "selection", "edit", "history", "region.read", "command"):
        lp(s, f"user Nora permission set buildpali.{node} true")
    s.rc.cmd(f"bp ai mcp start {MCP_PORT}")
    time.sleep(2.2)
    s.rc.cmd("fill 0 100 0 20 103 20 air")
    key = re.search(r"bp_[0-9a-f]{16,}", " ".join(said(nora, "ai mcp key add helper owner")))
    if not key:
        check("program.key", False, texts(nora)[-3:])
        return
    key = key.group(0)
    at = lambda x, y, z: {"x": x, "y": y, "z": z}
    edit = lambda block: call(key, "command.run", {"name": "bp edit set", "arguments": {"pattern": block}})
    chosen = call(key, "selection.set", {"pos1": at(0, 100, 0), "pos2": at(9, 100, 9)})
    first = edit("gold_block")
    time.sleep(1)
    check("program.builds_with_its_owners_right", first == "ok" and s.has((9, 100, 9), "gold_block"), f"{chosen} {first}")
    lp(s, "user Nora permission set buildpali.edit false")
    time.sleep(2.2)
    then = edit("stone")
    time.sleep(1)
    check("program.loses_the_right_with_its_owner", s.has((9, 100, 9), "gold_block"), then)
    lp(s, "user Nora permission set buildpali.edit true")
    lp(s, "user Nora permission set buildpali.limits.small true")
    time.sleep(2.2)
    then = edit("stone")
    time.sleep(1)
    check("program.is_held_to_its_owners_group", s.has((9, 100, 9), "gold_block"), then)
    nora.close()
    time.sleep(1)
    try:
        then = edit("dirt")
    except OSError as e:
        then = str(e)
    time.sleep(1)
    check("program.does_nothing_without_its_owner", s.has((9, 100, 9), "gold_block"), then)
    s.rc.cmd("bp ai mcp stop")


def typed(p, line):
    """One command as the player types it; what they are told."""
    before = len(p.messages())
    p.send_command(line)
    time.sleep(1)
    return texts(p)[before:]


def opac(s):
    check("opac.connected_by_itself", "Open Parties and Claims connected" in s.text())
    opac_claims(s, "opac")
    biomes(s, "opac", lambda ann: stand_and(s, ann, "/oclaims claim"), lambda ann: stand_and(s, ann, "/oclaims unclaim"))
    leaving(s, "opac", lambda ann: stand_and(s, ann, "/oclaims claim"), lambda ann: stand_and(s, ann, "/oclaims unclaim"))


def opac_claims(s, name):   # a claim is the chunk she stands in
    claims(s, name, lambda ann: stand_and(s, ann, "/oclaims claim"), lambda ann: stand_and(s, ann, "/oclaims unclaim"))


FLAN_LAND = "/flan add 32 64 32 47 64 47"


def flan(s):
    check("flan.found_by_itself", "no protection providers connected" not in s.text())
    claims(s, "flan", lambda ann: typed(ann, FLAN_LAND), lambda ann: stand_and(s, ann, "/flan delete"))
    biomes(s, "flan", lambda ann: typed(ann, FLAN_LAND), lambda ann: stand_and(s, ann, "/flan delete"))
    leaving(s, "flan", lambda ann: typed(ann, FLAN_LAND), lambda ann: stand_and(s, ann, "/flan delete"))


def stand_and(s, p, line):
    s.rc.cmd("execute in overworld run tp Ann 40 105 40")
    time.sleep(0.5)
    return typed(p, line)


def together(s):
    """LuckPerms, Flan and Open Parties and Claims at once: each land is kept by its own mod."""
    check("together.both_connected", "Open Parties and Claims connected" in s.text()
          and "no protection providers connected" not in s.text())
    lp(s, "group default permission set buildpali.edit true")
    claims(s, "together_flan", lambda ann: typed(ann, FLAN_LAND), lambda ann: stand_and(s, ann, "/flan delete"))
    opac_claims(s, "together_opac")


def without(s):
    p = s.player("Ann", op=True)
    s.rc.cmd("fill 32 100 32 47 100 47 stone")
    check("without.edits_run", "no protection providers connected" in s.text()
          and base.edit(s, p, (32, 100, 32), (47, 100, 47), "gold_block"))
    p.close()


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--work-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-claim-mods"))
    p.add_argument("--ready-server", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab", "fabric"))
    p.add_argument("--mods-from", default=os.path.join(os.path.expanduser("~"), "dev-out", "test-mods"))
    p.add_argument("--only", default="luckperms,every_edit,left_limit,program,flan,opac,together,without")
    p.add_argument("--ask", help="server commands to run with the mods of --only, separated by ';': prints their answers and ends")
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula to acknowledge the Minecraft EULA (https://aka.ms/MinecraftEULA).")
    base.prepare(args.work_dir, args.ready_server)
    with open(os.path.join(args.work_dir, "server.properties"), "a", encoding="utf-8") as f:
        f.write("op-permission-level=2\n")   # level 4 has buildpali.bypass.protection
    s = base.Server(args.work_dir, base.bench.resolve_java21(""))
    for part in args.only.split(","):
        mods = {"together": list(JARS), "flan": ["flan", "ai"], "opac": ["opac", "ai"], "cost_without": [],
                "cost_flan": ["flan"], "cost_flan_inside": ["flan"], "cost_opac": ["opac"], "cost_drag": [], "cost_filter": [], "without": [], "program": ["luckperms", "ai"], "every_edit": ["luckperms"], "left_limit": ["luckperms"]}.get(part, [part])
        put_mods(args.work_dir, args.mods_from, mods)
        config = os.path.join(args.work_dir, "config", "buildpali-core.json")
        os.makedirs(os.path.dirname(config), exist_ok=True)
        with open(config, "w", encoding="utf-8") as f:
            json.dump({"groupLimits": {"small": {"maxBlocksPerEdit": 50, "maxBrushRadius": 3, "maxUndoSteps": 3, "maxJobs": 2},
                                       "big": {"maxBlocksPerEdit": 1000}, "fifty": {"maxBlocksPerEdit": 50},
                                       "one": {"maxBlocksPerEdit": 1000000, "maxJobs": 1}}}, f)
        try:
            s.start()
        except RuntimeError as e:
            sys.exit(f"{e}\n" + s.text()[-3000:])
        try:
            s.rc.cmd("forceload add 0 0 63 63")
            s.wait(60, lambda: "passed" in s.rc.cmd("execute if loaded 60 100 60").lower())
            if args.ask:
                for line in args.ask.split(";"):
                    print(f"> {line}\n{s.rc.cmd(line.strip())}", flush=True)
            else:
                PARTS[part](s)
            s.stop()
        finally:
            if s.proc.poll() is None:
                s.kill()
    print(f"{sum(base.RESULTS)} of {len(base.RESULTS)} passed", flush=True)
    sys.exit(0 if all(base.RESULTS) else 1)


PARTS = {"luckperms": luckperms, "every_edit": every_edit, "left_limit": left_limit, "program": program, "flan": flan, "together": together, "opac": opac, "without": without,
         "cost_without": cost_without, "cost_flan": cost_flan, "cost_flan_inside": cost_flan_inside, "cost_opac": cost_opac, "cost_drag": cost_drag, "cost_filter": cost_filter}

if __name__ == "__main__":
    main()
