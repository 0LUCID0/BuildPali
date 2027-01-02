"""Real dedicated-server checks no JUnit test can make: two players at once, a player without permission or of another version, a flood, a server killed during an edit, and undo after a restart.

Parts:
- Server: one of our own folder and world, started from the built core jar
- Player: the benchmark's bot plus raw BuildPali packets
- permissions, packets, other_version, two_players, same_block, same_block_restart, rollback, cancel, restart, broken_step, half_saved, kill: the checks, each printing PASS or FAIL with what was seen
"""
import argparse
import glob
import hashlib
import json
import os
import re
import shutil
import struct
import subprocess
import sys
import time
from datetime import datetime
import uuid

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "bench"))
import dedicated_ab_bench as bench  # noqa: E402
from mc1211_bot import Mc1211Bot, pack_string, unpack_string  # noqa: E402

RESULTS = []
WIRE = "buildpali:w1/"   # WireFormat.id: the packets' names carry the number of their format
RCON_PASSWORD = "local-check"   # a server on this PC that lives for one run


def check(name, ok, saw=""):
    RESULTS.append(ok)
    print(f"{'PASS' if ok else 'FAIL'} {name} {saw}", flush=True)


def our_messages():
    """The names of the mod's messages, read from the code that registers them."""
    here = os.path.dirname(os.path.abspath(__file__))
    found = {"buildpali:version"}   # the one name without the number of the format
    for path in glob.glob(os.path.join(here, "..", "..", "core", "mod-fabric-1_21_1", "src", "main", "java", "**", "*.java"), recursive=True):
        with open(path, encoding="utf-8") as f:
            found.update(WIRE + name for name in re.findall(r'WireFormat\.id\("([a-z_]+)"\)', f.read()))
    return sorted(found)


class Player(Mc1211Bot):
    def __init__(self, *args):
        super().__init__(*args)
        self.mod_messages = []   # (name, bytes) of every mod's message, in order

    def _handle_packet(self, pid, payload, wire_total, uncomp_total):
        if pid == 0x19 and self.state == "play":
            name, at = unpack_string(payload, 0)
            self.mod_messages.append((name, len(payload) - at))
        super()._handle_packet(pid, payload, wire_total, uncomp_total)
        if self.closed:   # the bot stops answering; close for real so the server sees it leave
            self.close()

    def bp(self, line):
        self.send_command("/bp " + line)

    def payload(self, channel, body):
        self._send_packet(0x12, pack_string(channel) + body)

    def announce(self):
        """Says what a game with the mod says when it joins: the messages it takes. The server sends ours to no one else."""
        self.payload("minecraft:register", "\0".join(our_messages()).encode("ascii"))

    def wand(self, action):
        self.payload(WIRE + "wand_action", pack_string(action))


class Server:
    def __init__(self, folder, java, heap="4g"):
        self.folder, self.java, self.heap, self.runs = folder, java, heap, 0
        self.proc = self.rc = self.log = None

    def start(self):
        self.runs += 1
        self.proc, self.log = bench.start_server(self.java, self.folder, "fabric-server-launch.jar",
                                                 ["-Xms1g", "-Xmx" + self.heap], f"console-{self.runs}.log")
        self.rc = bench.RconClient("127.0.0.1", bench.RCON_PORT, RCON_PASSWORD)

    def stop(self):
        bench.stop_server(self.rc, self.proc, self.log)

    def kill(self):
        """Ends this server's own process at once, as a crash or a power cut would."""
        self.proc.kill()
        self.proc.wait(timeout=30)
        self.rc.close()
        self.log.close()

    def text(self):
        with open(os.path.join(self.folder, f"console-{self.runs}.log"), encoding="utf-8", errors="replace") as f:
            return f.read()

    def longest_pause(self, since):
        """The longest garbage collection pause after the time {since}, in ms: what of a wait is not the edit's doing."""
        longest = 0
        with open(os.path.join(self.folder, "gc.log"), encoding="utf-8", errors="replace") as f:
            for line in f:
                at, took = re.match(r"\[(\S+?)([+-]\d{4})\]", line), re.search(r"Pause .* ([\d.]+)ms$", line.rstrip())
                if at and took and datetime.fromisoformat(at[1]).timestamp() >= since:
                    longest = max(longest, float(took[1]))
        return longest

    def has(self, pos, block, world="overworld"):
        return "passed" in self.rc.cmd(f"execute in {world} if block {pos[0]} {pos[1]} {pos[2]} {block}").lower()

    def wait(self, seconds, what):
        end = time.time() + seconds
        while time.time() < end:
            if what():
                return True
            time.sleep(0.1)
        return False

    def player(self, name, op):
        p = Player("127.0.0.1", bench.SERVER_PORT, name)
        p.connect()
        p.announce()
        p.mark_edit((0, 0, 0, 0, 0, 0))
        self.rc.cmd(("op " if op else "deop ") + name)
        self.rc.cmd(f"gamemode creative {name}")
        self.rc.cmd(f"execute in overworld run tp {name} 8 120 8")
        time.sleep(1)
        return p


