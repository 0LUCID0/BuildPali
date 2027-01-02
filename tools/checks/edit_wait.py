"""How long a large path, slope or surface holds a dedicated server: the longest wait of another command, and how long it takes to refuse one that is too large."""
import argparse
import os
import re
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import server_safety as base  # noqa: E402

SIDE = 1440   # loaded land from 0,0
GROUND = -61   # the flat world's grass


def longest_wait(s, done, seconds):
    """The longest the server thread left a command waiting, in ms, until {@code done}. The game's own tick times leave out
    what runs between two ticks, and commands run there."""
    worst, end = 0.0, time.time() + seconds
    while time.time() < end:
        start = time.perf_counter()
        s.rc.cmd("list")
        worst = max(worst, (time.perf_counter() - start) * 1000)
        if done():
            break
    return round(worst)


def rows(length, apart, count, y):
    """Points of a path that goes up and down the land."""
    return ";".join(f"{x},{y},{z}" for k in range(count) for x, z in
                    [(70, 70 + k * apart), (70 + length, 70 + k * apart)][::1 if k % 2 == 0 else -1])


def line(width, options, points, depth=1):
    return f"generate path line stone_bricks 0 {depth} {width}{options} points={points}"


def plain(low, high):
    """An {@code edit set} of a box, what the others are held against."""
    return low, high


def cases():
    g = GROUND
    yield "edit set 200 x 5", plain((70, g, 70), (269, g, 74))
    yield "edit set 1000 x 64", plain((70, g, 100), (1069, g, 163))
    yield "edit set 1300 x 1249", plain((70, g, 6), (1369, g, 1254))
    yield "edit set 1300 x 128 x 12", plain((70, 89, 36), (1369, 100, 163))
    on = " ground=true smooth=true"
    yield "path 200 x 5 on the ground", line("width=5", on, f"70,{g},70;269,{g},70")
    yield "path 200 x 5, at a slant", line("width=5", on, f"70,{g},70;210,{g},210")
    yield "path 1000 x 64 on the ground", line("width=64", on, f"70,{g},100;1069,{g},100")
    yield "path 1000 x 64, curve's heights", line("width=64", "", f"70,{g},100;1069,{g},100")
    yield "path 1300 x 128 x 12 deep (largest)", line("width=128", "", "70,100,100;1369,100,100", 12)
    yield "path 9 rows of 1300 x 128 (largest)", line("width=128", on, rows(1299, 140, 9, g))
    yield "path 9 rows, curve's heights (largest)", line("width=128", "", rows(1299, 140, 9, 100))
    yield "round path 2 rows of 1100, 16 thick (largest)", line("", "", rows(1100, 200, 2, 100), 16)
    yield "path refused: across the world", line("", "", "0,64,0;30000000,64,30000000")
    yield "path refused: 100000 x 128", line("width=128", on, f"0,{g},0;100000,{g},0")
    yield "slope 200 x 5, 20 up", f"generate slope 5 points=70,{g},70;269,{g + 20},70"
    yield "slope 1000 x 64, 20 up", f"generate slope 64 points=70,{g},200;1069,{g + 20},200"
    for length in (700, 400, 300, 200, 120):
        yield f"slope {length} x 128, 60 up (largest: the first not refused)", f"generate slope 128 stone_bricks smooth=true points=70,{g},300;{69 + length},{g + 60},300"
    for kind in ("flat", "smart", "bezier", "catmull"):
        yield f"surface {kind} 650 x 650 (largest)", f"generate path surface {kind} stone points=70,100,70;720,100,70;70,110,720;720,100,720"
    net = ";".join(f"{70 + 90 * c},{100 + (r * c) % 5},{70 + 215 * r}" for r in range(4) for c in range(8))
    yield "surface smart through 32 points", "generate path surface smart stone points=" + net
    yield "surface bezier through 32 points", "generate path surface bezier stone points=" + net
    yield "path 1000 x 64 where nothing is loaded", line("width=64", on, f"20000,{g},20000;20999,{g},20000")


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--work-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-edit-wait"))
    p.add_argument("--ready-server", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab", "fabric"))
    p.add_argument("--only", default="", help="runs only the cases whose name has one of these texts, separated by commas")
    p.add_argument("--minutes", type=float, default=7, help="starts no further case after this long")
    p.add_argument("--times", type=int, default=3)
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula to acknowledge the Minecraft EULA (https://aka.ms/MinecraftEULA).")
    base.prepare(args.work_dir, args.ready_server)
    s = base.Server(args.work_dir, base.bench.resolve_java21(""))
    s.start()
    try:
        s.rc.sock.settimeout(600)   # an edit may hold the server for long
        for x in range(0, SIDE, 240):
            for z in range(0, SIDE, 240):
                s.rc.cmd(f"forceload add {x} {z} {x + 239} {z + 239}")
        s.wait(300, lambda: all("passed" in s.rc.cmd(f"execute if loaded {x} 100 {z}").lower()
                                for x in range(8, SIDE, 120) for z in range(8, SIDE, 120)))
        p = s.player("Alice", op=True)
        time.sleep(5)
        print(f"resting: longest wait {longest_wait(s, lambda: False, 5)} ms", flush=True)
        slope_done, end = False, time.time() + args.minutes * 60
        for name, command in cases():
            if not any(o in name for o in args.only.split(",")) or slope_done and "first not refused" in name:
                continue
            if time.time() > end:
                print(f"{name}: left out, out of time", flush=True)
                continue
            waits, said = [], ""
            for _ in range(args.times):
                before = len(p.messages())
                answer = lambda: [re.sub("§.", "", str(m)) for _, m in p.messages()[before:]
                                  if re.search("blocks|large|changed|allowed|BuildPali", re.sub("§.", "", str(m)))]
                if isinstance(command, tuple):
                    base.select(p, *command)
                    p.bp("edit set stone_bricks")
                else:
                    p.bp(command)
                plan = longest_wait(s, lambda: bool(answer()), 300)
                after = longest_wait(s, lambda: False, 4)
                waits.append(f"{plan}+{after}")
                said = (answer() or ["no answer"])[0][:110]
                if "large" in said:
                    continue
                p.bp("history undo")
                time.sleep(1)
                longest_wait(s, lambda: False, 2)
            slope_done |= "first not refused" in name and "large" not in said
            print(f"{name}: longest wait (ms, until the answer + after it) {', '.join(waits)} | {said}", flush=True)
        p.close()
        s.stop()
    finally:
        if s.proc.poll() is None:
            s.kill()


if __name__ == "__main__":
    main()
