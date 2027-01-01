"""Tree-Sitter Java AST and dependency-graph static analyzer for BuildPali Minecraft runtime risks."""

from __future__ import annotations

import argparse
import collections
import dataclasses
import hashlib
import json
import os
import re
import subprocess
import sys
import time
import tracemalloc
from pathlib import Path
from typing import Any, Callable, Iterable

import tree_sitter
import tree_sitter_java

JAVA_LANGUAGE = tree_sitter.Language(tree_sitter_java.language())

SEVERITY_ORDER = {"P0": 0, "P1": 1, "P2": 2, "P3": 3}

RULE_META: dict[str, dict[str, str]] = {
    "MC-THREAD-01": {"tier": "fast", "severity": "P0", "confidence": "High", "title": "Blocking wait (.get/.join/.await/Thread.sleep) on server/main/render path"},
    "MC-THREAD-02": {"tier": "fast", "severity": "P1", "confidence": "Medium", "title": "Fire-and-forget CompletableFuture without exception handler"},
    "MC-THREAD-03": {"tier": "fast", "severity": "P1", "confidence": "Medium", "title": "ThreadLocal without .remove() cleanup in class"},
    "MC-THREAD-04": {"tier": "fast", "severity": "P1", "confidence": "Medium", "title": "ExecutorService created without shutdown lifecycle in class"},
    "MC-THREAD-05": {"tier": "fast", "severity": "P1", "confidence": "Medium", "title": "Non-concurrent mutable static collection in server/shared code"},
    "MC-WORLD-01":  {"tier": "fast", "severity": "P1", "confidence": "Medium", "title": "Hardcoded 0..255/256 world Y-height limit"},
    "MC-WORLD-02":  {"tier": "fast", "severity": "P1", "confidence": "High",   "title": "Signed division/modulo by 16 on coordinate (negative coord bug)"},
    "MC-WORLD-03":  {"tier": "fast", "severity": "P0", "confidence": "High",   "title": "BlockPos.Mutable leaked into collection/field/return without toImmutable()"},
    "MC-WORLD-04":  {"tier": "fast", "severity": "P1", "confidence": "Confirmed", "title": "World.getHeight() compared directly against Y coordinate instead of getTopY()"},
    "MC-LIFE-01":   {"tier": "fast", "severity": "P0", "confidence": "High",   "title": "Static field holding Minecraft World/Server/Player/Chunk/Entity reference"},
    "MC-LIFE-02":   {"tier": "fast", "severity": "P1", "confidence": "Medium", "title": "Closeable I/O stream or Files stream allocated outside try-with-resources"},
    "MC-NET-01":    {"tier": "fast", "severity": "P0", "confidence": "Confirmed", "title": "Client-only class imported in server/main source root"},
    "MC-NET-02":    {"tier": "fast", "severity": "P1", "confidence": "High",   "title": "Unbounded PacketByteBuf.readString() without explicit max length"},
    "MC-MIXIN-01":  {"tier": "fast", "severity": "P1", "confidence": "Medium", "title": "Fragile Mixin (@Redirect, ordinal, CAPTURE_FAILHARD, or missing cancellable=true)"},
    "BP-PIPE-02":   {"tier": "fast", "severity": "P0", "confidence": "Confirmed", "title": "PalettedContainer.copy() near section write/swap (1.21.1 resizer corruption)"},
    "BP-PIPE-03":   {"tier": "fast", "severity": "P1", "confidence": "High",   "title": "3D volume/span multiplication in 32-bit int (overflow risk)"},
    "BP-ERR-01":    {"tier": "fast", "severity": "P2", "confidence": "Medium", "title": "Silent empty catch block swallowing exception"},
    "BP-PERF-01":   {"tier": "fast", "severity": "P2", "confidence": "Medium", "title": "Hot-loop Pattern.compile() or 3D-nested new BlockPos() allocation"},
    "BP-ARCH-01":   {"tier": "deep", "severity": "P1", "confidence": "Confirmed", "title": "Package dependency cycle (ADP violation)"},
    "BP-ARCH-02":   {"tier": "deep", "severity": "P0", "confidence": "Confirmed", "title": "Platform/loader type imported in version-independent module (SDP violation)"},
    "BP-DUP-01":    {"tier": "deep", "severity": "P1", "confidence": "Confirmed", "title": "Duplicate fully-qualified class name across modules (split-package shadowing)"},
    "BP-PIPE-01":   {"tier": "deep", "severity": "P1", "confidence": "Medium", "title": "Mask.test() called without MaskBinding.bind() in class or direct callers"},
    "BP-PIPE-04":   {"tier": "deep", "severity": "P1", "confidence": "High",   "title": "Non-identity Map/Set keyed by BuildPali Block in platform code (state-loss risk)"},
    "BP-LIFE-03":   {"tier": "deep", "severity": "P1", "confidence": "Medium", "title": "Per-player static/singleton Map<UUID,...> with put/computeIfAbsent but no remove/clear"},
}

LIFECYCLE_TYPES = {
    "ServerWorld", "World", "ClientWorld", "MinecraftServer",
    "ServerPlayerEntity", "PlayerEntity", "ClientPlayerEntity",
    "WorldChunk", "ProtoChunk", "Chunk", "Entity", "ServerCommandSource",
}
NON_CONCURRENT_COLLECTIONS = {
    "HashMap", "LinkedHashMap", "TreeMap", "ArrayList", "LinkedList",
    "HashSet", "LinkedHashSet", "TreeSet", "ArrayDeque",
}
CLOSEABLE_TYPES = {
    "FileInputStream", "FileOutputStream", "BufferedReader", "BufferedWriter",
    "FileReader", "FileWriter", "ZipInputStream", "ZipOutputStream",
    "GZIPInputStream", "GZIPOutputStream", "DataInputStream", "DataOutputStream",
    "RandomAccessFile", "InputStreamReader", "OutputStreamWriter",
}
CLIENT_ONLY_PREFIXES = ("net.minecraft.client.", "imgui.", "org.lwjgl.")
PLATFORM_LEAK_PREFIXES = (
    "net.minecraft.", "net.fabricmc.", "net.minecraftforge.",
    "com.mojang.", "imgui.", "org.lwjgl.",
)
COORD_NAMES = {
    "x", "y", "z", "bx", "by", "bz", "wx", "wy", "wz", "px", "py", "pz",
    "posX", "posY", "posZ", "blockX", "blockY", "blockZ",
    "minX", "minY", "minZ", "maxX", "maxY", "maxZ", "cx", "cz",
}
Y_NAMES = {"y", "by", "wy", "py", "minY", "maxY", "posY", "blockY", "topY", "bottomY", "startY", "endY", "curY"}
SAFE_GET_RECEIVERS = {
    "Optional", "Map", "List", "Set", "Queue", "Deque", "AtomicReference",
    "AtomicInteger", "AtomicLong", "AtomicBoolean", "ThreadLocal",
    "EditorState", "CurrentMaterial", "EditorStyle", "BuildPaliKeybindingManager",
    "ImInt", "ImFloat", "ImBoolean", "ImString", "ImDouble", "Supplier",
    "Config", "BuildPaliConfig", "Registries", "Registry", "Property",
}


