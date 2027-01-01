"""Dedicated-server A/B benchmark runner for native BuildPali (Fabric: Vanilla/Moonrise/ScalableLux) vs FAWE (Paper) under identical JVM, world, and client packet accounting."""
import argparse
import glob
import inspect
import hashlib
import json
import math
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


# The chat line each engine ends a command with.
FINISH_BP = re.compile(r"blocks in ")
FINISH_FAWE = re.compile(r"blocks|Undid")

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


# A gap between two parts of one edit's updates is shorter than this on both servers; changesBeforeStart would show one.
QUIET_S = 1.5


def finish_message(bot: Mc1211Bot, is_fabric: bool, commands: int = 1):
    """When the engine told the player that the last of the commands is done, in ms since the first, or None."""
    pattern = FINISH_BP if is_fabric else FINISH_FAWE
    times = [ms for ms, text in bot.messages() if pattern.search(text)]
    return times[commands - 1] if len(times) >= commands else None


def finished(status: dict, bot: Mc1211Bot, is_fabric: bool, message_ms) -> bool:
    """
    The blocks are in place, the engine said so, and the client has had nothing new for QUIET_S. FAWE's message can come
    before its blocks, so it is never enough alone; without one the edit counts as finished after a long quiet.
    """
    quiet = bot.quiet_for()
    if not status["done"] or (is_fabric and not status["settled"]):
        return False
    return quiet >= QUIET_S if message_ms is not None else quiet >= 20.0


def finish_time(net: dict, status: dict, is_fabric: bool):
    """
    (ms, clock) of one edit. The last change that reached the player counts, or, for a box out of the player's sight, the
    later of the engine's message and its last sampled block. BuildPali is also held to its own background work (light,
    history, sending); what FAWE still does out of sight is not known, so FAWE is given the benefit of the doubt.
    """
    seen = net["seenMs"] >= 0
    ms = net["seenMs"] if seen else max(net["finishMessageMs"], status["sampleMs"])
    return max(ms, status["settledMs"]) if is_fabric else ms, "client" if seen else "message"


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
    if suite == "real":
        return with_positions(real_steps()), (REAL_X0, bz, REAL_X0 + 255, bz + 255)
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


REAL_X0 = 1856
REAL_HOME = (REAL_X0 + 128, 150, 1152 + 128)
# The contents box: barrels and furnaces with items, sand and gravel, contained water (built untimed each round).
REAL_CONTENTS = (REAL_X0 + 16, 16, 1152 + 16, REAL_X0 + 111, 47, 1152 + 111)
# Far terrain: 432 x 64 x 432 (11.9M), 320 blocks from the player, beyond view and simulation distance. Larger boxes
# stall the server thread while the probe snapshots and checks every cell, and a stall over 15 s drops the bot.
REAL_FAR = (2304, -16, 1152, 2735, 47, 1583)
# A brush stroke: radius-4 spheres 5 blocks apart, sent one after another.
REAL_STROKE_R = 4
REAL_STROKE = [(REAL_X0 + 130 + 5 * i, 40, 1152 + 180) for i in range(20)]
BARREL = 'minecraft:barrel{Items:[{Slot:0b,id:"minecraft:diamond",count:3},{Slot:5b,id:"minecraft:oak_log",count:64}]}'
FURNACE = 'minecraft:furnace{Items:[{Slot:0b,id:"minecraft:iron_ore",count:5}]}'


REAL_OVERLAY = (REAL_X0 + 16, 60, 1152 + 120, REAL_X0 + 111, 140, 1152 + 170)
# Cleared from the overlay box in setup: FAWE's overlay treats snow layers, plants and leaves as not ground and
# BuildPali's treats them as ground, so on bare ground both mean the same cells.
REAL_OVERLAY_CLEAR = ("#minecraft:leaves", "#minecraft:logs", "#minecraft:replaceable", "#minecraft:flowers",
                      "#minecraft:saplings")


