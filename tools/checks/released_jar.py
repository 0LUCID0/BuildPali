"""Runs the built release jars without the dev environment: a clean server and a real game client in folders of their own, a first edit and its undo typed in the chat.

Parts:
- Client: the installed launcher's game files started offline with our own game folder, and keys sent to its window only
- single: the mods in a single-player world
- both, client_only, server_only: client and server with and without the mods
- two: two clients at once, each moving blocks in the editor
- vanilla: the unmodified game on a server with the mods: what it is sent, words the game does not know, completion
"""
import argparse
import ctypes
import glob
import json
import os
import re
import shutil
import subprocess
import sys
import time
from ctypes import wintypes

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import server_safety as base  # noqa: E402
from server_safety import check  # noqa: E402
from wire_tap import OWN_TYPES_FROM, SCORE_HOLDER, WireTap  # noqa: E402

bench = base.bench
USER32 = ctypes.WinDLL("user32")
KEYS = {"t": (0x54, 0x14), "enter": (0x0D, 0x1C), "esc": (0x1B, 0x01), "f2": (0x71, 0x3C), "tab": (0x09, 0x0F), "rshift": (0x10, 0x36), "g": (0x47, 0x22), "x": (0x58, 0x2D)}   # virtual key, scan code
OPTIONS = {
    "soundCategory_master": "0.0", "pauseOnLostFocus": "false", "onboardAccessibility": "false", "tutorialStep": "none",
    "skipMultiplayerWarning": "true", "joinedFirstServer": "true", "narrator": "0", "lang": "en_us", "fullscreen": "false",
    "renderDistance": "6", "overrideWidth": "1280", "overrideHeight": "720",
}


def our_jars():
    jars = []
    for module in ("core", "gui", "terrain", "3dio", "ai"):
        found = [j for j in glob.glob(os.path.join(bench.REPO_ROOT, module, "mod-fabric-1_21_1", "build", "libs", "*.jar"))
                 if not j.endswith(("-dev.jar", "-sources.jar", "-all.jar"))]
        if len(found) != 1:
            sys.exit(f"{module}: {len(found)} jars built; run remapJar of every mod-fabric-1_21_1 module")
        jars += found
    return jars


def fabric_api():
    found = glob.glob(os.path.join(os.path.expanduser("~"), ".gradle", "caches", "modules-2", "files-2.1", "net.fabricmc.fabric-api",
                                   "fabric-api", "*+1.21.1", "**", "fabric-api-*.jar"), recursive=True)
    return sorted(j for j in found if not j.endswith("-sources.jar"))[-1]


def library(root, name):
    """The launcher's file of a library: group:artifact:version[:classifier]."""
    group, artifact, version, *classifier = name.split(":")
    # the launcher names the native parts as artifacts of their own; the files are the plain ones with a classifier
    native = re.fullmatch(r"(lwjgl(?:-[a-z]+)?)-(natives-.+)", artifact)
    folder = os.path.join(root, *group.split("."), artifact, version)
    hits = glob.glob(os.path.join(folder, "*.jar"))
    if not hits and native:
        hits = glob.glob(os.path.join(root, *group.split("."), native[1], version, f"{native[1]}-{version}-{native[2]}.jar"))
    return hits if not classifier else [h for h in hits if classifier[0] in h]


def class_path(launcher, loader_libraries, fabric):
    paths, missing = [], []
    for meta in ("net.minecraft/1.21.1.json", "org.lwjgl3/3.3.3.json", "net.fabricmc.intermediary/1.21.1.json")[:3 if fabric else 2]:
        with open(os.path.join(launcher, "meta", meta), encoding="utf-8") as f:
            for lib in json.load(f)["libraries"]:
                name = lib["name"]
                if re.search("linux|macos|osx|arm64|x86:|java-objc", name):
                    continue
                found = library(os.path.join(launcher, "libraries"), name)
                paths += found
                if not found:
                    missing.append(name)
    for part in ("fabric-loader", "sponge-mixin", "asm*") if fabric else ():
        paths += glob.glob(os.path.join(loader_libraries, "**", part, "*", "*.jar"), recursive=True)
    paths += glob.glob(os.path.join(launcher, "libraries", "com", "mojang", "minecraft", "1.21.1", "minecraft-1.21.1-client.jar"))
    if missing:
        print(f"     not in the launcher's libraries: {missing}", flush=True)
    return list(dict.fromkeys(paths))


