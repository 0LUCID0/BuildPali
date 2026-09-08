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
        if (type == null) return (c, m, r) -> c.child(infoLabel("패널이 선택되지 않았습니다."));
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
            default          -> (c, m, r) -> c.child(infoLabel("§8" + type.displayName + " 뷰 로드됨"));
        };
    }

    /** 왼쪽 도구 도크: '도구 종류 선택 -> 그 도구의 세부 옵션'. (AXIOM 모델) */
    public static void buildLeftToolView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BuildPaliOwoMainScreen.LeftToolMenu menu = mainScreen != null ? mainScreen.getLeftToolMenu() : BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE;

        content.child(sectionHeader("▶ 도구 팔레트 (Tools)"));

        // 4x2 정사각형 아이콘 그리드 (AXIOM 스타일 도구 팔레트)
        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        row1.gap(2);
        row1.padding(io.wispforest.owo.ui.core.Insets.of(1, 1, 1, 1));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE, "편집", GuiIconResources.SETBLOCK,
                "§e[편집 (Edit)]§r\n블록 채우기, 교체 및 기본 명령")));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT, "브러시", GuiIconResources.BRUSH,
                "§e[브러시 (Brush)]§r\n구형/원형 3D 브러시 페인팅 및 지형 조각")));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP, "도형", GuiIconResources.icon("cube"),
                "§e[도형 (Shape)]§r\n육면체, 구, 원기둥 3D 프리미티브 생성")));
        row1.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.GENERATE, "생성", GuiIconResources.icon("action_generated"),
                "§e[생성 (Generate)]§r\n벽체, 지붕 및 식생 자율 절차 생성")));
        content.child(row1);

        FlowLayout row2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        row2.gap(2);
        row2.padding(io.wispforest.owo.ui.core.Insets.of(1, 1, 1, 1));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.SELECTION, "선택", GuiIconResources.icon("selection_box"),
                "§e[선택 (Selection)]§r\n영역 3D 박스 선택 및 바운딩 조작")));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.MATERIAL_PAINT, "패턴", GuiIconResources.MATERIAL,
                "§e[패턴 (Pattern)]§r\n블록 비율 팔레트 및 재질 페인팅")));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.MASK, "마스크", GuiIconResources.icon("air_mask"),
                "§e[마스크 (Mask)]§r\n특정 블록 대상 필터링 및 조건부 마스킹")));
        row2.child(w(squareToolButton(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.TERRAIN, "지형", GuiIconResources.WORLD,
                "§e[지형 (Terrain)]§r\n지형 융기, 침식, 평탄화 및 바이옴 편집")));
        content.child(row2);

        // 현재 활성 도구 설명 바
        content.child(activeToolBadge(menu));

        content.child(sectionHeader("▶ 도구 옵션 (Options)"));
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
        String text = switch (menu) {
            case EDIT_CORE -> "§b[편집] §7채우기/교체/기본조작";
            case BRUSH_SCULPT -> "§b[브러시] §73D 조각 및 페인팅";
            case SHAPE_STAMP -> "§b[도형] §73D 프리미티브 생성";
            case GENERATE -> "§b[생성] §7절차적 구조물 생성";
            case SELECTION -> "§b[선택] §73D 바운딩 박스 조작";
            case MATERIAL_PAINT -> "§b[패턴] §7재질 비율 팔레트";
            case MASK -> "§b[마스크] §7조건부 블록 필터링";
            case TERRAIN -> "§b[지형] §7지형 융기/침식/바이옴";
        };
        var label = Components.label(net.minecraft.text.Text.literal(text));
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

        content.child(sectionHeader("▶ AI 건축 코파일럿 (Multi-turn)"));

        content.child(infoLabel("§7건축 스타일 프리셋:"));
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
            "자율 건축 생성", b -> {
                String p = promptBox.getText();
                if (!p.isBlank()) {
                    sessionMgr.submitPrompt(p);
                    promptBox.setText("");
                    if (onRebuild != null) onRebuild.run();
                }
            },
            "세션 초기화", b -> {
                sessionMgr.clearHistory();
                if (onRebuild != null) onRebuild.run();
            }
        ));
    }

    // ── 도구 옵션: 파라미터 중심(세부 옵션만) ──────────────

    public static void buildOperationsView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 편집 도구: 대상 패턴만 정하고 채우기/비우기.
        content.child(infoLabel("§7채울 패턴 (Pattern):"));
        var state = dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState.get();
        String initialPat = (state != null) ? state.buildPatternExpr() : "stone";
        var patBox = Components.textBox(Sizing.fill(100), initialPat);
        content.child(w(patBox));
        content.child(fullWidthBtn(net.minecraft.text.Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.openPatternModal();
        }));
        content.child(halfBtnRow(
            "채우기 (Set)", b -> CommandBuilder.sendSetCommand(patBox.getText()),
            "비우기 (Air)", b -> CommandBuilder.sendSetCommand("air")
        ));
    }

    public static void buildBrushView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 브러시 도구: 종류 + 반경 + 재료.
        content.child(infoLabel("§7브러시 종류:"));
        final String[] mode = { "sphere" };
        content.child(optionChips(new String[]{"구", "평탄화", "중력"}, i -> {
            mode[0] = switch (i) { case 1 -> "flatten"; case 2 -> "gravity"; default -> "sphere"; };
            EditorState.get().showToast("브러시: " + mode[0], false);
        }));
        content.child(buildSliderRow("반경 (Radius):", 1, 30, 5, v -> {}));
        content.child(infoLabel("§7재료 (Material):"));
        var matBox = Components.textBox(Sizing.fill(100), "stone");
        content.child(w(matBox));
        content.child(fullWidthBtn("브러시 장착 (Bind)", b -> {
            switch (mode[0]) {
                case "flatten" -> CommandBuilder.sendFlattenBrushCommand(5, 1.0);
                case "gravity" -> CommandBuilder.sendGravityBrushCommand(matBox.getText(), 5);
                default -> CommandBuilder.sendBrushCommand("sphere", 5, matBox.getText());
            }
        }));
    }

    public static void buildShapeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 도형 도구: 종류 + 반경 + 솔리드/할로우.
        content.child(infoLabel("§7도형 종류:"));
        final String[] shape = { "sphere" };
        String[] names1 = { "구", "돔", "원기둥" };
        String[] keys1 = { "sphere", "dome", "cylinder" };
        content.child(optionChips(names1, i -> {
            shape[0] = keys1[i];
            EditorState.get().shapePreviewActive = true;
            GhostPreviewRenderer.invalidateCache();
        }));
        String[] names2 = { "원뿔", "피라미드", "타원체" };
        String[] keys2 = { "cone", "pyramid", "ellipsoid" };
        content.child(optionChips(names2, i -> {
            shape[0] = keys2[i];
            EditorState.get().shapePreviewActive = true;
            GhostPreviewRenderer.invalidateCache();
        }));
        content.child(buildSliderRow("반경 (Radius):", 1, 50, 8, v -> {
            EditorState.get().shapePreviewActive = true;
            EditorState.get().shapePreviewRadius = v;
            GhostPreviewRenderer.invalidateCache();
        }));
        content.child(halfBtnRow(
            "솔리드 (Solid)", b -> CommandBuilder.sendShapeCommand(shape[0], "stone", 8, 0),
            "속 비우기 (Hollow)", b -> CommandBuilder.sendHollowShapeCommand(shape[0], "stone", 8, 1)
        ));
    }

    public static void buildGenerateView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 생성 도구: 생성 종류만 고르면 즉시 실행.
        content.child(infoLabel("§7생성 종류:"));
        content.child(optionChips(new String[]{"나무", "광맥", "노이즈", "동굴", "미로"}, i -> {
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
        content.child(infoLabel("§83D 기즈모로 선택 영역을 조정합니다 (플레이어 위치 무관)."));
        content.child(infoLabel("§7선택 모드:"));
        content.child(optionChips(new String[]{"직육면체", "확장", "폴리곤"}, i -> {
            String m = switch (i) { case 1 -> "extend"; case 2 -> "poly"; default -> "cuboid"; };
            CommandBuilder.sendSelModeCommand(m);
        }));
        content.child(buildSliderRow("확장/축소 량:", 1, 16, 1, v -> {}));
        content.child(halfBtnRow(
            "Expand", b -> CommandBuilder.sendExpandCommand(1),
            "Contract", b -> CommandBuilder.sendContractCommand(1)
        ));
        content.child(fullWidthBtn("선택 해제 (Clear)", b -> CommandBuilder.sendClearSelectionCommand()));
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
        content.child(infoLabel("§7마스크 식 (mask):"));
        var maskBox = Components.textBox(Sizing.fill(100), "#solid");
        content.child(w(maskBox));
        content.child(halfBtnRow(
            "적용 (Set)", b -> CommandBuilder.sendMaskCommand(maskBox.getText()),
            "해제 (Clear)", b -> CommandBuilder.sendMaskClearCommand()
        ));
    }

    public static void buildTerrainView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 지형 도구: 모드 + 반경/강도.
        content.child(infoLabel("§7지형 모드:"));
        final String[] mode = { "smooth" };
        content.child(optionChips(new String[]{"스무딩", "올리기", "내리기", "평탄화"}, i -> {
            mode[0] = switch (i) { case 1 -> "raise"; case 2 -> "lower"; case 3 -> "flatten"; default -> "smooth"; };
            EditorState.get().showToast("지형 모드: " + mode[0], false);
        }));
        content.child(buildSliderRow("반경 (Radius):", 1, 50, 8, v -> {}));
        content.child(buildSliderRow("강도 (Strength):", 1, 10, 5, v -> {}));
        content.child(fullWidthBtn("지형 적용 (Apply)", b -> {
            if ("flatten".equals(mode[0])) CommandBuilder.sendTerrainGenerateCommand("flat", 16);
            else CommandBuilder.sendTerrainBrushCommand(mode[0], 8, 0.5);
        }));
    }

    // ── 우측 도크 패널(정보/보조 뷰) ──────────────────────

    public static void buildIoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader("▶ 스키매틱 I/O (Schem)"));
        var nameBox = Components.textBox(Sizing.fill(100), "my_structure");
        content.child(w(nameBox));
        content.child(halfBtnRow(
            "저장 (Save)", b -> CommandBuilder.sendSchematicSaveCommand(nameBox.getText()),
            "불러오기 (Load)", b -> CommandBuilder.sendSchematicLoadCommand(nameBox.getText())
        ));
        content.child(halfBtnRow(
            "목록 (List)", b -> CommandBuilder.sendSchematicListCommand(),
            "삭제 (Delete)", b -> CommandBuilder.sendSchematicDeleteCommand(nameBox.getText())
        ));
    }

    public static void buildNbtView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader("▶ NBT & 속성 인스펙터"));
        content.child(halfBtnRow(
            "상/하 반전 (half)", b -> CommandBuilder.sendQuickStateFlipCommand("half"),
            "90도 회전 (facing)", b -> CommandBuilder.sendQuickStateFlipCommand("facing")
        ));
        content.child(infoLabel("§7표지판 인라인 편집기:"));
        var l1 = Components.textBox(Sizing.fill(100), "BuildPali");
        var l2 = Components.textBox(Sizing.fill(100), "Studio 2.0");
        content.child(w(l1));
        content.child(w(l2));
        content.child(fullWidthBtn("표지판 동기화 (Apply Sign)", b -> CommandBuilder.sendSignTextUpdateCommand(l1.getText(), l2.getText(), "", "")));
    }

    public static void buildHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader("▶ 히스토리 타임라인 (History)"));
        content.child(halfBtnRow(
            "실행 취소 (Undo)", b -> CommandBuilder.sendUndoCommand(),
            "다시 실행 (Redo)", b -> CommandBuilder.sendRedoCommand()
        ));
        var snapBox = Components.textBox(Sizing.fill(100), "snapshot1");
        content.child(w(snapBox));
        content.child(halfBtnRow(
            "스냅샷 (Snapshot)", b -> CommandBuilder.sendSnapshotCommand(snapBox.getText()),
            "복원 (Restore)", b -> CommandBuilder.sendRestoreCommand(snapBox.getText())
        ));
    }

    public static void buildClipboardView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader("▶ 클립보드 (Clipboard)"));
        content.child(halfBtnRow(
            "복사 (Copy)", b -> CommandBuilder.sendCopyCommand(),
            "잘라내기 (Cut)", b -> CommandBuilder.sendCommand("cut")
        ));
        content.child(halfBtnRow(
            "회전 (Rotate)", b -> CommandBuilder.sendRotateCommand(90),
            "뒤집기 (Flip)", b -> CommandBuilder.sendFlipCommand("x")
        ));
        content.child(fullWidthBtn("붙여넣기 (Paste)", b -> CommandBuilder.sendPasteCommand()));
    }

    public static void buildRegionInfoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader("▶ 영역 정보 (Region Info)"));
        content.child(halfBtnRow(
            "크기 (Size)", b -> CommandBuilder.sendRegionSizeCommand(),
            "중심 (Center)", b -> CommandBuilder.sendRegionCenterCommand()
        ));
        content.child(halfBtnRow(
            "블록 분포 (Distr)", b -> CommandBuilder.sendRegionDistrCommand(),
            "상세 분포 (Detail)", b -> CommandBuilder.sendRegionDistrDetailedCommand()
        ));
    }

    public static void buildCreativeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader("▶ 크리에이티브 팔레트"));
        content.child(infoLabel("§8블록 및 그라디언트 탐색"));
    }
}