@dataclasses.dataclass(frozen=True)
class Finding:
    rule_id: str
    severity: str
    confidence: str
    file: str
    line: int
    symbol: str
    message: str
    snippet: str
    group_key: str
    status: str = "new"

    def fingerprint(self) -> str:
        raw = f"{self.rule_id}|{self.file}|{self.symbol}|{self.group_key}"
        return hashlib.sha1(raw.encode("utf-8")).hexdigest()[:12]


@dataclasses.dataclass
class ParsedFile:
    rel_path: str
    abs_path: Path
    source: bytes
    lines: list[str]
    tree: tree_sitter.Tree
    package: str
    imports: list[str]
    top_types: list[str]
    module: str
    is_test: bool
    is_client_root: bool


def node_text(node: tree_sitter.Node, src: bytes) -> str:
    return src[node.start_byte:node.end_byte].decode("utf-8", errors="replace")


def iter_nodes(node: tree_sitter.Node) -> Iterable[tree_sitter.Node]:
    stack = [node]
    while stack:
        cur = stack.pop()
        yield cur
        children = cur.children
        for i in range(len(children) - 1, -1, -1):
            stack.append(children[i])


def enclosing_symbol(node: tree_sitter.Node, src: bytes) -> str:
    cls = None
    meth = None
    cur = node
    while cur is not None:
        t = cur.type
        if meth is None and t in ("method_declaration", "constructor_declaration"):
            name_n = cur.child_by_field_name("name")
            if name_n is not None:
                meth = node_text(name_n, src)
        elif cls is None and t in ("class_declaration", "interface_declaration", "enum_declaration", "record_declaration"):
            name_n = cur.child_by_field_name("name")
            if name_n is not None:
                cls = node_text(name_n, src)
        cur = cur.parent
    if cls and meth:
        return f"{cls}.{meth}"
    return cls or meth or "<top>"


def has_ancestor(node: tree_sitter.Node, types: set[str]) -> bool:
    cur = node.parent
    while cur is not None:
        if cur.type in types:
            return True
        cur = cur.parent
    return False


def loop_depth(node: tree_sitter.Node) -> int:
    depth = 0
    cur = node.parent
    while cur is not None:
        if cur.type in ("for_statement", "enhanced_for_statement", "while_statement", "do_statement"):
            depth += 1
        cur = cur.parent
    return depth


def line_snippet(lines: list[str], line_1: int) -> str:
    if 1 <= line_1 <= len(lines):
        return lines[line_1 - 1].strip()[:180]
    return ""


def detect_module(rel_path: str) -> str:
    parts = rel_path.split("/")
    if len(parts) >= 2 and parts[0] in ("core", "gui", "terrain", "3dio", "ai"):
        return f"{parts[0]}/{parts[1]}"
    return parts[0]


def parse_java_file(root: Path, abs_path: Path, parser: tree_sitter.Parser) -> ParsedFile:
    rel = abs_path.relative_to(root).as_posix()
    src = abs_path.read_bytes()
    tree = parser.parse(src)
    text = src.decode("utf-8", errors="replace")
    lines = text.splitlines()
    pkg = ""
    imports: list[str] = []
    top_types: list[str] = []
    for child in tree.root_node.children:
        if child.type == "package_declaration":
            raw = node_text(child, src)
            m = re.search(r"package\s+([\w.]+)\s*;", raw)
            if m:
                pkg = m.group(1)
        elif child.type == "import_declaration":
            raw = node_text(child, src)
            m = re.search(r"import\s+(?:static\s+)?([\w.*]+)\s*;", raw)
            if m:
                imports.append(m.group(1))
        elif child.type in ("class_declaration", "interface_declaration", "enum_declaration", "record_declaration"):
            n = child.child_by_field_name("name")
            if n is not None:
                top_types.append(node_text(n, src))
    is_test = "/src/test/" in rel or "/testing/cases/" in rel or rel.endswith("Test.java") or rel.endswith("Tests.java")
    is_client_root = "/src/client/" in rel or "/client/" in rel
    return ParsedFile(
        rel_path=rel,
        abs_path=abs_path,
        source=src,
        lines=lines,
        tree=tree,
        package=pkg,
        imports=imports,
        top_types=top_types,
        module=detect_module(rel),
        is_test=is_test,
        is_client_root=is_client_root,
    )


def collect_local_types(method_node: tree_sitter.Node, src: bytes) -> dict[str, str]:
    """Collect simple type names for local variables and parameters in a method."""
    types: dict[str, str] = {}
    for n in iter_nodes(method_node):
        if n.type == "local_variable_declaration":
            t_node = n.child_by_field_name("type")
            if t_node is None:
                continue
            t_txt = node_text(t_node, src).split("<")[0].strip().split(".")[-1]
            for c in n.children:
                if c.type == "variable_declarator":
                    name_n = c.child_by_field_name("name")
                    if name_n is not None:
                        types[node_text(name_n, src)] = t_txt
        elif n.type == "formal_parameter":
            t_node = n.child_by_field_name("type")
            name_n = n.child_by_field_name("name")
            if t_node is not None and name_n is not None:
                t_txt = node_text(t_node, src).split("<")[0].strip().split(".")[-1]
                types[node_text(name_n, src)] = t_txt
    return types


def collect_field_types(root: tree_sitter.Node, src: bytes) -> dict[str, str]:
    types: dict[str, str] = {}
    for n in iter_nodes(root):
        if n.type == "field_declaration":
            t_node = n.child_by_field_name("type")
            if t_node is None:
                continue
            t_txt = node_text(t_node, src).split("<")[0].strip().split(".")[-1]
            for c in n.children:
                if c.type == "variable_declarator":
                    name_n = c.child_by_field_name("name")
                    if name_n is not None:
                        types[node_text(name_n, src)] = t_txt
    return types


