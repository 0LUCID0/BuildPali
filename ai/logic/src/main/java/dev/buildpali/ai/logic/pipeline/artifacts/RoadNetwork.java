package dev.buildpali.ai.logic.pipeline.artifacts;

import dev.buildpali.ai.logic.pipeline.ModuleArtifact;

import java.util.*;

/** Road graph artifact (nodes and width/material segments) that the road module hands to plot layout and decoration. */
public final class RoadNetwork extends ModuleArtifact {
    public static final String KEY = "road.network";

    private final List<Node> nodes;
    private final List<Segment> segments;

    public RoadNetwork(List<Node> nodes, List<Segment> segments) {
        super(KEY, build(nodes, segments));
        this.nodes = nodes == null ? Collections.<Node>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(nodes));
        this.segments = segments == null ? Collections.<Segment>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(segments));
    }

    public List<Node> nodes() { return nodes; }
    public List<Segment> segments() { return segments; }

    private static Map<String, Object> build(List<Node> nodes, List<Segment> segments) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nodeCount", nodes == null ? 0 : nodes.size());
        m.put("segmentCount", segments == null ? 0 : segments.size());
        if (nodes != null && !nodes.isEmpty()) {
            List<String> ns = new ArrayList<>();
            for (Node n : nodes) ns.add(n.toString());
            m.put("nodes", ns);
        }
        if (segments != null && !segments.isEmpty()) {
            List<String> ss = new ArrayList<>();
            for (Segment s : segments) ss.add(s.toString());
            m.put("segments", ss);
        }
        return m;
    }

    public static final class Node {
        public final int x;
        public final int y;
        public final int z;
        public final String label;
        public Node(int x, int y, int z, String label) {
            this.x = x; this.y = y; this.z = z;
            this.label = label == null ? "" : label;
        }
        @Override public String toString() {
            return (label.isEmpty() ? "" : label + ":") + "(" + x + "," + y + "," + z + ")";
        }
    }

    public static final class Segment {
        public final int fromIndex;
        public final int toIndex;
        public final int width;
        public final String material;
        public Segment(int fromIndex, int toIndex, int width, String material) {
            this.fromIndex = fromIndex;
            this.toIndex = toIndex;
            this.width = width;
            this.material = material == null ? "" : material;
        }
        @Override public String toString() {
            return fromIndex + "->" + toIndex + "(w=" + width + "," + material + ")";
        }
    }
}

