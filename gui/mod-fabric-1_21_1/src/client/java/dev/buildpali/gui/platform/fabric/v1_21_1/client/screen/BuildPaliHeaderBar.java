package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIImageButtonFactory;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 상단바 UI 관리자 (Header Bar Manager)
 * SRP 원칙에 따라 상단 퀵액션, 인라인 커맨드 입력창, 스포트라이트 모달 열기(Ctrl+P), 설정/닫기 버튼을 통합 관리한다.
 */
public class BuildPaliHeaderBar {

    private static final int TOOLBAR_H = 28;
    private static final int C_TOOLBAR  = 0xFF1A1A1A;

    private final BuildPaliOwoMainScreen mainScreen;
    private FlowLayout container;
    private String paletteInput = "";
    private TextBoxComponent paletteInputBox;

    public BuildPaliHeaderBar(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public FlowLayout createHeaderBar() {
        container = Containers.horizontalFlow(Sizing.fill(), Sizing.fixed(TOOLBAR_H));
        container.surface(Surface.flat(C_TOOLBAR));
        container.padding(Insets.of(4, 4, 2, 2));
        container.verticalAlignment(VerticalAlignment.CENTER);

        buildContent();
        return container;
    }

    public void rebuild() {
        if (container != null) {
            container.clearChildren();
            buildContent();
        }
    }

    private void buildContent() {
        container.horizontalAlignment(HorizontalAlignment.LEFT);
        container.verticalAlignment(VerticalAlignment.CENTER);
        container.gap(4);

        // 1. 좌측 영역: 사이드바 접기 버튼 + [BP] 로고 뱃지
        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.gap(6);
        leftGroup.child(glyphBtn(mainScreen != null && mainScreen.isLeftSidebarCollapsed() ? "\u00bb" : "\u00ab",
                "좌측 사이드바(아이콘+독) 접기/펼치기",
                b -> { if (mainScreen != null) mainScreen.toggleLeftSidebarCollapse(); }));

        var logoLabel = Components.label(Text.literal("§9§lBP §fBuildPali"));
        logoLabel.color(Color.ofArgb(0xFFB0B0B8));
        tooltip(logoLabel, Text.literal("§9BuildPali §7Next-Gen In-Game Editor"));
        leftGroup.child(w(logoLabel));
        container.child(leftGroup);

        // 2. 중앙 영역: VS Code 스타일 Command Center (완전 중앙 정렬)
        FlowLayout center = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        center.verticalAlignment(VerticalAlignment.CENTER);
        center.horizontalAlignment(HorizontalAlignment.CENTER);

        FlowLayout commandCenterPill = Containers.horizontalFlow(Sizing.fixed(300), Sizing.fixed(20));
        commandCenterPill.surface(Surface.flat(0xFF252529));
        commandCenterPill.padding(Insets.of(1, 1, 6, 6));
        commandCenterPill.verticalAlignment(VerticalAlignment.CENTER);
        commandCenterPill.gap(4);

        // 돋보기 아이콘
        var searchIcon = UIImageButtonFactory.create(GuiIconResources.SEARCH, 16, "명령어 검색 포커스", b -> focusInput());
        commandCenterPill.child(searchIcon);

        // 인라인 텍스트박스 (투명 배경으로 커맨드 센터에 자연스럽게 흡수)
        paletteInputBox = Components.textBox(Sizing.expand(), this.paletteInput);
        paletteInputBox.setDrawsBackground(false);
        paletteInputBox.setPlaceholder(Text.literal("명령어 또는 도구 검색..."));
        paletteInputBox.setMaxLength(128);
        paletteInputBox.onChanged().subscribe(value -> {
            this.paletteInput = value == null ? "" : value;
            if (mainScreen != null) {
                mainScreen.updateCommandDropdown(this.paletteInput);
            }
        });
        commandCenterPill.child(w(paletteInputBox));

        // 단축키 힌트 라벨
        var shortcutHint = Components.label(Text.literal("§8Ctrl+P"));
        commandCenterPill.child(w(shortcutHint));

        // 실행 버튼 (↵)
        var runButton = Components.button(Text.literal("↵"), b -> executeCurrentInput());
        size(runButton, Sizing.fixed(16), Sizing.fixed(16));
        runButton.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(
                0xFF1D4ED8, 0xFF2563EB, 0xFF1E3A8A));
        runButton.textShadow(false);
        tooltip(runButton, Text.literal("입력한 명령어/패널 즉시 실행 (Enter)"));
        commandCenterPill.child(w(runButton));

        center.child(commandCenterPill);
        container.child(center);

        // 3. 우측 영역: 커맨드 팔레트 모달(⌘), 환경설정(⚙), 우측 접기(») 버튼
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.gap(4);

        var openModalBtn = Components.button(Text.literal("⌘"), b -> openCommandPalette(this.paletteInput));
        size(openModalBtn, Sizing.fixed(20), Sizing.fixed(20));
        openModalBtn.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(
                0xFF2A2A2E, 0xFF3D3D44, 0xFF1E1E22));
        openModalBtn.textShadow(false);
        tooltip(openModalBtn, Text.literal("스포트라이트 커맨드 팔레트 모달 열기 (Ctrl+P)"));
        rightGroup.child(w(openModalBtn));

