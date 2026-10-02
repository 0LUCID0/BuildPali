package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/**
 * A detail screen's header on its own (← back, the name), for a screen that isn't a {@link DetailScreen}: the clock,
 * whose dial is its own component. Looks and works as a DetailScreen's header.
 */
public final class DetailHeader extends BaseComponent {

    private final String titleKey;
    private final Runnable onBack;

    public DetailHeader(String titleKey, Runnable onBack) {
        this.titleKey = titleKey;
        this.onBack = onBack;
        this.sizing(Sizing.fixed(DetailScreen.W), Sizing.fixed(DetailScreen.HEADER));
    }

    /** The middle of ←, relative to the header (for the harness). */
    public int[] backPoint() {
        return new int[]{6, DetailScreen.HEADER / 2};
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        super.onMouseDown(mouseX, mouseY, button);
        if (button != 0 || mouseX >= 14) return false;
        onBack.run();
        return true;
    }

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        var font = MinecraftClient.getInstance().textRenderer;
        boolean over = isInBoundingBox(mouseX, mouseY) && mouseX - x < 14;
        ctx.fill(x, y, x + width, y + height, 0xFF18181E);
        ctx.drawText(font, "←", x + 3, y + 3, over ? 0xFFFFD84A : 0xFFFFFFFF, false);
        ctx.drawText(font, font.trimToWidth(Text.translatable(titleKey).getString(), width - 18), x + 14, y + 3, 0xFFE0E0EA, false);
    }
}
