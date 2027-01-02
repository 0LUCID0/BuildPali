package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import dev.buildpali.api.msg.InputException;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Language;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

/**
 * Turns language keys into display text with filled arguments, and groups long block counts with separators.
 */
public final class LocalizationService {

    private LocalizationService() {}

    /**
     * Placeholders that hold how many of something there are (blocks, chunks, jobs, entries): a whole number of 4 digits
     * or more is written grouped, 1,000,000 ("set 1000000 blocks" was hard to read at a glance). Coordinates, box sizes,
     * ids, pages, times and percentages keep their plain digits: 60240 is a place, not a quantity.
     */
    static final Set<String> QUANTITIES = Set.of(
        "count", "blocks", "total", "completed", "amount", "vol", "volume", "limit", "max", "chunks", "regions",
        "cells", "voxels", "placed", "removed", "skipped", "woken", "used", "objects", "trees", "remaining",
        "entries", "mappings", "points", "more", "waiting", "queued", "running", "active", "jobs", "workers");
    private static final Pattern WHOLE_NUMBER = Pattern.compile("-?\\d{4,}");

    /**
     * The text of {@code key} (its %s filled with {@code args}) in the reader's own language, and in this server's words
     * for a client without the mod, which would show the key.
     */
    public static MutableText translated(String key, Object... args) {
        Object[] sent = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            // the game sends these and refuses the whole message over anything else (a file's path)
            sent[i] = args[i] instanceof Text || args[i] instanceof Number || args[i] instanceof Boolean
                ? args[i] : String.valueOf(args[i]);
        }
        return Text.translatableWithFallback(key, Language.getInstance().get(key, null), sent);
    }

    // Lightweight message helper used by many command sites
    public static MutableText msg(String key, Object... args) {
        return Text.literal(getLocalizedString(key, args));
    }

    // Localization helper (simplified)
    public static String getLocalizedString(String key, Object... args) {
        try {
            try {
                String translated = Text.translatable(key).getString();
                if (translated != null && !translated.equals(key)) {   // "" is a real translation (actionbar.clear)
                    return fill(translated, args);
                }
            } catch (Throwable ignored) {}
            return fill(key, args);
        } catch (Throwable t) {
            return key;
        }
    }

    /**
     * A value as text: an InputException (a refused input from the logic modules) in the player's language, any other
     * exception its message, the rest as they print.
     */
    private static String text(Object value) {
        if (value instanceof InputException ie) return getLocalizedString(ie.getKey(), ie.getArgs());
        if (value instanceof Throwable t) return Objects.toString(t.getMessage(), t.getClass().getSimpleName());
        return Objects.toString(value, "");
    }

    /** {@code template} with each {name} replaced by its value from {@code args} (name, value, ...), and {prefix}. */
    private static String fill(String template, Object... args) {
        Map<String, String> replacements = new HashMap<>();
        if (args != null) {
            for (int i = 0; i + 1 < args.length; i += 2) {
                String name = Objects.toString(args[i], "");
                replacements.put(name, display(name, text(args[i + 1])));
            }
        }
        if (template.contains("{prefix}") && !replacements.containsKey("prefix")) {
            String prefix = Text.translatable("msg.prefix").getString();
            if (prefix == null || prefix.isEmpty() || prefix.equals("msg.prefix")) prefix = "[BuildPali]";
            replacements.put("prefix", prefix);
        }
        String res = template;
        for (var e : replacements.entrySet()) {
            res = res.replace("{" + e.getKey() + "}", e.getValue());
        }
        return res;
    }

    /**
     * A placeholder's value as it's shown: a quantity's whole number grouped (see {@link #QUANTITIES}); in any other
     * value, counts of blocks inside its text ({@link #groupBlockCounts}: an engine's message, an entry's description).
     */
    static String display(String name, String value) {
        if (!QUANTITIES.contains(name)) return groupBlockCounts(value);
        if (!WHOLE_NUMBER.matcher(value).matches()) return value;
        try {
            return String.format(Locale.ROOT, "%,d", Long.parseLong(value));
        } catch (NumberFormatException e) {
            return value;   // longer than a long: leave it
        }
    }

    /** A number of 4+ digits just before "block(s)" / "블록": a count, never a coordinate or an id. */
    private static final Pattern BLOCK_COUNT = Pattern.compile("(?<![\\d,.\\-])(\\d{4,})(?=\\s?(?:surface\\s)?(?:block|블록))");

    /**
     * {@code text} with its block counts grouped, "Smoothed 12345 blocks" → "Smoothed 12,345 blocks": for text that
     * doesn't come through a message key (the engine's and the brushes' own sentences).
     */
    public static String groupBlockCounts(String text) {
        if (text == null || text.length() < 4) return text;
        Matcher m = BLOCK_COUNT.matcher(text);
        if (!m.find()) return text;
        StringBuilder sb = new StringBuilder();
        do {
            String digits = m.group(1);
            String grouped;
            try {
                grouped = String.format(Locale.ROOT, "%,d", Long.parseLong(digits));
            } catch (NumberFormatException e) {
                grouped = digits;
            }
            m.appendReplacement(sb, grouped);
        } while (m.find());
        m.appendTail(sb);
        return sb.toString();
    }
}
