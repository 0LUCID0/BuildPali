package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An owo button's text, when it's wider than the button: shortened with "…" and shown whole in a tooltip on hover
 * (when the button has no tooltip of its own). owo centres the text as it is, so a long label lost both ends ("3D
 * Shape Generator" in the palette's quick buttons, "위/아래 뒤집기 (half)" in a two-button row, and more: the layout
 * audit found them at every screen size). Text that fits is drawn by owo as before.
 */
@Mixin(value = ButtonComponent.class)
public abstract class OwoButtonTextFitMixin extends ButtonWidget {

    @Shadow(remap = false) protected ButtonComponent.Renderer renderer;
    @Shadow(remap = false) protected boolean textShadow;

    protected OwoButtonTextFitMixin() {
        super(0, 0, 0, 0, Text.empty(), b -> { }, DEFAULT_NARRATION_SUPPLIER);
    }

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void buildpali$fitText(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        var font = MinecraftClient.getInstance().textRenderer;
        Text message = getMessage();
        int room = getWidth() - 2;   // a pixel each side, as owo's own centring leaves
        if (room <= 0 || font.getWidth(message) <= room) return;

        this.renderer.draw((OwoUIDrawContext) context, (ButtonComponent) (Object) this, delta);
        String shown = font.trimToWidth(message.getString(), Math.max(0, room - font.getWidth("…"))) + "…";
        var sc = message.getStyle().getColor();
        int color = !this.active ? 0xa0a0a0 : (sc != null ? sc.getRgb() : 0xffffff);
        int tx = getX() + (getWidth() - font.getWidth(shown)) / 2, ty = getY() + (getHeight() - 8) / 2;
        context.drawText(font, shown, tx, ty, color, this.textShadow);

        if (this.hovered) {
            var own = getTooltip();
            if (own != null) {
                context.drawOrderedTooltip(font, own.getLines(MinecraftClient.getInstance()), mouseX, mouseY);
            } else {
                context.drawTooltip(font, message, mouseX, mouseY);
            }
        }
        ci.cancel();
    }
}
