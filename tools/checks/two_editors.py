"""Two real game clients with the editor open on one local server: what one does, seen from the other's world and the server's.

Parts:
- Editor: one client in its own folder, led line by line through a local port (HarnessPairClient)
- seen, overlap, same_block, at_once, share, leave, no_permission: the scenes, each printing PASS or FAIL with what was seen
- main: checks free memory, starts the server and both clients, runs the scenes, stops only what it started

Before it: gradlew :core:mod-fabric-1_21_1:remapJar :gui:mod-fabric-1_21_1:editorPairCommand
"""
import argparse
import ctypes
import glob
import json
import os
import shutil
import socket
import subprocess
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import server_safety as safety  # noqa: E402

bench, check = safety.bench, safety.check
NEED_MB = 6000   # a 2 GB server and two clients of 2 GB, which do not fill their heaps in two minutes
COMMAND = os.path.join(bench.REPO_ROOT, "gui", "mod-fabric-1_21_1", "build", "editor-pair", "client.json")
OPTIONS = """onboardAccessibility:false
skipMultiplayerWarning:true
joinedFirstServer:true
tutorialStep:none
pauseOnLostFocus:false
soundCategory_master:0.0
renderDistance:6
simulationDistance:5
maxFps:60
lang:en_us
"""


class Editor:
    def __init__(self, name, port, folder, command):
        self.name, self.port, self.sock = name, port, None
        os.makedirs(os.path.join(folder, "mods"))
        with open(os.path.join(folder, "options.txt"), "w", encoding="utf-8") as f:
            f.write(OPTIONS)
        # BuildPali's own jars only: no other mod belongs to what is checked here
        for jar in glob.glob(os.path.join(command["mods"], "buildpali-*.jar")):
            shutil.copy2(jar, os.path.join(folder, "mods"))
        quote = lambda a: '"' + a.replace("\\", "\\\\").replace('"', '\\"') + '"'
        args = [a for a in command["jvm"] if not a.startswith("-Xm")]
        args += ["-Xms512m", "-Xmx2g", "-Dbuildpali.editorTest=true", f"-Dbuildpali.editorTest.pair={port}",
                 "-cp", os.pathsep.join(command["classpath"]), command["main"], *command["args"],
                 "--username", name, "--quickPlayMultiplayer", f"127.0.0.1:{bench.SERVER_PORT}"]
        with open(os.path.join(folder, "start.args"), "w", encoding="utf-8") as f:   # longer than a command line may be
            f.write("\n".join(map(quote, args)))
        self.log = open(os.path.join(folder, "console.log"), "wb")
        self.proc = subprocess.Popen([command["java"], "@start.args"], cwd=folder, stdin=subprocess.DEVNULL,
                                     stdout=self.log, stderr=subprocess.STDOUT)

    def connect(self, until):
        while time.time() < until and self.proc.poll() is None:
            try:
                self.sock = socket.create_connection(("127.0.0.1", self.port), 2)
                self.sock.settimeout(40)
                self.lines = self.sock.makefile("r", encoding="utf-8")
                return True
            except OSError:
                time.sleep(1)
        return False

    def send(self, step):
        self.sock.sendall((step + "\n").encode("utf-8"))

    def answer(self):
        return self.lines.readline().strip()

    def ask(self, step):
        self.send(step)
        got = self.answer()
        if not got or got.startswith(("error", "out")) and step != "state":
            raise RuntimeError(f"{self.name}: '{step}' answered '{got}'")
        return got

    def set(self, lo, hi, block):
        self.ask("select " + xyz(lo) + " " + xyz(hi))
        self.ask("op set " + block)

    def count(self, lo, hi):
        """Blocks by kind in the box, in this client's own world."""
        return {k: int(n) for k, n in (e.split("=") for e in self.ask(f"count {xyz(lo)} {xyz(hi)}").split())}

    def stop(self):
        try:
            self.ask("quit")
            self.proc.wait(timeout=20)
        except (OSError, RuntimeError, AttributeError, subprocess.TimeoutExpired):
            self.proc.kill()   # the process started above, nothing else
            self.proc.wait(timeout=20)
        self.log.close()


def xyz(p):
    return " ".join(map(str, p))


def wait(seconds, what):
    end = time.time() + seconds
    while time.time() < end:
        if what():
            return True
        time.sleep(0.2)
    return what()


