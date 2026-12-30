package dev.buildpali.core.logic.object;

import dev.buildpali.api.object.ObjectOrigin;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.object.VoxelObjectType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Which of a player's objects a command means: a type, a species or material, and who made it.
 *
 * <p>Asked for trees without saying whose, it means those that grew: a tree somebody built is left alone and counted.
 * An object the classifier was only guessing at is left alone too, unless asked for.
 */
public final class ObjectFilter {

    /** Below this confidence a type is a guess. */
    public static final double SURE = 0.5;
    /** The words for the types; {@code all} is every type. */
    public static final Map<String, VoxelObjectType> TYPES;
    static {
        Map<String, VoxelObjectType> t = new LinkedHashMap<>();
        t.put("tree", VoxelObjectType.TREE);
        t.put("building", VoxelObjectType.BUILDING);
        t.put("path", VoxelObjectType.ROAD_PATH);
        t.put("redstone", VoxelObjectType.REDSTONE_CIRCUIT);
        t.put("decoration", VoxelObjectType.DECORATION);
        t.put("terrain", VoxelObjectType.TERRAIN_FEATURE);
        t.put("other", VoxelObjectType.UNKNOWN);
        t.put("all", null);
        TYPES = Collections.unmodifiableMap(t);
    }

    /** What a filter says of an object: meant, not meant, or meant but left out for its maker or because it is a guess. */
    public enum Match { YES, NO, BUILT, UNSURE }

    private final VoxelObjectType type;
    private final String kind;
    private final String made;
    private final boolean unsure;

    /**
     * @param word   one of {@link #TYPES}
     * @param kind   species or material; empty for any
     * @param made   {@code natural}, {@code built}, {@code all}, or empty for the default
     * @param unsure whether guesses count
     */
    public ObjectFilter(String word, String kind, String made, boolean unsure) {
        if (!isType(word)) throw new IllegalArgumentException(word);
        this.type = TYPES.get(word.toLowerCase(Locale.ROOT));
        this.kind = kind == null ? "" : kind.toLowerCase(Locale.ROOT);
        this.made = made == null ? "" : made;
        this.unsure = unsure;
    }

    public static boolean isType(String word) {
        return word != null && TYPES.containsKey(word.toLowerCase(Locale.ROOT));
    }

    public Match match(VoxelObject o) {
        VoxelObjectMetadata m = o.metadata();
        if (type != null && o.objectType() != type || !kind.isEmpty() && !m.kind().equals(kind)) return Match.NO;
        if (made.equals("natural") && m.origin() == ObjectOrigin.BUILT || made.equals("built") && m.origin() != ObjectOrigin.BUILT) {
            return Match.NO;
        }
        if (made.isEmpty() && type == VoxelObjectType.TREE && m.origin() == ObjectOrigin.BUILT) return Match.BUILT;
        return m.confidence() < SURE && !unsure ? Match.UNSURE : Match.YES;
    }

    /**
     * What becomes of {@code o} when only what this filter names is kept: {@code YES} it is one of those (built or a
     * guess too, unless {@code made} says whose), {@code NO} it goes, {@code UNSURE} it stays though it is not one:
     * land always, and what the classifier could not name or was guessing at unless guesses count.
     */
    public Match keep(VoxelObject o) {
        VoxelObjectMetadata m = o.metadata();
        boolean named = (type == null || o.objectType() == type) && (kind.isEmpty() || m.kind().equals(kind))
            && !(made.equals("natural") && m.origin() == ObjectOrigin.BUILT) && !(made.equals("built") && m.origin() != ObjectOrigin.BUILT);
        if (named) return Match.YES;
        if (o.objectType() == VoxelObjectType.TERRAIN_FEATURE) return Match.UNSURE;
        boolean sure = m.confidence() >= SURE && o.objectType() != VoxelObjectType.UNKNOWN;
        return sure || unsure ? Match.NO : Match.UNSURE;
    }
}
