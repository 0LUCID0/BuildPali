package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.Locale;
import java.util.function.ToDoubleFunction;

/** How much the editor's tools and action tiles write beside their icon; the hover tooltip always has everything. */
public enum ControlDensity {
    ICONS("grid"),
    LABELS("list_view"),
    COMMANDS("command");

    public final String icon;
    public final String langKey;

    ControlDensity(String icon) {
        this.icon = icon;
        this.langKey = "gui.density." + name().toLowerCase(Locale.ROOT);
    }

    public boolean showsLabel() {
        return this != ICONS;
    }

    public boolean showsCommand() {
        return this == COMMANDS;
    }

    /** The next one, back to icons after commands. */
    public ControlDensity next() {
        return values()[(ordinal() + 1) % values().length];
    }

    /** The command a tooltip's detail starts with, or "" when it says something else. */
    public static String commandIn(String detail) {
        if (detail == null || !detail.startsWith("/")) return "";
        int end = detail.indexOf('\n');
        return end < 0 ? detail : detail.substring(0, end);
    }

    /** A command without the {@code /bp} every one starts with. */
    public static String keywords(String command) {
        return command.startsWith("/bp ") ? command.substring(4) : command;
    }

    /**
     * The end of a {@code /bp} command that fits {@code width}: its first words go first, since the last ones tell the
     * tools apart; "" when not even the last word fits.
     */
    public static String keywordsThatFit(String command, float width, ToDoubleFunction<String> textWidth) {
        String rest = keywords(command);
        while (textWidth.applyAsDouble(rest) > width) {
            int space = rest.indexOf(' ');
            if (space < 0) return "";
            rest = rest.substring(space + 1);
        }
        return rest;
    }
}
