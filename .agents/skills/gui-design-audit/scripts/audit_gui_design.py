#!/usr/bin/env python3
"""Static design-system, WCAG contrast, and dual-architecture audit for BuildPali's `gui` module."""

from __future__ import annotations

import argparse
import json
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

GUI_ROOT = Path("gui")
CLIENT_REL = Path("gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client")
EDITOR_STYLE_PATH = CLIENT_REL / "ui/EditorStyle.java"

COLOR_REGISTRY_ALLOWLIST = {
    "EditorStyle.java",
    "EditorFixedColors.java",
    "UIThemeManager.java",
}

ARGB_HEX_RE = re.compile(r"\b0x[0-9A-Fa-f]{8}\b")


def srgb_channel(byte_val: int) -> float:
    c = byte_val / 255.0
    return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4


def relative_luminance(argb: int) -> float:
    r = (argb >> 16) & 0xFF
    g = (argb >> 8) & 0xFF
    b = argb & 0xFF
    return 0.2126 * srgb_channel(r) + 0.7152 * srgb_channel(g) + 0.0722 * srgb_channel(b)


def alpha_blend(fg_argb: int, bg_argb: int) -> int:
    a = ((fg_argb >> 24) & 0xFF) / 255.0
    if a >= 0.999:
        return fg_argb
    r = round(((fg_argb >> 16) & 0xFF) * a + ((bg_argb >> 16) & 0xFF) * (1 - a))
    g = round(((fg_argb >> 8) & 0xFF) * a + ((bg_argb >> 8) & 0xFF) * (1 - a))
    b = round((fg_argb & 0xFF) * a + (bg_argb & 0xFF) * (1 - a))
    return (0xFF << 24) | (r << 16) | (g << 8) | b


def contrast_ratio(fg_argb: int, bg_argb: int) -> float:
    bg_opaque = 0xFF000000 | (bg_argb & 0x00FFFFFF)
    fg_comp = alpha_blend(fg_argb, bg_opaque)
    l1 = relative_luminance(fg_comp)
    l2 = relative_luminance(bg_opaque)
    lighter, darker = max(l1, l2), min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)


def parse_editor_style_presets(repo_root: Path) -> dict:
    style_file = repo_root / EDITOR_STYLE_PATH
    if not style_file.is_file():
        return {"error": f"Missing {EDITOR_STYLE_PATH}"}

    text = style_file.read_text(encoding="utf-8", errors="replace")
    token_block = re.search(r"public enum Token\s*\{(.*?);", text, re.S)
    tokens = re.findall(r"\b([A-Z0-9_]+)\s*\(", token_block.group(1)) if token_block else []

    keys_match = re.search(r"PRESET_KEYS\s*=\s*\{([^}]+)\}", text)
    preset_keys = re.findall(r'"([^"]+)"', keys_match.group(1)) if keys_match else []

    presets_block = re.search(r"PRESETS\s*=\s*\{(.*?)\n\s*\};", text, re.S)
    row_blocks = re.findall(r"\{([0-9A-Fa-fxX,\s]+)\}", presets_block.group(1)) if presets_block else []

    results = []
    pairs = [
        ("TEXT", "WINDOW_BG", 4.5, "AA text"),
        ("TEXT", "SECTION_BG", 4.5, "AA text"),
        ("TEXT", "BUTTON", 4.5, "AA text"),
        ("TEXT", "PANEL_HEADER_BG", 4.5, "AA text"),
        ("TEXT_MUTED", "WINDOW_BG", 3.0, "AA muted/UI"),
        ("TEXT_MUTED", "SECTION_BG", 3.0, "AA muted/UI"),
        ("TEXT_MUTED", "BUTTON", 3.0, "AA muted/UI"),
        ("ACCENT", "WINDOW_BG", 3.0, "AA UI accent"),
        ("ACCENT", "SECTION_BG", 3.0, "AA UI accent"),
    ]

    for idx, row in enumerate(row_blocks):
        vals = [int(x, 16) for x in ARGB_HEX_RE.findall(row)]
        if len(vals) != len(tokens):
            continue
        pname = preset_keys[idx] if idx < len(preset_keys) else f"preset_{idx}"
        tok_map = dict(zip(tokens, vals))
        checks = []
        failures = []
        for fg_tok, bg_tok, min_ratio, kind in pairs:
            ratio = contrast_ratio(tok_map[fg_tok], tok_map[bg_tok])
            ok = ratio >= min_ratio
            entry = {
                "pair": f"{fg_tok} on {bg_tok}",
                "ratio": round(ratio, 2),
                "min": min_ratio,
                "kind": kind,
                "pass": ok,
            }
            checks.append(entry)
            if not ok:
                failures.append(entry)
        results.append({
            "preset": pname,
            "checks": checks,
            "failures": failures,
        })

    return {"tokens": len(tokens), "presets": results}


