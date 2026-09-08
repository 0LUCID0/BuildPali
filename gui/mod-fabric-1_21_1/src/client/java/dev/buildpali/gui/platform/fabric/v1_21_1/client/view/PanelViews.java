package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * AXIOM 스타일 통합 순수 패널 뷰 레지스트리 (PanelViews)
 *
 * <p>왼쪽 도구 도크는 AXIOM과 동일한 모델로 동작한다:
 * <b>도구(Tools)</b>는 도구의 종류만 고르고, <b>도구 옵션(Options)</b>은 선택된
 * 그 도구의 세부 파라미터만 결정한다. 모든 명령어를 버튼으로 나열하지 않는다.</p>
 */
public class PanelViews {

    public static BPPanelView getPanelView(DockablePanel.PanelType type) {
        if (type == null) return (c, m, r) -> c.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.no_panel").getString()));
        return switch (type) {
            case AI          -> PanelViews::buildAiView;
            case TERRAIN     -> PanelViews::buildTerrainView;
            case IO          -> PanelViews::buildIoView;
            case SELECTION   -> PanelViews::buildSelectionView;
            case SHAPE       -> PanelViews::buildShapeView;
            case BRUSH       -> PanelViews::buildBrushView;
            case NBT_EDITOR, PROPERTIES -> PanelViews::buildNbtView;
            case HISTORY     -> PanelViews::buildHistoryView;
            case CLIPBOARD   -> PanelViews::buildClipboardView;
            case OPERATIONS  -> PanelViews::buildOperationsView;
            case PATTERN     -> PanelViews::buildPatternView;
            case MASK        -> PanelViews::buildMaskView;
            case REGION_INFO -> PanelViews::buildRegionInfoView;
            case CREATIVE, INVENTORY -> PanelViews::buildCreativeView;
            default          -> (c, m, r) -> c.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.loaded", type.displayName).getString()));
        };
    }

    /** 왼쪽 도구 도크: '도구 종류 선택 -> 그 도구의 세부 옵션'. (AXIOM 모델) */
    public static void buildLeftToolView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BuildPaliOwoMainScreen.LeftToolMenu menu = mainScreen != null ? mainScreen.getLeftToolMenu() : BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE;

        content.child(sectionHeader(net.minecraft.text.Text.translatable("gui.panel.tool_palette_header").getString()));

