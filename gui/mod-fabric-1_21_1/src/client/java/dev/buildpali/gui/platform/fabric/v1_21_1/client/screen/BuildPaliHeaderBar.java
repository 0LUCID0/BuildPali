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
        // ?? ??? ??? ??(??? ?/? ?)? ????, ?? ??? ?? ?? ?? ????.
        container.horizontalAlignment(HorizontalAlignment.LEFT);
        container.gap(4);

        // ?? [?? ?] ?? ???? ??/??? ??
        container.child(glyphBtn(mainScreen != null && mainScreen.isLeftSidebarCollapsed() ? "\u00bb" : "\u00ab",
                "\uc88c\uce21 \uc0ac\uc774\ub4dc\ubc14(\uc544\uc774\ucf58+\ub3c5) \uc811\uae30/\ud3bc\uce58\uae30",
                b -> { if (mainScreen != null) mainScreen.toggleLeftSidebarCollapse(); }));

        // ?? [??] ???? ?? + ??? ??? + ??/?? + ?? (?? ? ?? ??) ??
        FlowLayout center = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        center.verticalAlignment(VerticalAlignment.CENTER);
        center.gap(6);
        center.padding(Insets.horizontal(4));

        String contextText = mainScreen != null ? mainScreen.getTopbarContextText() : "BuildPali";
        if (contextText.length() > 20) contextText = contextText.substring(0, 19) + "\u2026";
        var contextLabel = Components.label(Text.literal(contextText));
        contextLabel.color(Color.ofArgb(0xFFB0B0B0));
        contextLabel.maxWidth(160);
        center.child(w(contextLabel));

        // ??? ??? (??? ? ?? ??? ????)
        paletteInputBox = Components.textBox(Sizing.expand(), this.paletteInput);
        paletteInputBox.onChanged().subscribe(value -> {
            this.paletteInput = value == null ? "" : value;
            if (mainScreen != null) {
                mainScreen.updateCommandDropdown(this.paletteInput);
            }
        });
        center.child(w(paletteInputBox));

        var runButton = Components.button(Text.literal("\u21b5"), b -> executeCurrentInput());
        size(runButton, Sizing.fixed(32), Sizing.fixed(TOOLBAR_H - 8));
        runButton.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(
                0xFF2E7D32, 0xFF388E3C, 0xFF1B5E20));
        runButton.textShadow(false);
        tooltip(runButton, Text.literal("\uc785\ub825\ud55c \uba85\ub839\uc5b4/\ud328\ub110 \uc989\uc2dc \uc2e4\ud589 (Enter)"));
        center.child(w(runButton));

        var openModalBtn = Components.button(Text.literal("\uD83D\uDD0D"), b -> openCommandPalette(this.paletteInput));
        size(openModalBtn, Sizing.fixed(32), Sizing.fixed(TOOLBAR_H - 8));
        openModalBtn.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(
                0xFF2A2A2E, 0xFF3D3D44, 0xFF1E1E22));
        openModalBtn.textShadow(false);
        tooltip(openModalBtn, Text.literal("\uc2a4\ud3ec\ud2b8\ub77c\uc774\ud2b8 \ucee4\ub9e8\ub4dc \ud314\ub808\ud2b8 \ubaa8\ub2ec \uc5f4\uae30 (Ctrl+P)"));
        center.child(w(openModalBtn));

        center.child(w(UIImageButtonFactory.create(GuiIconResources.SETTINGS, TOOLBAR_H - 8, "\uc124\uc815 \ubaa8\ub2ec \uc5f4\uae30 (Settings)", b -> {
            if (mainScreen != null) mainScreen.openSettingsModal();
        })));

        container.child(center);

        // ?? [?? ?] ?? ???? ??/??? ??
        container.child(glyphBtn(mainScreen != null && mainScreen.isRightSidebarCollapsed() ? "\u00ab" : "\u00bb",
                "\uc6b0\uce21 \uc0ac\uc774\ub4dc\ubc14(\uc544\uc774\ucf58+\ud328\ub110) \uc811\uae30/\ud3bc\uce58\uae30",
                b -> { if (mainScreen != null) mainScreen.toggleRightSidebarCollapse(); }));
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