def clean(s, a, b):
    """The scenes' place as it was: a floor at y 100, air above it, nothing said and nothing in hand."""
    for y in range(100, 196, 8):   # /fill takes 32768 blocks at most
        s.rc.cmd(f"fill 0 {y} 0 63 {y + 7} 63 air")
    s.rc.cmd("fill 0 100 0 31 100 31 stone")
    time.sleep(0.5)
    for e in (a, b):
        e.ask("hands_empty")
        e.ask("told")


FLOOR = ((0, 100, 0), (31, 100, 31))


def both_see(a, b, lo, hi, want, seconds=20):
    """Whether both clients come to hold exactly {@code want} (blocks by kind) in the box, and what they hold."""
    ok = wait(seconds, lambda: a.count(lo, hi) == want and b.count(lo, hi) == want)
    return ok, f"A={a.count(lo, hi)} B={b.count(lo, hi)}"


def seen(s, a, b):
    lo, hi = (0, 98, 0), (20, 106, 20)
    a.ask("shape sphere gold_block 2")
    print("INFO seen.click " + a.ask("click 8.5 100.98 8.5"), flush=True)
    wait(10, lambda: b.count(lo, hi).get("gold_block", 0) > 0)
    time.sleep(1)
    gold = [e.count(lo, hi).get("gold_block", 0) for e in (a, b)]
    check("seen.a_click_reaches_the_other_client", gold[0] == gold[1] > 0 and s.has((8, 100, 8), "gold_block"), f"gold={gold}")
    a.ask("hands_empty")
    lo, hi = (0, 130, 0), (63, 161, 63)
    a.set(lo, hi, "glowstone")
    ok, saw = both_see(a, b, lo, hi, {"glowstone": 64 * 32 * 64}, 40)
    check("seen.a_large_edit_reaches_the_other_client", ok and s.has(lo, "glowstone") and s.has(hi, "glowstone"), saw)
    # right under the slab its own light, far under it no sky: the light was sent with the blocks, not left as it was
    near, far = "block 32 129 32", "block 32 110 32"
    want = ("air block=14 sky=0", "air block=0 sky=0")
    lit = wait(20, lambda: all((e.ask(near), e.ask(far)) == want for e in (a, b)))
    light = 'execute positioned 32 129 32 if predicate {condition:"minecraft:location_check",predicate:{light:{light:{min:14,max:14}}}}'
    server = s.rc.cmd(light)
    check("seen.its_light_too", lit and "passed" in server.lower(), f"A={a.ask(near)}/{a.ask(far)} B={b.ask(near)}/{b.ask(far)} server={server.strip()}")


def overlap(s, a, b):
    line = ((0, 100, 0), (15, 100, 0))
    a_set = lambda: a.set((0, 100, 0), (10, 100, 0), "gold_block")
    b_set = lambda: b.set((5, 100, 0), (15, 100, 0), "diamond_block")
    gold, both, start = {"gold_block": 11, "stone": 5}, {"gold_block": 5, "diamond_block": 11}, {"stone": 16}

    def then(name, step, want):
        step()
        ok, saw = both_see(a, b, *line, want)
        time.sleep(1)   # the history step is closed
        check("overlap." + name, ok, saw)

    then("a_sets", a_set, gold)
    then("b_sets_over_it", b_set, both)
    then("a_undoes_only_its_own", lambda: a.ask("op undo"), {"stone": 5, "diamond_block": 11})
    then("b_undoes_the_rest", lambda: b.ask("op undo"), start)
    then("a_redoes", lambda: a.ask("op redo"), gold)
    then("b_redoes", lambda: b.ask("op redo"), both)
    then("b_undoes_first", lambda: b.ask("op undo"), gold)
    then("a_undoes_last", lambda: a.ask("op undo"), start)
    check("overlap.the_server_agrees", all(s.has((x, 100, 0), "stone") for x in (0, 5, 10, 15)))


