package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.HashMap;
import java.util.Map;

/**
 * The slab and the stairs made of a full block's material, when the game has them. Kept for one edit: answers are
 * remembered, so a pattern's few materials are looked up once each.
 */
public final class BlockForms {

    private static final String SLAB = "slab", STAIRS = "stairs";

    /** Full block id and form to the form's id; an empty text when there is none. */
    private final Map<String, String> known = new HashMap<String, String>();

    /** The slab of {@code full}'s material, or null. */
    public Block slab(Block full) {
        return form(full, SLAB);
    }

    /** The stairs of {@code full}'s material, or null. */
    public Block stairs(Block full) {
        return form(full, STAIRS);
    }

    /** The slab or stairs {@code form} as it stands where {@code there} was: in water it holds the water. */
    static Block inPlaceOf(Block form, Block there) {
        boolean wet = there != null && (there.getId().endsWith(":water") || "true".equals(there.getProperties().get("waterlogged")));
        return wet ? form.withProperty("waterlogged", "true") : form;
    }

    private Block form(Block full, String form) {
        if (full == null || full.getDataKey() != null) return null;
        String key = full.getId() + '/' + form;
        String id = known.get(key);
        if (id == null) known.put(key, id = find(full.getId(), form));
        return id.isEmpty() ? null : new SimpleBlock(id);
    }

    private static String find(String full, String form) {
        PlatformBlockInfo game = PlatformBlockInfo.get();
        String listed = game.formVariant(full, "full", form);
        if (listed != null) return listed;
        if (full.endsWith('_' + SLAB) || full.endsWith('_' + STAIRS)) return "";
        // the game's list leaves some out (smooth stone, waxed copper, most mods): then the names tell
        for (String stem : new String[] {full, cut(full, "_planks"), cut(full, "_block"), cut(full, "s")}) {
            if (stem != null && game.blockExists(stem + '_' + form)) return stem + '_' + form;
        }
        return "";
    }

    private static String cut(String id, String end) {
        return id.endsWith(end) ? id.substring(0, id.length() - end.length()) : null;
    }
}
