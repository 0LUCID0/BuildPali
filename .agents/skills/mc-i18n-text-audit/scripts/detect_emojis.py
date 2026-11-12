#!/usr/bin/env python3
"""
Detect emojis and pictographic symbols across BuildPali localization files,
Java source files (distinguishing string literals vs comments), and optional docs.

Usage:
  python .agents/skills/mc-i18n-text-audit/scripts/detect_emojis.py
  python .agents/skills/mc-i18n-text-audit/scripts/detect_emojis.py --module gui --strict
  python .agents/skills/mc-i18n-text-audit/scripts/detect_emojis.py --include-comments --json
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

SKIP_PARTS = {
    "build",
    ".gradle",
    ".claude",
    ".git",
    "graphify-out",
    "datasets",
    "run",
    "node_modules",
}

# Supplementary / pictographic emoji ranges + variation selector-16 + combining keycap
VARIATION_SELECTOR_16 = 0xFE0F
COMBINING_ENCLOSING_KEYCAP = 0x20E3
ZERO_WIDTH_JOINER = 0x200D

ALLOWED_BMP_SYMBOLS = {
    0x2713,  # CHECK MARK (✓)
    0x2714,  # HEAVY CHECK MARK (✔)
    0x2715,  # MULTIPLICATION X (✕)
    0x2717,  # BALLOT X (✗)
    0x279C,  # HEAVY ROUNDED-TIPPED RIGHTWARDS ARROW (➜)
    0x2600,  # BLACK SUN WITH RAYS (☀)
    0x2605,  # BLACK STAR (★)
    0x2694,  # CROSSED SWORDS (⚔)
    0x270E,  # LOWER RIGHT PENCIL (✎)
    0x23F8,  # PAUSE BUTTON (⏸)
}


def is_emoji_codepoint(cp: int) -> bool:
    """Return True for pictographic/emoji codepoints (excluding plain UI arrows/geometry)."""
    if cp in ALLOWED_BMP_SYMBOLS:
        return False
    # Variation Selector-16 or Combining Keycap
    if cp in (VARIATION_SELECTOR_16, COMBINING_ENCLOSING_KEYCAP):
        return True
    # Emoticons, Dingbats pictographs, Transport & Map, Supplemental Symbols, Extended-A
    if 0x1F000 <= cp <= 0x1FAFF:
        return True
    # Miscellaneous Symbols & Dingbats (e.g. ☀, ⚙, ⚠, ⚡, ✅, ✨, ❌, ❓, ❗, ❤)
    if 0x2600 <= cp <= 0x27BF:
        return True
    # Clocks / timers / media controls (⌚⌛⏩..⏺)
    if cp in (0x231A, 0x231B, 0x2328, 0x23CF) or (0x23E9 <= cp <= 0x23FA):
        return True
    # Enclosed characters / circled ideographs / mahjong / etc.
    if cp in (0x24C2, 0x2B50, 0x2B55, 0x3030, 0x303D, 0x3297, 0x3299):
        return True
    return False


def is_ui_symbol_codepoint(cp: int) -> bool:
    """Geometric/arrow/check symbols sometimes used as compact UI glyphs without SVG/PNG icons."""
    if cp in ALLOWED_BMP_SYMBOLS:
        return True
    if 0x2190 <= cp <= 0x21FF:  # Arrows (← ↑ → ↓ ↔ ⇄ ↩)
        return True
    if 0x25A0 <= cp <= 0x25FF:  # Geometric Shapes (■ ▶ ▾ ● ◆)
        return True
    return False


def scan_text_tokens(text: str, include_ui_symbols: bool = False) -> list[dict]:
    """Find emoji (and optional UI symbol) runs with exact codepoints."""
    hits: list[dict] = []
    i = 0
    n = len(text)
    while i < n:
        ch = text[i]
        cp = ord(ch)
        has_vs16 = i + 1 < n and ord(text[i + 1]) == VARIATION_SELECTOR_16
        emoji = is_emoji_codepoint(cp) or has_vs16
        ui_sym = (not emoji) and include_ui_symbols and is_ui_symbol_codepoint(cp)

        if emoji or ui_sym:
            # Capture full ZWJ/VS16 cluster if applicable
            end = i + 1
            while end < n:
                ncp = ord(text[end])
                if ncp in (VARIATION_SELECTOR_16, COMBINING_ENCLOSING_KEYCAP, ZERO_WIDTH_JOINER) or (
                    0x1F3FB <= ncp <= 0x1F3FF
                ):
                    end += 1
                    if ncp == ZERO_WIDTH_JOINER and end < n:
                        end += 1
                else:
                    break
            cluster = text[i:end]
            hits.append(
                {
                    "token": cluster,
                    "kind": "emoji" if emoji else "ui_symbol",
                    "codepoints": [f"U+{ord(c):04X}" for c in cluster],
                }
            )
            i = end
        else:
            i += 1
    return hits


def iter_files(
    root: Path,
    pattern: str,
    module_filter: str | None,
    include_tests: bool = False,
    include_package_info: bool = False,
):
    for p in sorted(root.rglob(pattern)):
        if any(part in SKIP_PARTS for part in p.parts):
            continue
        if ".agents" in p.parts:
            continue
        if not include_tests and any(part in ("test", "tests", "packedTest", "testing") for part in p.parts):
            continue
        if not include_package_info and p.name == "package-info.java":
            continue
        rel = p.relative_to(root)
        if module_filter and (not rel.parts or rel.parts[0] != module_filter):
            continue
        yield p, rel


def scan_lang_files(
    root: Path,
    module_filter: str | None,
    include_ui_symbols: bool,
    include_tests: bool = False,
) -> list[dict]:
    findings: list[dict] = []
    for p, rel in iter_files(root, "*.json", module_filter, include_tests=include_tests):
        if p.parent.name != "lang":
            continue
        try:
            data = json.loads(p.read_text(encoding="utf-8"))
        except Exception:
            continue
        if not isinstance(data, dict):
            continue
        for key, val in data.items():
            if not isinstance(val, str):
                continue
            hits = scan_text_tokens(val, include_ui_symbols=include_ui_symbols)
            if hits:
                findings.append(
                    {
                        "scope": "runtime_lang",
                        "file": str(rel).replace("\\", "/"),
                        "location": key,
                        "hits": hits,
                        "preview": val[:100],
                    }
                )
    return findings


def strip_java_string_and_comment_segments(src: str) -> list[tuple[int, str, str]]:
    """
    Yield (1-based line, segment_type ['java_string' | 'java_comment'], text)
    using a lightweight lexer so string literals and comments are cleanly separated.
    """
    out: list[tuple[int, str, str]] = []
    i = 0
    n = len(src)
    line = 1
    while i < n:
        ch = src[i]
        if ch == "\n":
            line += 1
            i += 1
        elif ch == "/" and i + 1 < n and src[i + 1] == "/":
            start_line = line
            j = src.find("\n", i + 2)
            if j == -1:
                j = n
            out.append((start_line, "java_comment", src[i:j]))
            i = j
        elif ch == "/" and i + 1 < n and src[i + 1] == "*":
            start_line = line
            j = src.find("*/", i + 2)
            end = n if j == -1 else j + 2
            seg = src[i:end]
            out.append((start_line, "java_comment", seg))
            line += seg.count("\n")
            i = end
        elif ch == '"':
            start_line = line
            if src.startswith('"""', i):
                j = src.find('"""', i + 3)
                end = n if j == -1 else j + 3
                seg = src[i:end]
                out.append((start_line, "java_string", seg))
                line += seg.count("\n")
                i = end
            else:
                j = i + 1
                while j < n:
                    if src[j] == "\\" and j + 1 < n:
                        j += 2
                    elif src[j] == '"' or src[j] == "\n":
                        if src[j] == '"':
                            j += 1
                        break
                    else:
                        j += 1
                seg = src[i:j]
                out.append((start_line, "java_string", seg))
                line += seg.count("\n")
                i = j
        elif ch == "'":
            j = i + 1
            while j < n:
                if src[j] == "\\" and j + 1 < n:
                    j += 2
                elif src[j] == "'" or src[j] == "\n":
                    if src[j] == "'":
                        j += 1
                    break
                else:
                    j += 1
            line += src[i:j].count("\n")
            i = j
        else:
            i += 1
    return out


