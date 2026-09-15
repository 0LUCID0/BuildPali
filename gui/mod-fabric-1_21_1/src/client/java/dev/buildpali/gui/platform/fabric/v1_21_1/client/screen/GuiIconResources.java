package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import net.minecraft.util.Identifier;

/**
 * Shared icon resources and renderers for shell-level GUI controls.
 */
public final class GuiIconResources {

    public static final Identifier TOOLS = icon("tools");
    public static final Identifier BRUSH = icon("brush_sculpt");
    public static final Identifier MATERIAL = icon("category_blocks");
    public static final Identifier PALETTE = icon("category_colors");
    public static final Identifier WORLD = icon("mountain");
    public static final Identifier SETTINGS = icon("action_option_bullet");
    public static final Identifier AI = icon("ai_sparkle");
    public static final Identifier CLIPBOARD = icon("copy");
    public static final Identifier HISTORY = icon("history_clock");
    public static final Identifier HELP = icon("book");
    public static final Identifier UNDO = icon("action_retry");
    public static final Identifier REDO = icon("swap");
    public static final Identifier CLOSE = icon("close");
    public static final Identifier SETBLOCK = icon("action_set");
    public static final Identifier CLEAR = icon("trash");
    public static final Identifier SEARCH = icon("search");
    public static final Identifier MONITORING = icon("lightning");
    public static final Identifier CUBE = icon("cube");

    private static final int ICON_SIZE = 12;
    private static final int ICON_TEX_SIZE = 16;

    private GuiIconResources() {}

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

            int iconX = button.getX() + (button.getWidth() - ICON_SIZE) / 2;
            int iconY = button.getY() + (button.getHeight() - ICON_SIZE) / 2;
            context.drawTexture(icon, iconX, iconY, 0, 0, ICON_SIZE, ICON_SIZE, ICON_TEX_SIZE, ICON_TEX_SIZE);
        };
    }

    public static ButtonComponent.Renderer themedFlatWithIcon(Identifier icon) {
        int idle = UIThemeManager.getColor("surface_variant");
        int hover = UIThemeManager.getLightenColor(idle, 0.12f);
        int disabled = UIThemeManager.getColor("disabled");
        return flatWithIcon(icon, idle, hover, disabled);
    }
}