def check_fast_rules(pf: ParsedFile, enabled: set[str]) -> list[Finding]:
    findings: list[Finding] = []
    if pf.is_test:
        return findings

    src = pf.source
    root = pf.tree.root_node
    field_types = collect_field_types(root, src)

    def emit(rule_id: str, node: tree_sitter.Node, msg: str, group_suffix: str = "",
             severity: str | None = None, confidence: str | None = None) -> None:
        if rule_id not in enabled:
            return
        meta = RULE_META[rule_id]
        line = node.start_point[0] + 1
        sym = enclosing_symbol(node, src)
        findings.append(Finding(
            rule_id=rule_id,
            severity=severity or meta["severity"],
            confidence=confidence or meta["confidence"],
            file=pf.rel_path,
            line=line,
            symbol=sym,
            message=msg,
            snippet=line_snippet(pf.lines, line),
            group_key=f"{rule_id}:{group_suffix or sym}",
        ))

    # --- MC-NET-01: Client-only import in non-client src/main/java ---
    if "MC-NET-01" in enabled and "/src/main/java/" in pf.rel_path and "/client/" not in pf.rel_path:
        for child in root.children:
            if child.type == "import_declaration":
                imp = node_text(child, src)
                for pref in CLIENT_ONLY_PREFIXES:
                    if pref in imp:
                        emit("MC-NET-01", child, f"Client-only import `{pref}*` in server/main source root", group_suffix=pref)

    # Track class-level constructs for MC-THREAD-03 & MC-THREAD-04
    thread_locals: list[tuple[str, tree_sitter.Node]] = []
    executor_creates: list[tree_sitter.Node] = []
    is_mixin_file = b"@Mixin" in src
    is_packet_file = any(k in pf.rel_path for k in ("Payload", "Packet", "/network/")) or b"PacketByteBuf" in src or b"RegistryByteBuf" in src
    has_safe_files = b"SafeFiles.write" in src

    # Pre-scan class-level identifiers (fast byte checks)
    has_tl_remove = b".remove()" in src
    has_exec_shutdown = b".shutdown(" in src or b".shutdownNow(" in src

    # Traverse methods with local type resolution
    method_local_cache: dict[int, dict[str, str]] = {}

    def get_locals_for(node: tree_sitter.Node) -> dict[str, str]:
        cur = node
        while cur is not None and cur.type not in ("method_declaration", "constructor_declaration"):
            cur = cur.parent
        if cur is None:
            return field_types
        key = cur.start_byte
        if key not in method_local_cache:
            merged = dict(field_types)
            merged.update(collect_local_types(cur, src))
            method_local_cache[key] = merged
        return method_local_cache[key]

    for n in iter_nodes(root):
        nt = n.type

        # --- Field declarations: MC-LIFE-01, MC-THREAD-03, MC-THREAD-05 ---
        if nt == "field_declaration":
            ftxt = node_text(n, src)
            mods_n = next((c for c in n.children if c.type == "modifiers"), None)
            mods = node_text(mods_n, src) if mods_n else ""
            t_node = n.child_by_field_name("type")
            t_raw = node_text(t_node, src) if t_node else ""
            t_base = t_raw.split("<")[0].strip().split(".")[-1]
            is_static = "static" in mods.split()
            is_final = "final" in mods.split()

            if "MC-THREAD-03" in enabled and t_base == "ThreadLocal":
                thread_locals.append((ftxt.strip()[:80], n))

            if "MC-LIFE-01" in enabled and is_static:
                if t_base in LIFECYCLE_TYPES and "WeakReference" not in t_raw:
                    emit("MC-LIFE-01", n, f"Static field retains Minecraft lifecycle type `{t_raw}`", group_suffix=f"static:{t_base}")
                elif t_base in ("Map", "ConcurrentHashMap", "HashMap", "Set", "List", "ArrayList", "ConcurrentMap", "Reference", "AtomicReference"):
                    for lt in LIFECYCLE_TYPES:
                        if re.search(rf"\b{lt}\b", t_raw) and "WeakHashMap" not in ftxt and "WeakReference" not in ftxt:
                            emit("MC-LIFE-01", n, f"Static collection/reference retains `{lt}` ({t_raw})", group_suffix=f"static_col:{lt}")
                            break

            if "MC-THREAD-05" in enabled and is_static and not pf.is_client_root and pf.module not in ("gui/common", "gui/mod-fabric-1_21_1"):
                if t_base in NON_CONCURRENT_COLLECTIONS or any(f"new {c}" in ftxt for c in NON_CONCURRENT_COLLECTIONS):
                    immutable_markers = ("Collections.unmodifiable", "Map.of(", "List.of(", "Set.of(", "Collections.synchronized", "EnumMap", "EnumSet", "Arrays.asList")
                    if not (is_final and any(m in ftxt for m in immutable_markers)):
                        # Skip small immutable static initializer maps if final and never mutated? Keep candidate for triage unless unmodifiable.
                        if not any(m in ftxt for m in immutable_markers):
                            emit("MC-THREAD-05", n, f"Static non-concurrent mutable collection `{t_raw}` in shared/server module", group_suffix=f"static_mut:{t_base}")

        # --- Method invocations: MC-THREAD-01, MC-THREAD-02, MC-THREAD-04, MC-WORLD-03, MC-NET-02, BP-PIPE-02, BP-PERF-01 ---
        elif nt == "method_invocation":
            name_n = n.child_by_field_name("name")
            if name_n is None:
                continue
            mname = node_text(name_n, src)
            obj_n = n.child_by_field_name("object")
            obj_txt = node_text(obj_n, src) if obj_n is not None else ""
            args_n = n.child_by_field_name("arguments")
            args_txt = node_text(args_n, src) if args_n is not None else "()"
            call_txt = node_text(n, src)

            # MC-THREAD-01: blocking wait
            if "MC-THREAD-01" in enabled:
                if mname == "sleep" and obj_txt == "Thread":
                    emit("MC-THREAD-01", n, "Thread.sleep() call may block server/render thread", group_suffix="Thread.sleep")
                elif mname in ("get", "join") and obj_n is not None:
                    locals_map = get_locals_for(n)
                    recv_var = obj_txt.split("(")[0].split(".")[-1].strip()
                    recv_type = locals_map.get(recv_var, "")
                    is_future = (
                        "Future" in recv_type
                        or "Future" in obj_txt
                        or "future" in recv_var.lower()
                        or "supplyAsync" in obj_txt
                        or "runAsync" in obj_txt
                        or "submit(" in obj_txt
                        or "getChunkFuture" in obj_txt
                    )
                    if is_future and recv_type not in SAFE_GET_RECEIVERS and obj_txt != "String":
                        sev = "P0" if any(k in pf.rel_path for k in ("Server", "Handler", "Packet", "Mixin", "Command", "WorldAccess", "Scheduler")) else "P1"
                        emit("MC-THREAD-01", n, f"Blocking `{mname}()` on Future `{obj_txt[:60]}` (type `{recv_type or 'inferred'}`)",
                             group_suffix=f"future_{mname}", severity=sev)
                elif mname == "await" and obj_n is not None:
                    locals_map = get_locals_for(n)
                    recv_var = obj_txt.split(".")[-1].strip()
                    recv_type = locals_map.get(recv_var, "")
                    if recv_type in ("CountDownLatch", "CyclicBarrier", "Condition") or "latch" in recv_var.lower():
                        emit("MC-THREAD-01", n, f"Blocking `.await()` on `{obj_txt}`", group_suffix="latch_await", severity="P1")

            # MC-THREAD-02: CompletableFuture without exception handler
            if "MC-THREAD-02" in enabled and mname in ("runAsync", "supplyAsync") and "CompletableFuture" in obj_txt:
                # Walk up chained method_invocations
                top_chain = n
                while top_chain.parent is not None and top_chain.parent.type == "method_invocation":
                    top_chain = top_chain.parent
                if top_chain.parent is not None and top_chain.parent.type == "expression_statement":
                    chain_txt = node_text(top_chain, src)
                    if not any(h in chain_txt for h in (".exceptionally", ".handle(", ".whenComplete(")):
                        emit("MC-THREAD-02", n, f"Discarded `CompletableFuture.{mname}()` without exceptionally/handle/whenComplete",
                             group_suffix=f"cf_{mname}")

            # MC-THREAD-04: Executors.new*
            if "MC-THREAD-04" in enabled and obj_txt == "Executors" and mname.startswith("new"):
                executor_creates.append(n)

            # MC-WORLD-03: BlockPos.Mutable passed into collection/storage without toImmutable
            if "MC-WORLD-03" in enabled and obj_n is not None and mname in ("add", "put", "offer", "push", "enqueue", "addFirst", "addLast"):
                locals_map = get_locals_for(n)
                if args_n is not None:
                    for arg in args_n.children:
                        if arg.type == "identifier":
                            aname = node_text(arg, src)
                            if locals_map.get(aname) == "Mutable":
                                emit("MC-WORLD-03", n, f"`BlockPos.Mutable` variable `{aname}` stored via `{obj_txt}.{mname}()` without `.toImmutable()`",
                                     group_suffix=f"mutable_{mname}")

            # MC-NET-02: Unbounded PacketByteBuf.readString()
            if "MC-NET-02" in enabled and is_packet_file and mname == "readString" and args_txt.replace(" ", "") == "()":
                emit("MC-NET-02", n, "Packet `readString()` called without explicit max length limit", group_suffix="readString_unbounded")

            # BP-PIPE-02: PalettedContainer.copy()
            if "BP-PIPE-02" in enabled and mname == "copy":
                locals_map = get_locals_for(n)
                recv_var = obj_txt.split(".")[-1].strip()
                recv_type = locals_map.get(recv_var, "")
                if "PalettedContainer" in recv_type or "getBlockStateContainer" in obj_txt or "blockStateContainer" in obj_txt:
                    emit("BP-PIPE-02", n, f"`PalettedContainer.copy()` called on `{obj_txt[:60]}` (1.21.1 shared-resizer hazard if mutated/written back)",
                         group_suffix="paletted_copy", confidence="Medium")

            # BP-PERF-01: Pattern.compile inside loop
            if "BP-PERF-01" in enabled and obj_txt == "Pattern" and mname == "compile" and loop_depth(n) >= 1:
                emit("BP-PERF-01", n, "`Pattern.compile()` called inside a loop; hoist to static final Pattern", group_suffix="Pattern.compile_loop")

        # --- Object creations: MC-LIFE-02, MC-THREAD-04, BP-PERF-01 ---
        elif nt == "object_creation_expression":
            t_node = n.child_by_field_name("type")
            if t_node is not None:
                t_name = node_text(t_node, src).split("<")[0].strip().split(".")[-1]
                if "MC-THREAD-04" in enabled and t_name in ("ThreadPoolExecutor", "ScheduledThreadPoolExecutor"):
                    executor_creates.append(n)
                if "MC-LIFE-02" in enabled and t_name in CLOSEABLE_TYPES:
                    if not has_ancestor(n, {"resource_specification", "return_statement", "field_declaration"}):
                        # Exclude DataOutputStream/BufferedOutputStream wrapping SafeFiles.write lambda's managed stream
                        if has_safe_files and t_name in ("DataOutputStream", "BufferedOutputStream", "GZIPOutputStream") and has_ancestor(n, {"lambda_expression"}):
                            pass
                        else:
                            emit("MC-LIFE-02", n, f"`new {t_name}(...)` allocated outside try-with-resources", group_suffix=f"unclosed:{t_name}")
                if "BP-PERF-01" in enabled and t_name == "BlockPos" and loop_depth(n) >= 3:
                    emit("BP-PERF-01", n, "`new BlockPos(...)` allocated inside 3+ nested loops; consider BlockPos.Mutable or packed long",
                         group_suffix="BlockPos_3d_loop")

        # --- Files.list / Files.walk outside try-with-resources ---
        if nt == "method_invocation" and "MC-LIFE-02" in enabled:
            name_n = n.child_by_field_name("name")
            obj_n = n.child_by_field_name("object")
            if name_n is not None and obj_n is not None:
                if node_text(obj_n, src) == "Files" and node_text(name_n, src) in ("list", "walk", "lines", "find"):
                    if not has_ancestor(n, {"resource_specification", "return_statement"}):
                        emit("MC-LIFE-02", n, f"`Files.{node_text(name_n, src)}()` Stream not in try-with-resources (FD leak)",
                             group_suffix=f"Files.{node_text(name_n, src)}")

        # --- Binary expressions: MC-WORLD-01, MC-WORLD-02, BP-PIPE-03 ---
        elif nt == "binary_expression":
            left = n.child_by_field_name("left")
            right = n.child_by_field_name("right")
            op = n.child_by_field_name("operator")
            if left is not None and right is not None and op is not None:
                ltxt = node_text(left, src).strip()
                rtxt = node_text(right, src).strip()
                otxt = node_text(op, src).strip()

                # MC-WORLD-02: signed / 16 or % 16 on coordinates
                if "MC-WORLD-02" in enabled and otxt in ("/", "%") and rtxt == "16":
                    l_id = ltxt.split(".")[-1].replace("()", "")
                    if l_id in COORD_NAMES or l_id in ("getX", "getY", "getZ") or re.search(r"\b(block|pos|min|max|world)[XYZ]\b", ltxt):
                        emit("MC-WORLD-02", n, f"Signed `{ltxt} {otxt} 16` fails for negative coordinates; use `>> 4`, `& 15`, `floorDiv`, or `floorMod`",
                             group_suffix=f"coord_{otxt}_16")

                # MC-WORLD-01: hardcoded 0..255/256 world Y bounds
                if "MC-WORLD-01" in enabled and otxt in ("<", "<=", ">", ">=") and rtxt in ("255", "256"):
                    l_id = ltxt.split(".")[-1].replace("()", "")
                    if l_id in Y_NAMES or l_id == "getY":
                        if not any(k in pf.rel_path.lower() for k in ("color", "theme", "image", "texture", "font", "palette", "png", "thumbnail")):
                            emit("MC-WORLD-01", n, f"Hardcoded Y bound `{ltxt} {otxt} {rtxt}` (MC 1.21.1 Overworld is -64..319)",
                                 group_suffix="hardcoded_y_255")

                # MC-WORLD-04: pos.getY() < world.getHeight() instead of world.getTopY()
                if "MC-WORLD-04" in enabled and otxt in ("<", "<=", ">", ">=") and rtxt.endswith(".getHeight()"):
                    recv = rtxt[:-len(".getHeight()")]
                    if any(w in recv.lower() for w in ("world", "level", "chunk")):
                        l_id = ltxt.split(".")[-1].replace("()", "")
                        if l_id in Y_NAMES or l_id == "getY":
                            emit("MC-WORLD-04", n, f"`{ltxt} {otxt} {rtxt}` compares Y coordinate to total world height instead of `getTopY()` (allows Y>=320 in Overworld -64..319)",
                                 group_suffix="world_getHeight_y")

                # BP-PIPE-03: 3D int volume multiplication a * b * c without long cast
                if "BP-PIPE-03" in enabled and otxt == "*":
                    if left.type == "binary_expression":
                        lop = left.child_by_field_name("operator")
                        if lop is not None and node_text(lop, src).strip() == "*":
                            expr_txt = node_text(n, src)
                            if "(long)" not in expr_txt and "L *" not in expr_txt and "L*" not in expr_txt and "1L" not in expr_txt:
                                if re.search(r"\b(width|sizeX|dx|maxX|lenX)\b", expr_txt, re.I) and re.search(r"\b(height|sizeY|dy|maxY|lenY)\b", expr_txt, re.I) and re.search(r"\b(depth|length|sizeZ|dz|maxZ|lenZ)\b", expr_txt, re.I):
                                    locals_map = get_locals_for(n)
                                    ids_in_expr = re.findall(r"\b([A-Za-z_]\w*)\b", expr_txt)
                                    already_wide = any(locals_map.get(v) in ("long", "double", "float") for v in ids_in_expr)
                                    parent_stmt = n.parent
                                    while parent_stmt is not None and parent_stmt.type not in ("local_variable_declaration", "return_statement", "assignment_expression", "expression_statement"):
                                        parent_stmt = parent_stmt.parent
                                    ptxt = node_text(parent_stmt, src) if parent_stmt else ""
                                    if not already_wide and not re.match(r"^\s*(float|double)\b", ptxt):
                                        emit("BP-PIPE-03", n, f"3D volume multiplication `{expr_txt[:70]}` may overflow 32-bit int before widening to long",
                                             group_suffix="int_volume_overflow")

        # --- MC-MIXIN-01: Fragile Mixin annotations ---
        elif nt == "annotation" and is_mixin_file and "MC-MIXIN-01" in enabled:
            atxt = node_text(n, src)
            aname_n = n.child_by_field_name("name")
            aname = node_text(aname_n, src) if aname_n else ""
            if aname == "Redirect":
                emit("MC-MIXIN-01", n, "`@Redirect` mixin conflicts with other mods hooking the same target", group_suffix="mixin_redirect")
            elif aname == "Inject":
                if "CAPTURE_FAILHARD" in atxt:
                    emit("MC-MIXIN-01", n, "`LocalCapture.CAPTURE_FAILHARD` is brittle across MC/mod updates", group_suffix="mixin_capture_failhard")
                if re.search(r"\bordinal\s*=", atxt):
                    emit("MC-MIXIN-01", n, "`@Inject` relies on fragile `ordinal =` index", group_suffix="mixin_ordinal", severity="P2", confidence="Low")
                # Check if annotated method calls ci.cancel() or cir.setReturnValue() without cancellable = true
                if "cancellable" not in atxt:
                    meth = n.parent
                    while meth is not None and meth.type != "method_declaration":
                        meth = meth.parent
                    if meth is not None:
                        mtxt = node_text(meth, src)
                        if re.search(r"\b(ci|cir)\.(cancel|setReturnValue)\s*\(", mtxt):
                            emit("MC-MIXIN-01", n, "`@Inject` calls `.cancel()`/`.setReturnValue()` without `cancellable = true` (runtime crash!)",
                                 group_suffix="mixin_missing_cancellable", severity="P0", confidence="Confirmed")

        # --- BP-ERR-01: Silent empty catch block ---
        elif nt == "catch_clause" and "BP-ERR-01" in enabled:
            body = n.child_by_field_name("body")
            if body is not None:
                # Only punctuation '{' and '}' with no statements AND no comments inside
                inner = [c for c in body.children if c.type not in ("{", "}")]
                if not inner:
                    emit("BP-ERR-01", n, "Empty catch block silently swallows exception without comment or logging", group_suffix="empty_catch")

    # Emit class-level MC-THREAD-03 / MC-THREAD-04
    if "MC-THREAD-03" in enabled and thread_locals and not has_tl_remove:
        for decl, node in thread_locals:
            emit("MC-THREAD-03", node, f"`ThreadLocal` field has no `.remove()` call in class: `{decl}`", group_suffix="threadlocal_no_remove")

    if "MC-THREAD-04" in enabled and executor_creates and not has_exec_shutdown:
        for node in executor_creates:
            emit("MC-THREAD-04", node, "ExecutorService created without `.shutdown()`/`.shutdownNow()` in class", group_suffix="executor_no_shutdown")

    return findings


