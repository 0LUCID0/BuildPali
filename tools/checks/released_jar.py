"""Runs the built release jars without the dev environment: a clean server and a real game client in folders of their own, a first edit and its undo typed in the chat.

Parts:
- Client: the installed launcher's game files started offline with our own game folder, and keys sent to its window only
- single: the mods in a single-player world
- both, client_only, server_only: client and server with and without the mods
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

bench = base.bench
USER32 = ctypes.WinDLL("user32")
KEYS = {"t": (0x54, 0x14), "enter": (0x0D, 0x1C), "esc": (0x1B, 0x01), "f2": (0x71, 0x3C)}   # virtual key, scan code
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


def class_path(launcher, loader_libraries):
    paths, missing = [], []
    for meta in ("net.minecraft/1.21.1.json", "org.lwjgl3/3.3.3.json", "net.fabricmc.intermediary/1.21.1.json"):
        with open(os.path.join(launcher, "meta", meta), encoding="utf-8") as f:
            for lib in json.load(f)["libraries"]:
                name = lib["name"]
                if re.search("linux|macos|osx|arm64|x86:|java-objc", name):
                    continue
                found = library(os.path.join(launcher, "libraries"), name)
                paths += found
                if not found:
                    missing.append(name)
    for part in ("fabric-loader", "sponge-mixin", "asm*"):
        paths += glob.glob(os.path.join(loader_libraries, "**", part, "*", "*.jar"), recursive=True)
    paths += glob.glob(os.path.join(launcher, "libraries", "com", "mojang", "minecraft", "1.21.1", "minecraft-1.21.1-client.jar"))
    if missing:
        print(f"     not in the launcher's libraries: {missing}", flush=True)
    return list(dict.fromkeys(paths))


class Client:
    def __init__(self, folder, launcher, loader_libraries, mods):
        shutil.rmtree(folder, ignore_errors=True)
        os.makedirs(os.path.join(folder, "mods"))
        for jar in mods:
            shutil.copy2(jar, os.path.join(folder, "mods"))
        with open(os.path.join(folder, "options.txt"), "w", encoding="utf-8") as f:
            f.write("version:3955\n" + "".join(f"{k}:{v}\n" for k, v in OPTIONS.items()))
        self.folder, self.launcher = folder, launcher
        self.paths = class_path(launcher, loader_libraries)
        self.proc = self.out = None

    def start(self, *quick_play):
        self.out = open(os.path.join(self.folder, "console.log"), "w", encoding="utf-8", errors="replace")
        self.proc = subprocess.Popen([
            bench.resolve_java21(""), "-Xmx3g", "-cp", os.pathsep.join(self.paths), "net.fabricmc.loader.impl.launch.knot.KnotClient",
            "--username", "Tester", "--version", "1.21.1", "--gameDir", self.folder, "--assetsDir", os.path.join(self.launcher, "assets"),
            "--assetIndex", "17", "--uuid", "00000000000030008000000000000001", "--accessToken", "0", "--userType", "legacy", *quick_play,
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

    def chat(self, line, seconds=2.0):
        """Types {@code line} into the chat as a person would; what the log got since."""
        before = len(self.text())
        self.key("t")
        for c in line:
            USER32.PostMessageW(self.window(), 0x0102, ord(c), 1)
            time.sleep(0.01)
        time.sleep(0.3)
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


def told(log):
    return " | ".join(re.findall(r"\[CHAT\] (.*)", log))[-400:]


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


def join(c, s):
    s.rc.cmd("defaultgamemode creative")
    s.rc.cmd("fill 0 100 0 9 100 9 stone")
    c.start("--quickPlayMultiplayer", f"127.0.0.1:{bench.SERVER_PORT}")
    there = s.wait(240, lambda: "Tester" in s.rc.cmd("list"))
    time.sleep(8)
    print("     " + s.rc.cmd("op Tester").strip() + " " + s.rc.cmd("gamemode creative Tester").strip(), flush=True)
    s.rc.cmd("execute in overworld run tp Tester 5 105 5")
    time.sleep(1)
    return there


def on_server(c, s, name):
    there = join(c, s)
    said, done = edit_and_undo(c, name)
    edited = there and s.has((9, 100, 9), "gold_block")
    check(f"{name}.first_edit", edited, told(said) + " | " + told(done))
    undone = c.chat("/bp history undo", 4)
    check(f"{name}.undo", edited and s.has((9, 100, 9), "stone"), told(undone))
    mixed = c.chat("/bp edit set 50%gold_block,50%diamond_block", 4)   # no argument of the game's own takes this unquoted but one
    both = s.has((9, 100, 9), "gold_block") or s.has((9, 100, 9), "diamond_block")
    check(f"{name}.a_mixed_pattern", both, told(mixed))
    still = "Tester" in s.rc.cmd("list")
    log = c.text()
    check(f"{name}.stays_connected_without_errors", still and c.stop() == 0 and not bad_lines(log) and not bad_lines(s.text()),
          bad_lines(log) + bad_lines(s.text()))


def both(c, s):
    on_server(c, s, "both")


def server_only(c, s):
    on_server(c, s, "server_only")


def client_only(c, s):
    there = join(c, s)
    done = c.chat("/bp selection pos1 0 100 0") + c.chat("/bp edit set gold_block")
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
    p.add_argument("--only", default="both,server_only,client_only,single")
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
                   [] if part == "server_only" else [fabric_api(), *ours])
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
