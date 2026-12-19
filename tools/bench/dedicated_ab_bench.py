"""Dedicated-server A/B benchmark runner for native BuildPali (Fabric: Vanilla/Moonrise/ScalableLux) vs FAWE (Paper) under identical JVM, world, and client packet accounting."""
import argparse
import glob
import hashlib
import json
import os
import re
import shutil
import socket
import statistics
import struct
import subprocess
import sys
import tempfile
import time
import urllib.request

from mc1211_bot import Mc1211Bot

try:
    import psutil  # Optional host counters for the dedicated server process.
except ImportError:
    psutil = None

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
DEFAULT_JAVA21 = r"C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot\bin\java.exe"

PAPER_URL = (
    "https://fill-data.papermc.io/v1/objects/"
    "39bd8c00b9e18de91dcabd3cc3dcfa5328685a53b7187a2f63280c22e2d287b9/paper-1.21.1-133.jar"
)
PAPER_SHA256 = "39bd8c00b9e18de91dcabd3cc3dcfa5328685a53b7187a2f63280c22e2d287b9"
FABRIC_LAUNCHER_URL = "https://meta.fabricmc.net/v2/versions/loader/1.21.1/0.20.1/1.1.2/server/jar"

SEED = "20260927"
SERVER_PORT = 25566
RCON_PORT = 25576
WORLD_NAME = "bench"


class RconClient:
    def __init__(self, host: str, port: int, password: str):
        self.sock = socket.create_connection((host, port), timeout=120.0)
        self.rid = 0
        rid, _ = self._send(3, password)
        if rid == -1:
            raise RuntimeError("RCON authentication refused")

    def _recv_exact(self, n: int) -> bytes:
        buf = bytearray()
        while len(buf) < n:
            chunk = self.sock.recv(n - len(buf))
            if not chunk:
                raise ConnectionError("RCON connection closed")
            buf.extend(chunk)
        return bytes(buf)

    def _send(self, kind: int, body: str):
        self.rid += 1
        data = struct.pack("<ii", self.rid, kind) + body.encode("utf-8") + b"\x00\x00"
        self.sock.sendall(struct.pack("<i", len(data)) + data)
        length = struct.unpack("<i", self._recv_exact(4))[0]
        payload = self._recv_exact(length)
        rid, _ = struct.unpack("<ii", payload[:8])
        return rid, payload[8:-2].decode("utf-8", "replace")

    def cmd(self, command: str) -> str:
        return self._send(2, command)[1]

    def cmd_json(self, command: str) -> dict:
        reply = self.cmd(command)
        m = re.search(r"\{.*\}", reply)
        if not m:
            raise RuntimeError(f"Expected JSON from '{command}', got: {reply!r}")
        return json.loads(m.group(0))

    def close(self):
        try:
            self.sock.close()
        except OSError:
            pass


def download_file(url: str, dest: str, expected_sha256: str = None):
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    if os.path.isfile(dest):
        if expected_sha256 is None or file_sha256(dest) == expected_sha256:
            return
    tmp = dest + ".part"
    print(f"[setup] downloading {url} -> {dest}", flush=True)
    req = urllib.request.Request(url, headers={"User-Agent": "BuildPali-AB-Bench/1.0"})
    with urllib.request.urlopen(req, timeout=180) as resp, open(tmp, "wb") as out:
        shutil.copyfileobj(resp, out)
    if expected_sha256 is not None:
        actual = file_sha256(tmp)
        if actual != expected_sha256:
            os.remove(tmp)
            raise RuntimeError(f"SHA-256 mismatch for {dest}: {actual} != {expected_sha256}")
    os.replace(tmp, dest)