def real_steps():
    """Workloads real servers see: containers and fluids, far unloaded terrain, and a brush stroke, each undone."""
    def pair(name, box, kind, expect, warmup, undo_kind="undo", **extra):
        where = extra.pop("tp", REAL_HOME)
        first = {"name": name, "box": box, "select": True, "kind": kind, "expect": expect, "warmup": warmup,
                 "tp": where, **extra}
        undo = {"name": "undo " + name, "box": box, "select": False, "kind": undo_kind, "expect": "original",
                "warmup": warmup, "tp": where, **{k: v for k, v in extra.items() if k == "unloaded"}}
        return [first, undo]
    xs = [c[0] for c in REAL_STROKE]
    r = REAL_STROKE_R
    cy, cz = REAL_STROKE[0][1], REAL_STROKE[0][2]
    stroke_box = (min(xs) - r, cy - r, cz - r, max(xs) + r, cy + r, cz + r)
    centres = ";".join(f"{x},{y},{z}" for x, y, z in REAL_STROKE)
    wx = REAL_X0 + 150
    steps = []
    steps += pair("warm-up set 32k contents", (wx, 48, 1152 + 20, wx + 31, 79, 1152 + 51), "set", "minecraft:stone", True)
    steps += pair("set over contents 295k", REAL_CONTENTS, "set", "minecraft:stone", False)
    steps += pair("replace water 295k", REAL_CONTENTS, "replace_water_stone", "map:minecraft:water=minecraft:stone", False)
    steps += pair("replace far 12M unloaded", REAL_FAR, "replace_stone_dirt", "map:minecraft:stone=minecraft:dirt", False,
                  unloaded=True)
    b = 1152
    steps += pair("walls 128x64x128", (REAL_X0 + 120, 30, b + 20, REAL_X0 + 247, 93, b + 147), "walls", "walls:minecraft:stone", False)
    hx, hy, hz = REAL_X0 + 184, 30, b + 84
    # BuildPali's hollow cylinder keeps both end caps and //hcyl has none, so each is checked against its own
    # shape (BuildPali writes the caps' extra blocks inside its measured time).
    steps += pair("hollow cylinder r48 h40", (hx - 48, hy, hz - 48, hx + 48, hy + 39, hz + 48), "hcyl",
                  f"hcyl:{hx},{hy},{hz},48,40:minecraft:stone", False, tp=(hx, hy, hz),
                  expect_bp=f"hcyl:{hx},{hy},{hz},48,40,caps:minecraft:stone")
    steps += pair("overlay 96x81x51", REAL_OVERLAY, "overlay",
                  "overlay:minecraft:stone", False)
    steps += pair("smooth x4 96x81x25", (REAL_X0 + 130, 50, b + 150, REAL_X0 + 225, 130, b + 174), "smooth", "any", False)
    src = (REAL_X0 + 16, 60, b + 200, REAL_X0 + 47, 91, b + 231)
    steps += pair("stack 4x 32k", (src[0], src[1], src[2], src[0] + 159, src[4], src[5]), "stack", "tilex", False,
                  copy_from=src, sel=src)
    steps += pair("brush stroke 20x r4", stroke_box, "stroke", f"spheres:{r}:minecraft:stone:{centres}", False,
                  undo_kind="undo_stroke", stroke=REAL_STROKE)
    only = os.environ.get("BENCH_ONLY")
    if only:
        # a trial of some tasks: names containing any of the |-separated words
        steps = [s for s in steps if s["warmup"] or any(w in s["name"] for w in only.split("|"))]
    return steps


def rcon_fill(rc, box, block):
    """Vanilla fill in pieces of at most 32768 blocks (the command's limit), so both engines get the same world."""
    x1, y1, z1, x2, y2, z2 = box
    for ax in range(x1, x2 + 1, 32):
        for az in range(z1, z2 + 1, 32):
            for ay in range(y1, y2 + 1, 32):
                rc.cmd(f"fill {ax} {ay} {az} {min(ax + 31, x2)} {min(ay + 31, y2)} {min(az + 31, z2)} {block}")


def freeze_lava(rc, bounds, y1=-64, y2=127):
    """Untimed, for every engine: turns the lava between y1 and y2 into obsidian. Generated lava creeps on for minutes, a
    step every 1.5 s, and each step asks for light: one that fell into the settle check added up to a second."""
    x1, z1, x2, z2 = bounds
    rc.cmd("gamerule commandModificationBlockLimit 1000000")
    changed = 0
    for ax in range(x1, x2 + 1, 64):
        for az in range(z1, z2 + 1, 64):
            reply = rc.cmd(f"fill {ax} {y1} {az} {min(ax + 63, x2)} {y2} {min(az + 63, z2)} "
                           "minecraft:obsidian replace minecraft:lava") or ""
            if "not loaded" in reply.lower() or "too many" in reply.lower():
                raise RuntimeError(f"lava not replaced at {ax},{az}: {reply}")
            changed += int(next((w for w in reply.split() if w.isdigit()), 0))
    rc.cmd("gamerule commandModificationBlockLimit 32768")
    print(f"[world] lava blocks turned to obsidian: {changed}", flush=True)