class Client:
    def __init__(self, folder, launcher, loader_libraries, mods, fabric=True, lang="en_us", name="Tester"):
        self.made_with = (launcher, loader_libraries, mods, fabric, lang)
        self.name = name
        shutil.rmtree(folder, ignore_errors=True)
        os.makedirs(os.path.join(folder, "mods"))
        for jar in mods:
            shutil.copy2(jar, os.path.join(folder, "mods"))
        with open(os.path.join(folder, "options.txt"), "w", encoding="utf-8") as f:
            f.write("version:3955\n" + "".join(f"{k}:{v}\n" for k, v in {**OPTIONS, "lang": lang}.items()))
        self.folder, self.launcher = folder, launcher
        self.paths = class_path(launcher, loader_libraries, fabric)
        self.main = "net.fabricmc.loader.impl.launch.knot.KnotClient" if fabric else "net.minecraft.client.main.Main"
        self.proc = self.out = None

    def another(self, name):
        """A second game beside this one, of another player."""
        return Client(f"{self.folder}_{name}", *self.made_with, name=name)

    def start(self, *quick_play):
        player = "00000000-0000-3000-8000-" + self.name.encode().hex()[:12].zfill(12)
        self.out = open(os.path.join(self.folder, "console.log"), "w", encoding="utf-8", errors="replace")
        self.proc = subprocess.Popen([
            bench.resolve_java21(""), "-Xmx3g", "-Dstdout.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8", "-cp", os.pathsep.join(self.paths), self.main,
            "--username", self.name, "--version", "1.21.1", "--gameDir", self.folder, "--assetsDir", os.path.join(self.launcher, "assets"),
            "--assetIndex", "17", "--uuid", player.replace("-", ""), "--accessToken", "0", "--userType", "legacy", *quick_play,
        ], cwd=self.folder, stdout=self.out, stderr=subprocess.STDOUT)

    def text(self):
        with open(os.path.join(self.folder, "console.log"), encoding="utf-8", errors="replace") as f:
            return re.sub("§.", "", f.read())

    def wait(self, seconds, what):
        end = time.time() + seconds
        while time.time() < end and self.proc.poll() is None:
            if what(self.text()):
                return True
            time.sleep(0.5)
        return False

    def window(self):
        """Our own game's window: the visible one of the process started here."""
        found = []

        @ctypes.WINFUNCTYPE(wintypes.BOOL, wintypes.HWND, wintypes.LPARAM)
        def each(hwnd, _):
            pid = wintypes.DWORD()
            USER32.GetWindowThreadProcessId(hwnd, ctypes.byref(pid))
            if pid.value == self.proc.pid and USER32.IsWindowVisible(hwnd) and USER32.GetWindowTextLengthW(hwnd):
                found.append(hwnd)
            return True
        USER32.EnumWindows(each, 0)
        return found[0] if found else None

    def key(self, name):
        code, scan = KEYS[name]
        hwnd = self.window()
        USER32.PostMessageW(hwnd, 0x0100, code, 1 | scan << 16)
        time.sleep(0.1)
        USER32.PostMessageW(hwnd, 0x0101, code, ctypes.c_long(1 | scan << 16 | 0xC0000000 - 0x100000000).value)
        time.sleep(0.4)

    def point(self, x, y):
        """The mouse over this pixel of the window, as the game is told it; the real pointer stays where it is."""
        USER32.PostMessageW(self.window(), 0x0200, 0, y << 16 | x)
        time.sleep(0.2)

    def focused(self):
        """Tells the game its window has the focus, which it needs to count how far the mouse moved; the real focus stays where it is."""
        USER32.PostMessageW(self.window(), 0x0007, 0, 0)
        time.sleep(0.2)

    def click(self, x, y):
        self.point(x, y)
        for message, held in ((0x0201, 1), (0x0202, 0)):
            USER32.PostMessageW(self.window(), message, held, y << 16 | x)
            time.sleep(0.2)

    def shot(self, name):
        """A picture of the game's window, kept beside the client's folder as {@code name}."""
        self.key("f2")
        time.sleep(1)
        taken = sorted(glob.glob(os.path.join(self.folder, "screenshots", "*.png")), key=os.path.getmtime)
        if taken:
            shutil.copy2(taken[-1], os.path.join(os.path.dirname(self.folder), name + ".png"))

    def chat(self, line, seconds=2.0, shot=None, complete=False):
        """Types {@code line} into the chat as a person would, with Tab at its end for {@code complete}; what the log got since."""
        before = len(self.text())
        self.key("t")
        for c in line:
            USER32.PostMessageW(self.window(), 0x0102, ord(c), 1)
            time.sleep(0.01)
        time.sleep(0.3)
        if complete:
            time.sleep(1)
            self.key("tab")
        if shot:
            time.sleep(0.5)
            self.shot(shot)
        self.key("enter")
        time.sleep(seconds)
        return self.text()[before:]

    def stop(self):
        if self.proc.poll() is None:
            USER32.PostMessageW(self.window(), 0x0010, 0, 0)   # its own close button
            try:
                self.proc.wait(timeout=60)
            except subprocess.TimeoutExpired:
                self.proc.kill()
        self.out.close()
        return self.proc.returncode


