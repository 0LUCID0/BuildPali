---
name: mc-i18n-lqa
description: Evaluate and maintain Korean UI/chat localization naturalness, terminology consistency, and minimalist/modern tone across all BuildPali modules (`3dio`, `ai`, `core`, `gui`, `terrain`). Use when reviewing or adding Korean translations in `ko_kr.json`, auditing cross-module terminology drift, or checking for literal/robotic phrasing.
---

# BuildPali Korean LQA (Localization Quality Assurance)

Companion to `mc-i18n-text-audit`: while `mc-i18n-text-audit` checks structural parity, format specifiers, and code-to-lang wiring, **`mc-i18n-lqa` enforces terminology, minimalist/modern tone, and natural Korean phrasing** across all 5 modules.

## Tone & Style Principles
- **Minimalist & Modern**: Prefer concise noun/completion forms over wordy polite sentences in UI labels, tooltips, and toasts (e.g., `클립보드에 복사됨`, `프리셋 저장됨: '%s'`, `에디터 카메라 꺼짐`).
- **No Mechanical Postpositions**: Never use `을(를)`, `이(가)`, `은(는)`, `(으)로`, `와(과)` around placeholders (`%s`, `{name}`). Restructure with colons or clean noun phrases (`파일을 찾을 수 없습니다: '%s'`, `테마 변경: %s`).
- **CLI Syntax vs. Type Helpers**: Keep literal commands and fixed enum keywords in English (e.g., `/bp terrain brush`, `chat|agent|status`), but translate user-facing placeholder/type-helper slots into Korean so users immediately understand what to input (e.g., `/bp terrain brush <종류>`, `/bp shape <도형> <블록> <크기>`).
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

## Automated LQA Check
Run the LQA script across all 5 modules (`3dio`, `ai`, `core`, `gui`, `terrain`):
```powershell
& "$env:USERPROFILE\.gemini\tools\graphify-venv\Scripts\python.exe" ".agents/skills/mc-i18n-lqa/scripts/audit_i18n_lqa.py"
```

After running the script, review any remaining `[4] Strict Same-EN -> Different-KO` or `[5] Advisory` items semantically against `en_us.json`.