def check_deep_rules(parsed_files: list[ParsedFile], enabled: set[str]) -> list[Finding]:
    findings: list[Finding] = []
    prod_files = [pf for pf in parsed_files if not pf.is_test]

    # --- BP-ARCH-02: Platform leakage into api / */logic / gui/common ---
    if "BP-ARCH-02" in enabled:
        for pf in prod_files:
            if pf.module in ("api", "core/logic", "gui/common", "terrain/logic", "3dio/logic", "ai/logic"):
                for child in pf.tree.root_node.children:
                    if child.type == "import_declaration":
                        imp = node_text(child, pf.source)
                        for pref in PLATFORM_LEAK_PREFIXES:
                            if pref in imp:
                                line = child.start_point[0] + 1
                                findings.append(Finding(
                                    rule_id="BP-ARCH-02",
                                    severity="P0",
                                    confidence="Confirmed",
                                    file=pf.rel_path,
                                    line=line,
                                    symbol=pf.top_types[0] if pf.top_types else "<file>",
                                    message=f"Platform-dependent import `{pref}*` in version-independent module `{pf.module}`",
                                    snippet=line_snippet(pf.lines, line),
                                    group_key=f"BP-ARCH-02:{pf.module}:{pref}",
                                ))

    # --- BP-ARCH-01: Package dependency cycles per module (Tarjan SCC) ---
    if "BP-ARCH-01" in enabled:
        by_mod: dict[str, dict[str, set[str]]] = collections.defaultdict(lambda: collections.defaultdict(set))
        pkg_sample_file: dict[tuple[str, str], ParsedFile] = {}
        mod_pkgs: dict[str, set[str]] = collections.defaultdict(set)
        for pf in prod_files:
            if not pf.package:
                continue
            mod_pkgs[pf.module].add(pf.package)
            pkg_sample_file.setdefault((pf.module, pf.package), pf)
        for pf in prod_files:
            if not pf.package:
                continue
            known = mod_pkgs[pf.module]
            for imp in pf.imports:
                target_pkg = imp.rsplit(".", 1)[0] if "." in imp else ""
                if target_pkg in known and target_pkg != pf.package:
                    by_mod[pf.module][pf.package].add(target_pkg)
                elif imp.endswith(".*"):
                    star_pkg = imp[:-2]
                    if star_pkg in known and star_pkg != pf.package:
                        by_mod[pf.module][pf.package].add(star_pkg)
                else:
                    # Static import: pkg.Class.member -> pkg
                    parts = imp.split(".")
                    if len(parts) >= 3:
                        cand = ".".join(parts[:-2])
                        if cand in known and cand != pf.package:
                            by_mod[pf.module][pf.package].add(cand)

        for mod, graph in sorted(by_mod.items()):
            sccs = tarjan_scc(graph)
            for scc in sccs:
                if len(scc) > 1:
                    scc_sorted = sorted(scc)
                    pf0 = pkg_sample_file[(mod, scc_sorted[0])]
                    short_names = [p.replace("dev.buildpali.", "") for p in scc_sorted]
                    findings.append(Finding(
                        rule_id="BP-ARCH-01",
                        severity="P2" if len(scc) <= 3 else "P1",
                        confidence="Confirmed",
                        file=pf0.rel_path,
                        line=1,
                        symbol=mod,
                        message=f"Package cycle ({len(scc)} packages) in `{mod}`: " + " <-> ".join(short_names[:6]) + (" ..." if len(short_names) > 6 else ""),
                        snippet=f"module={mod} scc_size={len(scc)}",
                        group_key=f"BP-ARCH-01:{mod}:{scc_sorted[0]}",
                    ))

    # --- BP-DUP-01: Duplicate FQN across modules ---
    if "BP-DUP-01" in enabled:
        fqn_files: dict[str, list[ParsedFile]] = collections.defaultdict(list)
        for pf in prod_files:
            if not pf.package:
                continue
            for t in pf.top_types:
                fqn_files[f"{pf.package}.{t}"].append(pf)
        for fqn, pfs in sorted(fqn_files.items()):
            if len(pfs) > 1:
                mods = sorted({p.module for p in pfs})
                for p in pfs:
                    findings.append(Finding(
                        rule_id="BP-DUP-01",
                        severity="P1",
                        confidence="Confirmed",
                        file=p.rel_path,
                        line=1,
                        symbol=fqn,
                        message=f"Duplicate class `{fqn}` defined in multiple modules ({', '.join(mods)}) — classpath shadowing hazard",
                        snippet=f"fqn={fqn} count={len(pfs)}",
                        group_key=f"BP-DUP-01:{fqn}",
                    ))

    # --- BP-PIPE-04: Non-identity Map/Set keyed by BuildPali Block in platform modules ---
    if "BP-PIPE-04" in enabled:
        for pf in prod_files:
            if "mod-fabric" not in pf.module and "mod-forge" not in pf.module:
                continue
            has_bp_block = any(imp == "dev.buildpali.api.world.Block" for imp in pf.imports)
            if not has_bp_block:
                continue
            for n in iter_nodes(pf.tree.root_node):
                if n.type in ("field_declaration", "local_variable_declaration"):
                    txt = node_text(n, pf.source)
                    if re.search(r"\b(HashMap|LinkedHashMap|ConcurrentHashMap|HashSet|LinkedHashSet)\s*<\s*Block\b", txt):
                        line = n.start_point[0] + 1
                        sym = enclosing_symbol(n, pf.source)
                        findings.append(Finding(
                            rule_id="BP-PIPE-04",
                            severity="P1",
                            confidence="High",
                            file=pf.rel_path,
                            line=line,
                            symbol=sym,
                            message="Non-identity Map/Set keyed by `Block` in platform module (`FabricBlockImpl.equals` ignores block state properties; use IdentityHashMap or BlockState)",
                            snippet=line_snippet(pf.lines, line),
                            group_key=f"BP-PIPE-04:{pf.rel_path}:{sym}",
                        ))

    # --- BP-PIPE-01: Mask.test() called without MaskBinding.bind() in class or importers ---
    if "BP-PIPE-01" in enabled:
        files_calling_bind: set[str] = set()
        for pf in prod_files:
            text = pf.source.decode("utf-8", errors="replace")
            if "MaskBinding.bind" in text or "bindMask(" in text or "bind(" in text:
                files_calling_bind.add(pf.rel_path)
        for pf in prod_files:
            if "mask" in pf.package.lower():
                continue  # Mask implementations themselves
            text = pf.source.decode("utf-8", errors="replace")
            if "Mask" not in text or "MaskBinding.bind" in text:
                continue
            if not any(imp.endswith(".Mask") or imp.endswith(".mask.*") for imp in pf.imports):
                continue
            for n in iter_nodes(pf.tree.root_node):
                if n.type == "method_invocation":
                    mn = n.child_by_field_name("name")
                    ob = n.child_by_field_name("object")
                    if mn is not None and ob is not None and node_text(mn, pf.source) == "test":
                        otxt = node_text(ob, pf.source)
                        if "mask" in otxt.lower():
                            line = n.start_point[0] + 1
                            sym = enclosing_symbol(n, pf.source)
                            findings.append(Finding(
                                rule_id="BP-PIPE-01",
                                severity="P1",
                                confidence="Medium",
                                file=pf.rel_path,
                                line=line,
                                symbol=sym,
                                message=f"`{otxt}.test(...)` invoked in class without `MaskBinding.bind(...)` (verify caller binds mask to WorldAccess)",
                                snippet=line_snippet(pf.lines, line),
                                group_key=f"BP-PIPE-01:{pf.rel_path}:{sym}",
                            ))
                            break

    # --- BP-LIFE-03: Per-player static Map<UUID,...> without remove/clear ---
    if "BP-LIFE-03" in enabled:
        for pf in prod_files:
            if pf.is_client_root or pf.module.startswith("gui/"):
                continue
            full_txt = pf.source.decode("utf-8", errors="replace")
            for n in iter_nodes(pf.tree.root_node):
                if n.type == "field_declaration":
                    mods_n = next((c for c in n.children if c.type == "modifiers"), None)
                    mods = node_text(mods_n, pf.source) if mods_n else ""
                    if "static" not in mods.split():
                        continue
                    t_node = n.child_by_field_name("type")
                    t_raw = node_text(t_node, pf.source) if t_node else ""
                    if re.search(r"Map\s*<\s*UUID\b", t_raw):
                        for c in n.children:
                            if c.type == "variable_declarator":
                                vn = c.child_by_field_name("name")
                                if vn is None:
                                    continue
                                vname = node_text(vn, pf.source)
                                has_put = bool(re.search(rf"\b{re.escape(vname)}\.(put|computeIfAbsent|putIfAbsent)\s*\(", full_txt))
                                has_rem = bool(re.search(rf"\b{re.escape(vname)}\.(remove|clear|entrySet\(\)\.removeIf|keySet\(\)\.removeIf)\b", full_txt))
                                if has_put and not has_rem:
                                    line = n.start_point[0] + 1
                                    findings.append(Finding(
                                        rule_id="BP-LIFE-03",
                                        severity="P1",
                                        confidence="Medium",
                                        file=pf.rel_path,
                                        line=line,
                                        symbol=f"{pf.top_types[0] if pf.top_types else '?'}.{vname}",
                                        message=f"Static `Map<UUID,...>` `{vname}` inserts entries but never removes/clears them (player disconnect leak)",
                                        snippet=line_snippet(pf.lines, line),
                                        group_key=f"BP-LIFE-03:{pf.rel_path}:{vname}",
                                    ))

    return findings