def freeze_lava_around_player(rc, positions):
    """Untimed: the same for the chunks that tick around each place the player stands in the run. With simulation
    distance 10 fluids still flow 11 chunks away. Drops the forced chunks again: run it before the suite's own."""
    for px, _, pz in dict.fromkeys(positions):
        cx, cz = px >> 4, pz >> 4
        x1, z1, x2, z2 = (cx - 11) * 16, (cz - 11) * 16, (cx + 11) * 16 + 15, (cz + 11) * 16 + 15
        box = (x1 + 1, 0, z1 + 1, x2 - 1, 0, z2 - 1)  # hold_loaded takes the chunks of a box one block wider
        hold_loaded(rc, box)
        freeze_lava(rc, (x1, z1, x2, z2))
        release_loaded(rc, box)


def real_setup(rc):
    """Untimed: builds the contents box and generates the far terrain, then lets the far chunks unload."""
    x1, y1, z1, x2, y2, z2 = REAL_CONTENTS
    rcon_fill(rc, (x1 - 1, y1 - 1, z1 - 1, x2 + 1, y2 + 1, z2 + 1), "minecraft:stone")
    for (lo, hi, block) in ((y1 + 8, y1 + 11, BARREL), (y1 + 12, y1 + 15, "minecraft:sand"),
                            (y1 + 16, y1 + 17, "minecraft:gravel"), (y1 + 18, y1 + 19, "minecraft:water"),
                            (y1 + 20, y1 + 21, FURNACE)):
        rcon_fill(rc, (x1, lo, z1, x2, hi, z2), block)
    # Generate the far terrain with tickets (in parallel), then drop them: the measured edit meets stored chunks.
    hold_loaded(rc, REAL_FAR)
    # Freshly generated chunks still run their worldgen fluid ticks: let lava and water settle while loaded, or
    # they flow between the snapshot and the check and read as wrong blocks.
    freeze_lava(rc, (REAL_FAR[0], REAL_FAR[2], REAL_FAR[3], REAL_FAR[5]))
    time.sleep(60.0)
    release_loaded(rc, REAL_FAR)
    for tag in REAL_OVERLAY_CLEAR:
        rcon_fill(rc, REAL_OVERLAY, f"minecraft:air replace {tag}")
    # Villagers open and shut village doors between the snapshot and the check (both engines saw it): remove the
    # mobs that use doors, so a check compares only what the edit wrote.
    for mob in ("villager", "zombie_villager", "zombie", "iron_golem"):
        rc.cmd(f"kill @e[type=minecraft:{mob}]")


def _forceload_tiles(box):
    """The box's chunks, one block wider, in 16x16-chunk tiles (the forceload command refuses more than 256 chunks,
    so a tile must start on a chunk edge: 256 blocks from mid-chunk span 17 chunks)."""
    x1, _, z1, x2, _, z2 = box
    cx1, cz1, cx2, cz2 = (x1 - 1) >> 4, (z1 - 1) >> 4, (x2 + 1) >> 4, (z2 + 1) >> 4
    for ax in range(cx1, cx2 + 1, 16):
        for az in range(cz1, cz2 + 1, 16):
            yield ax * 16, az * 16, min(cx2, ax + 15) * 16 + 15, min(cz2, az + 15) * 16 + 15


