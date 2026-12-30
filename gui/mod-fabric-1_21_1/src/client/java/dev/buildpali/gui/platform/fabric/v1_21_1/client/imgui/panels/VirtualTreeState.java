package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure state and flattening logic for the editor's virtualized tree widget (supports 5,000+ rows without lag).
 */
public final class VirtualTreeState {

    public record Node(String id, String label, String badge, boolean folder, List<Node> children) {
        public static Node leaf(String id, String label, String badge) {
            return new Node(id, label, badge == null ? "" : badge, false, List.of());
        }

        public static Node group(String id, String label, String badge, List<Node> children) {
            return new Node(id, label, badge == null ? "" : badge, true, children == null ? List.of() : children);
        }
    }

    public record Row(String id, String label, String badge, int depth, boolean folder, boolean expanded) {}

    private final Set<String> expanded = new HashSet<>();
    private String selectedId = "";
    private String filter = "";

    public boolean isExpanded(String id) {
        return expanded.contains(id);
    }

    public void toggle(String id) {
        if (!expanded.remove(id)) expanded.add(id);
    }

    public void setExpanded(String id, boolean open) {
        if (open) expanded.add(id);
        else expanded.remove(id);
    }

    public String selectedId() {
        return selectedId;
    }

    public void select(String id) {
        selectedId = id == null ? "" : id;
    }

    public String filter() {
        return filter;
    }

    public void setFilter(String raw) {
        filter = raw == null ? "" : raw;
    }

    /** Flattens currently visible rows honoring expand state and case-insensitive search filter. */
    public List<Row> flatten(List<Node> roots) {
        List<Row> out = new ArrayList<>();
        if (roots == null || roots.isEmpty()) return out;
        String q = filter.trim().toLowerCase(Locale.ROOT);
        for (Node n : roots) {
            visit(n, 0, q, out);
        }
        return out;
    }

    private boolean visit(Node node, int depth, String query, List<Row> out) {
        boolean selfMatch = query.isEmpty() || node.label().toLowerCase(Locale.ROOT).contains(query);
        if (!node.folder() || node.children().isEmpty()) {
            if (selfMatch) out.add(new Row(node.id(), node.label(), node.badge(), depth, node.folder(), false));
            return selfMatch;
        }
        boolean showChildren = !query.isEmpty() || expanded.contains(node.id());
        if (!showChildren) {
            if (selfMatch) out.add(new Row(node.id(), node.label(), node.badge(), depth, true, false));
            return selfMatch;
        }
        int insertAt = out.size();
        boolean childMatched = false;
        for (Node child : node.children()) {
            if (visit(child, depth + 1, query, out)) childMatched = true;
        }
        if (query.isEmpty() || selfMatch || childMatched) {
            out.add(insertAt, new Row(node.id(), node.label(), node.badge(), depth, true, true));
            return true;
        }
        return false;
    }
}
