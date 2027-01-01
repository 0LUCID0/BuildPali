"""Multi-player packet load (5/20 bots watching a 4M edit) and bounded soak check against a local Fabric server."""

import argparse
import os
import re
import statistics
import sys
import time

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "bench"))
import dedicated_ab_bench as bench  # noqa: E402
from mc1211_bot import Mc1211Bot  # noqa: E402

RCON_PASSWORD = "local-check"


def count_files(folder):
    total = 0
    if not os.path.isdir(folder):
        return 0
    for _, _, files in os.walk(folder):
        total += len(files)
    return total


def wait_for(seconds, fn):
    end = time.time() + seconds
    while time.time() < end:
        if fn():
            return True
        time.sleep(0.2)
    return False


def tick_stats(rc):
    out = rc.cmd("tick query")
    m = re.search(r"Average time per tick:\s*([\d.]+)ms.*P50:\s*([\d.]+)ms\s*P95:\s*([\d.]+)ms\s*P99:\s*([\d.]+)ms", out)
    if not m:
        return out.strip()
    return f"avg={m.group(1)}ms p50={m.group(2)}ms p95={m.group(3)}ms p99={m.group(4)}ms"


def connect_bots(rc, count, prefix, x=80, y=335, z=80):
    bots = []
    for i in range(count):
        name = f"{prefix}{i}"
        bot = Mc1211Bot("127.0.0.1", bench.SERVER_PORT, name)
        bot.connect()
        bot.mark_edit((0, 160, 0, 159, 319, 159))
        rc.cmd(f"op {name}" if i == 0 else f"deop {name}")
        rc.cmd(f"gamemode creative {name}")
        rc.cmd(f"execute in overworld run tp {name} {x + (i % 5) * 2} {y} {z + (i // 5) * 2}")
        bots.append(bot)
        time.sleep(0.15)
    time.sleep(2.0)
    return bots


def run_load(rc, count):
    print(f"\n=== LOAD TEST: {count} players watching 4M edit ===", flush=True)
    bots = connect_bots(rc, count, f"Load{count}_")
    editor = bots[0]
    for b in bots:
        b.mark_edit((0, 160, 0, 159, 319, 159))

    editor.send_command("/bp selection pos1 0 160 0")
    editor.send_command("/bp selection pos2 159 319 159")
    time.sleep(0.4)
    t0 = time.time()
    editor.send_command("/bp edit set stone")
    ok_set = wait_for(25, lambda: "passed" in rc.cmd("execute in overworld if block 80 240 80 minecraft:stone").lower())
    time.sleep(2.5)
    set_ms = (time.time() - t0) * 1000.0
    set_ticks = tick_stats(rc)

    alive_set = sum(1 for b in bots if not b.closed)
    wires_set = [b.get_metrics()["wireBytes"] for b in bots]
    pkts_set = [b.get_metrics()["worldPackets"] for b in bots]

    print(f"SET 4M: ok={ok_set} alive={alive_set}/{count} wall={set_ms:.0f}ms ticks=[{set_ticks}]", flush=True)
    print(f"  per-player wireBytes: min={min(wires_set):,} med={int(statistics.median(wires_set)):,} max={max(wires_set):,}", flush=True)
    print(f"  per-player worldPkts: min={min(pkts_set):,} med={int(statistics.median(pkts_set)):,} max={max(pkts_set):,}", flush=True)

    for b in bots:
        b.mark_edit((0, 160, 0, 159, 319, 159))
    t1 = time.time()
    editor.send_command("/bp history undo")
    ok_undo = wait_for(25, lambda: "passed" in rc.cmd("execute in overworld if block 80 240 80 minecraft:air").lower())
    time.sleep(2.5)
    undo_ms = (time.time() - t1) * 1000.0
    undo_ticks = tick_stats(rc)

    alive_undo = sum(1 for b in bots if not b.closed)
    wires_undo = [b.get_metrics()["wireBytes"] for b in bots]
    print(f"UNDO 4M: ok={ok_undo} alive={alive_undo}/{count} wall={undo_ms:.0f}ms ticks=[{undo_ticks}]", flush=True)
    print(f"  per-player wireBytes: min={min(wires_undo):,} med={int(statistics.median(wires_undo)):,} max={max(wires_undo):,}", flush=True)

    for b in bots:
        b.close()
    time.sleep(2.0)
    return ok_set and ok_undo and alive_set == count and alive_undo == count


