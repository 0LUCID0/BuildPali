package dev.buildpali.core.logic.generator.tree;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The woods a tree can be grown from ({@code tool tree}, {@code gen tree}, the GUI's tree planting): every block name
 * with both a {@code _log} and a {@code _leaves} block, worked out from the registry's ids so modded woods appear
 * without a hand-written list.
 */
public final class TreeWoods {

    private TreeWoods() {}

    /**
     * Wood names among {@code blockIds} ({@code namespace:path}): {@code oak}, {@code dark_oak}, and {@code mod:name}
     * outside minecraft; minecraft first, each part sorted.
     */
    public static List<String> from(Iterable<String> blockIds) {
        Set<String> ids = new HashSet<>();
        for (String id : blockIds) ids.add(id);
        List<String> vanilla = new ArrayList<>(), modded = new ArrayList<>();
        for (String id : ids) {
            int colon = id.indexOf(':');
            String ns = colon < 0 ? "minecraft" : id.substring(0, colon);
            String path = id.substring(colon + 1);
            if (!path.endsWith("_log") || path.startsWith("stripped_")) continue;
            String wood = path.substring(0, path.length() - "_log".length());
            if (!ids.contains(ns + ":" + wood + "_leaves")) continue;
            if (ns.equals("minecraft")) vanilla.add(wood);
            else modded.add(ns + ":" + wood);
        }
        Collections.sort(vanilla);
        Collections.sort(modded);
        vanilla.addAll(modded);
        return vanilla;
    }
}