def hold_loaded(rc, box, timeout_s=600.0):
    """Loads the box's chunks with forceload tickets (off the server thread) and waits for all of them, so a
    snapshot or check that reads them never loads them one by one on the server thread (a long stall drops the bot)."""
    for t in _forceload_tiles(box):
        rc.cmd("forceload add {} {} {} {}".format(*t))
    x1, _, z1, x2, _, z2 = box
    total = (((x2 + 1) >> 4) - ((x1 - 1) >> 4) + 1) * (((z2 + 1) >> 4) - ((z1 - 1) >> 4) + 1)
    t0 = time.perf_counter()
    while time.perf_counter() - t0 < timeout_s:
        n = int(rc.cmd_json(f"bpbench loaded {x1 - 1} {z1 - 1} {x2 + 1} {z2 + 1}").get("loaded", 0))
        if n >= total:
            return
        print(f"[world] loading {n}/{total} chunks", flush=True)
        time.sleep(3.0)


def release_loaded(rc, box):
    for t in _forceload_tiles(box):
        rc.cmd("forceload remove {} {} {} {}".format(*t))


def dir_bytes(path):
    """Total size of the files under path (0 when it does not exist): how much history an edit wrote to disk."""
    total = 0
    for root, _dirs, files in os.walk(path):
        for name in files:
            try:
                total += os.path.getsize(os.path.join(root, name))
            except OSError:
                pass
    return total


def wait_unloaded(rc, box, timeout_s=120.0):
    """Waits until none of the box's chunks is loaded; returns how many still were (0 when it worked)."""
    x1, _, z1, x2, _, z2 = box
    t0 = time.perf_counter()
    n = -1
    while time.perf_counter() - t0 < timeout_s:
        n = int(rc.cmd_json(f"bpbench loaded {x1} {z1} {x2} {z2}").get("loaded", 0))
        if n == 0:
            return 0
        time.sleep(1.0)
    print(f"[world] {n} chunks still loaded after {timeout_s:.0f}s", flush=True)
    return n


def measured_order(steps, round_idx, rotate, inner_reps, discard_first):
    """Warm-ups first, then the measured set/undo pairs: rotated by round, repeated, with an optional discarded pass."""
    warm = [s for s in steps if s["warmup"]]
    measured = [s for s in steps if not s["warmup"]]
    pairs = [measured[i:i + 2] for i in range(0, len(measured), 2)]
    if rotate and pairs:
        k = (round_idx - 1) % len(pairs)
        pairs = pairs[k:] + pairs[:k]
    out = list(warm)
    if discard_first and pairs:
        for pr in pairs:
            if pr[0].get("unloaded"):
                continue
            out += [dict(s, warmup=True, name="discard " + s["name"]) for s in pr]
    for rep_idx in range(1, inner_reps + 1):
        for pr in pairs:
            out += [dict(s, rep=rep_idx) for s in pr]
    return out


# Set to a folder (BENCH_TEMPLATES) to keep each prepared world and start every server from a copy of it: generating and
# preparing one took about three quarters of a measurement.
TEMPLATE_ROOT = os.environ.get("BENCH_TEMPLATES", "")


def template_dir(server_dir: str, engine: str, suite: str) -> str:
    """The prepared world for this engine, light engine and suite; its name changes with the code that prepares it."""
    mods = glob.glob(os.path.join(server_dir, "mods", "*.jar"))
    light = sorted(os.path.basename(m) for m in mods if os.path.basename(m).startswith(("ScalableLux", "Moonrise")))
    parts = [SEED, engine, suite, repr(light), repr(build_steps(suite)), repr((REAL_FAR, REAL_CONTENTS, REAL_OVERLAY_CLEAR))]
    parts += [inspect.getsource(fn) for fn in (open_session, prepare_world, settle_water, freeze_lava, freeze_lava_around_player,
                                               real_setup, rcon_fill)]
    key = hashlib.sha256("\n".join(parts).encode("utf-8")).hexdigest()[:12]
    return os.path.join(TEMPLATE_ROOT, f"{engine}-{light[0].split('-')[0] if light else 'own'}-{suite}-{key}")


def open_session(rc, bot, is_fabric: bool):
    """Fixed game rules and the watching player, the same for every engine."""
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


def prepare_world(rc, suite: str):
    """Untimed: generates the suite's terrain, stops its lava and builds what the tasks need."""
    steps, fl_bounds = build_steps(suite)
    freeze_lava_around_player(rc, [HOME] + [st["copy_from"][:3] for st in steps if st.get("copy_from")]
                              + [st["pos"] for st in steps])
    wait_for_forceload(rc, *fl_bounds)
    freeze_lava(rc, fl_bounds)
    if suite == "real":
        real_setup(rc)
        wait_world_idle(rc, "setup")


