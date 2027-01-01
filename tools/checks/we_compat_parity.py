"""Compares common we_compat WorldEdit/FAWE command lines cell-by-cell between BuildPali (Fabric) and FAWE (Paper)."""

import argparse
import os
import sys
import time

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "bench"))
import dedicated_ab_bench as bench  # noqa: E402
from mc1211_bot import Mc1211Bot  # noqa: E402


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


def read_box_rcon(rc, x1, y1, z1, x2, y2, z2):
    """Returns a dict (x,y,z) -> bool/block using quick probe commands for the target block set."""
    # Use a fixed set of candidate blocks for fast exact RCON verification without needing extra plugins.
    candidates = ["minecraft:air", "minecraft:stone", "minecraft:dirt", "minecraft:oak_planks",
                  "minecraft:glass", "minecraft:gold_block", "minecraft:cobblestone"]
    out = {}
    for x in range(x1, x2 + 1):
        for y in range(y1, y2 + 1):
            for z in range(z1, z2 + 1):
                found = "other"
                for blk in candidates:
                    resp = rc.cmd(f"execute in overworld if block {x} {y} {z} {blk}")
                    if "passed" in resp.lower():
                        found = blk
                        break
                out[(x, y, z)] = found
    return out


def run_suite(label, server_dir, jar, jvm_args, is_fabric):
    props = read_server_props(server_dir)
    port = int(props.get("server-port", bench.SERVER_PORT))
    rcon_port = int(props.get("rcon.port", bench.RCON_PORT))
    rcon_pw = props.get("rcon.password", "local-check")
    bench.SERVER_PORT = port

    java = bench.DEFAULT_JAVA21
    proc, log = bench.start_server(java, server_dir, jar, jvm_args, f"we-parity-{label}.log")
    rc = bench.RconClient("127.0.0.1", rcon_port, rcon_pw)
    results = {}
    try:
        rc.cmd("gamerule randomTickSpeed 0")
        rc.cmd("forceload add 0 0 63 63")
        time.sleep(1.5)
        bot = Mc1211Bot("127.0.0.1", port, "ParityBot")
        bot.connect()
        rc.cmd("op ParityBot")
        rc.cmd("gamemode creative ParityBot")
        rc.cmd("execute in overworld run tp ParityBot 10 120 10")
        time.sleep(1.0)

        cases = [
            ("set_stone", (4, 110, 4, 10, 114, 10), "air", ["//set stone"]),
            ("replace_stone_dirt", (4, 110, 4, 10, 114, 10), "stone", ["//replace stone dirt"]),
            ("walls_planks", (4, 110, 4, 10, 114, 10), "air", ["//walls oak_planks"]),
            ("faces_glass", (4, 110, 4, 10, 114, 10), "air", ["//faces glass"]),
            ("hollow_stone", (4, 110, 4, 10, 114, 10), "stone", ["//hollow"]),
            ("sphere_r3", (4, 110, 4, 12, 118, 12), "air", ["//sphere stone 3"]),
            ("hsphere_r3", (4, 110, 4, 12, 118, 12), "air", ["//hsphere stone 3"]),
            ("cyl_r3_h3", (4, 110, 4, 12, 116, 12), "air", ["//cyl stone 3 3"]),
            ("hcyl_r3_h3", (4, 110, 4, 12, 116, 12), "air", ["//hcyl stone 3 3"]),
            ("copy_paste", (4, 110, 4, 16, 114, 10), "air", None),
        ]

        for name, (x1, y1, z1, x2, y2, z2), base, cmds in cases:
            rc.cmd(f"fill {x1} {y1} {z1} {x2} {y2} {z2} {base}")
            rc.cmd("execute in overworld run tp ParityBot 8 114 8")
            time.sleep(0.3)
            if name == "copy_paste":
                rc.cmd("fill 4 110 4 6 112 6 gold_block")
                bot.send_command("//pos1 4,110,4")
                bot.send_command("//pos2 6,112,6")
                time.sleep(0.2)
                bot.send_command("//copy")
                time.sleep(0.5)
                rc.cmd("execute in overworld run tp ParityBot 14 114 8")
                time.sleep(0.3)
                bot.send_command("//paste")
                time.sleep(1.0)
            else:
                if name in ("sphere_r3", "hsphere_r3", "cyl_r3_h3", "hcyl_r3_h3"):
                    rc.cmd("execute in overworld run tp ParityBot 8 114 8")
                    time.sleep(0.2)
                else:
                    bot.send_command(f"//pos1 {x1},{y1},{z1}")
                    bot.send_command(f"//pos2 {x2},{y2},{z2}")
                    time.sleep(0.2)
                for c in cmds:
                    bot.send_command(c)
                    time.sleep(0.8)
            results[name] = read_box_rcon(rc, x1, y1, z1, x2, y2, z2)
            print(f"[{label}] captured {name} ({len(results[name])} cells)", flush=True)
        bot.close()
    finally:
        bench.stop_server(rc, proc, log)
    return results


def main():
    p = argparse.ArgumentParser(description="we_compat parity check vs FAWE")
    p.add_argument("--fabric-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab", "fabric"))
    p.add_argument("--paper-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab", "paper"))
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula")

    bp = run_suite("buildpali", args.fabric_dir, "fabric-server-launch.jar", ["-Xms1g", "-Xmx3g"], True)
    fw = run_suite("fawe", args.paper_dir, "paper-1.21.1-133.jar", ["-Xms1g", "-Xmx3g"], False)

    mismatches_total = 0
    for name in bp:
        a, b = bp[name], fw[name]
        diffs = [k for k in a if a[k] != b.get(k)]
        mismatches_total += len(diffs)
        status = "MATCH" if not diffs else f"DIFF({len(diffs)}/{len(a)})"
        print(f"PARITY {name:<20} {status}", flush=True)
        if diffs:
            for k in diffs[:5]:
                print(f"  {k}: BP={a[k]} vs FAWE={b.get(k)}", flush=True)
    print(f"\nTOTAL MISMATCHED CELLS: {mismatches_total}", flush=True)
    sys.exit(0 if mismatches_total == 0 else 1)


if __name__ == "__main__":
    main()