        rightGroup.child(w(UIImageButtonFactory.create(GuiIconResources.SETTINGS, 20, "설정 모달 열기 (Settings)", b -> {
            if (mainScreen != null) mainScreen.openSettingsModal();
        })));

        rightGroup.child(glyphBtn(mainScreen != null && mainScreen.isRightSidebarCollapsed() ? "\u00ab" : "\u00bb",
                "우측 사이드바(아이콘+패널) 접기/펼치기",
                b -> { if (mainScreen != null) mainScreen.toggleRightSidebarCollapse(); }));

        container.child(rightGroup);
    }

    public boolean isInputFocused() {
        return paletteInputBox != null && paletteInputBox.isFocused();
    }

    /**
     * 상단바 인라인 텍스트박스로 즉시 포커스를 이동하고 커서를 텍스트 끝으로 배치한다.
     */
    public void focusInput() {
        if (paletteInputBox != null) {
            paletteInputBox.setFocused(true);
            paletteInputBox.setCursorToEnd(false);
            if (mainScreen != null) {
                mainScreen.updateCommandDropdown(this.paletteInput);
            }
        }
    }

    public void executeCurrentInput() {
        if (mainScreen != null) mainScreen.closeCommandDropdown();
        executeCommand(this.paletteInput);
    }

    public void openCommandPalette() {
        if (mainScreen != null) {
            mainScreen.closeCommandDropdown();
            mainScreen.openCommandPalette();
        }
    }

    public void openCommandPalette(String initialQuery) {
        if (mainScreen != null) {
            mainScreen.closeCommandDropdown();
            String normalized = initialQuery == null ? "" : initialQuery.trim();
            mainScreen.openCommandPalette(normalized);
        }
    }

    public void executeCommand(String rawInput) {
        if (mainScreen == null) return;
        mainScreen.closeCommandDropdown();
        String input = rawInput == null ? "" : rawInput.trim();
        if (input.isEmpty()) return;

        if (input.startsWith("jump:")) {
            String target = input.substring(5).trim().toLowerCase();
            switch (target) {
                case "ai" -> mainScreen.openOwoPanelScreen("ai");
                case "terrain", "trn" -> mainScreen.openOwoPanelScreen("trn");
                case "io", "schem", "schematic" -> mainScreen.openOwoPanelScreen("io");
                case "shape" -> mainScreen.openOwoPanelScreen("shape");
                case "brush" -> mainScreen.openOwoPanelScreen("brush");
                case "sel", "selection" -> mainScreen.openOwoPanelScreen("sel");
                case "settings", "set" -> mainScreen.openSettingsModal();
                case "nbt" -> mainScreen.openOwoPanelScreen("nbt");
                case "clip", "clipboard" -> mainScreen.openOwoPanelScreen("clip");
                case "creative", "inv" -> mainScreen.openOwoPanelScreen("creative");
                case "hist", "history" -> mainScreen.openOwoPanelScreen("hist");
                case "ops", "operations" -> mainScreen.openOwoPanelScreen("ops");
                case "pat", "pattern" -> mainScreen.openOwoPanelScreen("pat");
                case "mask" -> mainScreen.openOwoPanelScreen("mask");
                case "region" -> mainScreen.openOwoPanelScreen("region");
                case "preset" -> mainScreen.openOwoPanelScreen("preset");
                case "multisel" -> mainScreen.openOwoPanelScreen("multisel");
                default -> EditorState.get().showToast("알 수 없는 패널: " + target, true);
            }
            return;
        }

        if (input.startsWith("tool:")) {
            String toolName = input.substring(5).trim().toLowerCase();
            mainScreen.sendPaletteCommand("bp " + toolName);
            EditorState.get().showToast("도구 실행: " + toolName, false);
            return;
        }

        if (input.startsWith("/")) {
            mainScreen.sendPaletteCommand(input.substring(1));
        } else if (input.startsWith("bp ")) {
            mainScreen.sendPaletteCommand(input);
        } else {
            mainScreen.sendPaletteCommand("bp " + input);
        }
    }

    private Component glyphBtn(String glyph, String tipText, java.util.function.Consumer<io.wispforest.owo.ui.component.ButtonComponent> onPress) {
        var btn = Components.button(Text.literal(glyph), onPress::accept);
        int dim = TOOLBAR_H - 8;
        size(btn, Sizing.fixed(dim), Sizing.fixed(dim));
        btn.textShadow(false);
        tooltip(btn, Text.literal(tipText));
        return w(btn);
    }
}
