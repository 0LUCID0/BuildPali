---
name: mc-i18n-text-audit
description: >-
  Audit Minecraft `en_us.json`/`ko_kr.json` localization parity, vanilla `Text.translatable`
  format specifier bugs (`%d`, `%,d`, `%.1f`), legacy `client.i18n.GuiText` usage, and Hangul/CJK
  bitmap scaling rules (`GuiText.needsUnicodeFont`). Use when adding or modifying GUI/command
  text, translation keys, or language JSON files.
---

# Minecraft i18n & Text Rendering Audit

Guards against Minecraft's silent `Text.translatable` formatting bugs, missing `ko_kr`/`en_us` translation keys, and non-integer bitmap Unicode font clipping.

## Run Audit Script

```powershell
python .agents/skills/mc-i18n-text-audit/scripts/audit_mc_i18n.py
```

Or via the dedicated Python venv if `python` is not on global PATH:

```powershell
$env:PYTHONUTF8="1"
& "$env:USERPROFILE\.gemini\tools\graphify-venv\Scripts\python.exe" .agents/skills/mc-i18n-text-audit/scripts/audit_mc_i18n.py
```

Optional flags:
- `--module gui` (or `core`, `ai`, `3dio`, `terrain`) — focus on one module
- `--json` — emit structured JSON output

## Run Emoji & Pictograph Detection

Scans `lang/*.json` and Java source files (separating runtime string literals from Javadoc/comments) for emojis and pictographic symbols (`U+1F000+`, `U+FE0F`, `U+2600..U+27BF`, clock/media dingbats) that fail or render inconsistently across Minecraft bitmap/TTF fonts:

```powershell
$env:PYTHONUTF8="1"
& "$env:USERPROFILE\.gemini\tools\graphify-venv\Scripts\python.exe" .agents/skills/mc-i18n-text-audit/scripts/detect_emojis.py
```

Optional flags:
- `--module gui` (or `core`, `ai`, `3dio`, `terrain`) — focus on one module
- `--include-comments` — also scan Java comments and Javadocs
- `--include-ui-symbols` — also flag geometric/arrow glyphs (`▶`, `▾`, `→`, `✕`, `✔`)
- `--strict` — exit with code 1 when any match is found in runtime strings (`lang/*.json` + Java literals)
- `--json` — emit structured JSON output

## Rules Verified by This Skill

1. **Translation Parity**: Every `en_us.json` and `ko_kr.json` pair must match on keys, avoid empty strings, and match format placeholders.
2. **Vanilla `%d` Trap**: Minecraft's `Text.translatable` only expands `%s`. Strings whose lang pattern uses `%d`, `%,d`, `%.1f`, etc. **must** use `dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText.tr(...)` instead of `Text.translatable(...)`.
3. **No Legacy `i18n.GuiText`**: Migrate callers away from `dev.buildpali.gui.platform.fabric.v1_21_1.client.i18n.GuiText` to `client.util.GuiText`.
4. **Hangul / CJK Non-Integer Scale Safety**: Never render text matching `GuiText.needsUnicodeFont(...)` (`char >= 0x0250`) at fractional scales such as `0.75x` inside custom draw passes — Minecraft's 16px unicode bitmaps drop strokes unless drawn at `1.0x` (or integer multiples).
