package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 우측 패널 상단: '아이콘 드롭다운 + 플로팅 라벨' 헤더 컴포넌트.
 *
 * <p>기존 30px 고정 세로 사이드바를 완전히 제거하고,
 * 패널 상단에 컴팩트한 아이콘 드롭다운 트리거와 마우스 반응형 플로팅 라벨(Pill Badge)을 결합하여
 * 뷰포트 가로 작업 공간을 극대화한다.</p>
 */
public final class BuildPaliPanelDropdownHeader {

    private static final int HEADER_H = 24;
    private static boolean dropdownOpen = false;

    public static void setDropdownOpen(boolean open) {
        dropdownOpen = open;
    }

    public static boolean isDropdownOpen() {
        return dropdownOpen;
    }

    public record PanelMenuItem(DockablePanel.PanelType type, String title, String subtitle, Identifier icon) {}

    public static final PanelMenuItem[] MENU_ITEMS = {
        new PanelMenuItem(DockablePanel.PanelType.AI, "AI 건축 코파일럿", "자율 생성 & 멀티턴 AI", GuiIconResources.AI),
        new PanelMenuItem(DockablePanel.PanelType.PROPERTIES, "속성 & 클립보드", "NBT 및 블록 데이터 편집", GuiIconResources.CLIPBOARD),
        new PanelMenuItem(DockablePanel.PanelType.HISTORY, "작업 히스토리", "실행 취소/다시 실행", GuiIconResources.HISTORY),
        new PanelMenuItem(DockablePanel.PanelType.REGION_INFO, "영역 정보", "3D 바운딩 박스 메트릭스", GuiIconResources.HELP),
        new PanelMenuItem(DockablePanel.PanelType.TERRAIN, "지형 편집", "브러시 및 지형 조각", GuiIconResources.WORLD),
        new PanelMenuItem(DockablePanel.PanelType.IO, "3D I/O 내보내기", "Web 3D 뷰어 / NBT", GuiIconResources.TOOLS)
    };

    private BuildPaliPanelDropdownHeader() {}

    public static FlowLayout create(BuildPaliOwoMainScreen mainScreen, DockablePanel.PanelType currentType, Runnable onToggleCollapse, Runnable onRebuild) {
        FlowLayout root = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        root.surface(Surface.BLANK);
        root.gap(2);

        // 1. 헤더 상단 바 (아이콘 드롭다운 + 플로팅 라벨 + 닫기 버튼)
        FlowLayout headerBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(HEADER_H));
        headerBar.surface(Surface.flat(0xFF1B1B1F));
        headerBar.padding(Insets.of(2, 2, 4, 4));
        headerBar.verticalAlignment(VerticalAlignment.CENTER);

        PanelMenuItem currentItem = getItemForType(currentType);

        // (1) 아이콘 드롭다운 트리거 버튼 [ Icon ▼ ]
        var iconTriggerBtn = Components.button(Text.empty(), b -> {
            dropdownOpen = !dropdownOpen;
            if (onRebuild != null) onRebuild.run();
        });
        size(iconTriggerBtn, Sizing.fixed(24), Sizing.fixed(20));
        iconTriggerBtn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            int bg = dropdownOpen ? 0xFF2563EB : (button.isHovered() ? 0xFF383842 : 0xFF26262C);
            int border = dropdownOpen ? 0xFF60A5FA : (button.isHovered() ? 0xFF52525E : 0xFF33333A);

            context.fill(x, y, x + w, y + h, border);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

