package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Size;
import io.wispforest.owo.ui.core.Sizing;

/**
 * A vertical owo scroll that moves straight to where it is scrolled and reaches the very end.
 *
 * <p>owo 0.12.15.4 offers two modes, and neither works in the settings modal. With a {@code scrollStep} it draws at a
 * multiple of the step and adds the remainder only when the offset is {@code maxScroll + 1}, while it clamps the
 * offset to {@code maxScroll + 0.5}: the last partial step (up to {@code step - 1} pixels, the Keybindings page's
 * Key Binds button) never comes into view. Without one it eases toward the offset in {@code update}, which the
 * modal's tree does not get, so it never moves. This one keeps the second mode but sets the drawn position at once,
 * and scrolls {@link #NOTCH} pixels per wheel notch.</p>
 */
public final class InstantScrollContainer<C extends Component> extends ScrollContainer<C> {

    /** Pixels per wheel notch (what the settings modal's {@code scrollStep(24)} gave). */
    public static final int NOTCH = 24;

    private InstantScrollContainer(Sizing horizontalSizing, Sizing verticalSizing, C child) {
        super(ScrollDirection.VERTICAL, horizontalSizing, verticalSizing, child);
    }

    public static <C extends Component> InstantScrollContainer<C> vertical(Sizing horizontalSizing, Sizing verticalSizing, C child) {
        return new InstantScrollContainer<>(horizontalSizing, verticalSizing, child);
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        if (this.child.onMouseScroll(this.x + mouseX - this.child.x(), this.y + mouseY - this.child.y(), amount)) return true;
        this.scrollBy(-amount * NOTCH, true, true);
        return true;
    }

    @Override
    protected void scrollBy(double offset, boolean instant, boolean showScrollbar) {
        // always instant: the eased position is only advanced by update, which never comes here
        super.scrollBy(offset, true, showScrollbar);
    }

    @Override
    public void layout(Size space) {
        super.layout(space);
        // layout clamps the offset when the page gets shorter; the drawn position follows it at once
        this.currentScrollPosition = this.scrollOffset;
    }
}
