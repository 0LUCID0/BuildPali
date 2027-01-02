"""Whether the light of a wide edit, handed to the game's light engine in portions, is cell for cell the light of one single pass, and whether a wide floor fits in memory."""
import argparse
import os
import re
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import server_safety as base  # noqa: E402
from edit_wait import longest_wait  # noqa: E402

bench = base.bench
ONE_PASS = 1 << 40
SIDE = 288
# The land the light is read from: the scenes reach 16 blocks from its border.
BOX = f"0 -64 0 {SIDE - 1} 200 {SIDE - 1}"
FULL = ((16, 100, 16), (271, 100, 271))


def scenes():
    """Name, selected box and command; each starts from what the one before left."""
    yield "thin floor", FULL, "edit set stone"
    yield "hole in it", ((60, 100, 60), (199, 100, 199)), "edit set air"
    yield "hole undone", None, "history undo"
    yield "glass floor", FULL, "edit set glass"
    yield "leaves floor", FULL, "edit set oak_leaves[persistent=true]"
    yield "water under it", ((16, 90, 16), (271, 90, 271)), "edit set blue_ice"
    yield "both undone", None, "history undo block 2"
    yield "lamps under the glass", ((20, 80, 20), (267, 80, 267)), "edit set glowstone"
    yield "lamps turned to stone", None, "edit replace glowstone stone"
    yield "lamps back", None, "history undo"
    yield "stairs floor", ((16, 120, 16), (271, 120, 271)), "edit set oak_stairs"
    yield "sphere through it", None, "generate sphere stone 40 at=140,110,140"
    yield "box from the ground", ((40, -60, 40), (247, 20, 247)), "edit set stone"
    yield "its walls only", ((41, -59, 41), (246, 20, 246)), "edit set air"
    yield "everything undone", None, "history undo block 8"


def settle(s, seconds=300):
    """Until the light has been idle five looks in a row."""
    quiet, end = 0, time.time() + seconds
    while quiet < 5:
        if time.time() > end:
            sys.exit("the light does not come to rest")
        quiet = quiet + 1 if '"idle":true' in s.rc.cmd("bpbench idle") else 0
        time.sleep(0.1)


def light(s, box=BOX):
    return s.rc.cmd("bpbench lighthash " + box)


def tiles(s):
    """The light of the wide land by 48 x 48 columns, so a difference has a place."""
    settle(s)
    return {(x, z): light(s, f"{x} -64 {z} {x + 47} 200 {z + 47}") for x in range(0, 1440, 48) for z in range(0, 1440, 48)}


def start(args, portion, heap):
    bench.EXTRA_JVM_FLAGS[:] = ["-Dbuildpali.serverBench=true", "-Xms1g", "-Xmx" + heap]
    if portion:
        bench.EXTRA_JVM_FLAGS.append(f"-Dbuildpali.light.portion={portion}")
    s = base.Server(args.work_dir, bench.resolve_java21(""), heap)
    s.start()
    s.rc.sock.settimeout(300)
    return s


def land(s, side):
    for x in range(0, side, 240):
        for z in range(0, side, 240):
            s.rc.cmd(f"forceload add {x} {z} {min(side, x + 240) - 1} {min(side, z + 240) - 1}")
    if not s.wait(200, lambda: all("passed" in s.rc.cmd(f"execute if loaded {x} 100 {z}").lower()
                                   for x in range(8, side, 120) for z in range(8, side, 120))):
        sys.exit("the land was not loaded")
    settle(s)


def run(p, box, command):
    """Sends an edit and waits for its answer."""
    if box:
        base.select(p, *box)
    before = len(p.messages())
    p.bp(command)
    end = time.time() + 120
    while time.time() < end:
        for _, m in p.messages()[before:]:
            text = re.sub("§.", "", str(m))
            if re.search(r"\d.*block|[Uu]ndid|[Uu]ndone|large|BuildPali|change", text):
                return text[:100]
        time.sleep(0.02)
    return "no answer"


def compare(args):
    """Every scene in one pass, in the usual portions and with a border between every two chunks."""
    results = {}
    for name, portion in (("one pass", ONE_PASS), ("usual", 0), ("every chunk alone", 1)):
        base.prepare(args.work_dir, args.ready_server)
        s = start(args, portion, "4g")
        try:
            land(s, SIDE)
            p = s.player("Alice", op=True)
            results.setdefault("start", []).append(light(s))
            for scene, box, command in scenes():
                said = run(p, box, command)
                settle(s)
                results.setdefault(scene, []).append(light(s))
                print(f"  {name}: {scene}: {said}", flush=True)
            # A second edit over the first while its light is still owed.
            run(p, FULL, "edit set stone")
            run(p, ((60, 100, 60), (199, 100, 199)), "edit set air")
            settle(s)
            results.setdefault("edit over unfinished light", []).append(light(s))
            run(p, None, "history undo block 2")
            settle(s)
            # The land is let go while light is owed, then read again.
            s.rc.cmd("tp Alice 2000 120 2000")
            time.sleep(3)
            run(p, FULL, "edit set stone")
            s.rc.cmd("forceload remove all")
            settle(s)
            s.wait(60, lambda: "passed" not in s.rc.cmd("execute if loaded 140 100 140").lower())
            land(s, SIDE)
            results.setdefault("land unloaded meanwhile", []).append(light(s))
            run(p, None, "history undo")
            settle(s)
            # The server is stopped while light is owed.
            run(p, FULL, "edit set stone")
            s.stop()
            s.start()
            s.rc.sock.settimeout(300)
            land(s, SIDE)
            results.setdefault("server stopped meanwhile", []).append(light(s))
            s.stop()
        finally:
            if s.proc.poll() is None:
                s.kill()
    plain = results["thin floor"][0]
    for scene, (one, usual, alone) in results.items():
        expect = plain if "meanwhile" in scene else one
        base.check("light." + scene.replace(" ", "_"), usual == alone == expect,
                   "" if usual == alone == expect else f"expected {expect} one pass {one} usual {usual} alone {alone}")
    base.check("light.scenes_differ", len({r[0] for r in results.values()}) > 8)


