#!/usr/bin/env python3
"""Audit Minecraft lang files (en_us/ko_kr), Text.translatable format bugs, and legacy GuiText usage."""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

SKIP_PARTS = {"build", ".gradle", ".claude", ".git", "graphify-out", "datasets", "run"}
SPEC_RE = re.compile(r"%(?:\d+\$)?[#,+0-]*(?:\d+)?(?:\.\d+)?[dfsxX]")
NON_VANILLA_SPEC_RE = re.compile(r"%(?:\d+\$)?[#,+0-]*(?:\d+)?(?:\.\d+)?[dfxX]")
TRANSLATABLE_CALL_RE = re.compile(r'Text\.translatable\(\s*"([^"]+)"')
KEY_CALL_RE = re.compile(
    r'(?:Text\.translatable|GuiText\.tr|GuiText\.label|BuildPaliCoreFabricMod\.msg|\.msg)\(\s*"([a-z][a-z0-9_]*(?:\.[a-z0-9_]+)+)"\s*(?:,|\))'
)
STRING_LITERAL_RE = re.compile(r'"([a-zA-Z0-9_.-]+)"')
DYNAMIC_PREFIX_RE = re.compile(r'"([a-z][a-z0-9_]*(?:\.[a-z0-9_]+)*\.?)"\s*\+')
HARDCODED_UI_RE = re.compile(r'(?:Text\.literal|showToast|sendMessage|sendError)\(\s*"([^"]+)"')
HARDCODED_PROSE_RE = re.compile(r'(?:[A-Za-z]{2,}\s+[A-Za-z]{2,}|[가-힣]{1,})')
KEY_NAMESPACE_PREFIXES = ("gui.", "msg.", "help.", "ai.", "actionbar.", "alias.", "schem.", "terrain.", "key.buildpali.", "category.buildpali.")
VANILLA_GUI_KEYS = {"gui.done", "gui.cancel", "gui.back", "gui.yes", "gui.no", "gui.ok", "gui.toTitle", "gui.proceed"}
TECH_ACRONYMS = {
    "AI", "NBT", "3D", "2D", "FPS", "TPS", "URL", "API", "RGB", "HEX", "UUID", "JSON", "PNG", "OBJ", "STL", "GLTF",
    "OK", "ON", "OFF", "SUIT", "IDE", "UI", "MCP", "LLM", "ETA", "CoT", "LOCAL", "CLOUD", "T", "md", "bp",
}
PROPER_NOUNS = {
    "BuildPali", "OpenAI", "Claude", "Gemini", "Blender", "WorldEdit", "Axiom", "VS", "Code",
    "Pos1", "Pos2", "LaTeX", "WebSocket", "VLM", "Minecraft", "Fabric", "Java", "GitHub",
}
CLI_SYNTAX_TOKENS = {
    "chat", "agent", "approve", "reject", "history", "reset", "status", "reload", "config", "plan",
    "start", "refine", "finalize", "execute", "next", "large", "feedback", "auto", "strategy",
    "weights", "preset", "compare", "circuit", "module", "list", "info", "run", "pipeline", "define",
    "prompts", "show",
}
APPROVED_DYNAMIC_PREFIXES = (
    "help.cmd.", "help.category.", "help.syntax.",
    "msg.brush.smask", "msg.brush.transform", "msg.util.gsmask", "msg.util.gtransform",
    "msg.gen.", "msg.sys.tip.", "msg.perf.", "msg.compass.dir.", "msg.entity.filter.", "msg.history.",
    "gui.ai.provider_short.opt", "gui.settings.ai.model.opt", "gui.palette_replace.by_",
    "gui.picker.", "gui.feature.", "gui.palette_preset.", "gui.panel.", "gui.biome.", "gui.structure.",
    "gui.brush.", "gui.shape.", "gui.sel.", "gui.keymap.", "gui.settings.", "gui.tools.", "gui.dropdown.",
    "gui.candidate.", "gui.terrain.mesh.", "gui.ai.style.", "gui.maze.", "gui.palette.kw.",
)
GLOSSARY_BANNED_KO = (
    "히스토리", "회로도", "홀로그램", "물체", "그러데이션",
    "속성 검사기", "속성 편집기", "라이브러리 & 월드", "채팅+에이전트", "AI 코파일럿", "3D 입출력",
)


def extract_specs(pattern: str, regex: re.Pattern[str]) -> list[str]:
    stripped = pattern.replace("%%", "")
    return [re.sub(r"^%\d+\$", "%", m) for m in regex.findall(stripped)]


def is_skipped(path: Path) -> bool:
    return any(part in SKIP_PARTS for part in path.parts)