        // 4x2 정사각형 아이콘 그리드 (AXIOM 스타일 도구 팔레트)
        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        row1.gap(2);
        row1.padding(io.wispforest.owo.ui.core.Insets.of(1, 1, 1, 1));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE, net.minecraft.text.Text.translatable("gui.panel.tool.edit").getString(), GuiIconResources.SETBLOCK,
                net.minecraft.text.Text.translatable("gui.panel.tool.edit.tip").getString())));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT, net.minecraft.text.Text.translatable("gui.panel.tool.brush").getString(), GuiIconResources.BRUSH,
                net.minecraft.text.Text.translatable("gui.panel.tool.brush.tip").getString())));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP, net.minecraft.text.Text.translatable("gui.panel.tool.shape").getString(), GuiIconResources.icon("cube"),
                net.minecraft.text.Text.translatable("gui.panel.tool.shape.tip").getString())));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.GENERATE, net.minecraft.text.Text.translatable("gui.panel.tool.generate").getString(), GuiIconResources.icon("action_generated"),
                net.minecraft.text.Text.translatable("gui.panel.tool.generate.tip").getString())));
        content.child(row1);

        FlowLayout row2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        row2.gap(2);
        row2.padding(io.wispforest.owo.ui.core.Insets.of(1, 1, 1, 1));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.SELECTION, net.minecraft.text.Text.translatable("gui.panel.tool.selection").getString(), GuiIconResources.icon("selection_box"),
                net.minecraft.text.Text.translatable("gui.panel.tool.selection.tip").getString())));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.MATERIAL_PAINT, net.minecraft.text.Text.translatable("gui.panel.tool.pattern").getString(), GuiIconResources.MATERIAL,
                net.minecraft.text.Text.translatable("gui.panel.tool.pattern.tip").getString())));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.MASK, net.minecraft.text.Text.translatable("gui.panel.tool.mask").getString(), GuiIconResources.icon("air_mask"),
                net.minecraft.text.Text.translatable("gui.panel.tool.mask.tip").getString())));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.TERRAIN, net.minecraft.text.Text.translatable("gui.panel.tool.terrain").getString(), GuiIconResources.WORLD,
                net.minecraft.text.Text.translatable("gui.panel.tool.terrain.tip").getString())));
        content.child(row2);

        // 현재 활성 도구 설명 바
        content.child(activeToolBadge(menu));

        content.child(sectionHeader(net.minecraft.text.Text.translatable("gui.panel.tool_options_header").getString()));
        switch (menu) {
            case BRUSH_SCULPT -> buildBrushView(content, mainScreen, onRebuild);
            case SHAPE_STAMP -> buildShapeView(content, mainScreen, onRebuild);
            case MATERIAL_PAINT -> buildPatternView(content, mainScreen, onRebuild);
            case GENERATE -> buildGenerateView(content, mainScreen, onRebuild);
            case SELECTION -> buildSelectionView(content, mainScreen, onRebuild);
            case MASK -> buildMaskView(content, mainScreen, onRebuild);
            case TERRAIN -> buildTerrainView(content, mainScreen, onRebuild);
            case EDIT_CORE -> buildOperationsView(content, mainScreen, onRebuild);
            default -> buildOperationsView(content, mainScreen, onRebuild);
        }
    }

    private static FlowLayout activeToolBadge(BuildPaliOwoMainScreen.LeftToolMenu menu) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(io.wispforest.owo.ui.core.Insets.of(2, 4, 3, 4));
        net.minecraft.text.Text text = switch (menu) {
            case EDIT_CORE -> net.minecraft.text.Text.translatable("gui.panel.badge.edit");
            case BRUSH_SCULPT -> net.minecraft.text.Text.translatable("gui.panel.badge.brush");
            case SHAPE_STAMP -> net.minecraft.text.Text.translatable("gui.panel.badge.shape");
            case GENERATE -> net.minecraft.text.Text.translatable("gui.panel.badge.generate");
            case SELECTION -> net.minecraft.text.Text.translatable("gui.panel.badge.selection");
            case MATERIAL_PAINT -> net.minecraft.text.Text.translatable("gui.panel.badge.pattern");
            case MASK -> net.minecraft.text.Text.translatable("gui.panel.badge.mask");
            case TERRAIN -> net.minecraft.text.Text.translatable("gui.panel.badge.terrain");
        };
        var label = Components.label(text);
        label.shadow(false);
        row.child(w(label));
        return row;
    }

    private static io.wispforest.owo.ui.component.ButtonComponent squareToolButton(
            BuildPaliOwoMainScreen mainScreen,
            BuildPaliOwoMainScreen.LeftToolMenu active, Runnable onRebuild,
            BuildPaliOwoMainScreen.LeftToolMenu menu, String label,
            Identifier icon, String tooltipText) {
        boolean sel = menu == active;
        var btn = Components.button(net.minecraft.text.Text.empty(), b -> {
            if (mainScreen != null) mainScreen.selectLeftToolMenu(menu);
            if (onRebuild != null) onRebuild.run();
        });
        size(btn, Sizing.fixed(26), Sizing.fixed(26));

        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            int bg = sel ? 0xFF1D4ED8 : (button.isHovered() ? 0xFF35353C : 0xFF222226);
            int border = sel ? 0xFF60A5FA : (button.isHovered() ? 0xFF4B4B55 : 0xFF2E2E34);

            // 외곽 테두리 및 내부 배경
            context.fill(x, y, x + w, y + h, border);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

            // 선택 상태 하단 액센트 바
            if (sel) {
                context.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0xFF93C5FD);
            }

            // 14x14 아이콘 중앙 정렬 렌더링
            if (icon != null) {
                int iconX = x + (w - 14) / 2;
                int iconY = y + (h - 14) / 2 - (sel ? 1 : 0);
                context.drawTexture(icon, iconX, iconY, 0, 0, 14, 14, 16, 16);
            }
        });

        UIButtonStyler.markCustomRenderer(btn);
        tooltip(btn, net.minecraft.text.Text.literal(tooltipText != null ? tooltipText : label));
        return btn;
    }

    /** 옵션 뷰 공용: 라벨 칩 그룹(세부 종류 선택). */
    private static FlowLayout optionChips(String[] labels, java.util.function.IntConsumer onPick) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            var btn = Components.button(net.minecraft.text.Text.literal(labels[i]), b -> onPick.accept(idx));
            size(btn, Sizing.content(), Sizing.fixed(16));
            btn.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(0xFF2A2A2E, 0xFF3D3D44, 0xFF1A1A1C));
            btn.textShadow(false);
            row.child(w(btn));
        }
        return row;
    }

    public static void buildAiView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        var sessionMgr = dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager.getInstance();

        content.child(sectionHeader(net.minecraft.text.Text.translatable("gui.panel.ai.header").getString()));

        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.ai.style_presets").getString()));
        FlowLayout chipsRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        chipsRow1.gap(2);
        FlowLayout chipsRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        chipsRow2.gap(2);
        int presetIdx = 0;
        for (var preset : dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager.PRESETS) {
            boolean isSelected = preset.id.equals(sessionMgr.getSelectedStyleId());
            var chip = Components.button(net.minecraft.text.Text.literal(preset.name), b -> {
                sessionMgr.setSelectedStyleId(preset.id);
                if (onRebuild != null) onRebuild.run();
            });
            size(chip, Sizing.content(), Sizing.fixed(15));
            chip.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(
                isSelected ? 0xFF1D4ED8 : 0xFF2A2A2E,
                isSelected ? 0xFF2563EB : 0xFF3D3D44,
                0xFF1A1A1C));
            tooltip(chip, net.minecraft.text.Text.literal(preset.promptAugmentation));
            if (presetIdx < 3) chipsRow1.child(w(chip));
            else chipsRow2.child(w(chip));
            presetIdx++;
        }
        content.child(chipsRow1);
        content.child(chipsRow2);

        FlowLayout chatLog = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        chatLog.surface(io.wispforest.owo.ui.core.Surface.flat(0xEE16161A));
        chatLog.padding(io.wispforest.owo.ui.core.Insets.of(4));
        chatLog.gap(2);
        var messages = sessionMgr.getMessages();
        int startIdx = Math.max(0, messages.size() - 3);
        for (int i = startIdx; i < messages.size(); i++) {
            var msg = messages.get(i);
            String prefix = switch (msg.role) {
                case USER -> "§b[You] ";
                case ASSISTANT -> "§a[AI] ";
                case SYSTEM -> "§8[System] ";
            };
            chatLog.child(infoLabel(prefix + "§f" + msg.content));
        }
        content.child(chatLog);

        var promptBox = Components.textBox(Sizing.fill(100), "");
        content.child(w(promptBox));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.ai.btn_autonomous").getString(), b -> {
                String p = promptBox.getText();
                if (!p.isBlank()) {
                    sessionMgr.submitPrompt(p);
                    promptBox.setText("");
                    if (onRebuild != null) onRebuild.run();
                }
            },
            net.minecraft.text.Text.translatable("gui.panel.ai.btn_reset_session").getString(), b -> {
                sessionMgr.clearHistory();
                if (onRebuild != null) onRebuild.run();
            }
        ));
    }

    // ── 도구 옵션: 파라미터 중심(세부 옵션만) ──────────────

    public static void buildOperationsView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 편집 도구: 대상 패턴만 정하고 채우기/비우기.
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.edit.fill_pattern").getString()));
        var state = dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState.get();
        String initialPat = (state != null) ? state.buildPatternExpr() : "stone";
        var patBox = Components.textBox(Sizing.fill(100), initialPat);
        content.child(w(patBox));
        content.child(fullWidthBtn(net.minecraft.text.Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.openPatternModal();
        }));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.edit.btn_fill").getString(), b -> CommandBuilder.sendSetCommand(patBox.getText()),
            net.minecraft.text.Text.translatable("gui.panel.edit.btn_air").getString(), b -> CommandBuilder.sendSetCommand("air")
        ));
    }

    public static void buildBrushView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 브러시 도구: 종류 + 반경 + 재료.
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.brush.type").getString()));
        final String[] mode = { "sphere" };
        content.child(optionChips(new String[]{
            net.minecraft.text.Text.translatable("gui.panel.brush.mode.sphere").getString(),
            net.minecraft.text.Text.translatable("gui.panel.brush.mode.flatten").getString(),
            net.minecraft.text.Text.translatable("gui.panel.brush.mode.gravity").getString()
        }, i -> {
            mode[0] = switch (i) { case 1 -> "flatten"; case 2 -> "gravity"; default -> "sphere"; };
            EditorState.get().showToast(net.minecraft.text.Text.translatable("gui.panel.brush.toast", mode[0]).getString(), false);
        }));
        content.child(buildSliderRow(net.minecraft.text.Text.translatable("gui.panel.brush.radius").getString(), 1, 30, 5, v -> {}));
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.brush.material").getString()));
        var matBox = Components.textBox(Sizing.fill(100), "stone");
        content.child(w(matBox));
        content.child(fullWidthBtn(net.minecraft.text.Text.translatable("gui.panel.brush.bind").getString(), b -> {
            switch (mode[0]) {
                case "flatten" -> CommandBuilder.sendFlattenBrushCommand(5, 1.0);
                case "gravity" -> CommandBuilder.sendGravityBrushCommand(matBox.getText(), 5);
                default -> CommandBuilder.sendBrushCommand("sphere", 5, matBox.getText());
            }
        }));
    }

    public static void buildShapeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 도형 도구: 종류 + 반경 + 솔리드/할로우.
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.shape.type").getString()));
        final String[] shape = { "sphere" };
        String[] names1 = {
            net.minecraft.text.Text.translatable("gui.panel.shape.sphere").getString(),
            net.minecraft.text.Text.translatable("gui.panel.shape.dome").getString(),
            net.minecraft.text.Text.translatable("gui.panel.shape.cylinder").getString()
        };
        String[] keys1 = { "sphere", "dome", "cylinder" };
        content.child(optionChips(names1, i -> {
            shape[0] = keys1[i];
            EditorState.get().shapePreviewActive = true;
            GhostPreviewRenderer.invalidateCache();
        }));
        String[] names2 = {
            net.minecraft.text.Text.translatable("gui.panel.shape.cone").getString(),
            net.minecraft.text.Text.translatable("gui.panel.shape.pyramid").getString(),
            net.minecraft.text.Text.translatable("gui.panel.shape.ellipsoid").getString()
        };
        String[] keys2 = { "cone", "pyramid", "ellipsoid" };
        content.child(optionChips(names2, i -> {
            shape[0] = keys2[i];
            EditorState.get().shapePreviewActive = true;
            GhostPreviewRenderer.invalidateCache();
        }));
        content.child(buildSliderRow(net.minecraft.text.Text.translatable("gui.panel.shape.radius").getString(), 1, 50, 8, v -> {
            EditorState.get().shapePreviewActive = true;
            EditorState.get().shapePreviewRadius = v;
            GhostPreviewRenderer.invalidateCache();
        }));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.shape.solid").getString(), b -> CommandBuilder.sendShapeCommand(shape[0], "stone", 8, 0),
            net.minecraft.text.Text.translatable("gui.panel.shape.hollow").getString(), b -> CommandBuilder.sendHollowShapeCommand(shape[0], "stone", 8, 1)
        ));
    }

    public static void buildGenerateView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 생성 도구: 생성 종류만 고르면 즉시 실행.
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.gen.type").getString()));
        content.child(optionChips(new String[]{
            net.minecraft.text.Text.translatable("gui.panel.gen.tree").getString(),
            net.minecraft.text.Text.translatable("gui.panel.gen.ore").getString(),
            net.minecraft.text.Text.translatable("gui.panel.gen.noise").getString(),
            net.minecraft.text.Text.translatable("gui.panel.gen.caves").getString(),
            net.minecraft.text.Text.translatable("gui.panel.gen.maze").getString()
        }, i -> {
            switch (i) {
                case 0 -> CommandBuilder.sendGenTreeCommand("oak");
                case 1 -> CommandBuilder.sendGenOreCommand("iron_ore", 8, 16);
                case 2 -> CommandBuilder.sendGenNoiseCommand("perlin", 0.05);
                case 3 -> CommandBuilder.sendGenCavesCommand(0.5);
                default -> CommandBuilder.sendGenMazeCommand("stone", 3, 1, "backtracker");
            }
        }));
    }

    public static void buildSelectionView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 선택 도구: GUI는 플레이어 좌표/시선이 아니라 3D 기즈모·선택 영역이 기준이다.
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.sel.gizmo_hint").getString()));
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.sel.mode").getString()));
        content.child(optionChips(new String[]{
            net.minecraft.text.Text.translatable("gui.panel.sel.mode.cuboid").getString(),
            net.minecraft.text.Text.translatable("gui.panel.sel.mode.extend").getString(),
            net.minecraft.text.Text.translatable("gui.panel.sel.mode.poly").getString()
        }, i -> {
            String m = switch (i) { case 1 -> "extend"; case 2 -> "poly"; default -> "cuboid"; };
            CommandBuilder.sendSelModeCommand(m);
        }));
        content.child(buildSliderRow(net.minecraft.text.Text.translatable("gui.panel.sel.amount").getString(), 1, 16, 1, v -> {}));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.sel.expand").getString(), b -> CommandBuilder.sendExpandCommand(1),
            net.minecraft.text.Text.translatable("gui.panel.sel.contract").getString(), b -> CommandBuilder.sendContractCommand(1)
        ));
        content.child(fullWidthBtn(net.minecraft.text.Text.translatable("gui.panel.sel.clear").getString(), b -> CommandBuilder.sendClearSelectionCommand()));
    }
    public static void buildPatternView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.pattern.panel_header").getString()));

        var model = new dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel();
        var state = dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState.get();
        if (state != null) {
            String expr = state.buildPatternExpr();
            if (expr != null && !expr.isBlank()) {
                model.loadFromPatternString(expr);
            }
        }

        // 미니 시각적 가중치 분포 바
        content.child(dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternDistributionBarComponent.create(model, 14));

        // 전체 화면 BE 에디터 모달 열기 버튼
        content.child(fullWidthBtn(net.minecraft.text.Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.openPatternModal();
        }));

        var patBox = Components.textBox(Sizing.fill(100), model.toPatternString());
        content.child(w(patBox));

        content.child(fullWidthBtn(net.minecraft.text.Text.translatable("gui.pattern.btn.set_pattern").getString(), b -> CommandBuilder.sendPatternSetCommand(patBox.getText())));
    }

    public static void buildMaskView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 마스크 도구: 필터 식만 정함.
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.mask.expr").getString()));
        var maskBox = Components.textBox(Sizing.fill(100), "#solid");
        content.child(w(maskBox));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.mask.btn_set").getString(), b -> CommandBuilder.sendMaskCommand(maskBox.getText()),
            net.minecraft.text.Text.translatable("gui.panel.mask.btn_clear").getString(), b -> CommandBuilder.sendMaskClearCommand()
        ));
    }

    public static void buildTerrainView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 지형 도구: 모드 + 반경/강도.
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.terrain.mode").getString()));
        final String[] mode = { "smooth" };
        content.child(optionChips(new String[]{
            net.minecraft.text.Text.translatable("gui.panel.terrain.mode.smooth").getString(),
            net.minecraft.text.Text.translatable("gui.panel.terrain.mode.raise").getString(),
            net.minecraft.text.Text.translatable("gui.panel.terrain.mode.lower").getString(),
            net.minecraft.text.Text.translatable("gui.panel.terrain.mode.flatten").getString()
        }, i -> {
            mode[0] = switch (i) { case 1 -> "raise"; case 2 -> "lower"; case 3 -> "flatten"; default -> "smooth"; };
            EditorState.get().showToast(net.minecraft.text.Text.translatable("gui.panel.terrain.toast", mode[0]).getString(), false);
        }));
        content.child(buildSliderRow(net.minecraft.text.Text.translatable("gui.panel.terrain.radius").getString(), 1, 50, 8, v -> {}));
        content.child(buildSliderRow(net.minecraft.text.Text.translatable("gui.panel.terrain.strength").getString(), 1, 10, 5, v -> {}));
        content.child(fullWidthBtn(net.minecraft.text.Text.translatable("gui.panel.terrain.apply").getString(), b -> {
            if ("flatten".equals(mode[0])) CommandBuilder.sendTerrainGenerateCommand("flat", 16);
            else CommandBuilder.sendTerrainBrushCommand(mode[0], 8, 0.5);
        }));
    }

    // ── 우측 도크 패널(정보/보조 뷰) ──────────────────────

    public static void buildIoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(net.minecraft.text.Text.translatable("gui.panel.io.header").getString()));
        var nameBox = Components.textBox(Sizing.fill(100), "my_structure");
        content.child(w(nameBox));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.io.save").getString(), b -> CommandBuilder.sendSchematicSaveCommand(nameBox.getText()),
            net.minecraft.text.Text.translatable("gui.panel.io.load").getString(), b -> CommandBuilder.sendSchematicLoadCommand(nameBox.getText())
        ));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.io.list").getString(), b -> CommandBuilder.sendSchematicListCommand(),
            net.minecraft.text.Text.translatable("gui.panel.io.delete").getString(), b -> CommandBuilder.sendSchematicDeleteCommand(nameBox.getText())
        ));
    }

    public static void buildNbtView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(net.minecraft.text.Text.translatable("gui.panel.nbt.header").getString()));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.nbt.flip_half").getString(), b -> CommandBuilder.sendQuickStateFlipCommand("half"),
            net.minecraft.text.Text.translatable("gui.panel.nbt.rotate_facing").getString(), b -> CommandBuilder.sendQuickStateFlipCommand("facing")
        ));
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.nbt.sign_editor").getString()));
        var l1 = Components.textBox(Sizing.fill(100), "BuildPali");
        var l2 = Components.textBox(Sizing.fill(100), "Studio 2.0");
        content.child(w(l1));
        content.child(w(l2));
        content.child(fullWidthBtn(net.minecraft.text.Text.translatable("gui.panel.nbt.apply_sign").getString(), b -> CommandBuilder.sendSignTextUpdateCommand(l1.getText(), l2.getText(), "", "")));
    }

    public static void buildHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(net.minecraft.text.Text.translatable("gui.panel.hist.header").getString()));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.hist.undo").getString(), b -> CommandBuilder.sendUndoCommand(),
            net.minecraft.text.Text.translatable("gui.panel.hist.redo").getString(), b -> CommandBuilder.sendRedoCommand()
        ));
        var snapBox = Components.textBox(Sizing.fill(100), "snapshot1");
        content.child(w(snapBox));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.hist.snapshot").getString(), b -> CommandBuilder.sendSnapshotCommand(snapBox.getText()),
            net.minecraft.text.Text.translatable("gui.panel.hist.restore").getString(), b -> CommandBuilder.sendRestoreCommand(snapBox.getText())
        ));
    }

    public static void buildClipboardView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(net.minecraft.text.Text.translatable("gui.panel.clip.header").getString()));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.clip.copy").getString(), b -> CommandBuilder.sendCopyCommand(),
            net.minecraft.text.Text.translatable("gui.panel.clip.cut").getString(), b -> CommandBuilder.sendCommand("cut")
        ));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.clip.rotate").getString(), b -> CommandBuilder.sendRotateCommand(90),
            net.minecraft.text.Text.translatable("gui.panel.clip.flip").getString(), b -> CommandBuilder.sendFlipCommand("x")
        ));
        content.child(fullWidthBtn(net.minecraft.text.Text.translatable("gui.panel.clip.paste").getString(), b -> CommandBuilder.sendPasteCommand()));
    }

    public static void buildRegionInfoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(net.minecraft.text.Text.translatable("gui.panel.region.header").getString()));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.region.size").getString(), b -> CommandBuilder.sendRegionSizeCommand(),
            net.minecraft.text.Text.translatable("gui.panel.region.center").getString(), b -> CommandBuilder.sendRegionCenterCommand()
        ));
        content.child(halfBtnRow(
            net.minecraft.text.Text.translatable("gui.panel.region.distr").getString(), b -> CommandBuilder.sendRegionDistrCommand(),
            net.minecraft.text.Text.translatable("gui.panel.region.distr_detail").getString(), b -> CommandBuilder.sendRegionDistrDetailedCommand()
        ));
    }

    public static void buildCreativeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(net.minecraft.text.Text.translatable("gui.panel.creative.header").getString()));
        content.child(infoLabel(net.minecraft.text.Text.translatable("gui.panel.creative.desc").getString()));
    }
}