def told(log, most=400):
    return " | ".join(re.findall(r"\[CHAT\] (.*)", log))[-most:]


def edit_and_undo(c, name):
    said = c.chat("/bp selection pos1 0 100 0") + c.chat("/bp selection pos2 9 100 9")
    done = c.chat("/bp edit set gold_block", 4)
    return said, done


def bad_lines(log):
    return [line[:200] for line in log.splitlines() if re.search(r"/(ERROR|FATAL)\]", line) and "authlib" not in line
            and "Realms" not in line and "No key layers in MapLike" not in line   # the game's own, for every new flat world
            and "profile" not in line.lower()][:5]


def single(c, s):
    c.start("--quickPlaySingleplayer", "first")
    there = c.wait(240, lambda t: "Tester joined the game" in t)
    time.sleep(8)
    _, done = edit_and_undo(c, "single")
    check("single.first_edit", there and re.search(r"set .*100", told(done)) is not None, told(done))
    undone = c.chat("/bp history undo", 4)
    check("single.undo", re.search(r"undo .*100", told(undone)) is not None, told(undone))
    opened = c.chat("/bp system gui", 4)
    c.key("f2")
    time.sleep(1)
    check("single.editor_opens", "Saved screenshot" in c.text() and not bad_lines(opened), c.folder)
    c.key("esc")
    log = c.text()
    check("single.closes_without_errors", c.stop() == 0 and not bad_lines(log), bad_lines(log))


def join(c, s, tap=None):
    """Starts the client and waits until it stands in the world; whether it does."""
    s.rc.cmd("defaultgamemode creative")
    s.rc.cmd("fill 0 100 0 9 100 9 stone")
    c.start("--quickPlayMultiplayer", f"127.0.0.1:{tap.port if tap else bench.SERVER_PORT}")
    there = s.wait(240, lambda: c.name in s.rc.cmd("list"))
    time.sleep(8)
    s.rc.cmd(f"execute in overworld run tp {c.name} 5 101 5 0 90")   # looking at the block it stands on
    time.sleep(1)
    return there


def op(s, name="Tester"):
    print("     " + s.rc.cmd(f"op {name}").strip() + " " + s.rc.cmd(f"gamemode creative {name}").strip(), flush=True)
    time.sleep(2)


def first_edit(c, s, name, there):
    said, done = edit_and_undo(c, name)
    edited = there and s.has((9, 100, 9), "gold_block")
    check(f"{name}.first_edit", edited, told(said) + " | " + told(done))
    undone = c.chat("/bp history undo", 4)
    check(f"{name}.undo", edited and s.has((9, 100, 9), "stone"), told(undone))


def leave(c, s, name):
    still = "Tester" in s.rc.cmd("list")
    log = c.text()
    check(f"{name}.stays_connected", still and c.stop() == 0)
    check(f"{name}.no_errors_logged", not bad_lines(log) and not bad_lines(s.text()), bad_lines(log) + bad_lines(s.text()))


def types_sent(tap):
    return [sorted(tap.types_of(tree)) for tree in tap.trees]


def both(c, s):
    """Our own argument types reach a client that has them: in the list sent at login and after a change of permission."""
    tap = WireTap()
    own = lambda types: any(t >= OWN_TYPES_FROM for t in types) and SCORE_HOLDER not in types
    there = join(c, s, tap)
    op(s)
    check("both.own_types_after_a_permission_change", bool(tap.trees) and own(types_sent(tap)[-1]), types_sent(tap))
    first_edit(c, s, "both", there)
    leave(c, s, "both")
    there = join(c, s, tap)
    check("both.own_types_at_login", there and bool(tap.trees) and own(types_sent(tap)[0]), types_sent(tap))
    leave(c, s, "both_again")
    tap.close()


