package dev.buildpali.ai.logic.pipeline.artifacts;

import dev.buildpali.ai.logic.pipeline.ModuleArtifact;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable architectural specification artifact that standardizes structural DNA
 * (palette, floor height, window cadence, roof style) across all partitioned sectors
 * to completely eliminate stylistic drift in macro builds.
 */
public final class ArchitecturalStyleSpec extends ModuleArtifact {

    public static final String KEY = "architectural.style.spec";

    private final String themeName;
    private final String foundationBlock;
    private final String wallPrimaryBlock;
    private final String wallAccentBlock;
    private final String roofPrimaryBlock;
    private final String roofStairBlock;
    private final String pillarBlock;
    private final String windowBlock;
    private final int floorHeight;
    private final int windowCadence;
    private final String roofPitchStyle;

    public ArchitecturalStyleSpec(String themeName, String foundationBlock, String wallPrimaryBlock,
                                  String wallAccentBlock, String roofPrimaryBlock, String roofStairBlock,
                                  String pillarBlock, String windowBlock, int floorHeight,
                                  int windowCadence, String roofPitchStyle) {
        super(KEY, toMap(themeName, foundationBlock, wallPrimaryBlock, wallAccentBlock, roofPrimaryBlock,
                roofStairBlock, pillarBlock, windowBlock, floorHeight, windowCadence, roofPitchStyle));
        this.themeName = themeName != null ? themeName : "Custom Architecture";
        this.foundationBlock = Objects.requireNonNull(foundationBlock, "foundationBlock must not be null");
        this.wallPrimaryBlock = Objects.requireNonNull(wallPrimaryBlock, "wallPrimaryBlock must not be null");
        this.wallAccentBlock = Objects.requireNonNull(wallAccentBlock, "wallAccentBlock must not be null");
        this.roofPrimaryBlock = Objects.requireNonNull(roofPrimaryBlock, "roofPrimaryBlock must not be null");
        this.roofStairBlock = Objects.requireNonNull(roofStairBlock, "roofStairBlock must not be null");
        this.pillarBlock = Objects.requireNonNull(pillarBlock, "pillarBlock must not be null");
        this.windowBlock = Objects.requireNonNull(windowBlock, "windowBlock must not be null");
        this.floorHeight = Math.max(3, floorHeight);
        this.windowCadence = Math.max(2, windowCadence);
        this.roofPitchStyle = roofPitchStyle != null ? roofPitchStyle : "custom";
    }

    private static Map<String, Object> toMap(String theme, String foundation, String wallPri, String wallAcc,
                                             String roofPri, String roofStair, String pillar, String window,
                                             int floorH, int cadence, String roofStyle) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("themeName", theme);
        m.put("foundationBlock", foundation);
        m.put("wallPrimaryBlock", wallPri);
        m.put("wallAccentBlock", wallAcc);
        m.put("roofPrimaryBlock", roofPri);
        m.put("roofStairBlock", roofStair);
        m.put("pillarBlock", pillar);
        m.put("windowBlock", window);
        m.put("floorHeight", floorH);
        m.put("windowCadence", cadence);
        m.put("roofPitchStyle", roofStyle);
        return m;
    }

    public String themeName() { return themeName; }
    public String foundationBlock() { return foundationBlock; }
    public String wallPrimaryBlock() { return wallPrimaryBlock; }
    public String wallAccentBlock() { return wallAccentBlock; }
    public String roofPrimaryBlock() { return roofPrimaryBlock; }
    public String roofStairBlock() { return roofStairBlock; }
    public String pillarBlock() { return pillarBlock; }
    public String windowBlock() { return windowBlock; }
    public int floorHeight() { return floorHeight; }
    public int windowCadence() { return windowCadence; }
    public String roofPitchStyle() { return roofPitchStyle; }

    @Override
    public String summary() {
        return "Architectural Style [" + themeName + "]: Walls=" + wallPrimaryBlock + " (" + wallAccentBlock +
                "), Roof=" + roofPrimaryBlock + " (" + roofPitchStyle + "), FloorHeight=" + floorHeight + "b";
    }
}
