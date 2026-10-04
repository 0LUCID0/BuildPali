package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * The selection's own menu, opened by a right click on one of its gizmo's handles: turn, flip, stack, extrude and move
 * the blocks in it, about the axis (or out of the face) of the handle clicked. The drags do the same with an amount;
 * this is the one-step way. A click outside or Esc closes it.
 */
public final class GizmoMenu {

    /** What the menu acts along: the axis ("x", "y", "z") and the way ("east", "up"...) of the handle right-clicked. */
    public record Target(String axis, String dir) {}

    private final Target target;
    private final int x, y;
    private final Runnable onClose;
    private FlowLayout overlay;
    private boolean ignoreFirstBackdropClick = true;

    public GizmoMenu(Target target, int x, int y, Runnable onClose) {
        this.target = target;
        this.x = x;
        this.y = y;
        this.onClose = onClose;
    }

    public FlowLayout buildModal() {
        overlay = AdaptiveContainer.screenOverlay();
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK);
        overlay.mouseDown().subscribe((mx, my, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            close();
            return true;
        });

        FlowLayout card = Containers.verticalFlow(Sizing.fixed(150), Sizing.content());
        card.surface(Surface.flat(0xF61E1E22).and(Surface.outline(0xFF3A3A44)));
        card.padding(Insets.of(3));
        card.gap(1);
        card.mouseDown().subscribe((mx, my, btn) -> true);
        String ax = target.axis().toUpperCase(java.util.Locale.ROOT);
        item(card, "gizmo.menu.rotate_cw", Text.translatable("gui.gizmo.menu.rotate", "90", ax),
            () -> GuiEditorPackets.op("rotate_sel", "90", 90, target.axis(), ""));
        item(card, "gizmo.menu.rotate_ccw", Text.translatable("gui.gizmo.menu.rotate", "-90", ax),
            () -> GuiEditorPackets.op("rotate_sel", "270", 270, target.axis(), ""));
        item(card, "gizmo.menu.rotate_180", Text.translatable("gui.gizmo.menu.rotate", "180", ax),
            () -> GuiEditorPackets.op("rotate_sel", "180", 180, target.axis(), ""));
        item(card, "gizmo.menu.flip", Text.translatable("gui.gizmo.menu.flip", ax), () -> SelectionGrabHandler.flip(target.axis()));
        item(card, "gizmo.menu.stack", Text.translatable("gui.gizmo.menu.stack", dirName()), () -> GuiEditorPackets.op("stack", 1, target.dir()));
        item(card, "gizmo.menu.extrude", Text.translatable("gui.gizmo.menu.extrude", dirName()),
            () -> GuiEditorPackets.op("extrude_sel", 1, target.dir()));
        item(card, "gizmo.menu.move", Text.translatable("gui.gizmo.menu.move", dirName()), () -> GuiEditorPackets.op("move", 1, target.dir()));

        // at the cursor, kept on the screen
        var mc = MinecraftClient.getInstance();
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        int cx = Math.max(2, Math.min(x, sw - 152)), cy = Math.max(2, Math.min(y, sh - 7 * 15 - 8));
        card.positioning(Positioning.absolute(cx, cy));
        card.id("gizmo.menu");
        overlay.child(card);
        return overlay;
    }

    private String dirName() {
        return Text.translatable("gui.gizmo.dir." + target.dir()).getString();
    }

    private void item(FlowLayout card, String id, Text label, Runnable run) {
        var b = Components.button(label, btn -> {
            close();
            run.run();
        });
        size(b, Sizing.fill(100), Sizing.fixed(14));
        b.renderer(ButtonComponent.Renderer.flat(0x00000000, 0xFF2D3A5A, 0x00000000));
        card.child(w(b).id(id));
    }

    public void close() {
        if (overlay != null && overlay.parent() != null) overlay.parent().removeChild(overlay);
        if (onClose != null) onClose.run();
    }
}
