package dev.buildpali.ai.logic.pipeline.artifacts;

import dev.buildpali.ai.logic.pipeline.ModuleArtifact;

import java.util.*;

/**
 * 부지 배치 모듈의 산출: 건물용 plot 직사각형 목록.
 */
public final class PlotLayout extends ModuleArtifact {

    public static final String KEY = "plot.layout";

    public static final class Plot {
        public final int x;
        public final int y;
        public final int z;
        public final int sizeX;
        public final int sizeZ;
        public final String purpose;   // 예: house, shop, well

        public Plot(int x, int y, int z, int sizeX, int sizeZ, String purpose) {
            this.x = x; this.y = y; this.z = z;
            this.sizeX = sizeX; this.sizeZ = sizeZ;
            this.purpose = purpose == null ? "" : purpose;
        }

        @Override public String toString() {
            return (purpose.isEmpty() ? "plot" : purpose)
                    + "@(" + x + "," + y + "," + z + ")"
                    + "[" + sizeX + "x" + sizeZ + "]";
        }
    }

    private final List<Plot> plots;

    public PlotLayout(List<Plot> plots) {
        super(KEY, build(plots));
        this.plots = plots == null ? Collections.<Plot>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(plots));
    }

    private static Map<String, Object> build(List<Plot> plots) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("count", plots == null ? 0 : plots.size());
        if (plots != null && !plots.isEmpty()) {
            List<String> list = new ArrayList<>();
            for (Plot p : plots) list.add(p.toString());
            m.put("plots", list);
        }
        return m;
    }

    public List<Plot> plots() { return plots; }
}