def server_only(c, s):
    there = join(c, s)
    op(s)
    first_edit(c, s, "server_only", there)
    leave(c, s, "server_only")


def words(c, s):
    """Lines the game without the mod may paint red; each still has to do its work, or be answered by the server."""
    def line(name, text, done, prepare="fill 0 100 0 9 100 9 stone"):
        s.rc.cmd(prepare)
        said = c.chat(text, 3, shot="typed_" + name)
        check(f"vanilla.{name}", done(told(said)), told(said))
    gold = lambda _: s.has((5, 100, 5), "gold_block") and s.has((4, 100, 4), "stone")
    c.chat("/bp selection pos2 9 100 9")
    for name, where in (("aim", "aim"), ("relative", "~ ~-1 ~"), ("corner_word", "pos1")):
        c.chat("/bp selection pos1 " + ("5 100 5" if where == "pos1" else "0 100 0"))
        c.chat(f"/bp selection pos1 {where}", shot="typed_" + name)
        line(name + "_edit", "/bp edit set gold_block", gold)
    line("mixed_pattern", "/bp edit set weight(50,gold_block),weight(50,diamond_block)",
         lambda _: s.has((9, 100, 9), "gold_block") or s.has((9, 100, 9), "diamond_block"))
    line("space_in_quotes", """/bp edit set chest{CustomName:'"a b"'}""", lambda _: s.has((9, 100, 9), """chest{CustomName:'"a b"'}"""))
    line("hash_first", "/bp edit replace #logs gold_block", lambda told: told != "", "fill 0 100 0 9 100 9 oak_log")
    line("at_first", "/bp edit set @stone", lambda told: "Invalid pattern" in told)   # no pattern begins with it
    for name, text in (("tag", "set #@logs"), ("state", "set oak_stairs[@a=b]"), ("weight", "set weight(1,@stone),stone"),
                       ("mask", "replace @stone gold_block"), ("mask_tag", "replace #@logs gold_block"),
                       ("mask_option", "set gold_block mask=@stone"), ("mask_biome", "replace biome(@plains) gold_block")):
        said = told(c.chat("/bp edit " + text, 2))
        check(f"vanilla.refuses_a_bad_{name}", s.has((9, 100, 9), "stone") and said != "" and "Non [a-z" not in said, said)
    s.rc.cmd("fill 0 100 0 9 100 9 stone")
    said = c.chat("/bp edit set gold_blo", 3, shot="typed_completion", complete=True)
    check("vanilla.completes_a_pattern", s.has((9, 100, 9), "gold_block"), told(said))


def vanilla(c, s):
    tap = WireTap()
    there = join(c, s, tap)
    check("vanilla.joins_without_permission", there, types_sent(tap))
    check("vanilla.no_word_of_the_ai_without_its_permission", there and "/bp ai" not in c.text() and "ai.join" not in c.text())
    op(s)
    check("vanilla.only_the_games_types", bool(tap.trees) and SCORE_HOLDER in types_sent(tap)[-1]
          and max(types_sent(tap)[-1]) < OWN_TYPES_FROM, types_sent(tap))
    first_edit(c, s, "vanilla", there and "Tester" in s.rc.cmd("list"))
    words(c, s)
    ours = [name for name in tap.channels if "buildpali" in name]
    for text in ("/bp ai status", "/bp ai config", "/bp ai module", "/bp ai plan status"):
        c.chat(text, 2)
    for name, text in (("gui", "system gui open"), ("tutorial", "system gui tutorial"), ("verify", "schematic verify start house"),
                       ("verify_status", "schematic verify status"), ("verify_stop", "schematic verify stop")):
        said = told(c.chat("/bp " + text, 2))
        check(f"vanilla.{name}_needs_the_mod", "install the mod" in said and "Opening" not in said, said)
    words_and_values(c, "vanilla", ENGLISH)
    raw = sorted(key for key in our_keys() if re.search(r"(?<![\w.])" + re.escape(key) + r"(?![\w.])", c.text()))
    check("vanilla.reads_words_not_keys", bool(our_keys()) and not raw, raw)
    check("vanilla.no_messages_of_ours", not ours and bool(tap.trees), f"ours={sorted(set(ours))} others={sorted(set(tap.channels))}")
    leave(c, s, "vanilla")
    there = join(c, s, tap)   # an operator already: the list with /bp is sent during the login
    check("vanilla.only_the_games_types_at_login", bool(tap.trees) and SCORE_HOLDER in types_sent(tap)[0]
          and max(types_sent(tap)[0]) < OWN_TYPES_FROM, types_sent(tap))
    check("vanilla_operator.told_of_the_ai_in_words", "Use /bp ai" in c.text())
    first_edit(c, s, "vanilla_operator", there)
    leave(c, s, "vanilla_operator")
    tap.close()


