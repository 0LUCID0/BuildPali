package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;

import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 상단바 UI 관리자 (Header Bar Manager)
 * SRP 원칙에 따라 상단 모드 스위처, 커맨드 팔레트, AI 프롬프트바, 유틸리티 버튼을 독립 관리한다.
 */
public class BuildPaliHeaderBar {

    private static final int TOOLBAR_H = 28;
    private static final int C_TOOLBAR  = 0xFF1A1A1A;
    private static final int C_SPLIT    = 0xFF2A2A2A;

    private final BuildPaliOwoMainScreen mainScreen;
    private FlowLayout container;

    public BuildPaliHeaderBar(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public FlowLayout createHeaderBar() {
        container = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TOOLBAR_H));
        container.surface(Surface.flat(C_TOOLBAR));
        container.padding(Insets.of(4, 6, 4, 6));
        container.gap(6);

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
        container.verticalAlignment(VerticalAlignment.CENTER);

        // ── 1. [좌측 그룹] 전역 퀵 액션 (Undo, Redo) ──
        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill(100));
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.gap(4);

        leftGroup.child(w(iconBtn("↩", "실행 취소 (Ctrl+Z)", b -> sendCmd("history undo"))));
        leftGroup.child(w(iconBtn("↪", "다시 실행 (Ctrl+Y)", b -> sendCmd("history redo"))));

        container.child(leftGroup);

        // ── 2. [중앙 스페이서 1] ──
        FlowLayout spacer1 = Containers.horizontalFlow(Sizing.fill(), Sizing.fill(100));
        container.child(spacer1);

        // ── 3. [중앙 그룹] 플로팅 드롭다운 통합 검색바 (Fixed Centered Width) ──
        FlowLayout centerGroup = Containers.horizontalFlow(Sizing.fixed(320), Sizing.fill(100));
        centerGroup.horizontalAlignment(HorizontalAlignment.CENTER);
        centerGroup.verticalAlignment(VerticalAlignment.TOP);

        FlowLayout searchWrapper = Containers.verticalFlow(Sizing.fixed(320), Sizing.content());
        searchWrapper.horizontalAlignment(HorizontalAlignment.CENTER);

        var searchBox = Components.textBox(Sizing.fixed(320), "🔍 명령어(>), 블록(@), AI(#) 검색... (Ctrl+P)");
        searchBox.setMaxLength(150);
        size((Component) searchBox, Sizing.fixed(320), Sizing.fixed(TOOLBAR_H - 8));
        tooltip((Component) searchBox, Text.literal("VS Code 스타일 플로팅 커맨드 팔레트 검색 (Ctrl+P)"));

        FlowLayout dropdownCard = Containers.verticalFlow(Sizing.fixed(320), Sizing.content());
        dropdownCard.surface(Surface.flat(0xF1141416));
        dropdownCard.padding(Insets.of(6));
        dropdownCard.gap(4);

        searchBox.onChanged().subscribe(query -> {
            dropdownCard.clearChildren();
            if (query == null || query.isBlank()) return;

            var item1 = Components.label(Text.literal("> /bp setblock " + query));
            item1.color(Color.ofArgb(0xFF4A9EFF));
            dropdownCard.child(item1);

            var item2 = Components.label(Text.literal("@ minecraft:" + query.toLowerCase()));
            item2.color(Color.ofArgb(0xFF55FF55));
            dropdownCard.child(item2);

            var item3 = Components.label(Text.literal("# ✨ AI 자동 빌드: " + query));
            item3.color(Color.ofArgb(0xFFFF55FF));
            dropdownCard.child(item3);
        });

        searchWrapper.child(w((Component) searchBox));
        searchWrapper.child(dropdownCard);
        centerGroup.child(searchWrapper);

        container.child(centerGroup);

        // ── 4. [중앙 스페이서 2] ──
        FlowLayout spacer2 = Containers.horizontalFlow(Sizing.fill(), Sizing.fill(100));
        container.child(spacer2);

        // ── 5. [우측 그룹] 설정 ⚙️ & 닫기 ❌ (Right Aligned Header Controls) ──
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill(100));
        rightGroup.horizontalAlignment(HorizontalAlignment.RIGHT);
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.gap(4);

        rightGroup.child(w(iconBtn("⚙", "설정 모달 열기 (Settings)", b -> {
            if (mainScreen != null) mainScreen.openSettingsModal();
        })));
        rightGroup.child(w(iconBtn("✖", "에디터 닫기 (Esc)", b -> {
            if (mainScreen != null) mainScreen.close();
        })));

        container.child(rightGroup);
    }

    private Component iconBtn(String icon, String tipText, java.util.function.Consumer<io.wispforest.owo.ui.component.ButtonComponent> onPress) {
        var btn = Components.button(Text.literal(icon), onPress::accept);
        int dim = TOOLBAR_H - 8; // 20px x 20px 완벽한 플랫 다크 정사각형 아이콘 버튼!
        size(btn, Sizing.fixed(dim), Sizing.fixed(dim));
        btn.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        tooltip(btn, Text.literal(tipText));
        return (Component)(Object) btn;
    }

    private void sendCmd(String cmd) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            client.player.networkHandler.sendCommand("bp " + cmd);
        }
    }
}
