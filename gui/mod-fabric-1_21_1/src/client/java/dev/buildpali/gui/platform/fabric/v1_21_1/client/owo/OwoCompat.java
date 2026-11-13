package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.tooltip.TooltipComponent;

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

    /**
     * A hover label, wrapped to under half the screen's width: one long line ran past the screen's edge, and the
     * vanilla placement can only move a label to the cursor's other side, not shorten it. A "\n" or " - " starts a line
     * (the name, then what it does).
     */
    public static <T> T tooltip(T widget, Text text) {
        if (text == null) {
            w(widget).tooltip((List<TooltipComponent>) null);
            return widget;
        }
        var mc = MinecraftClient.getInstance();
        if (mc == null || mc.textRenderer == null || mc.getWindow() == null) {
            w(widget).tooltip(text);
            return widget;
        }
        int maxW = Math.max(100, Math.min(240, mc.getWindow().getScaledWidth() * 45 / 100));
        List<TooltipComponent> lines = new ArrayList<>();
        for (String part : text.getString().replace(" - ", "\n").split("\n")) {
            for (var line : mc.textRenderer.wrapLines(Text.literal(part).setStyle(text.getStyle()), maxW))
                lines.add(TooltipComponent.of(line));
        }
        w(widget).tooltip(lines);
        return widget;
    }
}

