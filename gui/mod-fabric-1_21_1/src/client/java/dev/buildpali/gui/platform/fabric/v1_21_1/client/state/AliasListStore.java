package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The aliases the server says this player can run (own, shared with them, published), with their usage line - for the
 * command palette. The core client's receiver calls {@link #set} (on join and after every alias change).
 */
public final class AliasListStore {

    /** One alias: its name, its usage ("/bp tower <block:pattern> [r:int=4]"), whose it is. */
    public record Alias(String name, String usage, String owner) {}

    private static final AtomicReference<List<Alias>> ALIASES = new AtomicReference<>(Collections.emptyList());

    private AliasListStore() {}

    /** Rows "name TAB usage TAB owner" (the network thread). */
    public static void set(List<String> rows) {
        List<Alias> out = new ArrayList<>();
        if (rows != null) {
            for (String r : rows) {
                String[] p = r.split("\t", -1);
                if (p.length >= 3 && !p[0].isEmpty()) out.add(new Alias(p[0], p[1], p[2]));
            }
        }
        ALIASES.set(Collections.unmodifiableList(out));
    }

    public static List<Alias> get() {
        return ALIASES.get();
    }
}
