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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;

import java.util.ArrayList;
import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import io.wispforest.owo.ui.core.Component;
import java.util.Locale;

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
    /** Whether secondary sub-panels (>3) are expanded in narrow right docks (<185px). */
    private static boolean subtabMoreOpen = false;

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

    /**
     * The header of a dock's panel: its group's panels in a dropdown, its title, the dock's x. {@code left}: the left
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

        // Current dock width for responsive layout
        int dockWidth = 240;
        if (mainScreen != null && mainScreen.getActivitySidebarManager() != null) {
            dockWidth = left ? mainScreen.getActivitySidebarManager().getLeftDockWidth()
                             : mainScreen.getActivitySidebarManager().getRightDockWidth();
        }
        if (dockWidth <= 0) dockWidth = 240;
        final boolean isCompact = dockWidth < 195;
        final boolean isTightRight = !left && dockWidth < 160;
        final boolean isWide = dockWidth > 260;

        // 1. 헤더 상단 바 (아이콘 + 타이틀 라벨 + 우측 닫기 버튼)
        // 2번 방향: 패널 내부의 드롭다운/서브탭 이중 구조를 완전히 제거하고
        // 액티비티 레일과 패널을 1:1 직결하는 순수한 단일 책임 헤더로 구성
        FlowLayout headerBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(HEADER_H));
        headerBar.surface(EditorStyle.panelHeaderSurface(() -> mainScreen != null
            && mainScreen.getActivePanelZone() == (left ? PanelZone.LEFT_DOCK : PanelZone.RIGHT_DOCK)));
        headerBar.padding(Insets.of(2, 2, isTightRight ? 3 : 4, isTightRight ? 3 : 4));
        headerBar.verticalAlignment(VerticalAlignment.CENTER);

        final boolean showRightDockActions = !left && currentType != DockablePanel.PanelType.SETTINGS && dockWidth >= 165;
        final boolean showRightFloatAction = showRightDockActions && dockWidth >= 185;
        final boolean showLeftReturnAction = left && currentType != DockablePanel.PanelType.SETTINGS && dockWidth >= 140;

        // (1) 타이틀 라벨 (단일 책임 뷰의 이름 표시 - 좌상단 장식 아이콘 제거로 폭 확보)
        FlowLayout labelContainer = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(20));
        labelContainer.padding(Insets.of(2, 2, isTightRight ? 3 : 4, isTightRight ? 1 : 4));
        labelContainer.verticalAlignment(VerticalAlignment.CENTER);
        labelContainer.horizontalAlignment(HorizontalAlignment.LEFT);

        String titleStr = currentItem != null ? currentItem.title() : Text.translatable("gui.dropdown_header.default_title").getString();
        var mcClient = MinecraftClient.getInstance();
        int extraActionPx = showRightFloatAction ? 60 : (showRightDockActions ? 40 : (showLeftReturnAction ? 20 : 0));
        int availTitlePx = Math.max(24, dockWidth - (left ? 54 : (isTightRight ? 68 : 74)) - extraActionPx);
        if (mcClient != null && mcClient.textRenderer != null) {
            if (mcClient.textRenderer.getWidth(titleStr) > availTitlePx) {
                int ellW = mcClient.textRenderer.getWidth("…");
                titleStr = mcClient.textRenderer.trimToWidth(titleStr, Math.max(8, availTitlePx - ellW)) + "…";
            }
        } else {
            int maxChars = dockWidth < 155 ? 5 : (isCompact ? 9 : 24);
            if (titleStr.length() > maxChars) {
                titleStr = titleStr.substring(0, Math.max(1, maxChars - 1)) + "…";
            }
        }
        var label = Components.label(Text.literal(titleStr));
        label.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        labelContainer.child(w(label));
        headerBar.child(w(labelContainer));

        // (3) 우측 스페이서, 도크 이동/분할/플로팅, 패널 설정, 독 접기 [ x ] 버튼
        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        headerBar.child(spacer);

        if (showRightDockActions) {
            if (showRightFloatAction) {
                boolean floatOn = DockLayoutState.get().getFloatingPanel() == currentType;
                ButtonComponent floatBtn = subPanelIconButton(
                        GuiIconResources.EXPAND,
                        Text.translatable("gui.dock.float_toggle_tooltip"),
                        floatOn,
                        () -> {
                            if (mainScreen != null) {
                                mainScreen.toggleFloatRightPanel(currentType);
                            } else {
                                DockLayoutState.get().toggleFloatingPanel(currentType, 0, 0);
                                if (onRebuild != null) onRebuild.run();
                            }
                        });
                w(floatBtn).margins(Insets.right(2));
                headerBar.child(w(floatBtn).id("header.right.float"));
            }
            boolean splitOn = DockLayoutState.get().isRightSplitRequested();
            ButtonComponent splitBtn = subPanelIconButton(
                    GuiIconResources.LAYERS,
                    Text.translatable("gui.dock.split_toggle_tooltip"),
                    splitOn,
                    () -> {
                        DockablePanel.PanelType pinnedLeft = mainScreen != null ? mainScreen.getActiveLeftPanelType() : null;
                        DockLayoutState.get().toggleRightSplit(currentType, pinnedLeft);
                        if (onRebuild != null) onRebuild.run();
                    });
            w(splitBtn).margins(Insets.right(2));
            headerBar.child(w(splitBtn).id("header.right.split"));

            ButtonComponent moveLeftBtn = subPanelIconButton(
                    GuiIconResources.SWAP,
                    Text.translatable("gui.dock.move_left_tooltip"),
                    false,
                    () -> {
                        if (mainScreen != null) mainScreen.pinPanelToLeft(currentType);
                    });
            w(moveLeftBtn).margins(Insets.right(2));
            headerBar.child(w(moveLeftBtn).id("header.right.move_left"));
        } else if (showLeftReturnAction) {
            ButtonComponent moveRightBtn = subPanelIconButton(
                    GuiIconResources.SWAP,
                    Text.translatable("gui.dock.move_right_tooltip"),
                    false,
                    () -> {
                        if (mainScreen != null) {
                            mainScreen.pinPanelToLeft(null);
                            if (!LeftActivity.isLeft(currentType)) {
                                mainScreen.activateRightPanel(currentType);
                            }
                        }
                    });
            w(moveRightBtn).margins(Insets.right(2));
            headerBar.child(w(moveRightBtn).id("header.left.move_right"));
        }

        if (currentType != DockablePanel.PanelType.SETTINGS) {
            int settingsCat = settingsCategoryFor(currentType);
            ButtonComponent settingsBtn = subPanelIconButton(
                    GuiIconResources.SETTINGS,
                    Text.translatable("gui.panel.edit.settings_btn"),
                    false,
                    () -> BuildPaliOwoMainScreen.openSettings(settingsCat));
            w(settingsBtn).margins(Insets.right(isTightRight ? 1 : 2));
            headerBar.child(w(settingsBtn).id("header.right.settings"));
        }

        var closeBtn = GuiIconResources.styleCloseButton(
            Components.button(Text.empty(), b -> {
                closeOpen(left);
                if (onToggleCollapse != null) onToggleCollapse.run();
            })
        );
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        tooltip(closeBtn, Text.translatable("gui.dropdown_header.collapse_tooltip"));
        headerBar.child(w(closeBtn));

        root.child(headerBar);

        // (4) Option 1.5: 우측 하위 패널 퀵 전환 스트립 (좁은 도크에서 5개 이상이면 Core 3개 + 더보기▾ 1줄 유지)
        if (!left && hasMultipleSubPanels && dockWidth >= 120) {
            FlowLayout strip = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            strip.surface((ctx, c) -> {
                ctx.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(),
                        EditorStyle.get(EditorStyle.Token.ACTIVITY_BAR));
                ctx.fill(c.x(), c.y() + c.height() - 1, c.x() + c.width(), c.y() + c.height(),
                        EditorStyle.get(EditorStyle.Token.SEPARATOR));
            });
            strip.padding(Insets.of(2, 3, 4, 4));
            strip.gap(2);

            int activeIdx = -1;
            for (int i = 0; i < activityItems.size(); i++) {
                if (activityItems.get(i).type() == currentType) { activeIdx = i; break; }
            }
            boolean compactMore = activityItems.size() > 4 && dockWidth < 185;
            boolean showSecondary = !compactMore || subtabMoreOpen || activeIdx >= 3;
            int coreLimit = compactMore ? Math.min(3, activityItems.size()) : activityItems.size();
            int perRow = Math.max(1, (dockWidth - 8) / 20);

            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            row.gap(2);
            strip.child(row);
            int inRow = 0;

            for (int i = 0; i < coreLimit; i++) {
                if (inRow >= perRow) {
                    row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
                    row.gap(2);
                    strip.child(row);
                    inRow = 0;
                }
                row.child(buildSubtabBtn(activityItems.get(i), currentType, mainScreen, onRebuild));
                inRow++;
            }

            if (compactMore) {
                boolean expanded = showSecondary;
                ButtonComponent moreBtn = subPanelIconButton(
                        expanded ? GuiIconResources.ARROW_UP : GuiIconResources.ARROW_DOWN,
                        Text.translatable(expanded ? "gui.dropdown_header.subtab_less" : "gui.dropdown_header.subtab_more"),
                        expanded,
                        () -> {
                            subtabMoreOpen = !subtabMoreOpen;
                            if (onRebuild != null) onRebuild.run();
                        });
                row.child(w(moreBtn).id("right.subtab.more"));
            }

            if (compactMore && showSecondary) {
                FlowLayout extraRow = null;
                for (int j = 0, i = coreLimit; i < activityItems.size(); i++, j++) {
                    if (j % perRow == 0) {
                        extraRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
                        extraRow.gap(2);
                        strip.child(extraRow);
                    }
                    extraRow.child(buildSubtabBtn(activityItems.get(i), currentType, mainScreen, onRebuild));
                }
            }
            root.child(strip);
        }

        return root;
    }

    private static Component buildSubtabBtn(
            PanelMenuItem item, DockablePanel.PanelType currentType,
            BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        boolean active = item.type() == currentType;
        String sub = item.subtitle();
        Text tip = Text.literal(item.title()).append(sub == null || sub.isBlank() || sub.equals(item.title())
                ? Text.empty() : Text.literal("\n" + sub));
        ButtonComponent tabBtn = subPanelIconButton(item.icon(), tip, active, () -> {
            if (mainScreen != null) mainScreen.activateRightPanel(item.type());
            if (onRebuild != null) onRebuild.run();
        });
        return w(tabBtn).id("right.subtab." + item.type().name().toLowerCase(Locale.ROOT));
    }

    private static int settingsCategoryFor(DockablePanel.PanelType type) {
        if (type == null) return BuildPaliSettingsModal.CAT_BUILD;
        return switch (type) {
            case AI -> BuildPaliSettingsModal.CAT_AI;
            case WORLD -> BuildPaliSettingsModal.CAT_CAMERA;
            case MONITORING -> BuildPaliSettingsModal.CAT_BRIDGE;
            default -> BuildPaliSettingsModal.CAT_BUILD;
        };
    }

    public static ButtonComponent subPanelIconButton(Identifier icon, Text tooltipText, boolean active, Runnable onClick) {
        ButtonComponent btn = Components.button(Text.empty(), b -> onClick.run());
        size(btn, Sizing.fixed(18), Sizing.fixed(18));
        btn.textShadow(false);
        btn.renderer((context, button, delta) -> {
            int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
            int bg = active
                    ? EditorStyle.get(button.isHovered() ? EditorStyle.Token.CHIP_ARMED_HOVERED : EditorStyle.Token.CHIP_ARMED)
                    : (button.isHovered() ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED) : EditorStyle.get(EditorStyle.Token.BUTTON));
            context.fill(x, y, x + w, y + h, bg);
            if (active) {
                context.fill(x, y + h - 2, x + w, y + h, EditorStyle.get(EditorStyle.Token.ACCENT));
            }
            int iconCol = active ? EditorFixedColors.Semantic.ICON_WHITE : EditorStyle.get(EditorStyle.Token.TEXT);
            if (icon != null) {
                GuiIconResources.drawCentered(context, icon, x, y, w, h, iconCol);
            }
        });
        UIButtonStyler.markCustomRenderer(btn);
        if (tooltipText != null) tooltip(btn, tooltipText);
        return btn;
    }

    private static PanelMenuItem getItemForType(DockablePanel.PanelType type) {
        if (type == null) return MENU_ITEMS[0];
        for (PanelMenuItem item : MENU_ITEMS) {
            if (item.type() == type) return item;
        }
        return new PanelMenuItem(type, type.translationKey, "gui.dropdown_header.default_title", PanelIcons.of(type));
    }
}
