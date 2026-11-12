---
name: gui-design-audit
description: >-
  Audit BuildPali's `gui` module for design-system integrity, WCAG preset contrast,
  untokenized color literals, legacy dual-system drift, and architectural hub coupling.
  Use when evaluating GUI quality, reviewing UI refactors, adding panels/views, or
  verifying theme-preset readiness across `dark`, `cyber`, `minimal`, and `light`.
---

# BuildPali GUI Design Audit

Combines BuildPali's existing tools (**Graphify MCP** + **Headless `-PeditorTest` visual/interaction harness**) with a dedicated **Design System & Token Linter** for Minecraft Fabric `owo-ui` code.

## Audit Workflow

### Step 1: Design Token, WCAG & Drift Audit (Custom Script)
Run the standard-library audit script from the repository root:

```powershell
python .agents/skills/gui-design-audit/scripts/audit_gui_design.py
```

If `python` is not on global `PATH`, run via the Graphify venv interpreter:

```powershell
$env:PYTHONUTF8="1"
& "$env:USERPROFILE\.gemini\tools\graphify-venv\Scripts\python.exe" .agents/skills/gui-design-audit/scripts/audit_gui_design.py
```

Check optional flags:
- `--path view/panels/` — scope audit to a specific subpackage or modified area
- `--json` — machine-readable output for diffing before/after refactoring

Evaluate four gates:
1. **WCAG 2.1 Contrast (`EditorStyle`)**: Verify `TEXT` (`>= 4.5:1`) and `TEXT_MUTED` / `ACCENT` (`>= 3.0:1`) across all 4 presets (`dark`, `cyber`, `minimal`, `light`).
2. **Untokenized Color Literals**: Flag `0xAARRGGBB` literals outside `EditorStyle`, `EditorFixedColors`, and `UIThemeManager`. UI surfaces should bind `EditorStyle.Token`; immutable domain/3D/AI colors should live in `EditorFixedColors`.
3. **Legacy Drift**: Do not add new references to `UIThemeManager`, `client.i18n.GuiText` (use `client.util.GuiText`), or static `BPViewBuilder.COL_*` constants.
4. **Module Portability & File Size**: Keep UI math/state in `gui/common` where possible and avoid growing screens/views beyond ~450 lines without extracting subcomponents.

### Step 2: Architecture & Hub Coupling Check (Existing Skill: `graphify`)
When evaluating structural changes or new panels, consult `graphify` MCP (or CLI) first:
- `god_nodes` / `query_graph` — verify new screens/views do not inflate `BuildPaliOwoMainScreen` coupling unnecessarily or leak across `core` / `api` boundaries outside `gui/integration`.
- After editing Java files, run `graphify update .` to keep `graphify-out/graph.json` fresh.

### Step 3: Live Layout & Visual Verification (Existing Repo Bench: `-PeditorTest`)
When Java UI layout, icon grids, theme tokens, or text scaling change, run the headless E2E harness:

```powershell
.\gradlew :gui:mod-fabric-1_21_1:runEditorTest -PeditorTest=ui,tool_sweep,smoke
```

Inspect generated screenshots directly to catch text clipping, `needsUnicodeFont` non-integer scale distortion, unbalanced rows, or theme bleed across `dark` / `light` presets.
