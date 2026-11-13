package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.DrawContext;
import io.wispforest.owo.mixin.ui.DrawContextInvoker;
import io.wispforest.owo.ui.core.Component;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.tooltip.TooltipPositioner;
import org.joml.Vector2i;

/**
 * The editor's root: its tooltips (the hover labels) are drawn last, over everything. owo draws them right after the
 * root, but the top bar's text and icons are batched and went out after them - a label near the top was drawn under
 * the bar. The root holds the tooltip back; the screen draws it at the end of the frame, after the batches - and
 * places it in the window: the game's placing (above the cursor, kept off the right and bottom edges only) put the
 * top bar's labels above the window.
 */
public final class EditorRootLayout extends FlowLayout {

    private boolean pending;
    private int mouseX, mouseY;
    private float partialTicks, delta;
    private boolean drawingNow;

    public EditorRootLayout(Sizing horizontalSizing, Sizing verticalSizing) {
        super(horizontalSizing, verticalSizing, Algorithm.VERTICAL);
    }

    @Override
    public void drawTooltip(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
        if (drawingNow) {
            super.drawTooltip(context, mouseX, mouseY, partialTicks, delta);
            return;
        }
        pending = true;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.partialTicks = partialTicks;
        this.delta = delta;
    }

    /** The tooltip held back this frame, over everything drawn so far (its batches sent first). */
    public void drawHeldTooltip(DrawContext context) {
        if (!pending) return;
        pending = false;
        context.draw();
        Component hovered = childAt(mouseX, mouseY);
        while (hovered != null && (hovered.tooltip() == null || hovered.tooltip().isEmpty() || !hovered.shouldDrawTooltip(mouseX, mouseY)))
            hovered = hovered.parent();
        if (hovered == null) return;
        context.getMatrices().push();
        context.getMatrices().translate(0, 0, 1000);
        ((DrawContextInvoker) context).owo$renderTooltipFromComponents(
            MinecraftClient.getInstance().textRenderer, hovered.tooltip(), mouseX, mouseY, INSIDE);
        context.getMatrices().pop();
    }

    /**
     * Above and right of the cursor, as the game places it; below it when there is no room above (the top bar), left of
     * it when none to the right; inside the window on every side.
     */
    static final TooltipPositioner INSIDE = (screenW, screenH, x, y, w, h) -> {
        int px = x + 12, py = y - 12;
        if (px + w > screenW - 4) px = x - 12 - w;
        if (py - 4 < 0) py = y + 16;
        px = Math.max(4, Math.min(px, screenW - w - 4));
        py = Math.max(4, Math.min(py, screenH - h - 4));
        return new Vector2i(px, py);
    };
}