def tarjan_scc(graph: dict[str, set[str]]) -> list[list[str]]:
    index_counter = [0]
    stack: list[str] = []
    on_stack: set[str] = set()
    index: dict[str, int] = {}
    lowlink: dict[str, int] = {}
    result: list[list[str]] = []

    nodes = set(graph.keys())
    for vs in graph.values():
        nodes.update(vs)

    def strongconnect(v: str) -> None:
        index[v] = lowlink[v] = index_counter[0]
        index_counter[0] += 1
        stack.append(v)
        on_stack.add(v)
        for w in graph.get(v, ()):
            if w not in index:
                strongconnect(w)
                lowlink[v] = min(lowlink[v], lowlink[w])
            elif w in on_stack:
                lowlink[v] = min(lowlink[v], index[w])
        if lowlink[v] == index[v]:
            comp: list[str] = []
            while True:
                w = stack.pop()
                on_stack.remove(w)
                comp.append(w)
                if w == v:
                    break
            result.append(comp)

    sys.setrecursionlimit(max(sys.getrecursionlimit(), len(nodes) + 200))
    for v in sorted(nodes):
        if v not in index:
            strongconnect(v)
    return result


def discover_java_files(root: Path, roots: list[str]) -> list[Path]:
    out: list[Path] = []
    for r in roots:
        p = root / r
        if not p.exists():
            continue
        for dirpath, dirnames, filenames in os.walk(p):
            dirnames[:] = [d for d in dirnames if d not in ("build", ".gradle", "out", "bin", "graphify-out")]
            for fn in filenames:
                if fn.endswith(".java"):
                    out.append(Path(dirpath) / fn)
    out.sort()
    return out