def file_sha256(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while True:
            chunk = f.read(65536)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest()


def resolve_java21(user_java: str) -> str:
    if user_java:
        if not os.path.isfile(user_java):
            raise FileNotFoundError(user_java)
        return user_java
    if os.path.isfile(DEFAULT_JAVA21):
        return DEFAULT_JAVA21
    raise FileNotFoundError(f"JDK 21 java.exe not found at {DEFAULT_JAVA21}; pass --java")


def find_single_jar(patterns):
    for pat in patterns:
        hits = [p for p in glob.glob(pat, recursive=True)
                if not p.endswith(("-sources.jar", "-javadoc.jar", "-dev.jar"))]
        if hits:
            hits.sort()
            return hits[-1]
    return None


def write_server_config(server_dir: str, rcon_password: str):
    os.makedirs(server_dir, exist_ok=True)
    with open(os.path.join(server_dir, "eula.txt"), "w", encoding="utf-8") as f:
        f.write("eula=true\n")
    props = {
        "online-mode": "false",
        "server-port": str(SERVER_PORT),
        "enable-rcon": "true",
        "rcon.port": str(RCON_PORT),
        "rcon.password": rcon_password,
        "level-seed": SEED,
        "level-name": WORLD_NAME,
        "spawn-protection": "0",
        "max-tick-time": "-1",
        "view-distance": "10",
        "simulation-distance": "10",
        "difficulty": "peaceful",
        "spawn-monsters": "false",
        "spawn-animals": "false",
        "pvp": "false",
        "motd": "bp-ab-bench",
    }
    with open(os.path.join(server_dir, "server.properties"), "w", encoding="utf-8") as f:
        for k, v in props.items():
            f.write(f"{k}={v}\n")


# JVM flags added to every server of a run (the Java 25 secondary line sets compact object headers here).
EXTRA_JVM_FLAGS: list = []


def start_server(java_exe: str, server_dir: str, jar_name: str, extra_jvm: list, log_name: str):
    log_path = os.path.join(server_dir, log_name)
    cmd = [
        java_exe,
        "-Xms8g",
        "-Xmx8g",
        "-XX:+UseG1GC",
        "-Xlog:gc*:file=gc.log:time,uptime,level,tags",
        *EXTRA_JVM_FLAGS,
        *extra_jvm,
        "-jar",
        jar_name,
        "--nogui",
    ]
    log_file = open(log_path, "w", encoding="utf-8", errors="replace")
    proc = subprocess.Popen(cmd, cwd=server_dir, stdin=subprocess.PIPE, stdout=log_file, stderr=subprocess.STDOUT)
    t0 = time.time()
    while time.time() - t0 < 300:
        if proc.poll() is not None:
            log_file.close()
            raise RuntimeError(f"Server exited early ({proc.returncode}); see {log_path}")
        try:
            with open(log_path, "r", encoding="utf-8", errors="replace") as f:
                if re.search(r"Done \(\d", f.read()):
                    return proc, log_file
        except OSError:
            pass
        time.sleep(1.0)
    proc.kill()
    log_file.close()
    raise TimeoutError(f"Server did not finish starting within 300s; see {log_path}")


def stop_server(rc: RconClient, proc, log_file):
    try:
        rc.cmd("stop")
    except Exception:
        pass
    rc.close()
    try:
        proc.wait(timeout=120)
    except subprocess.TimeoutExpired:
        proc.kill()
        proc.wait(timeout=30)
    log_file.close()


def ensure_paper_probe(java_exe: str, paper_dir: str):
    paper_jar = os.path.join(paper_dir, "paper-1.21.1-133.jar")
    download_file(PAPER_URL, paper_jar, PAPER_SHA256)

    plugins_dir = os.path.join(paper_dir, "plugins")
    os.makedirs(plugins_dir, exist_ok=True)
    fawe_name = "FastAsyncWorldEdit-Paper-2.16.3.jar"
    for old in glob.glob(os.path.join(plugins_dir, "FastAsyncWorldEdit-*.jar")):
        if os.path.basename(old) != fawe_name:
            os.remove(old)
    fawe_dst = os.path.join(plugins_dir, fawe_name)
    shutil.copy2(os.path.join(REPO_ROOT, "libs", fawe_name), fawe_dst)

    # First-boot Paper briefly if libraries/ or versions/ are not unpacked yet
    versions_dir = os.path.join(paper_dir, "versions")
    libraries_dir = os.path.join(paper_dir, "libraries")
    if not os.path.isdir(versions_dir) or not os.path.isdir(libraries_dir):
        print("[setup] bootstrapping Paper once to unpack API/libraries...", flush=True)
        write_server_config(paper_dir, "bootstrap-pw")
        proc, lf = start_server(java_exe, paper_dir, "paper-1.21.1-133.jar", [], "bootstrap-console.log")
        rc = RconClient("127.0.0.1", RCON_PORT, "bootstrap-pw")
        stop_server(rc, proc, lf)

    probe_jar = os.path.join(plugins_dir, "bp-bench-probe.jar")
    probe_src = os.path.join(REPO_ROOT, "tools", "bench", "paper_probe", "BpBenchProbe.java")
    jdk_bin = os.path.dirname(java_exe)
    javac_exe = os.path.join(jdk_bin, "javac.exe" if os.name == "nt" else "javac")
    jar_exe = os.path.join(jdk_bin, "jar.exe" if os.name == "nt" else "jar")

    cp_jars = glob.glob(os.path.join(paper_dir, "versions", "**", "*.jar"), recursive=True)
    cp_jars += glob.glob(os.path.join(paper_dir, "libraries", "**", "*.jar"), recursive=True)
    cp_jars += glob.glob(os.path.join(paper_dir, "cache", "**", "*.jar"), recursive=True)
    cp_jars.append(fawe_dst)
    if not cp_jars:
        raise RuntimeError(f"Could not find Paper unpacked jars in {paper_dir}")

    with tempfile.TemporaryDirectory() as tmp:
        classes_dir = os.path.join(tmp, "classes")
        os.makedirs(classes_dir, exist_ok=True)
        cp = os.pathsep.join(cp_jars)
        print(f"[setup] compiling BpBenchProbe.java against {len(cp_jars)} Paper/FAWE jars...", flush=True)
        subprocess.run([javac_exe, "--release", "21", "-cp", cp, "-d", classes_dir, probe_src], check=True)
        with open(os.path.join(classes_dir, "plugin.yml"), "w", encoding="utf-8") as f:
            f.write(
                "name: BpBenchProbe\n"
                "version: 1.0.0\n"
                "main: dev.buildpali.bench.paper.BpBenchProbe\n"
                "api-version: '1.21'\n"
                "softdepend: [FastAsyncWorldEdit]\n"
                "commands:\n"
                "  bpbench:\n"
                "    description: Benchmark probe\n"
                "    permission: op\n"
            )
        subprocess.run([jar_exe, "cf", probe_jar, "-C", classes_dir, "."], check=True)
    print(f"[setup] built Paper probe -> {probe_jar}", flush=True)


def ensure_fabric_mods(fabric_dir: str, light_engine: str = "scalablelux"):
    os.makedirs(fabric_dir, exist_ok=True)
    launcher_jar = os.path.join(fabric_dir, "fabric-server-launch.jar")
    download_file(FABRIC_LAUNCHER_URL, launcher_jar)

    mods_dir = os.path.join(fabric_dir, "mods")
    os.makedirs(mods_dir, exist_ok=True)
    for old in glob.glob(os.path.join(mods_dir, "*.jar")):
        os.remove(old)

    core_jar = find_single_jar([
        os.path.join(REPO_ROOT, "core", "mod-fabric-1_21_1", "build", "libs", "buildpali-core-fabric-1_21_1-*.jar")
    ])
    if not core_jar:
        raise FileNotFoundError("BuildPali core jar not found; run :core:mod-fabric-1_21_1:remapJar first")

    fapi_jar = find_single_jar([
        os.path.join(
            os.path.expanduser("~"), ".gradle", "caches", "modules-2", "files-2.1",
            "net.fabricmc.fabric-api", "fabric-api", "0.115.6+1.21.1", "**", "fabric-api-*.jar"
        )
    ])
    if not fapi_jar:
        raise FileNotFoundError("Cached fabric-api-0.115.6+1.21.1.jar not found in ~/.gradle")

    staged = [core_jar, fapi_jar]
    if light_engine == "scalablelux":
        lux_jar = os.path.join(REPO_ROOT, "libs", "ScalableLux-0.1.0.1+fabric.d0d58ab-all.jar")
        if not os.path.isfile(lux_jar):
            raise FileNotFoundError(lux_jar)
        staged.append(lux_jar)
    elif light_engine == "moonrise":
        moon_jar = find_single_jar([os.path.join(REPO_ROOT, "libs", "Moonrise-Fabric-*.jar")])
        if not moon_jar:
            raise FileNotFoundError("libs/Moonrise-Fabric-*.jar not found")
        staged.append(moon_jar)

    for src in staged:
        shutil.copy2(src, os.path.join(mods_dir, os.path.basename(src)))
    print(f"[setup] staged Fabric mods: {[os.path.basename(x) for x in staged]}", flush=True)


def wait_for_forceload(rc: RconClient, x0: int, bz: int, x1: int, z1: int):
    rc.cmd("forceload remove all")
    # Keep each rectangle <= 256 chunks (1.21 limit)
    for ax0 in range(x0, x1 + 1, 176):
        ax1 = min(x1, ax0 + 175)
        rc.cmd(f"forceload add {ax0} {bz} {ax1} {z1}")
    while True:
        missing = 0
        for cx in range(x0 >> 4, (x1 >> 4) + 1):
            for cz in range(bz >> 4, (z1 >> 4) + 1):
                if "passed" not in rc.cmd(f"execute if loaded {cx * 16} 64 {cz * 16}").lower():
                    missing += 1
        if missing == 0:
            break
        print(f"[world] waiting for {missing} forceload chunks...", flush=True)
        time.sleep(2.0)
    time.sleep(3.0)


# Extra line (--settle-world): before measuring, wait until the probe reports lighting and queues idle.
SETTLE_WORLD = False


def wait_world_idle(rc: "RconClient", label: str, stable_s: float = 2.0, timeout_s: float = 120.0) -> float:
    """Waits until bpbench idle has held for stable_s; returns the seconds waited (timeout_s when it never settled)."""
    t0 = time.perf_counter()
    idle_since = None
    while time.perf_counter() - t0 < timeout_s:
        idle = bool(rc.cmd_json("bpbench idle").get("idle"))
        now = time.perf_counter()
        if not idle:
            idle_since = None
        elif idle_since is None:
            idle_since = now
        elif now - idle_since >= stable_s:
            waited = now - t0
            print(f"[world] idle after {label}: {waited:.1f}s", flush=True)
            return waited
        time.sleep(0.25)
    print(f"[world] not idle {timeout_s:.0f}s after {label}", flush=True)
    return timeout_s


def wait_bot_quiet(bot: Mc1211Bot, quiet_s: float = 2.0, timeout_s: float = 30.0):
    t0 = time.perf_counter()
    prev_total = -1
    quiet_since = time.perf_counter()
    while time.perf_counter() - t0 < timeout_s:
        m = bot.get_metrics()
        cur = m["worldPackets"]
        if cur != prev_total:
            prev_total = cur
            quiet_since = time.perf_counter()
        elif time.perf_counter() - quiet_since >= quiet_s:
            return
        time.sleep(0.15)


def build_steps(suite: str):
    x0, bz = 1152, 1152
    warm = (x0, 224, bz, x0 + 31, 255, bz + 31)
    warm_big = (x0 + 32, 211, bz + 112, x0 + 131, 310, bz + 211)
    s4 = (x0 + 160, 160, bz, x0 + 319, 319, bz + 159)
    u4 = (x0 + 160, 211, bz, x0 + 359, 310, bz + 199)
    s10 = (x0 + 160, 160, bz, x0 + 399, 319, bz + 255)
    above = (x0 + 240, 330, bz + 80)

    warmups = [
        {"name": "warm-up set 32k", "box": warm, "select": True, "kind": "set", "expect": "minecraft:stone", "warmup": True},
        {"name": "warm-up replace 32k", "box": warm, "select": False, "kind": "replace_stone_dirt", "expect": "minecraft:dirt", "warmup": True},
        {"name": "warm-up undo 1", "box": warm, "select": False, "kind": "undo", "expect": "minecraft:stone", "warmup": True},
        {"name": "warm-up undo 2", "box": warm, "select": False, "kind": "undo", "expect": "original", "warmup": True},
        {"name": "warm-up set 1M", "box": warm_big, "select": True, "kind": "set", "expect": "minecraft:stone", "warmup": True},
        {"name": "warm-up replace 1M", "box": warm_big, "select": False, "kind": "replace_stone_dirt", "expect": "minecraft:dirt", "warmup": True},
        {"name": "warm-up undo 1M 1", "box": warm_big, "select": False, "kind": "undo", "expect": "minecraft:stone", "warmup": True},
        {"name": "warm-up undo 1M 2", "box": warm_big, "select": False, "kind": "undo", "expect": "original", "warmup": True},
    ]
    small_steps = [
        {"name": "set 4M aligned", "box": s4, "select": True, "kind": "set", "expect": "minecraft:stone", "warmup": False},
        {"name": "undo 4M aligned", "box": s4, "select": False, "kind": "undo", "expect": "original", "warmup": False},
        {"name": "set 4M, neighbour mask", "box": s4, "select": True, "kind": "set_above_bedrock", "expect": "minecraft:stone", "warmup": False},
        {"name": "undo 4M, neighbour mask", "box": s4, "select": False, "kind": "undo", "expect": "original", "warmup": False},
        {"name": "set 4M, watched", "box": s4, "select": True, "kind": "set", "expect": "minecraft:stone", "warmup": False, "tp": above},
        {"name": "undo 4M, watched", "box": s4, "select": False, "kind": "undo", "expect": "original", "warmup": False},
    ]
    large_steps = [
        {"name": "set 4M mixed", "box": s4, "select": True, "kind": "set_mixed", "expect": "minecraft:stone,minecraft:cobblestone", "warmup": False},
        {"name": "undo 4M mixed", "box": s4, "select": False, "kind": "undo", "expect": "original", "warmup": False},
        {"name": "set 4M unaligned", "box": u4, "select": True, "kind": "set", "expect": "minecraft:stone", "warmup": False},
        {"name": "undo 4M unaligned", "box": u4, "select": False, "kind": "undo", "expect": "original", "warmup": False},
        {"name": "set 9.8M aligned", "box": s10, "select": True, "kind": "set", "expect": "minecraft:stone", "warmup": False},
        {"name": "undo 9.8M aligned", "box": s10, "select": False, "kind": "undo", "expect": "original", "warmup": False},
    ]
    if suite == "work":
        return with_positions(work_steps()), (WORK_X0, bz, WORK_X0 + 255, bz + 255)
    if suite == "small":
        return with_positions(warmups + small_steps), (x0, bz, x0 + 359, bz + 211)
    if suite == "large":
        return with_positions(warmups + large_steps), (x0, bz, x0 + 399, bz + 255)
    return with_positions(warmups + small_steps + large_steps), (x0, bz, x0 + 399, bz + 255)


HOME = (0, 200, 0)
WORK_X0 = 1600
# Above the middle of the work area, so every work task is watched like the sphere and paste, which need the player.
WORK_HOME = (WORK_X0 + 128, 150, 1152 + 128)


def with_positions(steps):
    """Gives every step the player position it has in the listed order, so a reordered step keeps its conditions."""
    pos = HOME
    for step in steps:
        pos = step.get("tp", pos)
        step["pos"] = pos
    return steps


def work_steps():
    """Edits in natural terrain, watched by the player: replace, a sphere, a paste, small sets, each then undone."""
    xw, bz = WORK_X0, 1152
    region = (xw, -16, bz, xw + 159, 143, bz + 159)
    cx, cy, cz, r = xw + 80, 40, bz + 80, 48
    sphere_box = (cx - r, cy - r, cz - r, cx + r, cy + r, cz + r)
    src = (xw + 170, 20, bz + 10, xw + 249, 99, bz + 89)
    dst = (xw + 170, 20, bz + 130, xw + 249, 99, bz + 209)
    w_src = (xw + 200, 40, bz + 230, xw + 215, 55, bz + 245)
    w_dst = (xw + 230, 40, bz + 230, xw + 245, 55, bz + 245)
    w_box = (xw + 10, 40, bz + 200, xw + 41, 71, bz + 231)

    def pair(name, box, kind, expect, warmup, **extra):
        where = extra.pop("tp", WORK_HOME)
        first = {"name": name, "box": box, "select": True, "kind": kind, "expect": expect, "warmup": warmup,
                 "tp": where, **extra}
        undo = {"name": "undo " + name, "box": box, "select": False, "kind": "undo", "expect": "original",
                "warmup": warmup, "tp": where}
        return [first, undo]

    steps = []
    steps += pair("warm-up replace 32k terrain", w_box, "replace_stone_dirt", "map:minecraft:stone=minecraft:dirt", True)
    steps += pair("warm-up sphere r8 terrain", (cx - 8, cy - 8, cz - 8, cx + 8, cy + 8, cz + 8), "sphere8",
                  f"sphere:{cx},{cy},{cz},8:minecraft:stone", True, tp=(cx, cy, cz))
    steps += pair("warm-up paste 4k terrain", w_dst, "paste", "copyof", True, tp=w_dst[:3], copy_from=w_src)
    steps += pair("replace 4M terrain", region, "replace_stone_dirt", "map:minecraft:stone=minecraft:dirt", False)
    steps += pair("sphere r48 terrain", sphere_box, "sphere48", f"sphere:{cx},{cy},{cz},{r}:minecraft:stone", False,
                  tp=(cx, cy, cz))
    steps += pair("paste 512k terrain", dst, "paste", "copyof", False, tp=dst[:3], copy_from=src)
    for i in range(5):
        x = xw + 10 + i * 40
        steps += pair(f"set 32k terrain #{i + 1}", (x, 48, bz + 220, x + 31, 79, bz + 251), "set", "minecraft:stone",
                      False)
    return steps


def measured_order(steps, round_idx, rotate, inner_reps, discard_first):
    """Warm-ups first, then the measured set/undo pairs: rotated by round, repeated, with an optional discarded pair."""
    warm = [s for s in steps if s["warmup"]]
    measured = [s for s in steps if not s["warmup"]]
    pairs = [measured[i:i + 2] for i in range(0, len(measured), 2)]
    if rotate and pairs:
        k = (round_idx - 1) % len(pairs)
        pairs = pairs[k:] + pairs[:k]
    out = list(warm)
    if discard_first and pairs:
        out += [dict(s, warmup=True, name="discard " + s["name"]) for s in pairs[0]]
    for rep_idx in range(1, inner_reps + 1):
        for pr in pairs:
            out += [dict(s, rep=rep_idx) for s in pr]
    return out


def run_engine_round(java_exe: str, work_dir: str, engine: str, suite: str, round_idx: int,
                     history_mode: str = "hybrid", rotate: bool = False, inner_reps: int = 1,
                     discard_first: bool = False):
    is_fabric = engine == "fabric"
    server_dir = os.path.join(work_dir, engine)
    jar_name = "fabric-server-launch.jar" if is_fabric else "paper-1.21.1-133.jar"
    extra_jvm = ["-Dbuildpali.serverBench=true", f"-Dbuildpali.historyMode={history_mode.upper()}"] if is_fabric else []
    password = f"bp-{engine}-{round_idx}"
    write_server_config(server_dir, password)

    proc, lf = start_server(java_exe, server_dir, jar_name, extra_jvm, f"console-r{round_idx}.log")
    server_process = psutil.Process(proc.pid) if psutil is not None else None
    rc = RconClient("127.0.0.1", RCON_PORT, password)
    bot = Mc1211Bot("127.0.0.1", SERVER_PORT, "BenchPlayer")
    try:
        rc.cmd("gamerule doDaylightCycle false")
        rc.cmd("gamerule doMobSpawning false")
        rc.cmd("gamerule doWeatherCycle false")
        # No random ticks: grass spreading or buds growing during a task would change blocks the checks compare.
        rc.cmd("gamerule randomTickSpeed 0")
        rc.cmd("time set noon")

        bot.connect(timeout_s=30.0)
        time.sleep(0.5)
        rc.cmd("op BenchPlayer")
        rc.cmd("gamemode creative BenchPlayer")
        rc.cmd("tp BenchPlayer 0 200 0")
        wait_bot_quiet(bot, quiet_s=1.5, timeout_s=15.0)
        if is_fabric:
            bot.send_command("/bp system configuration fast on")
            time.sleep(0.5)

        info = rc.cmd_json("bpbench info")
        print(f"[{engine} r{round_idx}] info={info}", flush=True)

        steps, fl_bounds = build_steps(suite)
        steps = measured_order(steps, round_idx, rotate, inner_reps, discard_first)
        wait_for_forceload(rc, *fl_bounds)
        if SETTLE_WORLD:
            wait_world_idle(rc, "forceload")

        records = []
        here = HOME
        for step in steps:
            x1, y1, z1, x2, y2, z2 = step["box"]
            if step.get("copy_from"):
                # Untimed setup: copy the source with the player on its lowest corner, so both engines paste the
                # clipboard's lowest corner where the player then stands.
                sx1, sy1, sz1, sx2, sy2, sz2 = step["copy_from"]
                rc.cmd(f"tp BenchPlayer {sx1} {sy1} {sz1}")
                here = (sx1, sy1, sz1)
                wait_bot_quiet(bot, quiet_s=2.0, timeout_s=30.0)
                if is_fabric:
                    bot.send_command(f"/bp selection pos1 {sx1} {sy1} {sz1}")
                    bot.send_command(f"/bp selection pos2 {sx2} {sy2} {sz2}")
                    time.sleep(0.4)
                    bot.send_command("/bp clipboard copy")
                else:
                    bot.send_command(f"//pos1 {sx1},{sy1},{sz1}")
                    bot.send_command(f"//pos2 {sx2},{sy2},{sz2}")
                    time.sleep(0.4)
                    bot.send_command("//copy")
                time.sleep(3.0)
                rc.cmd_json(f"bpbench source {sx1} {sy1} {sz1} {sx2} {sy2} {sz2}")
            if step["pos"] != here:
                tx, ty, tz = step["pos"]
                rc.cmd(f"tp BenchPlayer {tx} {ty} {tz}")
                here = step["pos"]
                wait_bot_quiet(bot, quiet_s=2.0, timeout_s=30.0)
                if SETTLE_WORLD:
                    wait_world_idle(rc, "teleport")

            if step["select"]:
                rc.cmd_json(f"bpbench snapshot {x1} {y1} {z1} {x2} {y2} {z2}")
                if is_fabric:
                    bot.send_command(f"/bp selection pos1 {x1} {y1} {z1}")
                    bot.send_command(f"/bp selection pos2 {x2} {y2} {z2}")
                else:
                    bot.send_command(f"//pos1 {x1},{y1},{z1}")
                    bot.send_command(f"//pos2 {x2},{y2},{z2}")
                time.sleep(0.4)

            if step["kind"] == "set_above_bedrock" and not is_fabric:
                bot.send_command("//gmask !>bedrock")
                time.sleep(0.3)

            time.sleep(1.5)
            bot.reset_metrics()
            step_mode = "undo" if step["kind"] == "undo" else "edit"
            expect_arg = f'"{step["expect"]}"'
            rc.cmd_json(f"bpbench start {x1} {y1} {z1} {x2} {y2} {z2} {step_mode} {expect_arg}")

            if is_fabric:
                cmd_map = {
                    "set": "/bp edit set stone",
                    "set_mixed": "/bp edit set stone,cobblestone",
                    "set_above_bedrock": "/bp edit set stone mask=!above(bedrock)",
                    "replace_stone_dirt": "/bp edit replace stone dirt",
                    "sphere8": "/bp generate sphere stone 8",
                    "sphere48": "/bp generate sphere stone 48",
                    "paste": "/bp clipboard paste",
                    "undo": "/bp history undo",
                }
            else:
                cmd_map = {
                    "set": "//set stone",
                    "set_mixed": "//set stone,cobblestone",
                    "set_above_bedrock": "//set stone",
                    "replace_stone_dirt": "//replace stone dirt",
                    "sphere8": "//sphere stone 8",
                    "sphere48": "//sphere stone 48",
                    "paste": "//paste",
                    "undo": "//undo",
                }
            process_metrics = {}
            if server_process is not None:
                cpu_start = server_process.cpu_times()
                io_start = server_process.io_counters()
                rss_start = server_process.memory_info().rss
                peak_rss = rss_start
                started = time.perf_counter()
            bot.send_command(cmd_map[step["kind"]])

            deadline = time.perf_counter() + 180.0
            status = None
            while time.perf_counter() < deadline:
                time.sleep(0.25)
                status = rc.cmd_json("bpbench status")
                if server_process is not None:
                    rss_end = server_process.memory_info().rss
                    peak_rss = max(peak_rss, rss_end)
                if status["settled"]:
                    break

            if server_process is not None:
                elapsed = time.perf_counter() - started
                cpu_end = server_process.cpu_times()
                io_end = server_process.io_counters()
                user_ms = (cpu_end.user - cpu_start.user) * 1000
                kernel_ms = (cpu_end.system - cpu_start.system) * 1000
                process_metrics = {
                    "processWindowMs": elapsed * 1000,
                    "cpuUserMs": user_ms,
                    "cpuKernelMs": kernel_ms,
                    "cpuCorePercent": (user_ms + kernel_ms) / (elapsed * 10),
                    "rssStartBytes": rss_start,
                    "rssEndBytes": rss_end,
                    "rssObservedPeakBytes": peak_rss,
                    "processReadBytes": io_end.read_bytes - io_start.read_bytes,
                    "processWriteBytes": io_end.write_bytes - io_start.write_bytes,
                    "processReadOps": io_end.read_count - io_start.read_count,
                    "processWriteOps": io_end.write_count - io_start.write_count,
                }
            time.sleep(0.5)
            net = bot.get_metrics()
            verify = rc.cmd_json(f'bpbench verify {x1} {y1} {z1} {x2} {y2} {z2} "{step["expect"]}"')
            if step["kind"] == "set_above_bedrock" and not is_fabric:
                bot.send_command("//gmask")
                time.sleep(0.3)

            counts = verify.get("counts") or {}
            if len(counts) > 1:
                # A pattern of n blocks should give each about 1/n of the box; off by more than 1 point is a fault.
                total_counted = sum(counts.values())
                worst = max(abs(c / total_counted - 1 / len(counts)) for c in counts.values()) if total_counted else 1.0
                verify["mixOff"] = round(worst, 4)
                verify["mixOk"] = worst <= 0.01
            row = {
                "engine": "BuildPali" if is_fabric else "FAWE",
                "round": round_idx,
                "rep": step.get("rep", 1),
                "step": step["name"],
                "blocks": (x2 - x1 + 1) * (y2 - y1 + 1) * (z2 - z1 + 1),
                **status,
                **net,
                **verify,
                **process_metrics,
            }
            print(
                f"[{row['engine']} r{round_idx}] {row['step']}: "
                f"sample={row['sampleMs']:.0f}ms settled={row['settledMs']:.0f}ms "
                f"ticks={row['ticks']} maxGap={row['settleMaxTickGapMs']:.0f}ms "
                f"wire={row['wireBytes']/1024:.1f}KiB pkts={row['worldPackets']} wrong={row['wrong']}"
                f" verifiedAll={row.get('verifiedAll')}" + (f" mixOff={row['mixOff']}" if "mixOff" in row else ""),
                flush=True,
            )
            if not step["warmup"]:
                records.append(row)
        return info, records
    finally:
        bot.close()
        stop_server(rc, proc, lf)


def median_val(vals):
    return statistics.median(vals) if vals else -1.0


def format_report(suite: str, repeats: int, infos: dict, rows: list) -> str:
    step_order = []
    for r in rows:
        if r["step"] not in step_order:
            step_order.append(r["step"])

    lines = [
        f"# Dedicated-Server A/B Benchmark (`suite={suite}`, `repeats={repeats}`, alternating rounds)",
        "",
        "## Server Environment & Configuration",
    ]
    for eng, info in infos.items():
        lines.append(f"- **{eng}**: `{json.dumps(info, sort_keys=True)}`")
    lines += [
        "",
        "## Summary (Median across rounds)",
        "",
        "| Step | Engine | Sample ms | Settled ms | Ticks | Max tick gap | P99 MSPT | GC ms | Wire bytes | World pkts | Wrong |",
        "|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|",
    ]
    for step in step_order:
        for eng in ("BuildPali", "FAWE"):
            sub = [r for r in rows if r["step"] == step and r["engine"] == eng]
            if not sub:
                continue
            lines.append(
                f"| `{step}` | {eng} | {median_val([x['sampleMs'] for x in sub]):.0f} | "
                f"{median_val([x['settledMs'] for x in sub]):.0f} | "
                f"{median_val([x['ticks'] for x in sub]):.0f} | "
                f"{median_val([x['settleMaxTickGapMs'] for x in sub]):.0f} ms | "
                f"{median_val([x['p99MsptMs'] for x in sub]):.1f} ms | "
                f"{median_val([x['gcMs'] for x in sub]):.0f} ms | "
                f"{median_val([x['wireBytes'] for x in sub]):,.0f} B | "
                f"{median_val([x['worldPackets'] for x in sub]):,.0f} | "
                f"{sum(x['wrong'] for x in sub)} |"
            )
    lines += [
        "",
        "## Per-Round Runs",
        "",
        "| Round | Engine | Step | Sample ms | Settled ms | Ticks | Max gap | P99 MSPT | GC | Wire bytes | World pkts | Wrong |",
        "|---:|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|",
    ]
    for r in rows:
        lines.append(
            f"| {r['round']} | {r['engine']} | `{r['step']}` | {r['sampleMs']:.0f} | {r['settledMs']:.0f} | "
            f"{r['ticks']} | {r['settleMaxTickGapMs']:.0f} ms | {r['p99MsptMs']:.1f} ms | "
            f"{r['gcCount']} ({r['gcMs']} ms) | {r['wireBytes']:,} B | {r['worldPackets']:,} | {r['wrong']} |"
        )
    # Keep every probe and bot measurement visible when collectors gain new fields.
    # Missing observations (for example no light packet) have no numeric median.
    for step in step_order:
        step_rows = [row for row in rows if row["step"] == step]
        engines = list(dict.fromkeys(row["engine"] for row in step_rows))
        fields = dict.fromkeys(key for row in step_rows for key in row
                               if key not in ("round", "step", "engine"))
        lines.extend(["", f"## All measurements: `{step}`", "",
                      "| Measurement | " + " | ".join(engines) + " |",
                      "|---|" + "---:|" * len(engines)])
        for key in fields:
            cells = []
            for engine in engines:
                group = [row for row in step_rows if row["engine"] == engine]
                values = [row[key] for row in group if row.get(key) is not None and row[key] >= 0]
                if not values:
                    cells.append("n/a")
                elif isinstance(values[0], bool):
                    cells.append(f"{sum(values)}/{len(group)}")
                else:
                    value = sum(values) if key == "wrong" else statistics.median(values)
                    cell = f"{value:,.2f}".rstrip("0").rstrip(".")
                    if len(values) < len(group):
                        cell += f" ({len(values)}/{len(group)})"
                    cells.append(cell)
            lines.append(f"| `{key}` | " + " | ".join(cells) + " |")
    return "\n".join(lines) + "\n"


def main():
    p = argparse.ArgumentParser(description="Dedicated-server A/B benchmark for BuildPali vs FAWE")
    p.add_argument("--work-dir", default=r"C:\Users\kjm28\dev-out\bp-bench-ab")
    p.add_argument("--suite", choices=("small", "large", "all", "work"), default="small")
    p.add_argument("--rotate", action="store_true", help="rotate the measured set/undo pairs by round")
    p.add_argument("--inner-reps", type=int, default=1, help="repeat the measured pairs this many times per round")
    p.add_argument("--discard-first", action="store_true", help="run the first measured pair once, unrecorded")
    p.add_argument("--repeats", type=int, default=3)
    p.add_argument("--engines", default="fabric,paper")
    p.add_argument("--java", default="")
    p.add_argument("--settle-world", action="store_true",
                   help="extra line: wait for lighting/queues to go idle after world prep and teleports")
    p.add_argument("--compact-headers", action="store_true",
                   help="secondary line: add -XX:+UseCompactObjectHeaders (needs JDK 25+ via --java)")
    p.add_argument("--fresh-world", action="store_true")
    p.add_argument("--no-scalablelux", action="store_true")
    p.add_argument("--moonrise", action="store_true")
    p.add_argument("--history-mode", choices=("hybrid", "disk", "memory"), default="hybrid")
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula to acknowledge the Minecraft EULA (https://aka.ms/MinecraftEULA).")
    if args.moonrise and args.no_scalablelux:
        sys.exit("Pass at most one of --moonrise and --no-scalablelux.")

    light_engine = "moonrise" if args.moonrise else ("vanilla" if args.no_scalablelux else "scalablelux")
    platform_label = {
        "moonrise": "Fabric 1.21.1 (Moonrise)",
        "vanilla": "Fabric 1.21.1 (Vanilla)",
        "scalablelux": "Fabric 1.21.1 (ScalableLux)",
    }[light_engine]

    java_exe = resolve_java21(args.java)
    if args.settle_world:
        global SETTLE_WORLD
        SETTLE_WORLD = True
    if args.compact_headers:
        EXTRA_JVM_FLAGS.append("-XX:+UseCompactObjectHeaders")
    engines = [e.strip().lower() for e in args.engines.split(",") if e.strip()]
    os.makedirs(args.work_dir, exist_ok=True)

    if "paper" in engines:
        ensure_paper_probe(java_exe, os.path.join(args.work_dir, "paper"))
    if "fabric" in engines:
        ensure_fabric_mods(os.path.join(args.work_dir, "fabric"), light_engine=light_engine)

    if args.fresh_world:
        for eng in engines:
            wdir = os.path.join(args.work_dir, eng, WORLD_NAME)
            if os.path.isdir(wdir):
                shutil.rmtree(wdir)

    all_rows = []
    infos = {}
    for r in range(1, args.repeats + 1):
        for eng in engines:
            info, rows = run_engine_round(java_exe, args.work_dir, eng, args.suite, r, history_mode=args.history_mode,
                                          rotate=args.rotate, inner_reps=args.inner_reps,
                                          discard_first=args.discard_first)
            if eng == "fabric":
                info["platform"] = platform_label
            infos["BuildPali" if eng == "fabric" else "FAWE"] = info
            all_rows.extend(rows)
            time.sleep(3.0)

    report = format_report(args.suite, args.repeats, infos, all_rows)
    md_path = os.path.join(args.work_dir, "ab-bench-report.md")
    json_path = os.path.join(args.work_dir, "ab-bench-results.json")
    with open(md_path, "w", encoding="utf-8") as f:
        f.write(report)
    with open(json_path, "w", encoding="utf-8") as f:
        json.dump({"infos": infos, "rows": all_rows}, f, indent=2)
    print("\n" + report, flush=True)


if __name__ == "__main__":
    main()
