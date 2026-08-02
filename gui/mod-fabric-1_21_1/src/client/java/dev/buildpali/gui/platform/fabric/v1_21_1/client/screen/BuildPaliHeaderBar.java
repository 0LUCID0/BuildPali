package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 상단바 UI 관리자 (Header Bar Manager)
 * SRP 원칙에 따라 상단 퀵액션, 플로팅 검색바, 설정/닫기 버튼을 안전하게 렌더링한다.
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
        container.surface(Surface.flat(C_TOOLBAR));
        container.padding(Insets.of(4, 8, 4, 8));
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
        FlowLayout strip = Containers.horizontalFlow(Sizing.fixed(800), Sizing.fill());
        strip.verticalAlignment(VerticalAlignment.CENTER);
        strip.gap(0);
        container.horizontalAlignment(HorizontalAlignment.CENTER);
        container.child(strip);

        // ── 1. [좌측] 좌측 사이드바 전체 토글 ──
        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.fixed(220), Sizing.fill());
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.gap(6);
        leftGroup.child(w(glyphBtn(mainScreen != null && mainScreen.isLeftSidebarCollapsed() ? "»" : "«",
                "좌측 사이드바(아이콘+독) 접기/펼치기",
                b -> { if (mainScreen != null) mainScreen.toggleLeftSidebarCollapse(); })));
        String contextText = mainScreen != null ? mainScreen.getTopbarContextText() : "BuildPali";
        if (contextText.length() > 20) contextText = contextText.substring(0, 19) + "…";
        var contextLabel = Components.label(Text.literal(contextText));
        contextLabel.color(Color.ofArgb(0xFFB0B0B0));
        leftGroup.child(contextLabel);
        strip.child(leftGroup);

        // ── 2. [중앙] 커맨드팔레트 ──
        FlowLayout centerGroup = Containers.horizontalFlow(Sizing.fixed(360), Sizing.fill());
        centerGroup.horizontalAlignment(HorizontalAlignment.CENTER);
        centerGroup.verticalAlignment(VerticalAlignment.CENTER);

        // 클릭 가능한 패널
        FlowLayout paletteButton = Containers.horizontalFlow(Sizing.fixed(360), Sizing.fixed(TOOLBAR_H - 8));
        paletteButton.surface(Surface.flat(0xFF2A2A2A));
        paletteButton.padding(Insets.of(0, 8, 0, 8));
        paletteButton.verticalAlignment(VerticalAlignment.CENTER);
        paletteButton.gap(6);

        // 돋보기 아이콘
        var searchIcon = Components.label(Text.literal("🔍"));
        paletteButton.child(searchIcon);

        // 텍스트 라벨
        var searchLabel = Components.label(Text.literal("명령어, 블록, AI 검색... (Ctrl+P)"));
        searchLabel.color(Color.ofArgb(0xFF888888));
        paletteButton.child(searchLabel);

        // 클릭 시 팔레트 열기
        paletteButton.mouseDown().subscribe((x, y, button) -> {
            if (button == 0 && mainScreen != null) {
                openCommandPalette();
            }
            return true;
        });

        centerGroup.child(w(paletteButton));
        strip.child(centerGroup);

        // ── 3. [우측] 설정 + 우측 사이드바 전체 토글 ──
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.fixed(220), Sizing.fill());
        rightGroup.horizontalAlignment(HorizontalAlignment.RIGHT);
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.gap(6);

        rightGroup.child(w(iconBtn(GuiIconResources.SETTINGS, "설정 모달 열기 (Settings)", b -> {
            if (mainScreen != null) mainScreen.openSettingsModal();
        })));
        rightGroup.child(w(glyphBtn(mainScreen != null && mainScreen.isRightSidebarCollapsed() ? "«" : "»",
                "우측 사이드바(아이콘+독) 접기/펼치기",
                b -> { if (mainScreen != null) mainScreen.toggleRightSidebarCollapse(); })));

        strip.child(rightGroup);
    }

    private void openCommandPalette() {
        if (mainScreen != null) {
            mainScreen.openCommandPalette();
        }
    }

    private Component iconBtn(Identifier icon, String tipText, java.util.function.Consumer<io.wispforest.owo.ui.component.ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress::accept);
        int dim = TOOLBAR_H - 8; // 20px x 20px
        size(btn, Sizing.fixed(dim), Sizing.fixed(dim));
        btn.textShadow(false);
        btn.renderer(GuiIconResources.flatWithIcon(icon, 0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        tooltip(btn, Text.literal(tipText));
        return (Component)(Object) btn;
    }

    private Component glyphBtn(String glyph, String tipText, java.util.function.Consumer<io.wispforest.owo.ui.component.ButtonComponent> onPress) {
        var btn = Components.button(Text.literal(glyph), onPress::accept);
        int dim = TOOLBAR_H - 8;
        size(btn, Sizing.fixed(dim), Sizing.fixed(dim));
        btn.textShadow(false);
        tooltip(btn, Text.literal(tipText));
        return (Component)(Object) btn;
    }

}
