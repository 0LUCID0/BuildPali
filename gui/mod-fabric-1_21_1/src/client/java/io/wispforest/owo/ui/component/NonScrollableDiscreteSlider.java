package io.wispforest.owo.ui.component;

import io.wispforest.owo.ui.core.Sizing;

/**
 * A {@link DiscreteSliderComponent} that ignores mouse wheel scrolling.
 * <p>
 * In scrollable containers (such as settings modal panels), mouse wheel scrolling
 * over standard sliders inadvertently adjusts the slider value instead of scrolling
 * the panel. This class returns {@code false} on {@link #onMouseScroll} so the parent
 * {@link io.wispforest.owo.ui.container.ScrollContainer} handles the scroll cleanly.
 * </p>
 */
public class NonScrollableDiscreteSlider extends DiscreteSliderComponent {

    public NonScrollableDiscreteSlider(Sizing horizontalSizing, double min, double max) {
        super(horizontalSizing, min, max);
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        // Do NOT consume mouse scroll and do NOT adjust slider value.
        // Returning false allows the parent ScrollContainer to scroll the panel.
        return false;
    }
}