def is_test_or_harness(rel_posix: str) -> bool:
    return "/src/test/" in rel_posix or "/util/testing/" in rel_posix


def run_audit(repo_root: Path, target_subpath: str | None = None) -> dict:
    gui_dir = repo_root / GUI_ROOT
    java_files = sorted(gui_dir.rglob("*.java"))

    prod_files = []
    test_files = []
    for p in java_files:
        rel = p.relative_to(repo_root).as_posix()
        if target_subpath and target_subpath not in rel:
            continue
        if is_test_or_harness(rel):
            test_files.append((p, rel))
        else:
            prod_files.append((p, rel))

    hardcoded_colors = []
    legacy_refs = Counter()
    legacy_files = defaultdict(list)
    bp_col_refs = []
    oversized_files = []
    pkg_lines = Counter()
    pkg_files = Counter()
    common_lines = 0
    fabric_lines = 0

    for p, rel in prod_files:
        text = p.read_text(encoding="utf-8", errors="replace")
        lines = text.count("\n") + 1

        if rel.startswith("gui/common/"):
            common_lines += lines
        elif rel.startswith("gui/mod-fabric-1_21_1/"):
            fabric_lines += lines

        if "/client/" in rel:
            sub = rel.split("/client/", 1)[1]
            pkg = sub.split("/")[0] if "/" in sub else "(root)"
        elif "/integration/" in rel:
            pkg = "integration"
        else:
            pkg = rel.split("/")[1] if len(rel.split("/")) > 1 else "other"
        pkg_lines[pkg] += lines
        pkg_files[pkg] += 1

        if lines >= 450:
            oversized_files.append({"file": rel, "lines": lines})

        if p.name not in COLOR_REGISTRY_ALLOWLIST:
            hexes = ARGB_HEX_RE.findall(text)
            if hexes:
                hardcoded_colors.append({"file": rel, "count": len(hexes)})

        if "UIThemeManager" in text and p.name != "UIThemeManager.java":
            legacy_refs["UIThemeManager"] += 1
            legacy_files["UIThemeManager"].append(rel)
        if "client.i18n.GuiText" in text:
            legacy_refs["i18n.GuiText"] += 1
            legacy_files["i18n.GuiText"].append(rel)
        if re.search(r"\bBPViewBuilder\.COL_|\bCOL_(BG|SURFACE|SECTION|ACCENT|TEXT|MUTED|BORDER)\b", text):
            if p.name != "BPViewBuilder.java":
                bp_col_refs.append(rel)
        if "EditorStyle" in text and p.name != "EditorStyle.java":
            legacy_refs["EditorStyle"] += 1
        if "EditorFixedColors" in text and p.name != "EditorFixedColors.java":
            legacy_refs["EditorFixedColors"] += 1
        if "BPViewBuilder" in text and p.name != "BPViewBuilder.java":
            legacy_refs["BPViewBuilder"] += 1

    test_lines = sum(
        p.read_text(encoding="utf-8", errors="replace").count("\n") + 1
        for p, _ in test_files
    )
    prod_lines = sum(pkg_lines.values())
    hardcoded_colors.sort(key=lambda x: -x["count"])
    oversized_files.sort(key=lambda x: -x["lines"])

    return {
        "footprint": {
            "prodFiles": len(prod_files),
            "prodLines": prod_lines,
            "testFiles": len(test_files),
            "testLines": test_lines,
            "commonLines": common_lines,
            "commonSharePct": round((common_lines / prod_lines * 100), 2) if prod_lines else 0.0,
        },
        "wcag": parse_editor_style_presets(repo_root),
        "tokens": {
            "hardcodedColorFiles": len(hardcoded_colors),
            "hardcodedColorLiterals": sum(x["count"] for x in hardcoded_colors),
            "topHardcodedFiles": hardcoded_colors[:12],
            "bpViewBuilderStaticColRefs": bp_col_refs,
        },
        "systemAdoption": {
            "EditorStyleRefs": legacy_refs["EditorStyle"],
            "EditorFixedColorsRefs": legacy_refs["EditorFixedColors"],
            "BPViewBuilderRefs": legacy_refs["BPViewBuilder"],
            "legacyUIThemeManagerRefs": legacy_refs["UIThemeManager"],
            "legacyI18nGuiTextRefs": legacy_refs["i18n.GuiText"],
            "legacyI18nGuiTextFiles": legacy_files["i18n.GuiText"],
        },
        "oversizedProdFiles": oversized_files[:12],
        "topPackages": [
            {"package": pkg, "files": pkg_files[pkg], "lines": lns}
            for pkg, lns in pkg_lines.most_common(12)
        ],
    }