def run_soak(rc, server_dir, cycles):
    print(f"\n=== SOAK TEST: {cycles} join -> edit 128k -> undo -> leave cycles ===", flush=True)
    bp_dir = os.path.join(server_dir, "bench", "buildpali")
    files_before = count_files(bp_dir)
    t0 = time.time()
    ok_all = True
    for i in range(cycles):
        bot = Mc1211Bot("127.0.0.1", bench.SERVER_PORT, f"Soak_{i % 3}")
        bot.connect()
        rc.cmd(f"op Soak_{i % 3}")
        rc.cmd(f"gamemode creative Soak_{i % 3}")
        rc.cmd(f"execute in overworld run tp Soak_{i % 3} 32 140 32")
        bot.send_command("/bp selection pos1 0 120 0")
        bot.send_command("/bp selection pos2 63 135 63")
        time.sleep(0.15)
        bot.send_command("/bp edit set stone")
        ok1 = wait_for(10, lambda: "passed" in rc.cmd("execute in overworld if block 32 128 32 minecraft:stone").lower())
        bot.send_command("/bp history undo")
        ok2 = wait_for(10, lambda: "passed" in rc.cmd("execute in overworld if block 32 128 32 minecraft:air").lower())
        if not (ok1 and ok2):
            ok_all = False
            print(f"  cycle {i+1}: FAIL ok1={ok1} ok2={ok2}", flush=True)
        bot.close()
        if (i + 1) % 10 == 0 or i + 1 == cycles:
            print(f"  cycle {i+1}/{cycles}: ok_all={ok_all} files={count_files(bp_dir)} ticks=[{tick_stats(rc)}]", flush=True)
    files_after = count_files(bp_dir)
    print(f"SOAK DONE: ok={ok_all} elapsed={time.time()-t0:.1f}s bp_files={files_before}->{files_after}", flush=True)
    return ok_all


def read_server_props(server_dir):
    props = {}
    path = os.path.join(server_dir, "server.properties")
    if os.path.isfile(path):
        with open(path, encoding="utf-8", errors="replace") as f:
            for line in f:
                line = line.strip()
                if not line or line.startswith("#") or "=" not in line:
                    continue
                k, v = line.split("=", 1)
                props[k.strip()] = v.strip()
    return props


def main():
    p = argparse.ArgumentParser(description="5/20-player packet load and bounded soak check")
    p.add_argument("--server-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab", "fabric"))
    p.add_argument("--cycles", type=int, default=30)
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula")

    props = read_server_props(args.server_dir)
    port = int(props.get("server-port", bench.SERVER_PORT))
    rcon_port = int(props.get("rcon.port", bench.RCON_PORT))
    rcon_pw = props.get("rcon.password", RCON_PASSWORD)
    bench.SERVER_PORT = port

    java = bench.DEFAULT_JAVA21
    bench.ensure_fabric_mods(args.server_dir, light_engine="scalablelux")
    proc, log = bench.start_server(java, args.server_dir, "fabric-server-launch.jar",
                                   ["-Xms2g", "-Xmx4g"], "load-soak.log")
    rc = bench.RconClient("127.0.0.1", rcon_port, rcon_pw)
    try:
        rc.cmd("gamerule randomTickSpeed 0")
        rc.cmd("forceload add 0 0 159 159")
        time.sleep(2.0)
        ok5 = run_load(rc, 5)
        ok20 = run_load(rc, 20)
        ok_soak = run_soak(rc, args.server_dir, args.cycles)
        print(f"\nRESULTS: load5={ok5} load20={ok20} soak{args.cycles}={ok_soak}", flush=True)
        sys.exit(0 if (ok5 and ok20 and ok_soak) else 1)
    finally:
        bench.stop_server(rc, proc, log)


if __name__ == "__main__":
    main()
