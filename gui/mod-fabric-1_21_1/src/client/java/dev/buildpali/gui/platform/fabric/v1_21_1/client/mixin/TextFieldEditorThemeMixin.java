package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The editor's text fields in the editor's colours. The game draws a field as its black sprite with light, shadowed
 * text: on the light theme the text the styler made dark sat on that black box. In the editor the box is the theme's
 * field colour with a border (the accent while typing), the text has no shadow and the placeholder is muted. Fields
 * elsewhere (the game's own screens) are left as they are.
 */
@Mixin(TextFieldWidget.class)
public abstract class TextFieldEditorThemeMixin {

    /** The game's default field text (light grey, for its black box) is the theme's text in the editor. */
    private static int buildpali$color(int color) {
        return (color & 0xFFFFFF) == 0xE0E0E0 ? EditorStyle.get(EditorStyle.Token.TEXT) : color;
    }

    private static boolean buildpali$inEditor() {
        return MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen;
    }

    @Redirect(method = "renderWidget", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lnet/minecraft/util/Identifier;IIII)V"))
    private void buildpali$fieldBox(DrawContext ctx, Identifier sprite, int x, int y, int w, int h) {
        if (!buildpali$inEditor()) {
            ctx.drawGuiTexture(sprite, x, y, w, h);
            return;
        }
        boolean focused = ((TextFieldWidget) (Object) this).isFocused();
        int fill = EditorStyle.isLightTheme() ? 0xFFFFFFFF
            : EditorStyle.blend(EditorStyle.get(EditorStyle.Token.WINDOW_BG), 0xFF000000, 0.45f);
        int border = focused ? EditorStyle.get(EditorStyle.Token.ACCENT) : EditorStyle.get(EditorStyle.Token.BORDER);
        ctx.fill(x, y, x + w, y + h, border);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    @Redirect(method = "renderWidget", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;III)I"))
    private int buildpali$text(DrawContext ctx, TextRenderer tr, OrderedText text, int x, int y, int color) {
        if (!buildpali$inEditor()) return ctx.drawTextWithShadow(tr, text, x, y, color);
        return ctx.drawText(tr, text, x, y, buildpali$color(color), false);
    }

    /** The placeholder (the one Text drawn): muted, so it doesn't read as typed text. */
    @Redirect(method = "renderWidget", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)I"))
    private int buildpali$placeholder(DrawContext ctx, TextRenderer tr, Text text, int x, int y, int color) {
        if (!buildpali$inEditor()) return ctx.drawTextWithShadow(tr, text, x, y, color);
        return ctx.drawText(tr, text, x, y, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
    }

    @Redirect(method = "renderWidget", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)I"))
    private int buildpali$caretAndSuggestion(DrawContext ctx, TextRenderer tr, String text, int x, int y, int color) {
        if (!buildpali$inEditor()) return ctx.drawTextWithShadow(tr, text, x, y, color);
        return ctx.drawText(tr, text, x, y, buildpali$color(color), false);
    }
}