def load_lang_pairs(repo_root: Path, module_filter: str | None) -> list[dict]:
    pairs = []
    for en_file in sorted(repo_root.rglob("en_us.json")):
        if is_skipped(en_file):
            continue
        rel = en_file.relative_to(repo_root).as_posix()
        mod = rel.split("/")[0]
        if module_filter and mod != module_filter:
            continue
        ko_file = en_file.with_name("ko_kr.json")
        en_data = json.loads(en_file.read_text(encoding="utf-8"))
        ko_data = json.loads(ko_file.read_text(encoding="utf-8")) if ko_file.is_file() else {}

        en_keys = set(en_data)
        ko_keys = set(ko_data)
        missing_ko = sorted(en_keys - ko_keys)
        extra_ko = sorted(ko_keys - en_keys)
        empty_en = sorted(k for k, v in en_data.items() if not isinstance(v, str) or not v.strip())
        empty_ko = sorted(k for k, v in ko_data.items() if not isinstance(v, str) or not v.strip())

        fmt_mismatches = []
        for k in sorted(en_keys & ko_keys):
            s_en = extract_specs(str(en_data[k]), SPEC_RE)
            s_ko = extract_specs(str(ko_data[k]), SPEC_RE)
            if sorted(s_en) != sorted(s_ko):
                fmt_mismatches.append({"key": k, "en": s_en, "ko": s_ko})

        pairs.append({
            "module": mod,
            "enFile": rel,
            "koFile": ko_file.relative_to(repo_root).as_posix() if ko_file.is_file() else None,
            "enCount": len(en_data),
            "koCount": len(ko_data),
            "missingInKo": missing_ko,
            "extraInKo": extra_ko,
            "emptyEn": empty_en,
            "emptyKo": empty_ko,
            "formatMismatches": fmt_mismatches,
            "allPatterns": {**en_data, **ko_data},
            "enData": en_data,
            "koData": ko_data,
        })
    return pairs


def scan_java_sources(
    repo_root: Path,
    key_patterns: dict[str, str],
    en_all: dict[str, str],
    module_filter: str | None,
) -> dict:
    legacy_i18n_refs = []
    vanilla_fmt_risks = []
    unicode_risk_keys = 0
    referenced_keys: set[str] = set()
    dynamic_prefixes: set[str] = set()
    unapproved_dynamic_sites: list[dict] = []
    hardcoded_ui_literals: list[dict] = []
    missing_key_calls: list[dict] = []

    for java_file in sorted(repo_root.rglob("*.java")):
        if is_skipped(java_file):
            continue
        rel = java_file.relative_to(repo_root).as_posix()
        mod = rel.split("/")[0]
        if module_filter and mod != module_filter:
            continue
        if "/src/test/" in rel or "/util/testing/" in rel:
            continue

        text = java_file.read_text(encoding="utf-8", errors="replace")
        if "client.i18n.GuiText" in text:
            legacy_i18n_refs.append(rel)

        for idx, line in enumerate(text.splitlines(), start=1):
            for m in DYNAMIC_PREFIX_RE.finditer(line):
                pref = m.group(1)
                if pref.startswith(KEY_NAMESPACE_PREFIXES):
                    dynamic_prefixes.add(pref)
                    if not pref.startswith(APPROVED_DYNAMIC_PREFIXES):
                        unapproved_dynamic_sites.append({"file": rel, "line": idx, "prefix": pref})
            for m in HARDCODED_UI_RE.finditer(line):
                val = m.group(1)
                clean = re.sub(r"§.", "", val).strip()
                if clean.startswith(("/", "http", "[trace]", "[Visual Critique:")):
                    continue
                if HARDCODED_PROSE_RE.search(clean):
                    hardcoded_ui_literals.append({"file": rel, "line": idx, "value": val})
        for m in STRING_LITERAL_RE.finditer(text):
            lit = m.group(1)
            if lit in en_all or lit.startswith(KEY_NAMESPACE_PREFIXES):
                referenced_keys.add(lit)
            if "|" in lit:
                head = lit.split("|", 1)[0]
                if head in en_all:
                    referenced_keys.add(head)

        for idx, line in enumerate(text.splitlines(), start=1):
            for m in TRANSLATABLE_CALL_RE.finditer(line):
                key = m.group(1)
                pat = key_patterns.get(key)
                if pat and extract_specs(str(pat), NON_VANILLA_SPEC_RE):
                    vanilla_fmt_risks.append({
                        "file": rel,
                        "line": idx,
                        "key": key,
                        "pattern": pat,
                    })
            for m in KEY_CALL_RE.finditer(line):
                key = m.group(1)
                if key.startswith(KEY_NAMESPACE_PREFIXES) and key not in VANILLA_GUI_KEYS and key not in en_all:
                    missing_key_calls.append({"file": rel, "line": idx, "key": key})

    for pat in key_patterns.values():
        if any(ord(ch) >= 0x0250 for ch in str(pat)):
            unicode_risk_keys += 1

    return {
        "legacyI18nGuiTextRefs": legacy_i18n_refs,
        "vanillaTranslatableFormatRisks": vanilla_fmt_risks,
        "unicodeGlyphStrings": unicode_risk_keys,
        "referencedKeys": referenced_keys,
        "dynamicPrefixes": sorted(dynamic_prefixes),
        "unapprovedDynamicSites": unapproved_dynamic_sites,
        "hardcodedUiLiterals": hardcoded_ui_literals,
        "missingKeyCalls": missing_key_calls,
    }


