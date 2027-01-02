"""Hours of players who join, edit, take it back and leave: does a server with BuildPali keep its memory, threads, files and world?"""

import argparse
import glob
import os
import random
import re
import subprocess
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import server_safety as base  # noqa: E402
from server_safety import check, select, texts  # noqa: E402

# the place they edit, and a copy of it to compare with after every visit
LO, HI = (0, 100, 0), (63, 107, 63)
COPY_Y = 200
EDITS = [
    "edit set gold_block",
    "edit replace stone dirt",
    "generate sphere glass 8 at=32,104,32",
    "near scatter diamond_block 12 0.5 at=32,103,32",
    "clipboard paste at=8,101,8",
    "edit set 50%stone,30%dirt,20%oak_planks",
]


def jcmd(java, pid, *command):
    tool = os.path.join(os.path.dirname(java), "jcmd.exe" if os.name == "nt" else "jcmd")
    return subprocess.run([tool, str(pid), *command], capture_output=True, text=True, timeout=120).stdout


def used_mb(java, pid):
    """Heap in use after a full collection: what is still held on to."""
    jcmd(java, pid, "GC.run")
    got = re.search(r"used (\d+)K", jcmd(java, pid, "GC.heap_info"))
    return int(got.group(1)) // 1024 if got else None


def threads(java, pid):
    return jcmd(java, pid, "Thread.print").count('\n"')


def size_mb(folder):
    return sum(os.path.getsize(f) for f in glob.glob(os.path.join(folder, "**", "*"), recursive=True) if os.path.isfile(f)) // 2**20


def as_before(s):
    """Whether the whole place equals its copy (the game compares at most 32768 blocks at once)."""
    return "passed" in s.rc.cmd(f"execute if blocks {LO[0]} {LO[1]} {LO[2]} {HI[0]} {HI[1]} {HI[2]} {LO[0]} {COPY_Y} {LO[2]} all").lower()


def visit(s, name, rnd):
    """One player's stay: some edits, a few of them redone, all taken back. What went wrong, or None."""
    p = s.player(name, op=True)
    try:
        select(p, (8, 101, 8), (23, 104, 23))
        p.bp("clipboard copy")
        select(p, LO, HI)
        edits = [rnd.choice(EDITS) for _ in range(rnd.randint(1, 4))]
        for line in edits:
            p.bp(line)
            time.sleep(rnd.uniform(0.1, 1.0))
        if rnd.random() < 0.3:
            p.bp("history undo")
            p.bp("history redo")
        if rnd.random() < 0.3:   # leaves in the middle of it, and takes it back on the next visit
            p.close()
            time.sleep(2)
            p = s.player(name, op=True)
        for _ in range(len(edits)):
            p.bp("history undo")
        if not s.wait(30, lambda: as_before(s)):
            return f"{name}: {edits} not taken back: {texts(p)[-3:]}"
        return None
    finally:
        p.close()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--hours", type=float, default=3.0)
    p.add_argument("--work-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-long-run"))
    p.add_argument("--ready-server", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab", "fabric"))
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula to acknowledge the Minecraft EULA (https://aka.ms/MinecraftEULA).")
    base.prepare(args.work_dir, args.ready_server)
    java = base.bench.resolve_java21("")
    s = base.Server(args.work_dir, java)
    s.start()
    rnd = random.Random(1)
    looks, wrong, visits = [], [], 0
    data = os.path.join(args.work_dir, "bench", "buildpali")
    try:
        for line in ("gamerule randomTickSpeed 0", "gamerule doMobSpawning false", "forceload add 0 0 63 63"):
            s.rc.cmd(line)
        s.wait(60, lambda: "passed" in s.rc.cmd("execute if loaded 60 100 60").lower())
        for y in (LO[1], COPY_Y):
            s.rc.cmd(f"fill 0 {y} 0 63 {y + 7} 63 air")
            s.rc.cmd(f"fill 0 {y} 0 63 {y + 2} 63 stone")
        check("long_run.place_is_ready", as_before(s))
        start, next_look = time.time(), 0.0
        while time.time() - start < args.hours * 3600 and len(wrong) < 5:
            if time.time() >= next_look:
                look = (round((time.time() - start) / 60), visits, used_mb(java, s.proc.pid), threads(java, s.proc.pid), size_mb(data))
                looks.append(look)
                print("     minute %d: %d visits, heap %s MB, %d threads, %d MB of our files" % look, flush=True)
                next_look = time.time() + max(120.0, args.hours * 3600 / 30)
            try:
                bad = visit(s, f"Long_{visits % 7}", rnd)
            except OSError as e:
                bad = f"visit {visits}: {e}"
            visits += 1
            if bad:
                wrong.append(bad)
                print("     " + bad, flush=True)
                s.rc.cmd(f"clone 0 {COPY_Y} 0 63 {COPY_Y + 7} 63 0 {LO[1]} 0")
        s.stop()
    finally:
        if s.proc.poll() is None:
            s.kill()
    check("long_run.every_visit_taken_back", not wrong, f"{visits} visits {wrong}")
    # caches fill at first: the second third against the last
    third = len(looks) // 3
    if third >= 2:
        for i, (what, slack) in {2: ("heap_mb", 1.15), 3: ("threads", 1.1)}.items():
            early = sorted(l[i] for l in looks[third:2 * third])[third // 2]
            late = sorted(l[i] for l in looks[-third:])[third // 2]
            check(f"long_run.{what}_holds", late <= early * slack + 5, f"{early} -> {late}")
    else:
        check("long_run.enough_looks", False, f"{len(looks)}: run it longer")
    bad = [l for l in s.text().splitlines() if "ERROR" in l or "OutOfMemory" in l]
    check("long_run.no_errors_logged", not bad, bad[:5])
    print(f"{sum(base.RESULTS)} of {len(base.RESULTS)} passed", flush=True)
    sys.exit(0 if all(base.RESULTS) else 1)


if __name__ == "__main__":
    main()
