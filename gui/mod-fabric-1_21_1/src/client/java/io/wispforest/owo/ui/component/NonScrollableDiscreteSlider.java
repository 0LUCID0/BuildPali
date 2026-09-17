package io.wispforest.owo.ui.component;

import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.util.FocusHandler;

/**
 * A {@link DiscreteSliderComponent} that only responds to mouse wheel scrolling
 * when explicitly focused (e.g. clicked by the user) AND currently hovered.
 * <p>
 * When unfocused or when the mouse is scrolling elsewhere, mouse scroll events pass through
 * to the parent {@link io.wispforest.owo.ui.container.ScrollContainer}, ensuring seamless panel
 * scrolling without accidental slider adjustments.
 * </p>
 */
public class NonScrollableDiscreteSlider extends DiscreteSliderComponent {

    public NonScrollableDiscreteSlider(Sizing horizontalSizing, double min, double max) {
        super(horizontalSizing, min, max);
    }

    public boolean isFocusedInHierarchy() {
        Component c = (Component) (Object) this;
        FocusHandler handler = c.focusHandler();
        return handler != null && handler.focused() == c;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Component c = (Component) (Object) this;
        FocusHandler handler = c.focusHandler();
        if (handler != null) {
            handler.focus(c, Component.FocusSource.MOUSE_CLICK);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!isFocusedInHierarchy()) {
            return false;
        }

        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN) {
            this.setFromDiscreteValue(this.discreteValue() - 1);
            return true;
        } else if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP) {
            this.setFromDiscreteValue(this.discreteValue() + 1);
            return true;
        } else if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
            Component c = (Component) (Object) this;
            FocusHandler handler = c.focusHandler();
            if (handler != null) {
                handler.focus(null, Component.FocusSource.KEYBOARD_CYCLE);
            }
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        // Only adjust slider value via scroll wheel if this component is actively focused AND hovered!
        // Unfocused scrolling passes through (returns false) so the parent scroll container scrolls smoothly.
        if (!isHovered() || !isFocusedInHierarchy()) {
            return false;
        }

        return super.onMouseScroll(mouseX, mouseY, amount);
    }

    @Override
    public void renderWidget(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderWidget(context, mouseX, mouseY, delta);
        if (isFocusedInHierarchy()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.drawFocusOutline(
                    context, this.getX(), this.getY(), this.getWidth(), this.getHeight());
        }
    }
}
