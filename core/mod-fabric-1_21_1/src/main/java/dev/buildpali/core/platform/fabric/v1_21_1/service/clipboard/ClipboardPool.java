package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.core.logic.edit.pattern.PositionRandom;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * FastAsyncWorldEdit's multi-clipboard ({@code //schem loadall}): several clipboards held at
 * once, and each paste — /bp clipboard paste, the clipboard brush — takes one of them at random,
 * so a folder of trees or rocks scatters varied. The pool lasts while the clipboard it made
 * current is still the player's: a copy, a load or a rotate sets another, and lets it go.
 */
public final class ClipboardPool {

    /** name → clipboard, in load order; {@code head} is the one made the player's clipboard. */
    private record Pool(Map<String, Clipboard> clipboards, Clipboard head) {}

    private static final Map<String, Pool> POOLS = new ConcurrentHashMap<>();

    private ClipboardPool() {}

    /** Holds {@code clipboards} (by name), the first of them made the player's clipboard. */
    public static void set(String playerId, Map<String, Clipboard> clipboards) {
        if (clipboards == null || clipboards.isEmpty()) {
            POOLS.remove(playerId);
            return;
        }
        Clipboard first = clipboards.values().iterator().next();
        BuildPaliCoreFabricMod.setPlayerClipboard(playerId, first);
        POOLS.put(playerId, new Pool(new LinkedHashMap<>(clipboards), first));
    }

    /** Lets go of the pool; the player keeps the clipboard they have. */
    public static void clear(String playerId) {
        POOLS.remove(playerId);
    }

    /**
     * Takes {@code name} out of the pool (the pool goes when it's the last).
     *
     * @return whether the pool held it
     */
    public static boolean unload(String playerId, String name) {
        Pool pool = live(playerId);
        if (pool == null) return false;
        Map<String, Clipboard> rest = new LinkedHashMap<>(pool.clipboards());
        if (rest.remove(name) == null) return false;
        if (rest.isEmpty()) POOLS.remove(playerId);
        else POOLS.put(playerId, new Pool(rest, pool.head()));
        return true;
    }

    public static List<String> names(String playerId) {
        Pool pool = live(playerId);
        return pool == null ? List.of() : new ArrayList<>(pool.clipboards().keySet());
    }

    /** What a paste uses: one of the pool at random, or the player's clipboard when there's no pool. */
    public static Clipboard forPaste(String playerId) {
        return forPaste(playerId, null);
    }

    /** A seeded stamp repeats the chosen blueprint as well as its orientation. */
    public static Clipboard forPaste(String playerId, Long seed) {
        Pool pool = live(playerId);
        if (pool == null) return BuildPaliCoreFabricMod.getPlayerClipboard(playerId);
        List<Clipboard> all = new ArrayList<>(pool.clipboards().values());
        int index = seed == null ? ThreadLocalRandom.current().nextInt(all.size())
            : PositionRandom.nextInt(PositionRandom.hash(seed, PositionRandom.salt("clipboard", "pool"), 0, 0, 0), all.size());
        return all.get(index);
    }

    private static Pool live(String playerId) {
        Pool pool = POOLS.get(playerId);
        if (pool != null && BuildPaliCoreFabricMod.getPlayerClipboard(playerId) != pool.head()) {
            POOLS.remove(playerId);   // the player has set another clipboard since
            return null;
        }
        return pool;
    }
}