def changed_files_with_reverse_deps(root: Path, base_ref: str, all_files: list[Path]) -> list[Path]:
    proc = subprocess.run(
        ["git", "diff", "--name-only", base_ref],
        cwd=root, capture_output=True, text=True, check=False,
    )
    changed_rel = {line.strip().replace("\\", "/") for line in proc.stdout.splitlines() if line.strip().endswith(".java")}
    # Also include untracked / staged changes
    proc2 = subprocess.run(
        ["git", "status", "--porcelain"],
        cwd=root, capture_output=True, text=True, check=False,
    )
    for line in proc2.stdout.splitlines():
        p = line[3:].strip().replace("\\", "/")
        if p.endswith(".java"):
            changed_rel.add(p)
    if not changed_rel:
        return []

    # Build lightweight reverse dependency map using graphify-out/graph.json if present, else simple class-name import scan
    rev_deps: dict[str, set[str]] = collections.defaultdict(set)
    graph_path = root / "graphify-out" / "graph.json"
    if graph_path.exists():
        try:
            g = json.loads(graph_path.read_text(encoding="utf-8"))
            id_to_file: dict[str, str] = {}
            for node in g.get("nodes", []):
                sf = node.get("source_file", "")
                if sf:
                    id_to_file[node["id"]] = sf.replace("\\", "/")
            for edge in g.get("links", g.get("edges", [])):
                s = id_to_file.get(edge.get("source", ""))
                t = id_to_file.get(edge.get("target", ""))
                if s and t and s != t:
                    rev_deps[t].add(s)
        except Exception:
            pass

    selected_rel = set(changed_rel)
    for rel in list(changed_rel):
        selected_rel.update(rev_deps.get(rel, ()))
    by_rel = {p.relative_to(root).as_posix(): p for p in all_files}
    return sorted([by_rel[r] for r in selected_rel if r in by_rel])


