package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;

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

        content.child(sectionHeader("▶ 도구 (Tools)"));
        content.child(toolSelectRow(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE, "편집",
                BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT, "브러시"));
        content.child(toolSelectRow(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP, "도형",
                BuildPaliOwoMainScreen.LeftToolMenu.GENERATE, "생성"));
        content.child(toolSelectRow(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.SELECTION, "선택",
                BuildPaliOwoMainScreen.LeftToolMenu.MATERIAL_PAINT, "패턴"));
        content.child(toolSelectRow(mainScreen, menu, onRebuild,
                BuildPaliOwoMainScreen.LeftToolMenu.MASK, "마스크",
                BuildPaliOwoMainScreen.LeftToolMenu.TERRAIN, "지형"));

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

    private static FlowLayout toolSelectRow(BuildPaliOwoMainScreen mainScreen,
                                            BuildPaliOwoMainScreen.LeftToolMenu active, Runnable onRebuild,
                                            BuildPaliOwoMainScreen.LeftToolMenu m1, String l1,
                                            BuildPaliOwoMainScreen.LeftToolMenu m2, String l2) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.gap(4);
        row.padding(io.wispforest.owo.ui.core.Insets.of(0, 2, 0, 0));
        row.child(w(toolChip(mainScreen, active, onRebuild, m1, l1)));
        row.child(w(toolChip(mainScreen, active, onRebuild, m2, l2)));
        return row;
    }

    private static io.wispforest.owo.ui.component.ButtonComponent toolChip(BuildPaliOwoMainScreen mainScreen,
                                            BuildPaliOwoMainScreen.LeftToolMenu active, Runnable onRebuild,
                                            BuildPaliOwoMainScreen.LeftToolMenu menu, String label) {
        boolean sel = menu == active;
        var btn = Components.button(net.minecraft.text.Text.literal(label), b -> {
            if (mainScreen != null) mainScreen.selectLeftToolMenu(menu);
            if (onRebuild != null) onRebuild.run();
        });
        size(btn, Sizing.expand(), Sizing.fixed(18));
        btn.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(
            sel ? 0xFF1D4ED8 : 0xFF2A2A2E,
            sel ? 0xFF2563EB : 0xFF3D3D44,
            0xFF1A1A1C));
        btn.textShadow(false);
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
        FlowLayout chipsRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        chipsRow.gap(3);
        for (var preset : dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager.PRESETS) {
            boolean isSelected = preset.id.equals(sessionMgr.getSelectedStyleId());
            var chip = Components.button(net.minecraft.text.Text.literal(preset.name), b -> {
                sessionMgr.setSelectedStyleId(preset.id);
                if (onRebuild != null) onRebuild.run();
            });
            size(chip, Sizing.content(), Sizing.fixed(16));
            chip.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(
                isSelected ? 0xFF1D4ED8 : 0xFF2A2A2E,
                isSelected ? 0xFF2563EB : 0xFF3D3D44,
                0xFF1A1A1C));
            tooltip(chip, net.minecraft.text.Text.literal(preset.promptAugmentation));
            chipsRow.child(w(chip));
        }
        content.child(chipsRow);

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
        var patBox = Components.textBox(Sizing.fill(100), "stone");
        content.child(w(patBox));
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
        String[] names = { "구", "돔", "원기둥", "원뿔", "피라미드", "타원체" };
        String[] keys = { "sphere", "dome", "cylinder", "cone", "pyramid", "ellipsoid" };
        content.child(optionChips(names, i -> {
            shape[0] = keys[i];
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
        // 패턴 도구: 혼합 패턴 문자열만 정함.
        content.child(infoLabel("§7혼합 패턴 (weighted):"));
        var patBox = Components.textBox(Sizing.fill(100), "50%stone,50%cobblestone");
        content.child(w(patBox));
        content.child(fullWidthBtn("패턴 적용 (Set)", b -> CommandBuilder.sendPatternSetCommand(patBox.getText())));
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