def scan_java_files(
    root: Path,
    module_filter: str | None,
    include_comments: bool,
    include_ui_symbols: bool,
    include_tests: bool = False,
    include_package_info: bool = False,
) -> list[dict]:
    findings: list[dict] = []
    for p, rel in iter_files(
        root,
        "*.java",
        module_filter,
        include_tests=include_tests,
        include_package_info=include_package_info,
    ):
        try:
            src = p.read_text(encoding="utf-8")
        except Exception:
            continue
        for line_no, seg_type, seg_text in strip_java_string_and_comment_segments(src):
            if seg_type == "java_comment" and not include_comments:
                continue
            hits = scan_text_tokens(seg_text, include_ui_symbols=include_ui_symbols)
            if hits:
                preview = " ".join(seg_text.splitlines())[:100]
                findings.append(
                    {
                        "scope": seg_type,
                        "file": str(rel).replace("\\", "/"),
                        "location": f"L{line_no}",
                        "hits": hits,
                        "preview": preview,
                    }
                )
    return findings


def main() -> int:
    parser = argparse.ArgumentParser(description="Detect emojis and pictographic symbols in BuildPali.")
    parser.add_argument("--root", default=".", help="Repository root directory")
    parser.add_argument("--module", default=None, help="Filter by module (gui, core, ai, 3dio, terrain)")
    parser.add_argument("--include-comments", action="store_true", help="Also scan Java comments/Javadocs")
    parser.add_argument("--include-ui-symbols", action="store_true", help="Also flag geometric/arrow UI glyphs (▶, ▾, →, ✕, ✔)")
    parser.add_argument("--include-tests", action="store_true", help="Also scan test sources (test, tests, packedTest)")
    parser.add_argument("--include-package-info", action="store_true", help="Also scan package-info.java files")
    parser.add_argument("--strict", action="store_true", help="Exit with code 1 if any finding exists in runtime scopes")
    parser.add_argument("--json", action="store_true", help="Emit JSON output")
    args = parser.parse_args()

    root = Path(args.root).resolve()
    lang_hits = scan_lang_files(root, args.module, args.include_ui_symbols, include_tests=args.include_tests)
    java_hits = scan_java_files(
        root,
        args.module,
        args.include_comments,
        args.include_ui_symbols,
        include_tests=args.include_tests,
        include_package_info=args.include_package_info,
    )
    all_hits = lang_hits + java_hits

    runtime_hits = [h for h in all_hits if h["scope"] in ("runtime_lang", "java_string")]
    comment_hits = [h for h in all_hits if h["scope"] == "java_comment"]

    if args.json:
        print(
            json.dumps(
                {
                    "runtimeCount": len(runtime_hits),
                    "commentCount": len(comment_hits),
                    "findings": all_hits,
                },
                ensure_ascii=False,
                indent=2,
            )
        )
    else:
        print("# BuildPali Emoji & Pictograph Detection")
        print(f"- Runtime strings (`lang/*.json` + Java string literals): **{len(runtime_hits)}** match(es)")
        if args.include_comments:
            print(f"- Java comments/Javadocs: **{len(comment_hits)}** match(es)")
        print()
        for f in all_hits:
            tokens = ", ".join(f"{h['token']}({'+'.join(h['codepoints'])})" for h in f["hits"])
            print(f"- [{f['scope']}] `{f['file']}:{f['location']}` -> {tokens}")
            print(f"  - `{f['preview']}`")

    if args.strict and runtime_hits:
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
