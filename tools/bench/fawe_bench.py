"""FastAsyncWorldEdit side of the edit speed benchmark (the other side: -PeditorTest -PeditorTestFlag=bench).

Starts a Paper server in <folder> and, over RCON, runs from the console the steps EditSpeedBenchmark
runs for WorldEdit and BuildPali, with the same seed and boxes (both in editor-bench-report.txt): each
timed from sending the command to the moment every sample point holds the expected block, with the
longest single RCON round trip meanwhile (a command waits for the main thread, so that is how long the
server stood still) and Paper's /mspt max for the window.

Setup, in <folder>: paper-1.21.1-133.jar (https://papermc.io) and
plugins/FastAsyncWorldEdit-Paper-<version>.jar (https://modrinth.com/plugin/fastasyncworldedit).
Running a server means accepting the Minecraft EULA (https://aka.ms/MinecraftEULA): pass --accept-eula.

usage: python fawe_bench.py <folder> <seed> <bx> <bz> --accept-eula
"""
import os, random, re, socket, struct, subprocess, sys, time

if len(sys.argv) < 5 or "--accept-eula" not in sys.argv:
    sys.exit(__doc__)
HERE = os.path.abspath(sys.argv[1])
SEED, BX, BZ = sys.argv[2], int(sys.argv[3]), int(sys.argv[4])
PASSWORD = "bp-bench-" + str(random.randint(10**8, 10**9))
RCON_PORT = 25576
WORLD = "bench"


def write_config():
    with open(os.path.join(HERE, "eula.txt"), "w") as f:
        f.write("eula=true\n")   # --accept-eula
    props = {
        "online-mode": "false", "server-port": "25566", "enable-rcon": "true", "rcon.port": str(RCON_PORT),
        "rcon.password": PASSWORD, "level-seed": SEED, "level-name": WORLD, "spawn-protection": "0",
        "max-tick-time": "-1", "view-distance": "10", "simulation-distance": "10", "motd": "bp-bench",
    }
    with open(os.path.join(HERE, "server.properties"), "w") as f:
        for k, v in props.items():
            f.write(f"{k}={v}\n")


class Rcon:
    def __init__(self, port, password):
        self.sock = socket.create_connection(("127.0.0.1", port), timeout=600)
        self.rid = 0
        if self._send(3, password)[0] == -1:
            raise RuntimeError("rcon login refused")

    def _recv(self, n):
        buf = b""
        while len(buf) < n:
            chunk = self.sock.recv(n - len(buf))
            if not chunk:
                raise ConnectionError("rcon closed")
            buf += chunk
        return buf

    def _send(self, kind, body):
        self.rid += 1
        data = struct.pack("<ii", self.rid, kind) + body.encode("utf-8") + b"\x00\x00"
        self.sock.sendall(struct.pack("<i", len(data)) + data)
        length = struct.unpack("<i", self._recv(4))[0]
        payload = self._recv(length)
        rid, _ = struct.unpack("<ii", payload[:8])
        return rid, payload[8:-2].decode("utf-8", "replace")

    def cmd(self, command):
        return self._send(2, command)[1]