def print_markdown(report: dict) -> None:
    fp = report["footprint"]
    tok = report["tokens"]
    sys_ad = report["systemAdoption"]
    wcag = report["wcag"]

    print("# BuildPali GUI Design Architecture Audit")
    print()
    print("## 1. Footprint & Multi-Loader Readiness")
    print(f"- Production: {fp['prodFiles']} files / {fp['prodLines']:,} lines")
    print(f"- Tests & Harness: {fp['testFiles']} files / {fp['testLines']:,} lines")
    print(f"- Shared `gui/common`: {fp['commonLines']:,} lines ({fp['commonSharePct']}%)")
    print()

    print("## 2. EditorStyle Presets WCAG 2.1 Contrast Check")
    if "error" in wcag:
        print(f"- [WARN] {wcag['error']}")
    else:
        for p in wcag["presets"]:
            status = "PASS" if not p["failures"] else f"WARN ({len(p['failures'])} pairs below target)"
            print(f"- Preset `{p['preset']}`: **{status}**")
            for f in p["failures"]:
                print(f"  - `{f['pair']}`: {f['ratio']}:1 (target >= {f['min']}:1 {f['kind']})")
    print()

    print("## 3. Design Token & Legacy Drift")
    print(f"- Adoption: `EditorStyle`={sys_ad['EditorStyleRefs']} files, `EditorFixedColors`={sys_ad['EditorFixedColorsRefs']} files, `BPViewBuilder`={sys_ad['BPViewBuilderRefs']} files")
    print(f"- Legacy refs: `UIThemeManager`={sys_ad['legacyUIThemeManagerRefs']} files, `i18n.GuiText`={sys_ad['legacyI18nGuiTextRefs']} files")
    print(f"- Untokenized `0xAARRGGBB` literals: {tok['hardcodedColorLiterals']:,} across {tok['hardcodedColorFiles']} files")
    print(f"- External `BPViewBuilder.COL_*` refs: {len(tok['bpViewBuilderStaticColRefs'])} files")
    if tok["topHardcodedFiles"]:
        print("- Top untokenized color hotspots:")
        for item in tok["topHardcodedFiles"][:8]:
            print(f"  - `{item['file']}` ({item['count']})")
    print()

    print("## 4. Complexity Hotspots (Prod >= 450L)")
    for item in report["oversizedProdFiles"][:10]:
        print(f"- `{item['file']}` ({item['lines']}L)")


def main() -> int:
    parser = argparse.ArgumentParser(description="Audit BuildPali GUI design system & architecture.")
    parser.add_argument("--root", default=".", help="Repository root directory")
    parser.add_argument("--path", default=None, help="Optional substring filter on file path")
    parser.add_argument("--json", action="store_true", help="Emit JSON instead of Markdown")
    args = parser.parse_args()

    report = run_audit(Path(args.root).resolve(), args.path)
    if args.json:
        print(json.dumps(report, ensure_ascii=False, indent=2))
    else:
        print_markdown(report)
    return 0


if __name__ == "__main__":
    sys.exit(main())