# what is typed, and what the answer has: words of the reader's language with the values in them
ENGLISH = (("/bp ai status", ("BuildPali AI Status", "Temperature: 0.", "| Config file: ")), ("/bp clipboard flip q", ("Axis must be x, y, or z: q",)))
KOREAN = (("/bp ai status", ("BuildPali AI 상태", "온도: 0.", "| 설정 파일: ")), ("/bp clipboard flip q", ("축은 x, y, z 중 하나여야 합니다: q",)),
          ("/bp schematic verify start nofile", ("파일을 찾을 수 없습니다: 'nofile'",)))


def words_and_values(c, name, wanted):
    for text, parts in wanted:
        said = told(c.chat(text, 2), 4000)
        check(f"{name}.reads[{text[4:]}]", all(p in said for p in parts) and "%s" not in said and "{" not in said, said[-500:])


def korean(c, s):
    """A client with the mod set to Korean reads Korean from a server whose own words are English."""
    there = join(c, s)
    op(s)
    check("korean.joins", there)
    words_and_values(c, "korean", KOREAN)
    raw = sorted(key for key in our_keys() if re.search(r"(?<![\w.])" + re.escape(key) + r"(?![\w.])", c.text()))
    check("korean.reads_words_not_keys", not raw, raw)
    leave(c, s, "korean")


def two(c, s):
    """Two people in the editor at once, by real keys: each one's gizmo moves its own blocks (two_editors.py has the other scenes)."""
    d = c.another("Second")
    try:
        check("two.both_join", join(c, s) and join(d, s))
        op(s)
        op(s, d.name)
        for who, x in ((c, 0), (d, 20)):
            s.rc.cmd(f"fill {x} 100 0 {x + 9} 100 9 stone")
            s.rc.cmd(f"execute in overworld run tp {who.name} {x + 5} 101 0 0 10")
            who.chat(f"/bp selection pos1 {x} 100 0")
            who.chat(f"/bp selection pos2 {x + 9} 100 9")
        said = [who.chat(f"/bp edit set {block}", 0.1) for who, block in ((c, "gold_block"), (d, "diamond_block"))]
        time.sleep(4)
        check("two.edits_at_once", s.has((9, 100, 9), "gold_block") and s.has((29, 100, 9), "diamond_block"), told("".join(said)))
        c.chat("/bp history undo", 4)
        check("two.undo_is_ones_own", s.has((9, 100, 9), "stone") and s.has((29, 100, 9), "diamond_block"))
        d.chat("/bp history undo", 4)

        for who, x, block in ((c, 0, "gold_block"), (d, 20, "diamond_block")):
            s.rc.cmd(f"fill {x + 4} 101 6 {x + 6} 103 8 {block}")
            who.chat(f"/bp selection pos1 {x + 4} 101 6")
            who.chat(f"/bp selection pos2 {x + 6} 103 8")
        for who in (c, d):
            who.key("rshift")
        time.sleep(3)
        for who in (c, d):
            who.shot("two_first_start_" + who.name)
            who.click(409, 474)   # "Start" in the window that asks for the controls when the editor opens for the first time
        time.sleep(1)
        for who in (c, d):
            who.focused()   # only one of two windows really has it
            who.point(640, 360)
            who.key("g")
            who.key("x")
        for who in (c, d):   # both hold their blocks now
            for x in range(660, 801, 20):
                who.point(x, 360)
        for who in (c, d):
            who.shot("two_editor_" + who.name)
            who.key("enter")
        time.sleep(4)
        row = lambda x, block: [i for i in range(-4, 14) if s.has((x + i, 102, 7), block)]
        gone = [row(0, "gold_block"), row(20, "diamond_block")]
        check("two.both_gizmos_move_their_own_blocks",
              all(len(r) == 3 and r[2] - r[0] == 2 and r != [4, 5, 6] for r in gone), gone)

        log = d.text()
        check("two.one_leaves_from_the_editor", d.stop() == 0 and not bad_lines(log), bad_lines(log))
        c.key("rshift")
        time.sleep(1)
        undone = c.chat("/bp history undo", 4)
        check("two.the_other_goes_on", row(0, "gold_block") == [4, 5, 6] and row(20, "diamond_block") == gone[1], told(undone))
        leave(c, s, "two")
    finally:
        if d.proc is not None and d.proc.poll() is None:
            d.proc.kill()