def analyze_wiring(pairs: list[dict], java_findings: dict) -> dict:
    referenced = java_findings.pop("referencedKeys")
    prefixes = tuple(java_findings.pop("dynamicPrefixes"))
    unapproved_dynamic_sites = java_findings.pop("unapprovedDynamicSites")
    missing_calls = java_findings.pop("missingKeyCalls")

    unused_by_module: dict[str, list[str]] = {}
    self_echo_keys: list[dict] = []
    untranslated_ko: list[dict] = []
    glossary_violations: list[dict] = []
    en_value_to_keys: dict[str, list[str]] = {}

    for p in pairs:
        mod = p["module"]
        en_data: dict[str, str] = p.pop("enData")
        ko_data: dict[str, str] = p.pop("koData")
        unused: list[str] = []

        for k, v_ko in sorted(ko_data.items()):
            if k.startswith("gui.palette.kw.") or not isinstance(v_ko, str):
                continue
            hit = [w for w in GLOSSARY_BANNED_KO if w in v_ko]
            if hit:
                glossary_violations.append({"module": mod, "key": k, "terms": hit, "value": v_ko})

        for k, v_en in sorted(en_data.items()):
            s_en = str(v_en).strip()
            s_ko = str(ko_data.get(k, "")).strip()

            if k not in referenced and not (prefixes and k.startswith(prefixes)):
                if not k.startswith(("modmenu.", "pack.", "gamerule.", "_")):
                    unused.append(k)

            if s_en == k or s_en in ("", "...", "…"):
                self_echo_keys.append({"module": mod, "key": k, "value": s_en})

            if s_ko and s_en == s_ko and re.search(r"[A-Za-z]{4,}", s_en):
                tokens = set(re.findall(r"[A-Za-z0-9]+", s_en))
                allowed = TECH_ACRONYMS | PROPER_NOUNS | CLI_SYNTAX_TOKENS
                if not tokens.issubset(allowed) and not s_en.startswith(("http", "/", "mc", "buildpali")) and "https://" not in s_en:
                    untranslated_ko.append({"module": mod, "key": k, "value": s_en})

            if len(s_en) >= 3:
                en_value_to_keys.setdefault(s_en, []).append(f"{mod}:{k}")

        unused_by_module[mod] = unused

    duplicate_en_groups = [
        {"value": val, "keys": keys}
        for idx, (val, keys) in enumerate(sorted(en_value_to_keys.items(), key=lambda kv: -len(kv[1])))
        if len(keys) >= 3
    ]

    return {
        "missingKeyCalls": missing_calls,
        "unusedKeysByModule": unused_by_module,
        "dynamicPrefixCount": len(prefixes),
        "unapprovedDynamicSites": unapproved_dynamic_sites,
        "selfEchoOrBlank": self_echo_keys,
        "untranslatedKo": untranslated_ko,
        "duplicateEnGroups": duplicate_en_groups,
        "glossaryViolations": glossary_violations,
    }


def run_audit(repo_root: Path, module_filter: str | None = None) -> dict:
    pairs = load_lang_pairs(repo_root, module_filter)
    merged_patterns = {}
    en_all = {}
    for p in pairs:
        merged_patterns.update(p.pop("allPatterns"))
        en_all.update(p["enData"])
    java_findings = scan_java_sources(repo_root, merged_patterns, en_all, module_filter)
    wiring = analyze_wiring(pairs, java_findings)
    return {"langPairs": pairs, "java": java_findings, "wiring": wiring}