def group_findings(findings: list[Finding]) -> list[dict[str, Any]]:
    buckets: dict[str, list[Finding]] = collections.defaultdict(list)
    for f in findings:
        buckets[f.group_key].append(f)
    groups = []
    for gk, items in buckets.items():
        items.sort(key=lambda x: (SEVERITY_ORDER.get(x.severity, 9), x.file, x.line))
        top = items[0]
        groups.append({
            "group_key": gk,
            "rule_id": top.rule_id,
            "severity": top.severity,
            "confidence": top.confidence,
            "count": len(items),
            "new_count": sum(1 for i in items if i.status == "new"),
            "sample": dataclasses.asdict(top),
            "locations": [{"file": i.file, "line": i.line, "symbol": i.symbol, "status": i.status, "message": i.message} for i in items],
        })
    groups.sort(key=lambda g: (SEVERITY_ORDER.get(g["severity"], 9), g["rule_id"], -g["count"], g["group_key"]))
    return groups


def render_markdown(report: dict[str, Any]) -> str:
    m = report["metrics"]
    counts = report["summary"]["by_severity"]
    lines = [
        "# BuildPali Static Audit Report",
        "",
        f"- **Mode**: `{m['mode']}` · **Tier**: `{m['tier']}` · **Files scanned**: `{m['files_scanned']}` (`{m['prod_files']}` prod, `{m['test_files']}` test)",
        f"- **Elapsed**: `{m['total_ms']:.1f} ms` (parse `{m['parse_ms']:.1f} ms`, fast `{m['fast_ms']:.1f} ms`, deep `{m['deep_ms']:.1f} ms`) · **Peak memory**: `{m['peak_memory_mb']:.2f} MiB`",
        f"- **Findings**: total `{report['summary']['total_findings']}` (new `{report['summary']['new_findings']}`, baseline `{report['summary']['baseline_findings']}`), grouped `{report['summary']['grouped_count']}`",
        f"- **By severity**: P0=`{counts.get('P0', 0)}` · P1=`{counts.get('P1', 0)}` · P2=`{counts.get('P2', 0)}` · P3=`{counts.get('P3', 0)}`",
        "",
        "## Findings by Rule",
        "",
        "| Rule | Severity | Findings | Groups | Description |",
        "|---|---|---:|---:|---|",
    ]
    by_rule = report["summary"]["by_rule"]
    for rid, rinfo in sorted(by_rule.items(), key=lambda kv: (SEVERITY_ORDER.get(RULE_META[kv[0]]["severity"], 9), kv[0])):
        lines.append(f"| `{rid}` | {RULE_META[rid]['severity']} | {rinfo['findings']} | {rinfo['groups']} | {RULE_META[rid]['title']} |")
    lines.append("")
    lines.append("## Grouped Findings")
    lines.append("")
    for g in report["groups"]:
        s = g["sample"]
        lines.append(f"### [{g['severity']} / {g['confidence']}] `{g['rule_id']}` — `{s['symbol']}` ({g['count']}x, new={g['new_count']})")
        lines.append(f"- {s['message']}")
        for loc in g["locations"][:10]:
            lines.append(f"  - `{loc['file']}:{loc['line']}` (`{loc['symbol']}`) [{loc['status']}]")
        if len(g["locations"]) > 10:
            lines.append(f"  - ... and {len(g['locations']) - 10} more")
        lines.append("")
    return "\n".join(lines)


