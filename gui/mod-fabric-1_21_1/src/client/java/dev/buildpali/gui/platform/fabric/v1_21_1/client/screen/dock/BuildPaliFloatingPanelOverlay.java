package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.UiFrameCache;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.PanelViews;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.ParentComponent;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Lightweight detached (floating) panel window rendered over the 3D viewport inside {@code bodyContainer}.
 *
 * <p>Mounted on {@code bodyContainer} with absolute positioning so its z-order sits above the 3D viewport
 * and side docks, while staying below root-level modals and command palette overlays.</p>
 */
public final class BuildPaliFloatingPanelOverlay {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-floating-panel");
    public static final String CARD_ID = "floating.panel.card";
    private static DockablePanel.PanelType lastBuiltFloatingType;

    private BuildPaliFloatingPanelOverlay() {}

    public static void sync(FlowLayout bodyContainer, BuildPaliOwoMainScreen screen, Runnable onRebuild) {
        if (bodyContainer == null || screen == null) return;

        Component existing = bodyContainer.childById(Component.class, CARD_ID);
        double prevScroll = existing instanceof ParentComponent pc ? BuildPaliDockManager.findScrollOffset(pc) : 0.0;
        BuildPaliDockManager.SavedFocus savedFocus = existing instanceof ParentComponent pc
                ? BuildPaliDockManager.captureFocusIn(pc)
                : null;
        if (existing instanceof ParentComponent pc) {
            BuildPaliDockManager.dropFocusIn(pc);
        }
        if (existing != null) {
            bodyContainer.removeChild(existing);
        }

        DockLayoutState state = DockLayoutState.get();
        DockablePanel.PanelType type = state.getFloatingPanel();
        if (type == null) {
            lastBuiltFloatingType = null;
            return;
        }

        double restoreScroll = (type == lastBuiltFloatingType) ? prevScroll : 0.0;
        lastBuiltFloatingType = type;

        state.clampFloatingBounds(screen.width, screen.height);
        int w = state.getFloatingWidth();
        int h = state.getFloatingHeight();
        int relX = state.getFloatingX();
        int relY = Math.max(0, state.getFloatingY() - DockLayoutState.SCREEN_TOP_RESERVE);

        FlowLayout card = Containers.verticalFlow(Sizing.fixed(w), Sizing.fixed(h));
        card.id(CARD_ID);
        card.positioning(Positioning.absolute(relX, relY));
        card.surface((ctx, comp) -> {
            int x = comp.x(), y = comp.y(), cw = comp.width(), ch = comp.height();
            int bg = EditorStyle.get(EditorStyle.Token.POPUP_BG);
            ctx.fill(x, y, x + cw, y + ch, bg);
            ctx.drawBorder(x, y, cw, ch, EditorStyle.get(EditorStyle.Token.BORDER));
        });
        card.mouseDown().subscribe((mx, my, btn) -> true);

        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(DockLayoutState.FLOATING_HEADER_HEIGHT));
        header.surface(EditorStyle.panelHeaderSurface(() -> true));
        header.padding(Insets.of(2, 2, 6, 4));
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.gap(2);

        String titleStr = type.getDisplayName();
        var mc = MinecraftClient.getInstance();
        int availTitlePx = Math.max(24, w - 56);
        if (mc != null && mc.textRenderer != null && mc.textRenderer.getWidth(titleStr) > availTitlePx) {
            int ellW = mc.textRenderer.getWidth("…");
            titleStr = mc.textRenderer.trimToWidth(titleStr, Math.max(8, availTitlePx - ellW)) + "…";
        }
        var titleLabel = Components.label(Text.literal(titleStr));
        titleLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        header.child(w(titleLabel));

        header.child(Containers.horizontalFlow(Sizing.expand(), Sizing.fill()));

        ButtonComponent redockBtn = BuildPaliPanelDropdownHeader.subPanelIconButton(
                GuiIconResources.CONTRACT,
                Text.translatable("gui.dock.float_redock_tooltip"),
                false,
                () -> {
                    state.setFloatingPanel(null);
                    screen.activateRightPanel(type);
                });
        header.child(w(redockBtn).id("floating.panel.redock"));

        var closeBtn = GuiIconResources.styleCloseButton(
                Components.button(Text.empty(), b -> {
                    state.setFloatingPanel(null);
                    if (onRebuild != null) onRebuild.run();
                }));
        size(closeBtn, Sizing.fixed(16), Sizing.fixed(16));
        tooltip(closeBtn, Text.translatable("gui.dock.float_close_tooltip"));
        header.child(w(closeBtn).id("floating.panel.close"));

        card.child(header);

        FlowLayout contentArea;
        if (type == DockablePanel.PanelType.AI) {
            contentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.expand());
            contentArea.padding(Insets.of(4));
            card.child(contentArea);
        } else {
            contentArea = Containers.verticalFlow(Sizing.fill(), Sizing.content());
            contentArea.surface(Surface.BLANK);
            contentArea.padding(Insets.of(4));
            contentArea.gap(3);
            var scroll = new BPViewBuilder.DockScrollContainer(Sizing.fill(), Sizing.expand(), contentArea);
            scroll.scrollbar(ScrollContainer.Scrollbar.vanilla());
            if (restoreScroll > 0) {
                scroll.restoreScrollOffset(restoreScroll);
            }
            card.child(scroll);
        }

        try {
            BPPanelView view = PanelViews.getPanelView(type);
            if (view != null) {
                view.build(contentArea, screen, onRebuild != null ? onRebuild : screen::rebuildAllDockTabs);
            }
            UIButtonStyler.apply(contentArea);
        } catch (Exception e) {
            LOGGER.error("Failed to render floating panel {}", type, e);
        }

        bodyContainer.child(card);
        BuildPaliDockManager.restoreFocusIn(card, savedFocus);
    }

    /**
     * Updates the mounted floating card's absolute coordinates during an active title-bar drag
     * without rebuilding its children.
     */
    public static void updateMountedPosition(FlowLayout bodyContainer) {
        if (bodyContainer == null) return;
        Component existing = bodyContainer.childById(Component.class, CARD_ID);
        if (existing == null) return;
        DockLayoutState state = DockLayoutState.get();
        int relX = state.getFloatingX();
        int relY = Math.max(0, state.getFloatingY() - DockLayoutState.SCREEN_TOP_RESERVE);
        existing.positioning(Positioning.absolute(relX, relY));
        UiFrameCache.markDirty();
    }
}