            if (currentItem != null && currentItem.icon() != null) {
                context.drawTexture(currentItem.icon(), x + 2, y + (h - 12) / 2, 0, 0, 12, 12, 16, 16);
            }
            // 미니 드롭다운 화살표 'v'
            context.drawText(net.minecraft.client.MinecraftClient.getInstance().textRenderer,
                    dropdownOpen ? "▲" : "▼", x + 15, y + 6, 0xFFB0B0B8, false);
        });
        UIButtonStyler.markCustomRenderer(iconTriggerBtn);
        tooltip(iconTriggerBtn, Text.literal("§e패널 전환 메뉴 토글§r\n클릭하여 AI, 인스펙터, 히스토리 등 전환"));
        headerBar.child(w(iconTriggerBtn));

        // (2) 플로팅 라벨 (Floating Label / Pill Badge)
        FlowLayout floatingLabelPill = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(20));
        floatingLabelPill.surface(Surface.flat(0xFF26262C));
        floatingLabelPill.padding(Insets.of(2, 2, 6, 6));
        floatingLabelPill.verticalAlignment(VerticalAlignment.CENTER);
        floatingLabelPill.horizontalAlignment(HorizontalAlignment.LEFT);

        String titleStr = currentItem != null ? currentItem.title() : "패널";
        var label = Components.label(Text.literal(titleStr));
        label.color(Color.ofArgb(0xFFE2E8F0));
        floatingLabelPill.child(w(label));

        // 플로팅 라벨 클릭 시에도 드롭다운 토글
        floatingLabelPill.mouseDown().subscribe((clickX, clickY, btn) -> {
            dropdownOpen = !dropdownOpen;
            if (onRebuild != null) onRebuild.run();
            return true;
        });
        tooltip(floatingLabelPill, Text.literal("§7현재 활성 패널: §f" + titleStr + "\n§8클릭하여 다른 패널로 전환"));
        headerBar.child(w(floatingLabelPill));

        // (3) 우측 스페이서 및 독 접기 [ ✕ ] 버튼
        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        headerBar.child(spacer);

        var closeBtn = Components.button(Text.literal("✕"), b -> {
            dropdownOpen = false;
            if (onToggleCollapse != null) onToggleCollapse.run();
        });
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        closeBtn.renderer(ButtonComponent.Renderer.flat(0xFF26262C, 0xFFDC2626, 0xFF1E1E22));
        closeBtn.textShadow(false);
        tooltip(closeBtn, Text.literal("우측 패널 접기"));
        headerBar.child(w(closeBtn));

        root.child(headerBar);

        // 2. 드롭다운 팝오버 메뉴 (dropdownOpen == true 일 때 렌더링)
        if (dropdownOpen) {
            FlowLayout popover = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            popover.surface(Surface.flat(0xF018181C));
            popover.padding(Insets.of(4));
            popover.gap(2);

            for (PanelMenuItem item : MENU_ITEMS) {
                boolean isCurrent = item.type() == currentType;
                var itemBtn = Components.button(Text.empty(), b -> {
                    dropdownOpen = false;
                    if (mainScreen != null) {
                        mainScreen.activateRightPanel(item.type());
                    }
                    if (onRebuild != null) onRebuild.run();
                });
                size(itemBtn, Sizing.fill(100), Sizing.fixed(22));

                itemBtn.renderer((context, button, delta) -> {
                    int x = button.getX();
                    int y = button.getY();
                    int w = button.getWidth();
                    int h = button.getHeight();

                    int bg = isCurrent ? 0xFF1E3A8A : (button.isHovered() ? 0xFF2D2D35 : 0xFF1E1E24);
                    int border = isCurrent ? 0xFF3B82F6 : (button.isHovered() ? 0xFF3F3F4C : 0xFF26262C);

                    context.fill(x, y, x + w, y + h, border);
                    context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

                    // 아이콘
                    if (item.icon() != null) {
                        context.drawTexture(item.icon(), x + 4, y + (h - 12) / 2, 0, 0, 12, 12, 16, 16);
                    }

                    var tr = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
                    // 메인 제목
                    int titleColor = isCurrent ? 0xFF93C5FD : 0xFFE2E8F0;
                    context.drawText(tr, item.title(), x + 20, y + 7, titleColor, false);

                    // 현재 활성화된 패널 표시 (체크마크)
                    if (isCurrent) {
                        context.drawText(tr, "✔", x + w - 12, y + 7, 0xFF60A5FA, false);
                    }
                });

                UIButtonStyler.markCustomRenderer(itemBtn);
                tooltip(itemBtn, Text.literal("§e" + item.title() + "§r\n§7" + item.subtitle()));
                popover.child(w(itemBtn));
            }

            root.child(popover);
        }

        return root;
    }

    private static PanelMenuItem getItemForType(DockablePanel.PanelType type) {
        if (type == null) return MENU_ITEMS[0];
        for (PanelMenuItem item : MENU_ITEMS) {
            if (item.type() == type) return item;
        }
        return new PanelMenuItem(type, type.displayName, "", GuiIconResources.HELP);
    }
}