def select(p, a, b):
    p.bp(f"selection pos1 {a[0]} {a[1]} {a[2]}")
    p.bp(f"selection pos2 {b[0]} {b[1]} {b[2]}")
    time.sleep(0.3)


def permissions(s):
    s.rc.cmd("fill 0 100 0 8 100 8 stone")
    s.rc.cmd("fill 0 101 0 8 105 8 air")
    guest = s.player("Guest", op=False)
    guest.wand("pos1:0,100,0")
    guest.wand("pos2:8,100,8")
    lines = ["selection pos1 0 100 0", "selection pos2 8 100 8", "edit set gold_block", "generate sphere gold_block 3 at=4,100,4",
             "tool brush sphere gold_block 3", "object create", "navigate up 5", "system speed 9", "history undo",
             "clipboard copy", "system report", "system configuration landProtection false", "near replace stone gold_block 5"]
    for line in lines:
        guest.bp(line)
        time.sleep(0.1)
    for tool in ("op", "brush", "shape", "stroke"):   # the editor's own packet, as if the client had the panel open
        for act in ("set", "apply", "paste", "undo"):
            guest.payload(WIRE + "editor_action", editor(tool, act, "gold_block"))
    time.sleep(2)
    count = s.rc.cmd("execute in overworld if blocks 0 100 0 8 100 8 0 100 0 all")
    changed = [(x, z) for x in range(0, 9, 2) for z in range(0, 9, 2) if not s.has((x, 100, z), "stone")]
    check("permissions.guest_changes_nothing", not changed, f"changed={changed} {count}")
    check("permissions.guest_is_told", len(guest.messages()) >= len(lines), f"messages={len(guest.messages())}")
    check("permissions.server_runs", "players" in s.rc.cmd("list"))
    guest.close()
    time.sleep(1)


def other_version(s):
    """A client of another wire format joins, sends its own packets and types commands."""
    old = s.player("Olduser", op=True)
    for i in range(20):
        old.payload("buildpali:w999/editor_action", os.urandom(40 + i))
    old.bp("selection pos1 0 100 0")
    old.bp("selection pos2 2 100 2")
    old.bp("edit set diamond_block")
    s.wait(10, lambda: s.has((2, 100, 2), "diamond_block"))
    check("other_version.stays_and_commands_work", not old.closed and s.has((2, 100, 2), "diamond_block"))
    old.close()
    time.sleep(1)


def editor(tool, act, block):
    """The bytes of EditorActionPayload: tool, action, shape, block, radius, amount, centre, mask."""
    centre = struct.pack(">Q", (4 << 38) | (4 << 12) | 100)
    shape = "" if tool == "op" else "sphere"
    return b"".join(map(pack_string, (tool, act, shape, block))) + struct.pack(">ii", 3, 3) + centre + pack_string("")


def packets(s):
    a = s.player("Alice", op=True)
    mspt = lambda: s.rc.cmd("tick query")
    for i in range(3000):
        a.wand(f"pos1:{i % 100},100,3")
    time.sleep(1)
    check("packets.flood_survived", not a.closed and "players" in s.rc.cmd("list"), mspt().replace("\n", " ")[:160])
    check("packets.flood_logged", "faster than allowed" in s.text())
    for action in ("pos1:2147483647,2147483647,2147483647", "pos1:nan,1,1", "jumpto:29999999,100,29999999", "thru:1,99999,1", ":", "x" * 60):
        a.wand(action)
        time.sleep(0.1)
    nested = "{a:" + "[" * 5000 + "]" * 5000 + "}"
    a.payload(WIRE + "nbt_edit", pack_string("block:4,100,4") + pack_string(nested))
    for line in ("edit set " + "(" * 90 + "stone" + ")" * 90, "edit replace " + "!" * 100 + "stone dirt",
                 "generate sphere stone " + "-" * 90 + "1"):
        a.bp(line[:250])
        time.sleep(0.2)
    time.sleep(1)
    check("packets.deep_input_survived", s.proc.poll() is None and not a.closed and "StackOverflow" not in s.text())
    a.payload(WIRE + "wand_action", pack_string("y" * 30000))
    s.wait(5, lambda: a.closed or "Alice" not in s.rc.cmd("list"))
    check("packets.too_long_disconnects_the_sender", "Alice" not in s.rc.cmd("list") and s.proc.poll() is None)
    a.close()
    time.sleep(1)


