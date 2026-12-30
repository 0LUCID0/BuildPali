package dev.buildpali.core.logic.clipboard;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Selects which entities travel with a clipboard, move, stack or clone edit ({@code off}, {@code decor}, {@code all}).
 *
 * <p>{@code DECOR} covers item frames (normal and glow), paintings, armor stands, and the three display entity types;
 * animals and mobs are included only with {@code ALL}.
 */
public enum EntityFilter {
    OFF,
    DECOR,
    ALL;

    private static final Set<String> DECOR_IDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "minecraft:item_frame",
        "minecraft:glow_item_frame",
        "minecraft:painting",
        "minecraft:armor_stand",
        "minecraft:block_display",
        "minecraft:item_display",
        "minecraft:text_display"
    )));

    /** Whether {@code entityId} is a decoration entity (frames, paintings, armor stands, displays). */
    public static boolean isDecorationId(String entityId) {
        if (entityId == null || entityId.trim().isEmpty()) return false;
        String id = entityId.trim().toLowerCase(Locale.ROOT);
        if (id.indexOf(':') < 0) id = "minecraft:" + id;
        return DECOR_IDS.contains(id);
    }

    /** Parses a command or editor token ({@code off}/{@code false}, {@code decor}/{@code decorations}, {@code all}/{@code true}). */
    public static EntityFilter parse(String token) {
        if (token == null) return OFF;
        String t = token.trim().toLowerCase(Locale.ROOT);
        switch (t) {
            case "decor":
            case "decorations":
                return DECOR;
            case "all":
            case "true":
            case "on":
            case "-e":
                return ALL;
            default:
                return OFF;
        }
    }

    /** Whether an entity with {@code entityId} matches this filter. */
    public boolean matches(String entityId) {
        if (this == OFF) return false;
        if (this == ALL) return true;
        return isDecorationId(entityId);
    }

    /** Next state when cycling the three-state editor switch: off -> decor -> all -> off. */
    public EntityFilter next() {
        if (this == OFF) return DECOR;
        if (this == DECOR) return ALL;
        return OFF;
    }

    /** Lowercase wire/command token. */
    public String token() {
        return name().toLowerCase(Locale.ROOT);
    }
}