def run_audit(
    root: Path,
    roots: list[str] | None = None,
    mode: str = "full",
    base_ref: str = "HEAD",
    tier: str = "all",
    enable: set[str] | None = None,
    disable: set[str] | None = None,
    baseline_path: Path | None = None,
) -> dict[str, Any]:
    tracemalloc.start()
    t0 = time.perf_counter()

    enabled = set(enable) if enable else set(RULE_META.keys())
    if disable:
        enabled -= disable
    if tier == "fast":
        enabled = {r for r in enabled if RULE_META[r]["tier"] == "fast"}
    elif tier == "deep":
        enabled = {r for r in enabled if RULE_META[r]["tier"] == "deep"}

    scan_roots = roots or ["api", "core", "gui", "terrain", "3dio", "ai"]
    all_files = discover_java_files(root, scan_roots)
    target_files = changed_files_with_reverse_deps(root, base_ref, all_files) if mode == "incremental" else all_files

    parser = tree_sitter.Parser(JAVA_LANGUAGE)
    t_parse0 = time.perf_counter()
    parsed = [parse_java_file(root, p, parser) for p in target_files]
    t_parse1 = time.perf_counter()

    fast_enabled = {r for r in enabled if RULE_META[r]["tier"] == "fast"}
    deep_enabled = {r for r in enabled if RULE_META[r]["tier"] == "deep"}

    t_fast0 = time.perf_counter()
    findings: list[Finding] = []
    if fast_enabled:
        for pf in parsed:
            findings.extend(check_fast_rules(pf, fast_enabled))
    t_fast1 = time.perf_counter()

    t_deep0 = time.perf_counter()
    if deep_enabled:
        findings.extend(check_deep_rules(parsed, deep_enabled))
    t_deep1 = time.perf_counter()

    baseline_fps: set[str] = set()
    if baseline_path and baseline_path.exists():
        bdata = json.loads(baseline_path.read_text(encoding="utf-8"))
        baseline_fps = set(bdata.get("fingerprints", []))

    tagged: list[Finding] = []
    for f in findings:
        st = "existing" if f.fingerprint() in baseline_fps else "new"
        tagged.append(dataclasses.replace(f, status=st))

    tagged.sort(key=lambda x: (SEVERITY_ORDER.get(x.severity, 9), x.rule_id, x.file, x.line))
    groups = group_findings(tagged)

    current_mem, peak_mem = tracemalloc.get_traced_memory()
    tracemalloc.stop()
    t1 = time.perf_counter()

    by_sev: dict[str, int] = collections.Counter(f.severity for f in tagged)
    by_rule: dict[str, dict[str, int]] = {}
    for f in tagged:
        by_rule.setdefault(f.rule_id, {"findings": 0, "groups": 0})["findings"] += 1
    for g in groups:
        by_rule.setdefault(g["rule_id"], {"findings": 0, "groups": 0})["groups"] += 1

    return {
        "metrics": {
            "mode": mode,
            "tier": tier,
            "files_scanned": len(parsed),
            "prod_files": sum(1 for p in parsed if not p.is_test),
            "test_files": sum(1 for p in parsed if p.is_test),
            "parse_ms": (t_parse1 - t_parse0) * 1000.0,
            "fast_ms": (t_fast1 - t_fast0) * 1000.0,
            "deep_ms": (t_deep1 - t_deep0) * 1000.0,
            "total_ms": (t1 - t0) * 1000.0,
            "peak_memory_mb": peak_mem / (1024 * 1024),
        },
        "summary": {
            "total_findings": len(tagged),
            "new_findings": sum(1 for f in tagged if f.status == "new"),
            "baseline_findings": sum(1 for f in tagged if f.status == "existing"),
            "grouped_count": len(groups),
            "by_severity": dict(by_sev),
            "by_rule": by_rule,
        },
        "groups": groups,
        "findings": [dataclasses.asdict(f) | {"fingerprint": f.fingerprint()} for f in tagged],
    }


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description="BuildPali AST & dependency-graph static analyzer")
    ap.add_argument("--root", default=".", help="Repository root path")
    ap.add_argument("--roots", nargs="+", default=["api", "core", "gui", "terrain", "3dio", "ai"])
    ap.add_argument("--mode", choices=["full", "incremental"], default="full")
    ap.add_argument("--base", default="HEAD", help="Git base ref for incremental mode")
    ap.add_argument("--tier", choices=["fast", "deep", "all"], default="all")
    ap.add_argument("--enable", help="Comma-separated rule IDs to enable")
    ap.add_argument("--disable", help="Comma-separated rule IDs to disable")
    ap.add_argument("--baseline", help="Baseline JSON path for separating existing vs new findings")
    ap.add_argument("--write-baseline", help="Write current finding fingerprints to baseline JSON")
    ap.add_argument("--json", dest="json_out", help="Write full JSON report to path")
    ap.add_argument("--md", dest="md_out", help="Write Markdown summary report to path")
    ap.add_argument("--list-rules", action="store_true", help="List available rules and exit")
    ap.add_argument("--fail-on-new", choices=["P0", "P1", "P2", "P3"], help="Exit non-zero if new findings at or above severity")
    args = ap.parse_args(argv)

    if args.list_rules:
        for rid, meta in sorted(RULE_META.items()):
            print(f"{rid:14s} [{meta['tier']:4s}] {meta['severity']} ({meta['confidence']:9s}) - {meta['title']}")
        return 0

    enable = {r.strip() for r in args.enable.split(",") if r.strip()} if args.enable else None
    disable = {r.strip() for r in args.disable.split(",") if r.strip()} if args.disable else None
    report = run_audit(
        root=Path(args.root).resolve(),
        roots=args.roots,
        mode=args.mode,
        base_ref=args.base,
        tier=args.tier,
        enable=enable,
        disable=disable,
        baseline_path=Path(args.baseline) if args.baseline else None,
    )

    if args.write_baseline:
        fps = sorted({f["fingerprint"] for f in report["findings"]})
        Path(args.write_baseline).write_text(json.dumps({"fingerprints": fps}, indent=2), encoding="utf-8")
    if args.json_out:
        Path(args.json_out).parent.mkdir(parents=True, exist_ok=True)
        Path(args.json_out).write_text(json.dumps(report, indent=2), encoding="utf-8")
    if args.md_out:
        Path(args.md_out).parent.mkdir(parents=True, exist_ok=True)
        Path(args.md_out).write_text(render_markdown(report), encoding="utf-8")

    m = report["metrics"]
    s = report["summary"]
    print(
        f"bp_audit ({m['mode']}/{m['tier']}): scanned {m['files_scanned']} files ({m['prod_files']} prod) "
        f"in {m['total_ms']:.1f} ms (peak {m['peak_memory_mb']:.2f} MiB) -> "
        f"{s['total_findings']} findings ({s['new_findings']} new, {s['grouped_count']} groups) "
        f"P0={s['by_severity'].get('P0', 0)} P1={s['by_severity'].get('P1', 0)} "
        f"P2={s['by_severity'].get('P2', 0)} P3={s['by_severity'].get('P3', 0)}"
    )

    if args.fail_on_new:
        thresh = SEVERITY_ORDER[args.fail_on_new]
        bad = [f for f in report["findings"] if f["status"] == "new" and SEVERITY_ORDER[f["severity"]] <= thresh]
        if bad:
            return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