def two_players(s):
    s.rc.cmd("fill 0 100 0 20 100 0 stone")
    a, b = s.player("Alice", op=True), s.player("Bob", op=True)
    select(a, (0, 100, 0), (10, 100, 0))
    a.bp("edit set gold_block")
    s.wait(5, lambda: s.has((10, 100, 0), "gold_block"))
    select(b, (5, 100, 0), (15, 100, 0))
    b.bp("edit set diamond_block")
    s.wait(5, lambda: s.has((15, 100, 0), "diamond_block"))
    a.bp("history undo")
    s.wait(5, lambda: s.has((0, 100, 0), "stone"))
    time.sleep(0.5)
    check("two.undo_keeps_the_other_players_blocks",
          s.has((0, 100, 0), "stone") and s.has((5, 100, 0), "diamond_block") and s.has((10, 100, 0), "diamond_block"))
    b.bp("history undo")
    s.wait(5, lambda: s.has((15, 100, 0), "stone"))
    time.sleep(0.5)
    check("two.then_the_other_undo_gives_the_start_back",
          all(s.has((x, 100, 0), "stone") for x in (0, 5, 10, 15)))

    # a big edit; its player leaves before it can be done, and comes back
    lo, hi = (0, 130, 0), (127, 190, 127)
    select(a, lo, hi)
    a.bp("edit set gold_block")
    time.sleep(0.15)
    a.close()
    done = s.wait(60, lambda: s.has(hi, "gold_block") and s.has(lo, "gold_block"))
    time.sleep(2)
    check("two.edit_finishes_after_leaving", done and all(s.has((x, 160, x), "gold_block") for x in range(0, 128, 16)))
    a = s.player("Alice", op=True)
    a.bp("history undo")
    check("two.undone_after_coming_back", s.wait(60, lambda: s.has(hi, "air") and s.has(lo, "air") and s.has((64, 160, 64), "air")))

    # the same edit while its player goes to the Nether, undone from there
    s.rc.cmd("execute in the_nether run forceload add 0 0 127 127")
    s.wait(60, lambda: "passed" in s.rc.cmd("execute in the_nether if loaded 120 100 120").lower())
    s.rc.cmd("execute in the_nether run setblock 64 160 64 obsidian")
    select(a, lo, hi)
    a.bp("edit set gold_block")
    time.sleep(0.15)
    s.rc.cmd("execute in the_nether run tp Alice 8 160 8")
    done = s.wait(60, lambda: s.has(hi, "gold_block") and s.has(lo, "gold_block"))
    time.sleep(2)
    check("two.edit_stays_in_its_dimension", done and s.has((64, 160, 64), "gold_block") and s.has((64, 160, 64), "obsidian", "the_nether"))
    a.bp("history undo")
    back = s.wait(60, lambda: s.has(hi, "air") and s.has(lo, "air") and s.has((64, 160, 64), "air"))
    check("two.undo_from_another_dimension", back and s.has((64, 160, 64), "obsidian", "the_nether"))
    s.rc.cmd("execute in the_nether run forceload remove all")
    a.close()
    b.close()
    time.sleep(1)