def same_block(s, a, b):
    for size, step, lo, hi in (("small", 3, (0, 130, 0), (5, 130, 1)), ("large", 16, (0, 130, 0), (47, 161, 63))):
        mine, end = (lo[0] + step, lo[1], lo[2]), (hi[0] + step, hi[1], hi[2])
        cells = lambda p, q: (q[0] - p[0] + 1) * (q[1] - p[1] + 1) * (q[2] - p[2] + 1)
        a.set(lo, hi, "gold_block")
        both_see(a, b, lo, hi, {"gold_block": cells(lo, hi)}, 30)
        time.sleep(1.5)
        b.set(mine, end, "gold_block")
        done, saw = both_see(a, b, mine, end, {"gold_block": cells(mine, end)}, 30)
        time.sleep(1.5)
        a.ask("op undo")
        gone = wait(30, lambda: a.count(lo, (mine[0] - 1, hi[1], hi[2])) == {"air": cells(lo, (mine[0] - 1, hi[1], hi[2]))})
        ok, saw = both_see(a, b, mine, end, {"gold_block": cells(mine, end)}, 3)
        check(f"same_block.{size}.b_keeps_what_b_set", done and gone and ok and s.has(mine, "gold_block"), f"a_gone={gone} {saw}")
        b.ask("op undo")
        time.sleep(2)
        clean(s, a, b)


def at_once(s, a, b):
    lo, hi = (0, 130, 0), (63, 161, 63)
    a_hi, b_lo = (39, 161, 63), (40, 130, 0)   # they meet inside a chunk
    a.ask(f"select {xyz(lo)} {xyz(a_hi)}")
    b.ask(f"select {xyz(b_lo)} {xyz(hi)}")
    for e, block in ((a, "gold_block"), (b, "diamond_block")):
        e.send("op set " + block)
    for e in (a, b):
        e.answer()
    n, m = 40 * 32 * 64, 24 * 32 * 64
    ok, saw = both_see(a, b, lo, hi, {"gold_block": n, "diamond_block": m}, 40)
    check("at_once.neither_edit_is_lost", ok, saw)
    time.sleep(1.5)
    a.ask("op undo")
    ok, saw = both_see(a, b, lo, hi, {"air": n, "diamond_block": m}, 40)
    check("at_once.a_undoes_only_its_own", ok, saw)
    time.sleep(1)
    b.ask("op undo")
    ok, saw = both_see(a, b, lo, hi, {"air": n + m}, 40)
    check("at_once.b_still_has_its_own_to_undo", ok and s.has(hi, "air"), saw)


def share(s, a, b):
    s.rc.cmd("setblock 1 101 1 gold_block")
    s.rc.cmd("setblock 2 101 1 diamond_block")
    a.ask("select 1 101 1 2 101 1")
    a.ask("op copy")
    time.sleep(1)
    a.ask("command bp clipboard share Bob")
    told = []
    wait(5, lambda: told.append(b.ask("told")) or "Alice" in told[-1])
    check("share.b_is_told_who_sent_it", "Alice" in "".join(told), "".join(told)[:200])
    b.ask("command bp clipboard received 1")
    time.sleep(1)
    b.ask("paste 12 101 12")
    box = ((8, 101, 8), (20, 104, 20))
    arrived = wait(10, lambda: all(e.count(*box).get(k) == 1 for e in (a, b) for k in ("gold_block", "diamond_block")))
    check("share.b_pastes_what_a_copied", arrived, f"A={a.count(*box)} B={b.count(*box)}")
    b.ask("op undo")
    gone = wait(10, lambda: set(a.count(*box)) == {"air"})
    check("share.the_paste_is_b_s_to_undo", gone and s.has((1, 101, 1), "gold_block"), f"A={a.count(*box)}")


def leave(s, a, b):
    lo, hi = (0, 130, 0), (63, 161, 63)
    a.set(lo, hi, "gold_block")
    time.sleep(0.1)
    a.ask("leave")
    b.set((40, 100, 40), (45, 100, 45), "diamond_block")
    ok = wait(20, lambda: b.count((40, 100, 40), (45, 100, 45)) == {"diamond_block": 36})
    check("leave.the_other_goes_on", ok)
    ok = wait(40, lambda: b.count(lo, hi) == {"gold_block": 64 * 32 * 64})
    check("leave.the_edit_is_finished", ok, str(b.count(lo, hi)))
    a.send(f"join 127.0.0.1:{bench.SERVER_PORT}")
    a.answer()
    back = wait(40, lambda: a.ask("state").startswith("in "))
    time.sleep(2)
    a.ask("editor")
    a.ask("op undo")
    ok, saw = both_see(a, b, lo, hi, {"air": 64 * 32 * 64}, 40)
    check("leave.a_can_undo_after_coming_back", back and ok and s.has((40, 100, 40), "diamond_block"), saw)


