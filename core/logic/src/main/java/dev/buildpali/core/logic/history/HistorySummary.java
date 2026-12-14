package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.Block;

import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/**
 * One line saying what a change set did, for the history view: "placed gold_block ×28",
 * "removed 12 blocks", "changed 40 blocks (3 kinds)". Edits record a bare "Command by
 * &lt;player&gt;", so the line is read off the blocks themselves.
 */
public final class HistorySummary {

    private HistorySummary() {}

    public static String describe(ChangeSet cs) {
        if (cs == null) return "";
        if (cs instanceof DiskBackedChangeSet) {
            String d = cs.getDescription();
            return meaningful(d) ? d : grouped(cs.size()) + " blocks";
        }
        if (cs instanceof CompoundChangeSet) {
            CompoundChangeSet c = (CompoundChangeSet) cs;
            int n = c.getChildren().size();
            String inner = n == 1 ? describe(c.getChildren().get(0)) : n + " steps, " + grouped(c.size()) + " blocks";
            return meaningful(c.getDescription()) ? c.getDescription() + ": " + inner : inner;
        }
        if (cs instanceof ChangeSetImpl) {
            ChangeSetImpl c = (ChangeSetImpl) cs;
            if (meaningful(c.getDescription())) return c.getDescription();
            Map<String, Integer> placed = new HashMap<String, Integer>();
            int total = 0;
            for (ChangeSetImpl.BlockChange ch : c.getBlockChangesInternal().values()) {
                Block after = ch.getAfter();
                String id = after == null ? "air" : after.getId();
                if (id.startsWith("minecraft:")) id = id.substring(10);
                Integer k = placed.get(id);
                placed.put(id, k == null ? 1 : k + 1);
                total++;
            }
            if (total == 0) return grouped(cs.size()) + " changes";
            String top = null;
            int topCount = 0;
            for (Map.Entry<String, Integer> e : placed.entrySet()) {
                if (e.getValue() > topCount) { top = e.getKey(); topCount = e.getValue(); }
            }
            if ("air".equals(top) && topCount == total) return "removed " + grouped(total) + " blocks";
            if (placed.size() == 1) return "placed " + top + " \u00d7" + grouped(total);
            return "changed " + grouped(total) + " blocks (" + placed.size() + " kinds, mostly " + top + ")";
        }
        String d = cs.getDescription();
        return meaningful(d) ? d + " (" + grouped(cs.size()) + ")" : grouped(cs.size()) + " changes";
    }

    /** 1,000,000: counts in a summary grouped like the messages around them. */
    static String grouped(long n) {
        return String.format(Locale.ROOT, "%,d", n);
    }

    private static boolean meaningful(String d) {
        return d != null && !d.isEmpty() && !d.startsWith("Command by ");
    }
}