def wide(args):
    """A floor of 1300 x 1249 above the ground, set and undone four times at 4 GB."""
    wide_run(args, args.portion, args.heap)


def wide_light(args):
    """The same floor in one pass (which needs more memory) and in the usual portions: every column's light is equal."""
    one, usual = (wide_run(args, portion, args.pass_heap, read=True) for portion in (ONE_PASS, 0))
    for step in one:
        differ = [at for at in one[step] if one[step][at] != usual[step][at]]
        base.check("wide.light_" + step.replace(" ", "_"), not differ, f"{len(differ)} of {len(one[step])} squares differ: {differ[:8]}")
        if step.startswith("history undo"):
            base.check("wide.back_" + step.replace(" ", "_"), usual[step] == usual["start"])
    base.check("wide.floor_changes_light", one["start"] != one[args.command + " 1"])


def wide_run(args, portion, heap, read=False):
    """Sets and undoes the floor; with read, gives the light of the land after every step."""
    base.prepare(args.work_dir, args.ready_server)
    with open(os.path.join(args.work_dir, "server.properties"), "a", encoding="utf-8") as f:
        # A village's people change its light while the steps run.
        f.write("generate-structures=false\n")
        if args.void:
            f.write('generator-settings={"layers"\\:[],"biome"\\:"minecraft\\:the_void"}\n')
    s = start(args, portion, heap)
    try:
        land(s, 1440)
        p = s.player("Alice", op=True)
        result = {"start": tiles(s)} if read else {}
        for k in range(args.times):
            for box, command in (((70, args.y, 6), (70 + args.width - 1, args.y, 1254)), args.command), (None, "history undo"):
                if box:
                    base.select(p, *box)
                before, began = len(p.messages()), time.time()
                p.bp(command)
                answered = longest_wait(s, lambda: len(p.messages()) > before and "block" in str(p.messages()[before:]), 120)
                lit = longest_wait(s, lambda: '"idle":true' in s.rc.cmd("bpbench idle") or "OutOfMemory" in s.text(), 300)
                dead = "OutOfMemory" in s.text() or '"idle":true' not in s.rc.cmd("bpbench idle")
                said = re.sub("§.", "", " ".join(str(m) for _, m in p.messages()[before:]))
                if "Error" in said or "blocks in" not in said.replace(" a ", " "):
                    sys.exit(f"{command} changed nothing: {said}")
                print(f"{command} {k + 1}: longest wait {max(answered, lit)} ms, light after {time.time() - began:.1f} s{' (not finished)' if dead else ''}; {said[-90:]}", flush=True)
                if dead:
                    break
                if read:
                    result[f"{command} {k + 1}"] = tiles(s)
            if dead:
                break
        base.check("wide.fits_in_" + heap, not dead)
        p.close()
        s.stop()
        return result
    finally:
        if s.proc.poll() is None:
            s.kill()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--work-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-edit-wait"))
    p.add_argument("--ready-server", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab", "fabric"))
    p.add_argument("--only", default="compare,wide", help="compare, wide, wide_light")
    p.add_argument("--heap", default="4g")
    p.add_argument("--width", type=int, default=1300)
    p.add_argument("--times", type=int, default=4)
    p.add_argument("--portion", type=int, default=0, help="cells of one portion for the wide floor; 0: as shipped")
    p.add_argument("--y", type=int, default=100, help="height of the wide floor")
    p.add_argument("--command", default="edit set stone_bricks", help="what makes the wide floor, e.g. one with holes")
    p.add_argument("--void", action="store_true", help="a world without any block for the wide floor")
    p.add_argument("--pass-heap", default="10g", help="memory for wide_light, whose single pass does not fit in 4 GB")
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula to acknowledge the Minecraft EULA (https://aka.ms/MinecraftEULA).")
    for name in args.only.split(","):
        {"compare": compare, "wide": wide, "wide_light": wide_light}[name](args)
    print(f"{sum(base.RESULTS)} of {len(base.RESULTS)} passed", flush=True)
    sys.exit(0 if all(base.RESULTS) else 1)


if __name__ == "__main__":
    main()
