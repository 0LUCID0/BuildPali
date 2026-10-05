package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.DrawContext;

/**
 * The editor's root: its tooltips (the hover labels) are drawn last, over everything. owo draws them right after the
 * root, but the top bar's text and icons are batched and went out after them - a label near the top was drawn under
 * the bar. The root holds the tooltip back; the screen draws it at the end of the frame, after the batches.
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
        drawingNow = true;
        try {
            context.getMatrices().push();
            context.getMatrices().translate(0, 0, 500);
            super.drawTooltip(OwoUIDrawContext.of(context), mouseX, mouseY, partialTicks, delta);
            context.getMatrices().pop();
        } finally {
            drawingNow = false;
        }
    }
}