class Box:
    def __init__(self, x1, y1, z1, x2, y2, z2):
        self.a, self.b = (x1, y1, z1), (x2, y2, z2)

    def volume(self):
        return (self.b[0] - self.a[0] + 1) * (self.b[1] - self.a[1] + 1) * (self.b[2] - self.a[2] + 1)

    def samples(self):
        # the same points as EditSpeedBenchmark.Box.samples(): corners, middle, 7 more (java.util.Random(7) there;
        # here any fixed spread does, as long as it's inside)
        (x1, y1, z1), (x2, y2, z2) = self.a, self.b
        out = [(x, y, z) for x in (x1, x2) for y in (y1, y2) for z in (z1, z2)]
        out.append(((x1 + x2) // 2, (y1 + y2) // 2, (z1 + z2) // 2))
        r = random.Random(7)
        for _ in range(7):
            out.append((x1 + r.randint(0, x2 - x1), y1 + r.randint(0, y2 - y1), z1 + r.randint(0, z2 - z1)))
        return out


def start_server():
    log = open(os.path.join(HERE, "paper-console.log"), "w", encoding="utf-8", errors="replace")
    proc = subprocess.Popen(["java", "-Xmx8G", "-jar", "paper-1.21.1-133.jar", "--nogui"], cwd=HERE,
                            stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT)
    t0 = time.time()
    while time.time() - t0 < 900:
        time.sleep(2)
        if proc.poll() is not None:
            raise RuntimeError("paper exited with " + str(proc.returncode))
        with open(os.path.join(HERE, "paper-console.log"), encoding="utf-8", errors="replace") as f:
            if re.search(r"Done \(\d", f.read()):
                return proc
    raise RuntimeError("paper did not start in 15 minutes")


def main():
    write_config()
    proc = start_server()
    rc = Rcon(RCON_PORT, PASSWORD)
    version = rc.cmd("version").strip()
    notes = [(version.splitlines() or ["?"])[0][:120], "max heap 8192 MB (-Xmx8G)"]
    print("[fawe] connected;", notes[0], flush=True)

    x0 = BX   # WorldEdit's boxes in the other run: same terrain here, same seed
    warm = Box(x0, 211, BZ, x0 + 9, 220, BZ + 9)
    a = Box(x0 + 32, 211, BZ, x0 + 131, 310, BZ + 99)
    b = Box(x0 + 160, 211, BZ, x0 + 359, 310, BZ + 199)
    for f in ((x0, BZ, x0 + 175, BZ + 199), (x0 + 176, BZ, x0 + 359, BZ + 199)):
        print("[fawe]", rc.cmd("forceload add %d %d %d %d" % f).strip(), flush=True)
    # every forceloaded chunk loaded before anything is timed
    while True:
        missing = 0
        for cx in range(x0 >> 4, ((x0 + 359) >> 4) + 1):
            for cz in range(BZ >> 4, ((BZ + 199) >> 4) + 1):
                if "passed" not in rc.cmd("execute if loaded %d 64 %d" % (cx * 16, cz * 16)).lower():
                    missing += 1
        if missing == 0:
            break
        print("[fawe] waiting for", missing, "chunks", flush=True)
        time.sleep(5)
    # what the samples were before: an undo of a set expects it back (air, unless terrain reaches up there)
    original_air = {}
    for box in (warm, a, b):
        for p in box.samples():
            original_air[p] = "passed" in rc.cmd("execute if block %d %d %d minecraft:air" % p).lower()
    notes.append("samples not air before the edits: %d" % sum(1 for v in original_air.values() if not v))

    print("[fawe]", rc.cmd("/world " + WORLD).strip(), flush=True)   # the console's world for //pos and //set
    steps = [
        ("warm-up set 1k", warm, True, "//set stone", "minecraft:stone", True),
        ("warm-up undo", warm, False, "//undo", None, True),
        ("set 1M", a, True, "//set stone", "minecraft:stone", False),
        ("replace 1M", a, False, "//replace stone dirt", "minecraft:dirt", False),
        ("undo replace 1M", a, False, "//undo", "minecraft:stone", False),
        ("undo set 1M", a, False, "//undo", None, False),
        ("set 4M", b, True, "//set stone", "minecraft:stone", False),
        ("undo set 4M", b, False, "//undo", None, False),
    ]
    results = []
    for name, box, select, command, expect, warmup in steps:
        if select:
            rc.cmd("/pos1 %d,%d,%d" % box.a)
            rc.cmd("/pos2 %d,%d,%d" % box.b)
            time.sleep(0.5)
        time.sleep(3)   # like the other run's 60-tick settle
        checks = []
        for p in box.samples():
            if expect is not None:
                checks.append("execute if block %d %d %d %s" % (p + (expect,)))
            elif original_air.get(p):
                checks.append("execute if block %d %d %d minecraft:air" % p)
        t0 = time.perf_counter()
        reply = rc.cmd(command[1:])   # the console drops one slash: //set is /set
        longest = time.perf_counter() - t0
        done = False
        while time.perf_counter() - t0 < 300:
            ok = True
            for c in checks:
                s = time.perf_counter()
                passed = "passed" in rc.cmd(c).lower()
                longest = max(longest, time.perf_counter() - s)
                if not passed:
                    ok = False
                    break
            if ok:
                done = True
                break
        ms = (time.perf_counter() - t0) * 1000
        window = 0 if ms < 5000 else (1 if ms < 10000 else 2)
        mspt = rc.cmd("mspt")
        nums = [float(n) for n in re.findall(r"\d+\.\d+", mspt)]
        mspt_max = nums[window * 3 + 2] if len(nums) >= 9 else -1
        line = "[fawe] %s (%d blocks): %.0f ms, longest stall %.0f ms, mspt max %.1f ms%s | %s" % (
            name, box.volume(), ms, longest * 1000, mspt_max, "" if done else " TIMED OUT", reply.strip()[:120])
        print(line, flush=True)
        if not warmup:
            results.append((name, box.volume(), ms, longest * 1000, mspt_max, done))

    out = ["FastAsyncWorldEdit (Paper) edit speed", "=" * 38] + ["  " + n for n in notes]
    out.append("  %-16s %10s %10s %14s %10s  %s" % ("step", "blocks", "ms", "longest stall", "mspt max", "done"))
    for name, blocks, ms, stall, mspt_max, done in results:
        out.append("  %-16s %10s %10.0f %11.0f ms %7.1f ms  %s" % (name, format(blocks, ","), ms, stall, mspt_max, "yes" if done else "TIMED OUT"))
    text = "\n".join(out) + "\n"
    with open(os.path.join(HERE, "fawe-bench-report.txt"), "w", encoding="utf-8") as f:
        f.write(text)
    print(text, flush=True)
    rc.cmd("stop")
    proc.wait(timeout=120)


if __name__ == "__main__":
    main()
