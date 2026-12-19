package dev.buildpali.core.logic.edit.paint;

/**
 * Whether a painted block survives where it is put, and what replaces it when it would not (sand falling off an
 * overhang, grass going to dirt under cover, powder setting in water): the correctness step every preset passes.
 */
public final class PaintPhysics {

    /** What the rules need to know about the six neighbours, from the world as it was before the edit. */
    public interface Around {
        /** Whether the cell at the offset fills its cell (ground or a fixture). */
        boolean fills(int dx, int dy, int dz);

        /** Whether the cell at the offset holds water (a water block or a waterlogged one). */
        boolean water(int dx, int dy, int dz);
    }

    private PaintPhysics() {}

    /** The block id to place instead of {@code id} (a full id such as "minecraft:sand"), or {@code id} when it survives. */
    public static String survivor(String id, Around around) {
        String n = name(id);
        String ns = id.indexOf(':') >= 0 ? id.substring(0, id.indexOf(':') + 1) : "minecraft:";
        if (n.endsWith("concrete_powder") && touchesWater(around)) {
            return ns + n.substring(0, n.length() - "_powder".length());
        }
        if (falls(n) && !around.fills(0, -1, 0)) return ns + standIn(n);
        if (needsLight(n) && (around.fills(0, 1, 0) || around.water(0, 1, 0))) return ns + "dirt";
        return id;
    }

    /** Leaves keep {@code persistent=true} so they never decay away from a log. */
    public static boolean keepsPersistent(String id) {
        return name(id).endsWith("_leaves");
    }

    /** Falls when unsupported: sand, gravel, concrete powder (and their suspicious kinds). */
    public static boolean falls(String name) {
        return name.equals("sand") || name.equals("red_sand") || name.equals("gravel")
            || name.equals("suspicious_sand") || name.equals("suspicious_gravel") || name.endsWith("concrete_powder");
    }

    /** Turns to dirt with a block or water on top. */
    public static boolean needsLight(String name) {
        return name.equals("grass_block") || name.equals("mycelium") || name.equals("podzol");
    }

    private static String standIn(String name) {
        if (name.endsWith("concrete_powder")) return name.substring(0, name.length() - "_powder".length());
        if (name.endsWith("red_sand")) return "red_sandstone";
        if (name.endsWith("sand")) return "sandstone";
        return "cobblestone";
    }

    private static boolean touchesWater(Around a) {
        return a.water(1, 0, 0) || a.water(-1, 0, 0) || a.water(0, 1, 0) || a.water(0, -1, 0)
            || a.water(0, 0, 1) || a.water(0, 0, -1);
    }

    /** The id's path ("minecraft:red_sand" to "red_sand"). */
    static String name(String id) {
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }
}
