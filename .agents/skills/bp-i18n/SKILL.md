---
name: bp-i18n
description: >-
  Keep BuildPali text right in en_us.json/ko_kr.json across all modules: key and placeholder parity,
  the vanilla Text.translatable %d trap, Hangul scale safety, no emoji, plus Korean tone and the
  shared glossary. Use when adding or changing GUI/command text, translation keys or lang files, or
  reviewing Korean wording.
---

# BuildPali text and Korean localization

Two halves: the code and files must be wired right (scripts check most of it), and the Korean must read naturally
with the same words everywhere (a person reviews it with the glossary below).

## Run the checks

When `python` is not on PATH, use the graphify venv: `$env:PYTHONUTF8="1"; & "$env:USERPROFILE\.gemini\tools\graphify-venv\Scripts\python.exe" <script>`.

```powershell
python .agents/skills/bp-i18n/scripts/audit_mc_i18n.py    # parity, placeholders, %d trap, scale rules
python .agents/skills/bp-i18n/scripts/detect_emojis.py    # emoji and pictographs in lang files and Java strings
python .agents/skills/bp-i18n/scripts/audit_i18n_lqa.py   # glossary and tone across the 5 modules
```

- Common flags: `--module gui` (or core, ai, 3dio, terrain), `--json`.
- `detect_emojis.py`: `--include-comments`, `--include-ui-symbols` (arrows, check marks), `--strict` (exit 1 on a runtime match; CI runs it this way).
- After the LQA script, review the remaining `[4] Strict Same-EN -> Different-KO` and `[5] Advisory` items against `en_us.json` by meaning.

## Code rules (checked by the audit script)

1. **Translation Parity**: Every `en_us.json` and `ko_kr.json` pair must match on keys, avoid empty strings, and match format placeholders.
2. **Vanilla `%d` Trap**: Minecraft's `Text.translatable` only expands `%s`. Strings whose lang pattern uses `%d`, `%,d`, `%.1f`, etc. **must** use `dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText.tr(...)` instead of `Text.translatable(...)`.
3. **No Legacy `i18n.GuiText`**: Migrate callers away from `dev.buildpali.gui.platform.fabric.v1_21_1.client.i18n.GuiText` to `client.util.GuiText`.
4. **Hangul / CJK Non-Integer Scale Safety**: Never render text matching `GuiText.needsUnicodeFont(...)` (`char >= 0x0250`) at fractional scales such as `0.75x` inside custom draw passes — Minecraft's 16px unicode bitmaps drop strokes unless drawn at `1.0x` (or integer multiples).

## Tone & Style Principles
- **Minimalist & Modern**: Prefer concise noun/completion forms over wordy polite sentences in UI labels, tooltips, and toasts (e.g., `클립보드에 복사됨`, `프리셋 저장됨: '%s'`, `에디터 카메라 꺼짐`).
- **No Mechanical Postpositions**: Never use `을(를)`, `이(가)`, `은(는)`, `(으)로`, `와(과)` around placeholders (`%s`, `{name}`). Restructure with colons or clean noun phrases (`파일을 찾을 수 없습니다: '%s'`, `테마 변경: %s`).
- **CLI Syntax vs. Type Helpers**: Keep literal commands and fixed enum keywords in English (e.g., `/bp terrain brush`, `chat|agent|status`), but translate user-facing placeholder/type-helper slots into Korean so users immediately understand what to input (e.g., `/bp terrain brush <종류>`, `/bp generate <도형> <블록> <크기>`).
- **Exact Whitespace Parity**: Match leading/trailing spaces of `en_us.json` (especially inline labels like `"Add Action: "` / `"동작 추가: "`).
- **Keep Command-Path & Component-Slot Key Pairs**: `help.cmd.*` alias/hierarchy pairs (e.g., `help.cmd.history.clip.*` vs. `help.cmd.clip.history.*`, `help.cmd.tool.sp.*` vs. `help.cmd.tool.superpickaxe.*`, `help.cmd.history.sel.*` vs. `help.cmd.selection.*`) are dynamically resolved by `HelpTreeResolver.pathDescKey`, and `gui.*` component slots (`gui.menu.item.*`, `gui.panel.type.*`, `gui.dropdown_header.*`, `gui.panel.*.header`) are intentionally separated per UI surface—do not merge them.

## Canonical Glossary (All Modules)
| Concept (EN) | Standard (KO) | Avoid |
|---|---|---|
| Object (3D/BuildPali) | `오브젝트` | `객체` |
| Gradient | `그라데이션` | `그레이디언트` |
| Eyedropper | `스포이트` | `스포이드` |
| Preview | `미리보기` | `미리 보기` |
| Undo / Redo | `실행 취소` / `다시 실행` | `되돌리기`, `취소`(Undo), `다시`(Redo) |
| Cut / Paste | `잘라내기` / `붙여넣기` | `자르기`, `붙이기` |
| Flatten | `평탄화` | `평평하게` |
| Hollow | `속 비우기` | `속 비움` |
| Replace blocks | `블록 교체` | `블록 치환` |
| Save & Close | `저장 후 닫기` | `저장하고 닫기` |
| Pos1 / Pos2 | `Pos1` / `Pos2` | `지점 1`, `지점 2` |
| Unknown ... | `알 수 없는 ...` | `모르는 ...` |

## Proper Nouns & Preserved English Terms
Keep these product, model, and technical terms untranslated in `ko_kr.json` (also registered in `audit_mc_i18n.py`):
- Products / Presets: `BuildPali IDE`, `Blender 3D`, `WorldEdit & Axiom`, `VS Code`, `GitHub`
- AI / Providers / Modes: `AI`, `OpenAI`, `Claude`, `Gemini`, `LOCAL`, `CLOUD`, `CoT`, `VLM`, `LLM`
- Technical / Domain Tokens: `NBT`, `Pos1`, `Pos2`, `LaTeX`, `WebSocket`, `ETA`