def settle_water(rc, bot, suite):
    """Untimed: stands at each place of the run until the generated water has stopped flowing. Kept half-flowed, it
    flowed on from every copy of the world: each move waited out its whole 30 s limit, and water moved during the edits."""
    steps, _ = build_steps(suite)
    for pos in dict.fromkeys([st["copy_from"][:3] for st in steps if st.get("copy_from")] + [st["pos"] for st in steps]):
        t0 = time.perf_counter()
        rc.cmd("tp BenchPlayer %d %d %d" % tuple(pos))
        wait_bot_quiet(bot, quiet_s=6.0, timeout_s=180.0)
        print(f"[world] quiet at {tuple(pos)} after {time.perf_counter() - t0:.0f} s", flush=True)


def make_template(java_exe: str, server_dir: str, jar_name: str, extra_jvm, is_fabric: bool, suite: str, target: str):
    """Prepares a world on a server of its own and keeps it, without the player's data, as target."""
    print(f"[world] preparing {os.path.basename(target)}", flush=True)
    write_server_config(server_dir, "bp-template")
    proc, lf = start_server(java_exe, server_dir, jar_name, extra_jvm, "console-template.log")
    rc = RconClient("127.0.0.1", RCON_PORT, "bp-template")
    bot = Mc1211Bot("127.0.0.1", SERVER_PORT, "BenchPlayer")
    done = False
    try:
        open_session(rc, bot, is_fabric)
        prepare_world(rc, suite)
        settle_water(rc, bot, suite)
        wait_world_idle(rc, "template")
        rc.cmd("save-all flush")
        done = True
    finally:
        bot.close()
        stop_server(rc, proc, lf)
    if done and proc.returncode == 0:
        # copied under another name first: an interrupted copy is never taken for a finished one
        shutil.copytree(os.path.join(server_dir, WORLD_NAME), target + ".part",
                        ignore=shutil.ignore_patterns("session.lock", "playerdata", "stats", "advancements"))
        os.replace(target + ".part", target)
    shutil.rmtree(os.path.join(server_dir, WORLD_NAME), ignore_errors=True)
    if not os.path.isdir(target):
        raise RuntimeError(f"could not prepare {target} (server exit code {proc.returncode})")


