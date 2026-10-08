package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.LeftActivity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.RightActivity;

import net.minecraft.client.MinecraftClient;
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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;

import java.util.ArrayList;
import java.util.List;

/**
 * 우측 패널 상단: '아이콘 드롭다운 + 플로팅 라벨' 헤더 컴포넌트.
 *
 * <p>IDE 액티비티 바(Activity Bar)와 연동되어 현재 선택된 액티비티 범주의 하위 패널들만
 * 컨텍스트 기반으로 전환할 수 있도록 제공한다.</p>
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

    public record PanelMenuItem(DockablePanel.PanelType type, String titleKey, String subtitleKey, Identifier icon) {
        public String title() { return Text.translatable(titleKey).getString(); }
        public String subtitle() { return Text.translatable(subtitleKey).getString(); }
        public Text titleText() { return Text.translatable(titleKey); }
        public Text subtitleText() { return Text.translatable(subtitleKey); }
    }

    public static final PanelMenuItem[] MENU_ITEMS = {
        new PanelMenuItem(DockablePanel.PanelType.AI, "gui.dropdown_header.ai.title", "gui.dropdown_header.ai.desc", PanelIcons.of(DockablePanel.PanelType.AI)),
        new PanelMenuItem(DockablePanel.PanelType.PROPERTIES, "gui.dropdown_header.properties.title", "gui.dropdown_header.properties.desc", PanelIcons.of(DockablePanel.PanelType.PROPERTIES)),
        new PanelMenuItem(DockablePanel.PanelType.BLOCK_STATE_INSPECTOR, "gui.dropdown_header.state_inspect.title", "gui.dropdown_header.state_inspect.desc", PanelIcons.of(DockablePanel.PanelType.BLOCK_STATE_INSPECTOR)),
        new PanelMenuItem(DockablePanel.PanelType.BLOCK_VIEWPORT_3D, "gui.dropdown_header.viewport3d.title", "gui.dropdown_header.viewport3d.desc", PanelIcons.of(DockablePanel.PanelType.BLOCK_VIEWPORT_3D)),
        new PanelMenuItem(DockablePanel.PanelType.HISTORY, "gui.dropdown_header.history.title", "gui.dropdown_header.history.desc", PanelIcons.of(DockablePanel.PanelType.HISTORY)),
        new PanelMenuItem(DockablePanel.PanelType.BLOCK_HISTORY, "gui.dropdown_header.block_hist.title", "gui.dropdown_header.block_hist.desc", PanelIcons.of(DockablePanel.PanelType.BLOCK_HISTORY)),
        new PanelMenuItem(DockablePanel.PanelType.REGION_INFO, "gui.dropdown_header.region.title", "gui.dropdown_header.region.desc", PanelIcons.of(DockablePanel.PanelType.REGION_INFO)),
        new PanelMenuItem(DockablePanel.PanelType.NBT_EDITOR, "gui.panel.type.nbt_editor", "gui.panel.type.nbt_editor", PanelIcons.of(DockablePanel.PanelType.NBT_EDITOR)),
        new PanelMenuItem(DockablePanel.PanelType.OBJECT, "gui.dropdown_header.object.title", "gui.dropdown_header.object.desc", PanelIcons.of(DockablePanel.PanelType.OBJECT)),
        new PanelMenuItem(DockablePanel.PanelType.GENERATE, "gui.dropdown_header.gen.title", "gui.dropdown_header.gen.desc", PanelIcons.of(DockablePanel.PanelType.GENERATE)),
        new PanelMenuItem(DockablePanel.PanelType.RECIPE_VIEWER, "gui.dropdown_header.recipes.title", "gui.dropdown_header.recipes.desc", PanelIcons.of(DockablePanel.PanelType.RECIPE_VIEWER)),
        new PanelMenuItem(DockablePanel.PanelType.SELECTION, "gui.dropdown_header.sel.title", "gui.dropdown_header.sel.desc", PanelIcons.of(DockablePanel.PanelType.SELECTION)),
        new PanelMenuItem(DockablePanel.PanelType.SHAPE, "gui.dropdown_header.shape.title", "gui.dropdown_header.shape.desc", PanelIcons.of(DockablePanel.PanelType.SHAPE)),
        new PanelMenuItem(DockablePanel.PanelType.OPERATIONS, "gui.dropdown_header.operations.title", "gui.dropdown_header.operations.desc", PanelIcons.of(DockablePanel.PanelType.OPERATIONS)),
        new PanelMenuItem(DockablePanel.PanelType.BRUSH, "gui.dropdown_header.brush.title", "gui.dropdown_header.brush.desc", PanelIcons.of(DockablePanel.PanelType.BRUSH)),
        new PanelMenuItem(DockablePanel.PanelType.CLIPBOARD, "gui.dropdown_header.clip.title", "gui.dropdown_header.clip.desc", PanelIcons.of(DockablePanel.PanelType.CLIPBOARD)),
        new PanelMenuItem(DockablePanel.PanelType.TERRAIN, "gui.dropdown_header.terrain.title", "gui.dropdown_header.terrain.desc", PanelIcons.of(DockablePanel.PanelType.TERRAIN)),
        new PanelMenuItem(DockablePanel.PanelType.IO, "gui.dropdown_header.io.title", "gui.dropdown_header.io.desc", PanelIcons.of(DockablePanel.PanelType.IO)),
        new PanelMenuItem(DockablePanel.PanelType.WORLD, "gui.dropdown_header.world.title", "gui.dropdown_header.world.desc", PanelIcons.of(DockablePanel.PanelType.WORLD)),
        new PanelMenuItem(DockablePanel.PanelType.BIOME, "gui.dropdown_header.biome.title", "gui.dropdown_header.biome.desc", PanelIcons.of(DockablePanel.PanelType.BIOME)),
        new PanelMenuItem(DockablePanel.PanelType.PATTERN, "gui.dropdown_header.pattern.title", "gui.dropdown_header.pattern.desc", PanelIcons.of(DockablePanel.PanelType.PATTERN)),
        new PanelMenuItem(DockablePanel.PanelType.MASK, "gui.dropdown_header.mask.title", "gui.dropdown_header.mask.desc", PanelIcons.of(DockablePanel.PanelType.MASK)),
        new PanelMenuItem(DockablePanel.PanelType.GRADIENT_BUILDER, "gui.dropdown_header.gradient.title", "gui.dropdown_header.gradient.desc", PanelIcons.of(DockablePanel.PanelType.GRADIENT_BUILDER)),
        new PanelMenuItem(DockablePanel.PanelType.COLOR_FILTER, "gui.dropdown_header.color.title", "gui.dropdown_header.color.desc", PanelIcons.of(DockablePanel.PanelType.COLOR_FILTER)),
        new PanelMenuItem(DockablePanel.PanelType.PROPERTY_FILTER, "gui.dropdown_header.prop_filter.title", "gui.dropdown_header.prop_filter.desc", PanelIcons.of(DockablePanel.PanelType.PROPERTY_FILTER)),
        new PanelMenuItem(DockablePanel.PanelType.PALETTE_MANAGER, "gui.dropdown_header.palette_mgr.title", "gui.dropdown_header.palette_mgr.desc", PanelIcons.of(DockablePanel.PanelType.PALETTE_MANAGER)),
        new PanelMenuItem(DockablePanel.PanelType.CUSTOM_COLLECTION, "gui.dropdown_header.fav.title", "gui.dropdown_header.fav.desc", PanelIcons.of(DockablePanel.PanelType.CUSTOM_COLLECTION)),
        new PanelMenuItem(DockablePanel.PanelType.ENTITY_MANAGER, "gui.dropdown_header.entity.title", "gui.dropdown_header.entity.desc", PanelIcons.of(DockablePanel.PanelType.ENTITY_MANAGER)),
        new PanelMenuItem(DockablePanel.PanelType.INVENTORY, "gui.dropdown_header.palette.title", "gui.dropdown_header.palette.desc", PanelIcons.of(DockablePanel.PanelType.INVENTORY)),
        new PanelMenuItem(DockablePanel.PanelType.CREATIVE, "gui.panel.type.creative", "gui.panel.type.creative", PanelIcons.of(DockablePanel.PanelType.CREATIVE)),
        new PanelMenuItem(DockablePanel.PanelType.MONITORING, "gui.dropdown_header.jobs.title", "gui.dropdown_header.jobs.desc", PanelIcons.of(DockablePanel.PanelType.MONITORING)),
    };

    /** The left dock header's dropdown, open or not (the right's is {@code dropdownOpen}). */
    private static boolean leftDropdownOpen = false;

    private static void toggleOpen(boolean left) {
        if (left) leftDropdownOpen = !leftDropdownOpen;
        else dropdownOpen = !dropdownOpen;
    }

    private static void closeOpen(boolean left) {
        if (left) leftDropdownOpen = false;
        else dropdownOpen = false;
    }

    /** Whether the left dock header's dropdown is open (for the harness). */
    public static boolean isLeftDropdownOpen() {
        return leftDropdownOpen;
    }

    private BuildPaliPanelDropdownHeader() {}

    public static FlowLayout create(BuildPaliOwoMainScreen mainScreen, DockablePanel.PanelType currentType, Runnable onToggleCollapse, Runnable onRebuild) {
        return create(mainScreen, currentType, false, onToggleCollapse, onRebuild);
    }

    /**
     * The header of a dock's panel: its group's panels in a dropdown, its title, the dock's ✕. {@code left}: the left
     * dock's (a {@link LeftActivity} group, its own open flag, a pick opening on the left).
     */
    public static FlowLayout create(BuildPaliOwoMainScreen mainScreen, DockablePanel.PanelType currentType, boolean left,
                                    Runnable onToggleCollapse, Runnable onRebuild) {
        FlowLayout root = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        root.surface(Surface.BLANK);
        root.gap(2);
        LeftActivity leftActivity = left ? LeftActivity.fromPanelType(currentType) : null;
        RightActivity currentActivity = RightActivity.fromPanelType(currentType);
        boolean open = left ? leftDropdownOpen : dropdownOpen;
        PanelMenuItem currentItem = getItemForType(currentType);

        List<PanelMenuItem> activityItems = new ArrayList<>();
        if (currentType == DockablePanel.PanelType.SETTINGS) {
            activityItems.add(currentItem);
        } else {
            for (PanelMenuItem item : MENU_ITEMS) {
                if (leftActivity != null ? leftActivity.matches(item.type()) : currentActivity.matches(item.type())) {
                    activityItems.add(item);
                }
            }
        }
        boolean hasMultipleSubPanels = activityItems.size() > 1;

        // 1. 헤더 상단 바 (아이콘 드롭다운 + 플로팅 라벨 + 닫기 버튼)
        FlowLayout headerBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(HEADER_H));
        headerBar.surface(EditorStyle.panelHeaderSurface(() -> mainScreen != null
            && mainScreen.getActivePanelZone() == (left ? PanelZone.LEFT_DOCK : PanelZone.RIGHT_DOCK)));
        headerBar.padding(Insets.of(2, 2, 4, 4));
        headerBar.verticalAlignment(VerticalAlignment.CENTER);

        // (1) 아이콘 드롭다운 트리거 버튼 [ Icon ▼ ]
        var iconTriggerBtn = Components.button(Text.empty(), b -> {
            if (hasMultipleSubPanels) {
                toggleOpen(left);
                if (onRebuild != null) onRebuild.run();
            }
        });
        int triggerWidth = hasMultipleSubPanels ? 24 : 18;
        size(iconTriggerBtn, Sizing.fixed(triggerWidth), Sizing.fixed(20));
        iconTriggerBtn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            int bg = (open && hasMultipleSubPanels) ? 0xFF2563EB : (button.isHovered() && hasMultipleSubPanels ? 0xFF383842 : 0xFF26262C);
            int border = (open && hasMultipleSubPanels) ? 0xFF60A5FA : (button.isHovered() && hasMultipleSubPanels ? 0xFF52525E : 0xFF33333A);

            context.fill(x, y, x + w, y + h, border);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

            if (currentItem != null && currentItem.icon() != null) {
                int iconX = hasMultipleSubPanels ? x + 2 : x + (w - GuiIconResources.SIZE) / 2;
                GuiIconResources.draw(context, currentItem.icon(), iconX, y + (h - GuiIconResources.SIZE) / 2, 0xFFE5E7EB);
            }
            if (hasMultipleSubPanels) {
                // 미니 드롭다운 화살표 'v'
                context.drawText(MinecraftClient.getInstance().textRenderer,
                        open ? "▲" : "▼", x + 15, y + 6, 0xFFB0B0B8, false);
            }
        });
        UIButtonStyler.markCustomRenderer(iconTriggerBtn);
        if (hasMultipleSubPanels) {
            tooltip(iconTriggerBtn, Text.translatable("gui.dropdown_header.trigger_tooltip"));
        }
        headerBar.child(w(iconTriggerBtn));

        // (2) 플로팅 라벨 (Floating Label / Pill Badge)
        FlowLayout floatingLabelPill = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(20));
        floatingLabelPill.surface(EditorStyle.surface(EditorStyle.Token.PILL_BG));
        floatingLabelPill.padding(Insets.of(2, 2, 6, 6));
        floatingLabelPill.verticalAlignment(VerticalAlignment.CENTER);
        floatingLabelPill.horizontalAlignment(HorizontalAlignment.LEFT);

        String titleStr = currentItem != null ? currentItem.title() : Text.translatable("gui.dropdown_header.default_title").getString();
        var label = Components.label(Text.literal(titleStr));
        label.color(Color.ofArgb(0xFFE2E8F0));
        floatingLabelPill.child(w(label));

        // 플로팅 라벨 클릭 시에도 드롭다운 토글 (하위 패널 복수 개일 때)
        if (hasMultipleSubPanels) {
            floatingLabelPill.mouseDown().subscribe((clickX, clickY, btn) -> {
                toggleOpen(left);
                if (onRebuild != null) onRebuild.run();
                return true;
            });
            tooltip(floatingLabelPill, Text.translatable("gui.dropdown_header.active_panel_tooltip", titleStr));
        }
        headerBar.child(w(floatingLabelPill));

        // (3) 우측 스페이서 및 독 접기 [ ✕ ] 버튼
        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        headerBar.child(spacer);

        var closeBtn = Components.button(Text.literal("×"), b -> {
            closeOpen(left);
            if (onToggleCollapse != null) onToggleCollapse.run();
        });
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        closeBtn.renderer(ButtonComponent.Renderer.flat(0xFF26262C, 0xFFDC2626, 0xFF1E1E22));
        closeBtn.textShadow(false);
        tooltip(closeBtn, Text.translatable("gui.dropdown_header.collapse_tooltip"));
        headerBar.child(w(closeBtn));

        root.child(headerBar);

        // 2. 드롭다운 팝오버 메뉴 (dropdownOpen == true 일 때 렌더링)
        if (open && hasMultipleSubPanels) {
            FlowLayout popover = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            popover.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
            popover.padding(Insets.of(4));
            popover.gap(2);

            for (PanelMenuItem item : activityItems) {
                boolean isCurrent = item.type() == currentType;
                var itemBtn = Components.button(Text.empty(), b -> {
                    closeOpen(left);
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
                        GuiIconResources.draw(context, item.icon(), x + 3, y + (h - GuiIconResources.SIZE) / 2, 0xFFE5E7EB);
                    }

                    var tr = MinecraftClient.getInstance().textRenderer;
                    // 메인 제목
                    int titleColor = isCurrent ? 0xFF93C5FD : 0xFFE2E8F0;
                    context.drawText(tr, item.title(), x + 20, y + 7, titleColor, false);

                    // 현재 활성화된 패널 표시 (체크마크)
                    if (isCurrent) {
                        context.drawText(tr, "✔", x + w - 12, y + 7, 0xFF60A5FA, false);
                    }
                });

                UIButtonStyler.markCustomRenderer(itemBtn);
                tooltip(itemBtn, Text.translatable("gui.dropdown_header.item_tooltip", item.title(), item.subtitle()));
                popover.child(w(itemBtn));
            }

            int neededHeight = activityItems.size() * 24 + 8;
            int maxH = mainScreen != null ? Math.max(120, mainScreen.height - 80) : 240;
            var scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.fixed(Math.min(maxH, neededHeight)), popover);
            scroll.scrollbar(io.wispforest.owo.ui.container.ScrollContainer.Scrollbar.vanilla());
            root.child(scroll);
        }

        return root;
    }

    private static PanelMenuItem getItemForType(DockablePanel.PanelType type) {
        if (type == null) return MENU_ITEMS[0];
        for (PanelMenuItem item : MENU_ITEMS) {
            if (item.type() == type) return item;
        }
        return new PanelMenuItem(type, type.translationKey, "gui.dropdown_header.default_title", PanelIcons.of(type));
    }
}