def our_keys():
    """Every language key of ours with a dot in it."""
    keys = set()
    for path in glob.glob(os.path.join(bench.REPO_ROOT, "*", "mod-fabric-1_21_1", "src", "main", "resources", "assets", "*", "lang", "en_us.json")):
        with open(path, encoding="utf-8") as f:
            keys.update(k for k in json.load(f) if "." in k)
    return keys


def client_only(c, s):
    there = join(c, s)
    op(s)
    done = c.chat("/bp selection pos1 0 100 0") + c.chat("/bp edit set gold_block")
    c.key("rshift")
    time.sleep(0.5)   # the line over the hotbar fades after 3 s
    c.shot("client_only_editor")   # says that the server has no BuildPali: looked at by a person
    c.key("esc")
    time.sleep(1)
    log = c.text()
    check("client_only.joins_and_stays", there and "Tester" in s.rc.cmd("list") and s.has((9, 100, 9), "stone"), told(done))
    check("client_only.closes_without_errors", c.stop() == 0 and not bad_lines(log), bad_lines(log))


def main():
    home = os.path.expanduser("~")
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--work-dir", default=os.path.join(home, "dev-out", "bp-released-jar"))
    p.add_argument("--ready-server", default=os.path.join(home, "dev-out", "bp-bench-ab", "fabric"))
    p.add_argument("--launcher", default=os.path.join(home, "AppData", "Roaming", "PrismLauncher"))
    p.add_argument("--only", default="both,two,korean,server_only,vanilla,client_only,single")
    p.add_argument("--accept-eula", action="store_true")
    args = p.parse_args()
    if not args.accept_eula:
        sys.exit("Pass --accept-eula to acknowledge the Minecraft EULA (https://aka.ms/MinecraftEULA).")
    ours = our_jars()
    for part in args.only.split(","):
        # a server's world is the single-player one too: flat, with a stone square to edit
        server = os.path.join(args.work_dir, "server")
        base.prepare(server, args.ready_server)
        for old in glob.glob(os.path.join(server, "mods", "*.jar")):
            os.remove(old)
        for jar in [] if part == "client_only" else [fabric_api(), *ours]:
            shutil.copy2(jar, os.path.join(server, "mods"))
        with open(os.path.join(server, "server.properties"), "a", encoding="utf-8") as f:
            f.write("gamemode=creative\n")
        s = base.Server(server, bench.resolve_java21(""))
        c = Client(os.path.join(args.work_dir, "client"), args.launcher, os.path.join(args.ready_server, "libraries"),
                   [] if part in ("server_only", "vanilla") else [fabric_api(), *ours], fabric=part != "vanilla",
                   lang="ko_kr" if part == "korean" else "en_us")
        s.start()
        try:
            s.rc.cmd("forceload add 0 0 15 15")
            s.wait(60, lambda: "passed" in s.rc.cmd("execute if loaded 8 100 8").lower())
            if part == "single":
                s.rc.cmd("fill 0 100 0 9 100 9 stone")
                s.rc.cmd("setworldspawn 5 101 5")
                s.stop()
                shutil.copytree(os.path.join(server, bench.WORLD_NAME), os.path.join(c.folder, "saves", "first"))
            globals()[part](c, s)
            if s.proc.poll() is None:
                s.stop()
        finally:
            if c.proc is not None and c.proc.poll() is None:
                c.proc.kill()
            if s.proc.poll() is None:
                s.kill()
    print(f"{sum(base.RESULTS)} of {len(base.RESULTS)} passed", flush=True)
    sys.exit(0 if all(base.RESULTS) else 1)


if __name__ == "__main__":
    main()