def run_engine_round(java_exe: str, work_dir: str, engine: str, suite: str, round_idx: int,
                     history_mode: str = "hybrid", rotate: bool = False, inner_reps: int = 1,
                     discard_first: bool = True):
    is_fabric = engine == "fabric"
    server_dir = os.path.join(work_dir, engine)
    jar_name = "fabric-server-launch.jar" if is_fabric else "paper-1.21.1-133.jar"
    extra_jvm = ["-Dbuildpali.serverBench=true", f"-Dbuildpali.historyMode={history_mode.upper()}"] if is_fabric else []
    password = f"bp-{engine}-{round_idx}"
    if TEMPLATE_ROOT:
        template = template_dir(server_dir, engine, suite)
        if not os.path.isdir(template):
            make_template(java_exe, server_dir, jar_name, extra_jvm, is_fabric, suite, template)
        shutil.copytree(template, os.path.join(server_dir, WORLD_NAME))
    write_server_config(server_dir, password)

    proc, lf = start_server(java_exe, server_dir, jar_name, extra_jvm, f"console-r{round_idx}.log")
    server_process = psutil.Process(proc.pid) if psutil is not None else None
    rc = RconClient("127.0.0.1", RCON_PORT, password)
    bot = Mc1211Bot("127.0.0.1", SERVER_PORT, "BenchPlayer")
    try:
        open_session(rc, bot, is_fabric)
        # The game saves every edited chunk at tick 6000, all in one tick: 1.4 s for whichever task it fell into.
        rc.cmd("save-off")

        info = rc.cmd_json("bpbench info")
        print(f"[{engine} r{round_idx}] info={info}", flush=True)

        steps, fl_bounds = build_steps(suite)
        steps = measured_order(steps, round_idx, rotate, inner_reps, discard_first)
        if TEMPLATE_ROOT:
            wait_for_forceload(rc, *fl_bounds)
            wait_world_idle(rc, "loading the prepared world")
        else:
            prepare_world(rc, suite)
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

            if step["kind"].startswith("sphere"):
                here = None  # FAWE lifts the player out of the stone, and the next sphere is centred on the player

            if step["select"]:
                if step.get("unloaded"):
                    hold_loaded(rc, step["box"])
                rc.cmd_json(f"bpbench snapshot {x1} {y1} {z1} {x2} {y2} {z2}")
                if step.get("unloaded"):
                    release_loaded(rc, step["box"])
                # a stack selects its source; the snapshot and checks cover everything it writes
                s1, t1, u1, s2, t2, u2 = step.get("sel", step["box"])
                if is_fabric:
                    bot.send_command(f"/bp selection pos1 {s1} {t1} {u1}")
                    bot.send_command(f"/bp selection pos2 {s2} {t2} {u2}")
                else:
                    bot.send_command(f"//pos1 {s1},{t1},{u1}")
                    bot.send_command(f"//pos2 {s2},{t2},{u2}")
                time.sleep(0.4)

            if step["kind"] == "set_above_bedrock" and not is_fabric:
                bot.send_command("//gmask !>bedrock")
                time.sleep(0.3)

            time.sleep(1.5)
            # The snapshot loaded the far chunks: let them unload, so the edit itself has to load them.
            loaded_at_start = wait_unloaded(rc, step["box"]) if step.get("unloaded") else None
            history_dir = os.path.join(server_dir, "config", "buildpali", "history") if is_fabric \
                else os.path.join(server_dir, "plugins", "FastAsyncWorldEdit", "history")
            history_before = dir_bytes(history_dir)
            bot.reset_metrics()
            step_mode = "undo" if step["kind"].startswith("undo") else "edit"
            expect = step["expect_bp"] if is_fabric and "expect_bp" in step else step["expect"]
            expect_arg = f'"{expect}"'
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
                    "replace_water_stone": "/bp edit replace water stone",
                    "stroke": f"/bp generate sphere stone {REAL_STROKE_R}",
                    "walls": "/bp edit walls stone",
                    "hcyl": "/bp generate cylinder stone 48 40 hollow=true",
                    "overlay": "/bp edit overlay stone",
                    "smooth": "/bp edit smooth 4",
                    "stack": "/bp edit stack 4 east",
                    "undo_stroke": f"/bp history undo {len(REAL_STROKE)}",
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
                    "replace_water_stone": "//replace water stone",
                    "stroke": f"//sphere stone {REAL_STROKE_R}",
                    "walls": "//walls stone",
                    "hcyl": "//hcyl stone 48 40",
                    "overlay": "//overlay stone",
                    "smooth": "//smooth 4",
                    "stack": "//stack 4 east",
                    "undo_stroke": f"//undo {len(REAL_STROKE)}",
                }
            process_metrics = {}
            if server_process is not None:
                cpu_start = server_process.cpu_times()
                io_start = server_process.io_counters()
                rss_start = server_process.memory_info().rss
                peak_rss = rss_start
                started = time.perf_counter()
            bot.mark_edit(step["box"])
            if step["kind"] == "stroke":
                # One edit per centre, sent as a player would: move there, run the shape, about 10 a second.
                for sx, sy, sz in step["stroke"]:
                    bot.send_command(f"/tp @s {sx} {sy} {sz}")
                    bot.send_command(cmd_map["stroke"])
                    time.sleep(0.1)
            else:
                bot.send_command(cmd_map[step["kind"]])

            deadline = time.perf_counter() + 180.0
            status = None
            released = False
            commands = len(step["stroke"]) if step["kind"] == "stroke" else 1
            while time.perf_counter() < deadline:
                time.sleep(0.25)
                status = rc.cmd_json("bpbench status")
                if server_process is not None:
                    rss_end = server_process.memory_info().rss
                    peak_rss = max(peak_rss, rss_end)
                message_ms = finish_message(bot, is_fabric, commands)
                if step.get("unloaded") and not released and message_ms is not None:
                    released = True
                    if not is_fabric:
                        rc.cmd_json("bpbench release")
                if finished(status, bot, is_fabric, message_ms):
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
            net = bot.get_metrics()
            net["finishMessageMs"] = -1.0 if message_ms is None else message_ms
            net.update(bot.seen_changes())
            finish_ms, net["clock"] = finish_time(net, status, is_fabric)
            if is_fabric:
                net["serverSettledMs"] = status["settledMs"]
            else:
                ago = max(0.0, (time.perf_counter() - bot.edit_started()) * 1000.0 - finish_ms)
                status = rc.cmd_json(f"bpbench finish {ago:.2f}")
            net["settledMs"] = finish_ms
            if step.get("unloaded"):
                hold_loaded(rc, step["box"])
            verify = rc.cmd_json(f'bpbench verify {x1} {y1} {z1} {x2} {y2} {z2} "{expect}"')
            if step.get("unloaded"):
                release_loaded(rc, step["box"])
            if step["kind"] == "set_above_bedrock" and not is_fabric:
                bot.send_command("//gmask")
                time.sleep(0.3)

            history_delta = dir_bytes(history_dir) - history_before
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
            if loaded_at_start is not None:
                row["loadedAtStart"] = loaded_at_start
            row["historyBytes"] = history_delta
            print(
                f"[{row['engine']} r{round_idx}] {row['step']}: "
                f"sample={row['sampleMs']:.0f}ms settled={row['settledMs']:.0f}ms blocks={row['seenBlocksMs']:.0f}ms late={row['changesBeforeStart']} "
                f"ticks={row['ticks']} maxGap={row['settleMaxTickGapMs']:.0f}ms "
                f"wire={row['wireBytes']/1024:.1f}KiB pkts={row['worldPackets']} wrong={row['wrong']}"
                f" verifiedAll={row.get('verifiedAll')}" + (f" mixOff={row['mixOff']}" if "mixOff" in row else ""),
                flush=True,
            )
            if row['wrong'] and verify.get("mismatches"):
                print(f"  mismatches: {verify['mismatches'][:6]}", flush=True)
            if not step["warmup"]:
                records.append(row)
            if step["kind"] == "stroke":
                # the stroke moved the player: the next step teleports back from the last centre
                here = step["stroke"][-1]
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
    # Repeated positions of one task (#1..#n) are one task, so no task counts more than once in the comparison.
    groups = {}
    cells_of = {}
    for r in rows:
        groups.setdefault((re.sub(r" #\d+$", "", r["step"]), r["engine"]), []).append(r["settledMs"])
        cells_of[re.sub(r" #\d+$", "", r["step"])] = r["blocks"]
    tasks = list(dict.fromkeys(k[0] for k in groups))
    ratios = []
    lines += ["", "## Per task (repeated positions merged; BuildPali / FAWE)", "",
              "| Task | BuildPali ms | FAWE ms | Ratio | Box cells/s BuildPali | Box cells/s FAWE |",
              "|---|---:|---:|---:|---:|---:|"]
    for task in tasks:
        bp = groups.get((task, "BuildPali")); fw = groups.get((task, "FAWE"))
        bpm = median_val(bp) if bp else None; fwm = median_val(fw) if fw else None
        ratio = bpm / fwm if bpm and fwm else None
        if ratio:
            ratios.append(ratio)
        rate = lambda ms: "n/a" if not ms else f"{cells_of[task] / (ms / 1000):,.0f}"
        lines.append(f"| `{task}` | {bpm if bpm is None else round(bpm)} | {fwm if fwm is None else round(fwm)} | "
                     f"{'n/a' if ratio is None else f'{ratio:.2f}'} | {rate(bpm)} | {rate(fwm)} |")
    if ratios:
        geo = math.exp(sum(math.log(x) for x in ratios) / len(ratios))
        lines += ["", f"Geometric mean of the ratios over {len(ratios)} tasks: **{geo:.2f}** (below 1: BuildPali faster)."]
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
                values = [
                    row[key] for row in group
                    if isinstance(row.get(key), (int, float)) and row[key] >= 0
                ]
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
    p.add_argument("--work-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab"))
    p.add_argument("--suite", choices=("small", "large", "all", "work", "real"), default="small")
    p.add_argument("--rotate", action="store_true", help="rotate the measured set/undo pairs by round")
    p.add_argument("--inner-reps", type=int, default=1, help="repeat the measured pairs this many times per round")
    p.add_argument("--discard-first", action=argparse.BooleanOptionalAction, default=True,
                   help="run every measured pair once unrecorded (skipping unloaded pairs) before measuring (default: on)")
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
