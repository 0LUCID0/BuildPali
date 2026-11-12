package dev.buildpali.ai.logic.analysis.aesthetics;

/**
 * 미적 평가 지표 정의와 기본 허용 구간(band).
 * <p>
 * 이 열거형은 "정답 건물"이 아니라 <b>판단 기준</b>만 담습니다. 모든 기준값은 이곳 한 곳에서 관리되며,
 * {@link AestheticCriteria}로 호출 시점에 구간·가중치를 재정의하거나 지표를 제외할 수 있습니다.
 * 각 지표는 "너무 적어도, 너무 많아도" 감점되는 과유불급 구간으로 정의되어 지표 맞추기 부작용을 억제합니다.
 * </p>
 */
public enum AestheticMetric {

    FACADE_DEPTH(0.10, 0.55, 1.5,
            "Share of facade wall cells that step forward/back from the dominant wall plane",
            "Facade reads as a flat plane. Introduce layered depth: project structural members (pillars, beams, sills, cornices) or recess panels by 1 block.",
            "Facade depth is fragmented. Consolidate projections so a clear dominant wall plane remains."),

    OPENING_RATIO(0.06, 0.35, 1.0,
            "Share of facade silhouette occupied by openings (glass, panes, doors, bars)",
            "Facade is nearly blind. Add openings that match the interior function.",
            "Facade is over-perforated. Reduce or group openings so solid wall area anchors the composition."),

    OPENING_RHYTHM(0.0, 0.60, 0.75,
            "Coefficient of variation of the spacing between opening columns (lower = more regular)",
            "",
            "Opening spacing is irregular. Align openings to a consistent bay rhythm or deliberate grouping."),

    SILHOUETTE(0.08, 0.70, 1.25,
            "Fraction of facade columns where the roofline height changes",
            "Silhouette is a plain box. Articulate the massing or roofline (pitch, setbacks, towers, dormers, parapets).",
            "Roofline is noisy. Simplify the skyline into fewer, stronger moves."),

    CROWN_TAPER(0.0, 0.85, 0.75,
            "Footprint area of the top 20% layers relative to the widest layer",
            "",
            "The top is as wide as the body. Terminate the mass with a crown that narrows (roof, setback, cornice)."),

    MATERIAL_FAMILIES(2.0, 6.0, 1.0,
            "Number of distinct material families (shape variants of one material count once)",
            "Single material family. Add a secondary family to separate base, body, frame or trim.",
            "Too many material families. Consolidate the palette so the build reads as one composition."),

    DOMINANT_SHARE(0.40, 0.80, 1.0,
            "Share of blocks belonging to the most-used material family",
            "No material dominates. Let one primary family carry the majority of surfaces.",
            "One material overwhelms. Introduce secondary/accent families at corners, base or trim."),

    VERTICAL_HIERARCHY(0.25, 1.0, 1.0,
            "Material distinctness of the base and crown bands from the body band (0 = identical)",
            "Base, body and crown use the same materials. Differentiate the base (plinth) and crown so the build has vertical order.",
            ""),

    DETAIL_DENSITY(0.05, 0.35, 1.0,
            "Share of blocks that are shaped variants (stairs, slabs, walls, fences, trapdoors, state blocks)",
            "Lacks block-level detail. Use stairs, slabs, walls and trapdoors with deliberate orientation for moldings, sills and eaves.",
            "Detail is excessive. Reserve shaped blocks for edges and transitions.");

    private final double defaultLow;
    private final double defaultHigh;
    private final double defaultWeight;
    private final String description;
    private final String hintWhenLow;
    private final String hintWhenHigh;

    AestheticMetric(double defaultLow, double defaultHigh, double defaultWeight,
                    String description, String hintWhenLow, String hintWhenHigh) {
        this.defaultLow = defaultLow;
        this.defaultHigh = defaultHigh;
        this.defaultWeight = defaultWeight;
        this.description = description;
        this.hintWhenLow = hintWhenLow;
        this.hintWhenHigh = hintWhenHigh;
    }

    public double defaultLow() { return defaultLow; }
    public double defaultHigh() { return defaultHigh; }
    public double defaultWeight() { return defaultWeight; }
    public String description() { return description; }
    public String hintWhenLow() { return hintWhenLow; }
    public String hintWhenHigh() { return hintWhenHigh; }
}