def print_markdown(report: dict) -> None:
    print("# Minecraft i18n & Text Rendering Audit")
    print()
    print("## 1. Language Parity (`en_us.json` vs `ko_kr.json`)")
    for p in report["langPairs"]:
        issues = len(p["missingInKo"]) + len(p["extraInKo"]) + len(p["formatMismatches"])
        status = "PASS" if issues == 0 else f"WARN ({issues} issues)"
        print(
            f"- `{p['module']}`: **{status}** · en={p['enCount']}, ko={p['koCount']}, "
            f"missing_ko={len(p['missingInKo'])}, extra_ko={len(p['extraInKo'])}, fmt_mismatch={len(p['formatMismatches'])}"
        )
        for k in p["missingInKo"][:5]:
            print(f"  - missing in ko_kr: `{k}`")
        for m in p["formatMismatches"][:5]:
            print(f"  - placeholder mismatch `{m['key']}`: en={m['en']} vs ko={m['ko']}")
    print()

    j = report["java"]
    print("## 2. Java Formatting & Legacy `GuiText` Check")
    print(f"- Legacy `client.i18n.GuiText` refs: {len(j['legacyI18nGuiTextRefs'])}")
    for f in j["legacyI18nGuiTextRefs"]:
        print(f"  - `{f}`")
    print(f"- `Text.translatable(...)` on non-`%s` format keys (`%d`/`%,d`/`%.1f`): {len(j['vanillaTranslatableFormatRisks'])}")
    for r in j["vanillaTranslatableFormatRisks"][:15]:
        print(f"  - `{r['file']}:{r['line']}` -> `{r['key']}` (`{r['pattern']}`)")
    print(f"- Lang values requiring `needsUnicodeFont` (>= U+0250): {j['unicodeGlyphStrings']}")

    w = report.get("wiring", {})
    print()
    print("## 3. Code-to-Lang Wiring & Redundancy Check")
    print(f"- Missing/broken key calls in Java (not in `en_us.json`): **{len(w.get('missingKeyCalls', []))}**")
    for mc in w.get("missingKeyCalls", [])[:15]:
        print(f"  - `{mc['file']}:{mc['line']}` -> `{mc['key']}`")
    print(f"- Dynamic prefix patterns detected: {w.get('dynamicPrefixCount', 0)}")
    print(f"- Unapproved dynamic key concatenations: **{len(w.get('unapprovedDynamicSites', []))}**")
    for site in w.get("unapprovedDynamicSites", [])[:15]:
        print(f"  - `{site['file']}:{site['line']}` -> `{site['prefix']}`")
    hardcoded = report["java"].get("hardcodedUiLiterals", [])
    print(f"- Hardcoded UI/chat prose literals: **{len(hardcoded)}**")
    for h in hardcoded[:15]:
        print(f"  - `{h['file']}:{h['line']}` -> `{h['value']}`")
    for mod, keys in w.get("unusedKeysByModule", {}).items():
        print(f"- Potentially unused/orphan keys in `{mod}`: **{len(keys)}**")
        for k in keys[:10]:
            print(f"  - `{k}`")
    print(f"- Self-echo / blank-punctuation values: {len(w.get('selfEchoOrBlank', []))}")
    for s in w.get("selfEchoOrBlank", [])[:10]:
        print(f"  - `{s['module']}:{s['key']}` = `{s['value']}`")
    print(f"- Untranslated `ko_kr` values (identical to `en_us`): {len(w.get('untranslatedKo', []))}")
    for u in w.get("untranslatedKo", [])[:10]:
        print(f"  - `{u['module']}:{u['key']}` = `{u['value']}`")
    print(f"- Duplicate English values (>= 3 keys sharing identical text): {len(w.get('duplicateEnGroups', []))}")
    for g in w.get("duplicateEnGroups", [])[:8]:
        print(f"  - `{g['value']}` -> {g['keys'][:5]}")
    glossary_hits = w.get("glossaryViolations", [])
    print(f"- Glossary banned-term hits (§9.9): **{len(glossary_hits)}**")
    for gv in glossary_hits[:15]:
        print(f"  - `{gv['module']}:{gv['key']}` ({', '.join(gv['terms'])}) = `{gv['value']}`")


def main() -> int:
    parser = argparse.ArgumentParser(description="Audit BuildPali Minecraft lang parity and Text.translatable safety.")
    parser.add_argument("--root", default=".", help="Repository root directory")
    parser.add_argument("--module", default=None, help="Filter by top-level module (gui, core, ai, 3dio, terrain)")
    parser.add_argument("--json", action="store_true", help="Emit JSON output")
    parser.add_argument("--strict-glossary", action="store_true", help="Exit non-zero if any §9.9 banned term is found")
    args = parser.parse_args()

    report = run_audit(Path(args.root).resolve(), args.module)
    if args.json:
        print(json.dumps(report, ensure_ascii=False, indent=2))
    else:
        print_markdown(report)
    if args.strict_glossary and report.get("wiring", {}).get("glossaryViolations"):
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
