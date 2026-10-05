package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import net.minecraft.util.Identifier;

/**
 * The editor's icons: 16x16 white line drawings (1px lines, 2px for the plain glyphs like close and check, a
 * pixel of margin), tinted when drawn and drawn whole at 16px ({@link #draw}). They replaced 64px pictures drawn
 * at 12 or 14 out of a stated 16 (so a quarter or an eighth of each was cut off, and lines came and went) and the
 * emoji, symbols and vanilla items the tool buttons mixed. {@link #icon(String)} is the old 64px set, kept for
 * anything still asking for it.
 */
public final class GuiIconResources {

    public static final Identifier TOOLS = icon16("tools");
    public static final Identifier BRUSH = icon16("brush");
    public static final Identifier MATERIAL = icon16("blocks");
    public static final Identifier PALETTE = icon16("palette");
    public static final Identifier WORLD = icon16("world");
    public static final Identifier SETTINGS = icon16("settings");   // it was a dot (action_option_bullet)
    public static final Identifier AI = icon16("ai");
    public static final Identifier CLIPBOARD = icon16("copy");
    public static final Identifier HISTORY = icon16("history");
    public static final Identifier HELP = icon16("help");
    public static final Identifier UNDO = icon16("undo");
    public static final Identifier REDO = icon16("redo");
    public static final Identifier CLOSE = icon16("close");
    public static final Identifier SETBLOCK = icon16("setblock");
    public static final Identifier CLEAR = icon16("trash");
    public static final Identifier SEARCH = icon16("search");
    public static final Identifier MONITORING = icon16("monitoring");
    public static final Identifier CUBE = icon16("cube");

    /** An icon's size, the only one it's drawn at (whole pixels: no lines lost to scaling). */
    public static final int SIZE = 16;
    private static final int ICON_SIZE = SIZE;
    private static final int ICON_TEX_SIZE = SIZE;

    private GuiIconResources() {}

    /** One of the 16x16 line icons (textures/gui/icons16). */
    public static Identifier icon16(String name) {
        return Identifier.of("buildpali", "textures/gui/icons16/" + name + ".png");
    }

    /** Draws {@code icon} whole at 16px with its top-left at (x, y), as it is (white). */
    public static void draw(net.minecraft.client.gui.DrawContext context, Identifier icon, int x, int y) {
        drawn++;
        context.drawTexture(icon, x, y, 0, 0, SIZE, SIZE, SIZE, SIZE);
    }

    /** Icons and item icons drawn this frame, and in the last whole frame (the editor's drawing cost, for the harness). */
    public static int drawn, items, lastDrawn, lastItems;

    public static void frameDone() {
        lastDrawn = drawn;
        lastItems = items;
        drawn = 0;
        items = 0;
    }

    /** Draws {@code icon} whole at 16px tinted {@code argb} (the icons are white, so this is their colour). */
    public static void draw(net.minecraft.client.gui.DrawContext context, Identifier icon, int x, int y, int argb) {
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f,
            (argb & 0xFF) / 255f, ((argb >>> 24) & 0xFF) / 255f);
        draw(context, icon, x, y);
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    /** Draws {@code icon} centred in the box (x, y, w, h). */
    public static void drawCentered(net.minecraft.client.gui.DrawContext context, Identifier icon, int x, int y, int w, int h,
                                    int argb) {
        draw(context, icon, x + (w - SIZE) / 2, y + (h - SIZE) / 2, argb);
    }

    public static Identifier icon(String fileName) {
        return Identifier.of("buildpali", "textures/gui/icons/" + fileName + ".png");
    }

    public static ButtonComponent.Renderer flatWithIcon(Identifier icon, int color, int hoveredColor, int disabledColor) {
        return (context, button, delta) -> {
            if (button.active()) {
                if (button.isHovered()) {
                    context.fill(button.getX(), button.getY(), button.getX() + button.getWidth(), button.getY() + button.getHeight(), hoveredColor);
                } else {
                    context.fill(button.getX(), button.getY(), button.getX() + button.getWidth(), button.getY() + button.getHeight(), color);
                }
            } else {
                context.fill(button.getX(), button.getY(), button.getX() + button.getWidth(), button.getY() + button.getHeight(), disabledColor);
            }

            drawCentered(context, icon, button.getX(), button.getY(), button.getWidth(), button.getHeight(),
                button.active() ? 0xFFE5E7EB : 0xFF6B7280);
        };
    }

    public static ButtonComponent.Renderer themedFlatWithIcon(Identifier icon) {
        int idle = UIThemeManager.getColor("surface_variant");
        int hover = UIThemeManager.getLightenColor(idle, 0.12f);
        int disabled = UIThemeManager.getColor("disabled");
        return flatWithIcon(icon, idle, hover, disabled);
    }
}