def same_block(s):
    """What one player set stays when the other, who had set the same block there before, undoes (CMD-HISTORY-03)."""
    a, b = s.player("Alice", op=True), s.player("Bob", op=True)
    # B covers the last two thirds of A's place and as much again beyond it: cells of both, of A only and of B only
    for size, step, lo, hi in (("small", 3, (0, 130, 0), (5, 130, 1)), ("medium", 16, (0, 130, 0), (31, 161, 31)),
                               ("large", 32, (0, 130, 0), (95, 190, 127))):
        both, end = (lo[0] + step, lo[1], lo[2]), (hi[0] + step, hi[1], hi[2])
        y, z = (lo[1] + hi[1]) // 2, (lo[2] + hi[2]) // 2
        shared = [both, hi, ((both[0] + hi[0]) // 2, y, z)]
        told = len(texts(b))
        done = edit(s, a, lo, hi, "gold_block")
        time.sleep(2)
        done &= edit(s, b, both, end, "gold_block")
        time.sleep(3)   # its history step is closed
        check(f"same.{size}.both_edits_done", done and all(s.has(c, "gold_block") for c in shared), str(texts(b)[told:])[-300:])
        a.bp("history undo")
        gone = s.wait(60, lambda: s.has(lo, "air") and s.has((both[0] - 1, hi[1], hi[2]), "air"))
        time.sleep(3)
        kept = [c for c in shared if s.has(c, "gold_block")]
        check(f"same.{size}.undo_keeps_what_the_other_set", gone and kept == shared and s.has(end, "gold_block"),
              f"gone={gone} kept={len(kept)} of {len(shared)}")
        b.bp("history undo")
        s.wait(60, lambda: s.has(end, "air"))
        time.sleep(2)
        check(f"same.{size}.the_others_undo_gives_the_start_back", all(s.has(c, "air") for c in shared + [end]))
        select(a, lo, end)   # empty again for the next size
        a.bp("edit set air")
        time.sleep(4)
    # a shape is written by another route than a filled box: the same rule, block by block and large
    at = (64, 160, 64)
    for size, radius in (("small_shape", 2), ("large_shape", 28)):
        cells = [at, (at[0] + radius - 1, at[1], at[2]), (at[0], at[1] - radius + 1, at[2])]
        for p in (a, b):
            s.rc.cmd(f"execute in overworld run tp {p.username} {at[0]} {at[1]} {at[2]}")
            time.sleep(0.5)
            p.payload(WIRE + "editor_action", b"".join(map(pack_string, ("shape", "apply", "sphere", "gold_block")))
                      + struct.pack(">ii", radius, radius) + struct.pack(">Q", (at[0] << 38) | (at[2] << 12) | at[1]) + pack_string(""))
            done = s.wait(20, lambda: all(s.has(c, "gold_block") for c in cells))
            time.sleep(3)
        check(f"same.{size}.both_edits_done", done, str(texts(b)[-3:])[-300:])
        a.bp("history undo")
        time.sleep(5)
        kept = [c for c in cells if s.has(c, "gold_block")]
        check(f"same.{size}.undo_keeps_what_the_other_set", kept == cells, f"kept={len(kept)} of {len(cells)}; A told {texts(a)[-2:]}")
        b.bp("history undo")
        check(f"same.{size}.the_others_undo_gives_the_start_back", s.wait(20, lambda: all(s.has(c, "air") for c in cells)))
        time.sleep(1)
    a.close()
    b.close()
    time.sleep(1)


def rollback(s):
    """A rollback and a rerun of 1.6M cells: the server goes on, and what the player builds there meanwhile stays (CMD-HISTORY-23)."""
    a, b = s.player("Alice", op=True), s.player("Bob", op=True)
    lo, hi = (0, 100, 0), (127, 195, 127)
    check("rollback.edit_done", edit(s, a, lo, hi, "stone"), str(texts(a)[-2:]))
    time.sleep(3)   # its history step is closed
    for z, word, after, mine in ((30, "rollback", "air", "gold_block"), (90, "rerun", "stone", "diamond_block")):
        spots = [(6 + 8 * i, 104 + 6 * i, z) for i in range(15)]
        beside = [lo, hi, (spots[0][0] - 1, spots[0][1], z), (spots[-1][0] + 1, spots[-1][1], z)]
        b.bp(f"history {word} Alice 60")
        for x, y, _ in spots:   # all the while: some fall between working it out and writing it
            a.bp(f"selection pos1 {x} {y} {z}")
            a.bp(f"selection pos2 {x} {y} {z}")
            a.bp("edit set " + mine)
            time.sleep(0.03)
        longest, until = 0, time.time() + 60
        while time.time() < until:
            t = time.perf_counter()
            done = all(s.has(c, after) for c in beside)
            longest = max(longest, (time.perf_counter() - t) / len(beside))
            if done and s.has(spots[-1], mine):
                break
            time.sleep(0.05)
        time.sleep(3)
        check(f"rollback.{word}_done", all(s.has(c, after) for c in beside), str(texts(b)[-3:]))
        kept = sum(s.has(c, mine) for c in spots)
        check(f"rollback.{word}_leaves_what_was_built_meanwhile", kept == len(spots), f"{kept} of {len(spots)}")
        check(f"rollback.{word}_does_not_stand_the_server_still", longest < 0.5, f"longest answer {longest * 1000:.0f} ms")
    b.bp("history undo")
    check("rollback.is_undone_like_any_edit", s.wait(30, lambda: s.has(lo, "air") and s.has(hi, "air")) and s.has((6, 104, 90), "diamond_block"),
          str(texts(b)[-2:]))


def progress(lines):
    """Percent done of every progress line among {lines}."""
    return [int(m[1]) for m in (re.search(r"(\d+)%", t) for t in lines) if m]


def cancel(s):
    """An edit cancelled at its start, half-way and near its end is taken back whole, whichever way it was made (CMD-SYS-JOB-03)."""
    a, b = s.player("Alice", op=True), s.player("Bob", op=True)
    lo, hi = (0, 100, 0), (127, 299, 127)   # 3M cells
    spots = [(x, y, z) for x in (0, 37, 64, 90, 127) for y in (100, 150, 200, 250, 299) for z in (0, 50, 127)]
    changed = lambda what: [c for c in spots if not s.has(c, what)]
    mark = (5, 99, 5)
    edit(s, a, mark, mark, "gold_block")   # what an undo must find after each cancel
    time.sleep(1)

    def run(name, line, before, at=None, after=None, told=None, end="cancel"):
        """Ends the edit {line} once {at} percent of it is shown as done, or {after} seconds on, or {told} is said, and looks at what is left."""
        select(a, lo, hi)
        seen = len(texts(a))
        since = lambda: texts(a)[seen:]
        a.bp(line)
        if after is not None:
            time.sleep(after)
        elif told is not None:
            s.wait(40, lambda: any(told in t for t in since()))
        else:
            s.wait(40, lambda: max(progress(since()), default=0) >= at)
        a.bp("system job " + end)
        said = lambda: [t for t in since() if re.search(r"[\d,]+ blocks (taken back|placed so far stay)", t)]
        longest, asked, until = 0, time.time(), time.time() + 40
        while time.time() < until and not said():
            t = time.perf_counter()
            s.has(lo, "air")
            longest = max(longest, time.perf_counter() - t)
            time.sleep(0.05)
        time.sleep(1.5)
        left = changed(before)
        if end == "cancel":
            taken = re.search(r"([\d,]+) blocks taken back", " ".join(said()))
            shown = f"{said()[-1:] or since()[-3:]}"
            check(f"cancel.{name}_leaves_nothing", not left, f"{len(left)} of {len(spots)} changed {shown}")
            check(f"cancel.{name}_tells_how_many", bool(taken) and int(taken[1].replace(",", "")) > 0, shown)
            # a collection stops everything whatever runs, so it is told apart: the rest is the edit's own
            own, pause = longest * 1000, s.longest_pause(asked)
            check(f"cancel.{name}_does_not_stand_the_server_still", own - pause < 300,
                  f"longest answer {own:.0f} ms, longest garbage collection {pause:.0f} ms")
        return left, said()


    def fast(on):
        """Off: block by block, seconds for such an edit, so that a cancel can come at any point of it."""
        a.bp("system configuration fast " + ("on" if on else "off"))
        a.bp("system configuration tickTimeBudgetMs " + ("40" if on else "5"))

    kinds = ("stone", "dirt", "oak_planks")
    mixed = "edit set weight(40,stone),weight(30,dirt),weight(30,oak_planks)"
    mixture = lambda: [next((k for k in kinds if s.has(c, k)), None) for c in spots]

    def undo():
        """Undoes the last edit, whatever was selected since."""
        a.bp("history undo block")

    run("whole_sections", mixed, "air", at=1)
    fast(False)
    select(a, lo, hi)
    for _ in range(2):   # the first is slower: the server has not compiled that code yet
        seen, began = len(texts(a)), time.time()
        a.bp(mixed)
        s.wait(60, lambda: "blocks in" in " ".join(texts(a)[seen:]))
        takes = time.time() - began
        undo()
        s.wait(60, lambda: not changed("air"))
        time.sleep(1)
    print(f"     the edit takes {takes:.1f} s by itself")
    for at in (2, 50, 90):
        run(f"set_at_{at}", mixed, "air", after=takes * at / 100)
    undo()
    check("cancel.leaves_no_step", s.wait(20, lambda: s.has(mark, "air")), str(texts(a)[-2:]))

    left, said = run("stop", mixed, "air", after=takes / 2, end="stop")
    check("cancel.a_stop_keeps_what_is_placed", 0 < len(left) < len(spots) and bool(said), f"{len(left)} of {len(spots)} {said}")
    undo()
    check("cancel.a_stop_is_one_step", s.wait(40, lambda: not changed("air")), str(texts(a)[-2:]))

    # what another player asks for there during the edit comes after the cancel, and stays
    select(a, lo, hi)
    seen = len(texts(a))
    a.bp(mixed)
    s.wait(5, lambda: any("started" in t for t in texts(a)[seen:]))   # two players' commands may arrive the other way round
    b.bp("selection pos1 64 200 50")
    b.bp("selection pos2 64 200 50")
    b.bp("edit set diamond_block")
    time.sleep(takes / 2)
    a.bp("system job cancel")
    there = s.wait(40, lambda: s.has((64, 200, 50), "diamond_block"))
    time.sleep(1)
    check("cancel.leaves_what_another_player_set", there and changed("air") == [(64, 200, 50)], f"{changed('air')[:3]} {texts(a)[-2:]}")
    b.bp("history undo")
    s.wait(10, lambda: s.has((64, 200, 50), "air"))

    fast(True)
    done = edit(s, a, lo, hi, "stone")
    time.sleep(3)
    fast(False)
    run("rollback", "history rollback Alice 600", "stone", at=30)
    # "Result" is said once the terrain is made, which the server waits for, and before any of it is placed
    run("regeneration", "edit regenerate", "stone", told="Result")

    fast(True)
    select(a, lo, hi)
    a.bp(mixed)
    done &= s.wait(60, lambda: "blocks in" in " ".join(texts(a)[-4:]) and None not in mixture())
    a.bp("clipboard copy")
    time.sleep(4)
    done &= edit(s, a, lo, hi, "air")
    time.sleep(3)
    fast(False)
    run("paste", "clipboard paste", "air", after=1.5)

    fast(True)   # three million mixed blocks one by one take over a minute
    select(a, lo, hi)
    seen = len(texts(a))
    a.bp("edit set gold_block")
    a.bp("system job cancel")   # the edit has hardly begun
    s.wait(20, lambda: any("taken back" in t for t in texts(a)[seen:]))
    time.sleep(1.5)
    check("cancel.at_once_leaves_nothing", any("taken back" in t for t in texts(a)[seen:]) and not any(s.has(c, "gold_block") for c in spots),
          str([t for t in texts(a)[seen:] if "%" not in t]))

    seen = len(texts(a))
    undo()   # of the air
    a.bp("system job cancel")
    done &= s.wait(40, lambda: None not in mixture())
    check("cancel.an_undo_says_it_runs_to_its_end", done and any("runs to its end" in t for t in texts(a)[seen:]),
          str([t for t in texts(a)[seen:] if "%" not in t]))
    fast(True)
    a.close()
    b.close()
    time.sleep(1)


def same_block_restart(s):
    """The same over a restart between the edits and the undos, one cell high and with whole sections (CMD-HISTORY-21)."""
    places = [((0, 130, 0), (20, 130, 0)), ((0, 144, 0), (47, 175, 31))]
    a, b = s.player("Alice", op=True), s.player("Bob", op=True)
    done = True
    for lo, hi in places:
        done &= edit(s, a, lo, hi, "gold_block")
        time.sleep(2)
        done &= edit(s, b, (16, lo[1], lo[2]), (hi[0] + 16, hi[1], hi[2]), "gold_block")
        time.sleep(2)
    a.close()
    b.close()
    time.sleep(1)
    s.stop()
    s.start()
    s.rc.cmd("forceload add 0 0 127 127")
    s.wait(60, lambda: "passed" in s.rc.cmd("execute if loaded 63 130 31").lower())
    a, b = s.player("Alice", op=True), s.player("Bob", op=True)
    for lo, hi in reversed(places):
        both, end = (16, lo[1], lo[2]), (hi[0] + 16, hi[1], hi[2])
        a.bp("history undo")
        gone = s.wait(20, lambda: s.has(lo, "air") and s.has((15, hi[1], hi[2]), "air"))
        time.sleep(2)
        check(f"same_restart.{hi[0] + 1}_wide.undo_keeps_what_the_other_set", done and gone and all(s.has(c, "gold_block") for c in (both, hi, end)),
              f"edits={done} gone={gone} {a.messages()[-2:]}")
    for lo, hi in reversed(places):
        both, end = (16, lo[1], lo[2]), (hi[0] + 16, hi[1], hi[2])
        b.bp("history undo")
        check(f"same_restart.{hi[0] + 1}_wide.the_others_undo_gives_the_start_back",
              s.wait(20, lambda: all(s.has(c, "air") for c in (both, hi, end))), b.messages()[-2:])
        time.sleep(1)
    a.close()
    b.close()
    time.sleep(1)


def edit(s, p, lo, hi, block):
    select(p, lo, hi)
    p.bp("edit set " + block)
    return s.wait(20, lambda: s.has(lo, block) and s.has(hi, block))


def loaded(s):
    s.rc.cmd("forceload add -16 0 15 15")
    return s.wait(60, lambda: all("passed" in s.rc.cmd(f"execute if loaded {x} 100 8").lower() for x in (-16, 15)))


def texts(p):
    """What the player was told, without colours."""
    return [re.sub("§.", "", str(text)) for _, text in p.messages()]


def restart(s):
    """Undo, redo, a removed entity and a snapshot after the server was stopped and started again."""
    s.rc.cmd("fill 0 100 0 20 100 0 stone")
    s.rc.cmd('summon armor_stand 3 101 0 {NoGravity:1b,Tags:["kept"]}')
    a = s.player("Alice", op=True)
    done = edit(s, a, (0, 100, 0), (20, 100, 0), "gold_block")
    a.bp("history snapshot save before")
    done &= edit(s, a, (5, 100, 0), (20, 100, 0), "diamond_block")
    a.bp("entity delete @e[tag=kept]")
    # another one in a chunk nothing loads after the restart
    s.rc.cmd("forceload add 4000 0")
    s.wait(60, lambda: "passed" in s.rc.cmd("execute if loaded 4000 100 0").lower())
    s.rc.cmd('summon armor_stand 4000 101 0 {NoGravity:1b,Tags:["far"]}')
    far = lambda: "passed" in s.rc.cmd("execute if entity @e[tag=far]").lower()
    done &= s.wait(10, far)
    a.bp("entity delete @e[tag=far]")
    done &= s.wait(10, lambda: not far())
    s.rc.cmd("forceload remove 4000 0")
    stands = lambda: "passed" in s.rc.cmd("execute if entity @e[tag=kept]").lower()
    done &= s.wait(10, lambda: not stands())
    a.close()
    time.sleep(1)
    s.stop()
    s.start()
    s.rc.cmd("forceload add 0 0 127 127")
    s.wait(60, lambda: "passed" in s.rc.cmd("execute if loaded 20 100 0").lower())
    check("restart.steps_are_loaded", done and "undo steps from before the restart" in s.text())
    s.rc.cmd("setblock 10 100 0 emerald_block")
    a = s.player("Alice", op=True)
    asleep = "passed" not in s.rc.cmd("execute if loaded 4000 100 0").lower()
    a.bp("history undo")
    time.sleep(5)
    s.rc.cmd("forceload add 4000 0")
    check("restart.an_entity_in_an_unloaded_chunk_comes_back", asleep and s.wait(20, far), f"chunk unloaded before the undo: {asleep}")
    s.rc.cmd("kill @e[tag=far]")
    s.rc.cmd("forceload remove 4000 0")
    a.bp("history undo")
    check("restart.a_removed_entity_comes_back", s.wait(10, stands))
    a.bp("history undo")
    s.wait(10, lambda: s.has((20, 100, 0), "gold_block"))
    time.sleep(0.5)
    check("restart.undo_leaves_what_changed_since", s.has((5, 100, 0), "gold_block") and s.has((20, 100, 0), "gold_block")
          and s.has((10, 100, 0), "emerald_block"), a.messages()[-3:])
    a.bp("history undo")
    check("restart.the_first_step_too", s.wait(10, lambda: s.has((20, 100, 0), "stone") and s.has((0, 100, 0), "stone"))
          and s.has((10, 100, 0), "emerald_block"))
    a.bp("history redo")
    check("restart.redo", s.wait(10, lambda: s.has((20, 100, 0), "gold_block") and s.has((0, 100, 0), "gold_block")))
    a.bp("selection clear")
    a.bp("history snapshot restore before")
    check("restart.the_snapshot_is_kept", s.wait(10, lambda: s.has((10, 100, 0), "gold_block")), a.messages()[-2:])
    # the same coordinates of another dimension: neither written there nor taken for the selection to restore
    nether = "the_nether"
    s.rc.cmd("execute in the_nether run forceload add 0 0 31 31")
    s.wait(60, lambda: "passed" in s.rc.cmd("execute in the_nether if loaded 20 100 0").lower())
    s.rc.cmd("execute in the_nether run fill 0 100 0 20 100 0 obsidian")
    s.rc.cmd("execute in the_nether run tp Alice 8 120 8")
    time.sleep(1)
    a.bp("history snapshot restore before")
    a.bp("history snapshot list")
    time.sleep(2)
    said = texts(a)
    check("restart.a_snapshot_stays_in_its_dimension", s.has((0, 100, 0), "obsidian", nether) and s.has((10, 100, 0), "obsidian", nether)
          and any("was taken in minecraft:overworld" in m for m in said) and any("(minecraft:overworld)" in m for m in said), said[-4:])
    select(a, (0, 100, 0), (2, 100, 0))
    s.rc.cmd("execute in overworld run tp Alice 8 120 8")
    time.sleep(1)
    s.rc.cmd("fill 0 100 0 20 100 0 emerald_block")
    a.bp("history snapshot restore before")
    check("restart.a_selection_elsewhere_does_not_narrow_it", s.wait(10, lambda: s.has((0, 100, 0), "gold_block"))
          and s.wait(3, lambda: s.has((10, 100, 0), "gold_block")), a.messages()[-2:])
    s.rc.cmd("execute in the_nether run forceload remove all")
    s.rc.cmd("kill @e[tag=kept]")
    a.close()
    time.sleep(1)


def broken_step(s):
    """The file of the middle one of three edits was damaged: undo says so and goes on to the one before it."""
    cells = [(x, 100, 12) for x in (0, 4, 8)]
    loaded(s)
    s.rc.cmd("fill 0 100 12 11 100 12 stone")
    a = s.player("Alice", op=True)
    a.bp("history clear")
    time.sleep(0.5)
    done = all(edit(s, a, at, (at[0] + 3, 100, 12), block) for at, block in zip(cells, ("gold_block", "diamond_block", "iron_block")))
    a.close()
    time.sleep(1)
    s.stop()
    folder = str(uuid.UUID(bytes=hashlib.md5(b"OfflinePlayer:Alice").digest(), version=3))
    files = glob.glob(os.path.join(s.folder, "bench", "buildpali", "history", "steps", folder, "*.bph"))
    files.sort(key=lambda f: int(os.path.basename(f).split("_")[0]))
    with open(files[-2], "r+b") as f:
        f.seek(-1, os.SEEK_END)
        last = f.read(1)
        f.seek(-1, os.SEEK_END)
        f.write(bytes([last[0] ^ 1]))
    s.start()
    loaded(s)
    a = s.player("Alice", op=True)
    a.bp("history undo")
    s.wait(10, lambda: s.has(cells[2], "stone"))
    a.bp("history undo")
    s.wait(5, lambda: any("broken" in m for m in texts(a)))
    told = any("broken" in m and os.path.basename(files[-2]) in m for m in texts(a))
    a.bp("history undo")
    back = s.wait(10, lambda: s.has(cells[0], "stone"))
    check("broken_step.is_named_and_skipped", done and told and back and s.has(cells[2], "stone") and s.has(cells[1], "diamond_block"),
          a.messages()[-4:])
    a.close()
    time.sleep(1)


def half_saved(s):
    """A stop that left the newest edit in one region file, an older state in the other, and the whole history."""
    lo, hi = (-16, 100, 8), (15, 100, 8)
    west, east = (-10, 100, 8), (10, 100, 8)
    region = os.path.join(s.folder, "bench", "region", "r.0.0.mca")   # x from 0 on; the west is in r.-1.0.mca
    for case in ("east_is_older", "nothing_was_saved"):
        loaded(s)
        s.rc.cmd("fill -16 100 8 15 100 8 stone")
        a = s.player("Alice", op=True)
        done = edit(s, a, lo, hi, "gold_block")
        s.rc.cmd("save-all flush")
        shutil.copy2(region, s.folder + ".region")
        done &= edit(s, a, lo, hi, "diamond_block")
        time.sleep(1)   # the step is on disk well before the world is
        if case == "east_is_older":
            s.rc.cmd("save-all flush")
        s.kill()
        a.close()
        if case == "east_is_older":
            shutil.copy2(s.folder + ".region", region)
        os.remove(s.folder + ".region")
        s.start()
        loaded(s)
        made = s.has(west, "diamond_block" if case == "east_is_older" else "gold_block") and s.has(east, "gold_block")
        check(f"half_saved.{case}.made", done and made, "else the case is not what it says")
        a = s.player("Alice", op=True)
        a.bp("history undo")
        time.sleep(2)
        check(f"half_saved.{case}.one_undo", s.has(west, "gold_block") and s.has(east, "gold_block"), a.messages()[-3:])
        if case == "nothing_was_saved":
            told = [m for m in texts(a) if "undo" in m.lower()]
            check("half_saved.the_count_is_of_changed_blocks",
                  bool(told and re.search(r"(?:^|[\s\W])f?0(?:\s|a|\W|$)", told[-1])), told[-2:])
        a.bp("history undo")
        back = s.wait(10, lambda: s.has(west, "stone") and s.has(east, "stone"))
        check(f"half_saved.{case}.the_start_is_back", back, a.messages()[-3:])
        a.close()
        time.sleep(1)


def unreadable_json(folder):
    bad = []
    for f in glob.glob(os.path.join(folder, "config", "**", "*.json"), recursive=True):
        try:
            with open(f, encoding="utf-8") as r:
                json.load(r)
        except ValueError as e:
            bad.append(f"{os.path.relpath(f, folder)}: {e}")
    return bad


def kill(s):
    lo, hi = (0, 130, 0), (127, 190, 127)
    most = 0
    for i, delay in enumerate((0.1, 0.3, 0.8, 2.0)):
        a = s.player("Alice", op=True)
        s.rc.cmd("fill 0 100 0 20 100 0 stone")
        block = ("gold_block", "diamond_block", "iron_block", "emerald_block")[i]
        select(a, lo, hi)
        a.bp("edit set " + block)
        for n in range(5):
            a.bp(f"custom alias add crash{i}{n} edit set stone")
        s.wait(20, lambda: s.has(lo, block) or s.has(hi, block))   # some of it is in the world, the rest may not be
        s.rc.sock.settimeout(0.05)
        try:
            s.rc.cmd("save-all flush")   # its chunks are being written when the process ends
        except OSError:
            pass
        time.sleep(delay)
        s.kill()
        a.close()
        bad = unreadable_json(s.folder)
        s.start()
        s.rc.cmd("forceload add 0 0 127 127")
        s.wait(60, lambda: "passed" in s.rc.cmd("execute if loaded 120 100 120").lower())
        solid = sum(not s.has((x, y, x), "air") for x in range(0, 128, 9) for y in range(130, 191, 10))
        log = s.text()
        errors = [l for l in log.splitlines() if any(w in l for w in ("Failed to read chunk", "corrupt", "Couldn't load chunk", ".broken", "Exception"))]
        most = max(most, solid)
        check(f"kill.{i}.settings_whole", not bad, bad)
        check(f"kill.{i}.world_loads", not errors, f"filled samples={solid}/105 {errors[:2]}")
        a = s.player("Alice", op=True)
        select(a, lo, hi)
        a.bp("edit set air")
        check(f"kill.{i}.edits_again", s.wait(60, lambda: s.has(hi, "air") and s.has(lo, "air") and s.has((64, 160, 64), "air")))
        a.close()
        time.sleep(1)
    check("kill.some_of_an_edit_was_saved", most > 0, "else no run ended while chunks were written")


def prepare(folder, ready):
    """A folder of our own; the launcher's downloads come from the benchmark's server when that is there."""
    if os.path.isdir(folder) and not os.path.isfile(os.path.join(folder, "server-safety.txt")):
        sys.exit(f"{folder} is not a folder this script made; pass another --work-dir")
    shutil.rmtree(folder, ignore_errors=True)
    os.makedirs(folder)
    with open(os.path.join(folder, "server-safety.txt"), "w", encoding="utf-8") as f:
        f.write("Made by tools/checks/server_safety.py and deleted at its next run.\n")
    for name in ("fabric-server-launch.jar", "libraries", ".fabric", "versions"):
        src = os.path.join(ready, name)
        if os.path.isdir(src):
            shutil.copytree(src, os.path.join(folder, name))
        elif os.path.isfile(src):
            shutil.copy2(src, folder)
    bench.ensure_fabric_mods(folder, light_engine="vanilla")
    bench.write_server_config(folder, RCON_PASSWORD)
    with open(os.path.join(folder, "server.properties"), "a", encoding="utf-8") as f:
        f.write("level-type=minecraft\\:flat\nserver-ip=127.0.0.1\n")


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--work-dir", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-server-safety"))
    p.add_argument("--ready-server", default=os.path.join(os.path.expanduser("~"), "dev-out", "bp-bench-ab", "fabric"))
    p.add_argument("--only", default="permissions,packets,other_version,two_players,same_block,same_block_restart,rollback,cancel,restart,broken_step,half_saved,kill")
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula to acknowledge the Minecraft EULA (https://aka.ms/MinecraftEULA).")
    prepare(args.work_dir, args.ready_server)
    s = Server(args.work_dir, bench.resolve_java21(""))
    s.start()
    try:
        s.rc.cmd("forceload add 0 0 127 127")
        s.wait(60, lambda: "passed" in s.rc.cmd("execute if loaded 120 100 120").lower())
        for name in args.only.split(","):
            globals()[name](s)
        s.stop()
    finally:
        if s.proc.poll() is None:
            s.kill()
    print(f"{sum(RESULTS)} of {len(RESULTS)} passed", flush=True)
    sys.exit(0 if all(RESULTS) else 1)


if __name__ == "__main__":
    main()
