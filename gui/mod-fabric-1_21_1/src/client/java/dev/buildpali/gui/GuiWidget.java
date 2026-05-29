package dev.buildpali.gui;

import net.minecraft.client.gui.DrawContext;

/**
 * Base interface for all GUI widgets in BuildPali.
 */
public interface GuiWidget {

    /**
     * Render the widget.
     */
    void render(DrawContext context, int mouseX, int mouseY, float delta);

    /**
     * Handle mouse click.
     */
    boolean mouseClicked(double mouseX, double mouseY, int button);

    /**
     * Handle mouse scroll.
     */
    boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical);

    /**
     * Handle key press.
     */
    boolean keyPressed(int keyCode, int scanCode, int modifiers);

    /**
     * Check if widget is active/focused.
     */
    boolean isActive();
}

