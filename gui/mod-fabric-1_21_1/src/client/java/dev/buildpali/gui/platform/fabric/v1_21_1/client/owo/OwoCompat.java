package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

/**
 * owo mixin bridge helpers.
 *
 * <p>Some owo widgets do not expose Component APIs at compile-time,
 * so we centralize the runtime bridge casts here.</p>
 */
public final class OwoCompat {

    private OwoCompat() {}

    @SuppressWarnings({"unchecked", "rawtypes", "cast"})
    public static Component w(Object widget) {
        return (Component) widget;
    }

    public static Component ws(Object widget, Sizing h, Sizing v) {
        Component c = w(widget);
        c.sizing(h, v);
        return c;
    }

    public static <T> T size(T widget, Sizing h, Sizing v) {
        w(widget).sizing(h, v);
        return widget;
    }

    public static <T> T tooltip(T widget, Text text) {
        w(widget).tooltip(text);
        return widget;
    }
}

