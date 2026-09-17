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
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        // Only adjust slider value via scroll wheel if this component is actively focused AND hovered!
        // Unfocused scrolling passes through (returns false) so the parent scroll container scrolls smoothly.
        if (!isHovered() || !isFocusedInHierarchy()) {
            return false;
        }

        return super.onMouseScroll(mouseX, mouseY, amount);
    }
}