def no_permission(s, a, b):
    s.rc.cmd("deop Bob")
    time.sleep(1)
    b.ask("told")
    try:
        b.set((0, 100, 0), (10, 100, 0), "gold_block")
        b.ask("shape sphere gold_block 2")
        b.ask("click 8.5 100.98 8.5")
        time.sleep(3)
        told = b.ask("told")
        ok, saw = both_see(a, b, *FLOOR, {"stone": 32 * 32}, 1)
        check("no_permission.nothing_is_written", ok and s.has((0, 100, 0), "stone") and s.has((8, 100, 8), "stone"), saw)
        check("no_permission.the_editor_says_so", "permission" in told.lower(), told[:300])
    finally:
        s.rc.cmd("op Bob")


SCENES = [seen, overlap, same_block, at_once, share, leave, no_permission]


def free_mb():
    class Status(ctypes.Structure):
        _fields_ = [("length", ctypes.c_ulong), ("load", ctypes.c_ulong)] + [(n, ctypes.c_ulonglong) for n in (
            "total", "free", "page_total", "page_free", "virtual_total", "virtual_free", "extended")]
    st = Status()
    st.length = ctypes.sizeof(st)
    ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(st))
    return st.free // (1 << 20)


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--work-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-two-editors"))
    p.add_argument("--ready-server", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab", "fabric"))
    p.add_argument("--only", default=",".join(f.__name__ for f in SCENES))
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula to acknowledge the Minecraft EULA (https://aka.ms/MinecraftEULA).")
    if free_mb() < NEED_MB:
        sys.exit(f"Not started: {free_mb()} MB of memory free, {NEED_MB} needed. Close a game or another program and run it again.")
    with open(COMMAND, encoding="utf-8") as f:
        command = json.load(f)
    began = time.time()
    safety.prepare(args.work_dir, args.ready_server)
    with open(os.path.join(args.work_dir, "server.properties"), "a", encoding="utf-8") as f:
        f.write("view-distance=6\nsimulation-distance=5\n")   # a later line wins
    s = safety.Server(args.work_dir, bench.resolve_java21(""), heap="2g")
    editors = []
    try:
        s.start()
        s.rc.cmd("forceload add 0 0 63 63")
        s.rc.cmd("gamerule doDaylightCycle false")
        s.rc.cmd("time set noon")
        for i, name in enumerate(("Alice", "Bob")):
            editors.append(Editor(name, 25601 + i, os.path.join(args.work_dir, "client-" + name), command))
        for i, e in enumerate(editors):
            if not e.connect(time.time() + 180) or not wait(120, lambda: e.ask("state").startswith("in ")):
                sys.exit(f"{e.name} did not get in; see {args.work_dir}/client-{e.name}/console.log")
            s.rc.cmd("op " + e.name)
            s.rc.cmd("gamemode creative " + e.name)
            x = 6 + 5 * i   # side by side on a step of their own, looking down at the floor's middle
            s.rc.cmd(f"fill {x - 1} 105 -9 {x + 1} 105 -7 bedrock")
            s.rc.cmd(f"execute in overworld run tp {e.name} {x + 0.5} 106 -7.5 0 24")
        time.sleep(2)
        for e in editors:
            e.ask("editor")
        time.sleep(1)
        for e in editors:
            e.ask("aim")
            print(f"INFO {e.name} {e.ask('state')}", flush=True)
        print(f"INFO ready after {time.time() - began:.0f} s, {free_mb()} MB free", flush=True)
        began = time.time()
        for scene in SCENES:
            if scene.__name__ not in args.only.split(","):
                continue
            clean(s, *editors)
            try:
                scene(s, *editors)
            except (RuntimeError, OSError, ValueError) as e:
                check(scene.__name__ + ".ran_to_its_end", False, repr(e)[:300])
        print(f"INFO scenes took {time.time() - began:.0f} s", flush=True)
    finally:
        for e in editors:
            e.stop()
        if s.proc and s.proc.poll() is None:
            s.stop()
    print(f"{sum(safety.RESULTS)} of {len(safety.RESULTS)} passed", flush=True)
    sys.exit(0 if safety.RESULTS and all(safety.RESULTS) else 1)


if __name__ == "__main__":
    main()
