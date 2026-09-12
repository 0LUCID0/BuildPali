package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import java.util.function.Consumer;
import io.wispforest.owo.ui.component.ButtonComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIImageButtonFactory;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 상단바 UI 관리자 (Header Bar Manager)
 * SRP 원칙에 따라 사이드바 토글, 커맨드 팔레트 모달 열기(Ctrl+P), 설정 버튼을 통합 관리한다.
 *
 * <p>중앙 Command Center는 VS Code처럼 클릭 시 커맨드 팔레트 모달을 여는 단일 진입점이다.
 * 인라인 텍스트박스와 별도 모달을 이중으로 두지 않는다.</p>
 */
public class BuildPaliHeaderBar {

    private static final int TOOLBAR_H = 28;
    private static final int C_TOOLBAR  = 0xFF1A1A1A;

    private final BuildPaliOwoMainScreen mainScreen;
    private FlowLayout container;

    public BuildPaliHeaderBar(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public FlowLayout createHeaderBar() {
        container = Containers.horizontalFlow(Sizing.fill(), Sizing.fixed(TOOLBAR_H));
        container.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.TOOLBAR_BG));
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
        leftGroup.child(glyphBtn(mainScreen != null && mainScreen.isLeftSidebarCollapsed() ? "»" : "«",
                Text.translatable("gui.header.toggle_left_sidebar"),
                b -> { if (mainScreen != null) mainScreen.toggleLeftSidebarCollapse(); }));

        var logoLabel = Components.label(Text.literal("§9§lBP §fBuildPali"));
        logoLabel.color(Color.ofArgb(0xFFB0B0B8));
        tooltip(logoLabel, Text.translatable("gui.header.logo_tooltip"));
        leftGroup.child(w(logoLabel));
        container.child(leftGroup);

        // 2. 중앙 영역: VS Code 스타일 Command Center (클릭 시 커맨드 팔레트 모달 열기)
        FlowLayout center = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        center.verticalAlignment(VerticalAlignment.CENTER);
        center.horizontalAlignment(HorizontalAlignment.CENTER);

        FlowLayout commandCenterPill = Containers.horizontalFlow(Sizing.fixed(300), Sizing.fixed(20));
        commandCenterPill.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.PILL_BG));
        commandCenterPill.padding(Insets.of(1, 1, 6, 6));
        commandCenterPill.verticalAlignment(VerticalAlignment.CENTER);
        commandCenterPill.gap(4);

        // 돋보기 아이콘
        commandCenterPill.child(UIImageButtonFactory.create(GuiIconResources.SEARCH, 16,
                Text.translatable("gui.header.palette_modal_tooltip").getString(), b -> openCommandPalette()));

        // 안내 라벨
        var hintLabel = Components.label(Text.translatable("gui.header.command_center_label"));
        hintLabel.color(Color.ofArgb(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.TEXT_MUTED)));
        commandCenterPill.child(w(hintLabel));

        // 우측 스페이서
        commandCenterPill.child(w(Containers.horizontalFlow(Sizing.expand(), Sizing.fill())));

        // 단축키 힌트 라벨
        commandCenterPill.child(w(Components.label(Text.literal("§8Ctrl+P"))));

        commandCenterPill.mouseDown().subscribe((mouseX, mouseY, button) -> {
            openCommandPalette();
            return true;
        });
        tooltip(commandCenterPill, Text.translatable("gui.header.palette_modal_tooltip"));

        center.child(commandCenterPill);
        container.child(center);

        // 3. 우측 영역: 환경설정(⚙), 우측 접기(») 버튼
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.gap(4);

        rightGroup.child(w(UIImageButtonFactory.create(GuiIconResources.SETTINGS, 20, Text.translatable("gui.header.settings_tooltip").getString(), b -> {
            if (mainScreen != null) mainScreen.openSettingsModal();
        })));

        rightGroup.child(glyphBtn(mainScreen != null && mainScreen.isRightSidebarCollapsed() ? "«" : "»",
                Text.translatable("gui.header.toggle_right_sidebar"),
                b -> { if (mainScreen != null) mainScreen.toggleRightSidebarCollapse(); }));

        container.child(rightGroup);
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
            // 패널 라우팅은 BuildPaliSubScreenRouter를 단일 진실 공급원으로 사용한다.
            // 여기서 별도 매핑을 두면 별칭/가용성 체크가 라우터와 어긋날 수 있으므로 위임만 한다.
            String target = input.substring(5).trim().toLowerCase();
            mainScreen.openOwoPanelScreen(target);
            return;
        }

        if (input.startsWith("tool:")) {
            String toolName = input.substring(5).trim().toLowerCase();
            mainScreen.sendPaletteCommand("bp " + toolName);
            EditorState.get().showToast(Text.translatable("gui.toast.tool_run", toolName).getString(), false);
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

    private Component glyphBtn(String glyph, Text tipText, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.literal(glyph), onPress::accept);
        int dim = TOOLBAR_H - 8;
        size(btn, Sizing.fixed(dim), Sizing.fixed(dim));
        btn.textShadow(false);
        tooltip(btn, tipText);
        return w(btn);
    }
}
