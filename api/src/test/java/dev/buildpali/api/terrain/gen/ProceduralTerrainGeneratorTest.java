package dev.buildpali.api.terrain.gen;

import dev.buildpali.api.terrain.brush.TerrainBrush;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pins deterministic heightmaps with sane slope, terraced/warped variants, surface painting rules, custom themes, and region output. */
public class ProceduralTerrainGeneratorTest {

    @Test
    public void testHeightmapDeterminismAndSlope() {
        HeightfieldSpec spec = HeightfieldSpec.builder()
                .baseHeight(64.0)
                .amplitude(20.0)
                .scale(0.02)
                .seed(12345L)
                .build();

        GenerativeHeightmap hm1 = new GenerativeHeightmap(spec);
        GenerativeHeightmap hm2 = new GenerativeHeightmap(spec);

        double h1 = hm1.getHeight(10.5, 20.5);
        double h2 = hm2.getHeight(10.5, 20.5);
        assertEquals(h1, h2, 1e-6, "Heightmap must be deterministic for the same coordinates and seed");

        double slope = hm1.getSlopeDegrees(10.5, 20.5);
        assertTrue(slope >= 0.0 && slope <= 90.0, "Slope must be between 0 and 90 degrees: " + slope);

        double flatness = hm1.evaluateFlatness(10.5, 20.5, 5);
        assertTrue(flatness >= 0.0 && flatness <= 1.0, "Flatness score must be between 0 and 1: " + flatness);
    }

    @Test
    public void testTerracedAndWarpedHeightmap() {
        HeightfieldSpec spec = HeightfieldSpec.builder()
                .baseHeight(64.0)
                .amplitude(30.0)
                .scale(0.05)
                .terraceStep(5.0)
                .warpStrength(8.0)
                .seed(777L)
                .build();

        GenerativeHeightmap hm = new GenerativeHeightmap(spec);
        double h = hm.getHeight(50, 50);
        assertTrue(h > 30.0 && h < 100.0, "Height should be within reasonable bounds: " + h);
    }

    @Test
    public void testNaturalSurfacePaintingRules() {
        SurfacePainter painter = SurfacePainter.createDefaultNaturalPainter();

        // 1. 가파른 절벽 (경사 60도) -> stone
        String cliffBlock = painter.paintBlock(0, 70, 0, 70.0, 0, 60.0, 62.0);
        assertEquals("minecraft:stone", cliffBlock);

        // 2. 완만한 육지 표면 (경사 10도, 깊이 0) -> grass_block
        String surfaceBlock = painter.paintBlock(0, 70, 0, 70.0, 0, 10.0, 62.0);
        assertEquals("minecraft:grass_block", surfaceBlock);

        // 3. 육지 표면 아래 (깊이 2) -> dirt
        String subSurfaceBlock = painter.paintBlock(0, 68, 0, 70.0, 2, 10.0, 62.0);
        assertEquals("minecraft:dirt", subSurfaceBlock);

        // 4. 깊은 지하 (깊이 6) -> fallback (stone)
        String deepBlock = painter.paintBlock(0, 64, 0, 70.0, 6, 10.0, 62.0);
        assertEquals("minecraft:stone", deepBlock);

        // 5. 수중 바닥 (수면 62, 표면 60, 깊이 0) -> sand
        String underwaterBlock = painter.paintBlock(0, 60, 0, 60.0, 0, 5.0, 62.0);
        assertEquals("minecraft:sand", underwaterBlock);
    }

    @Test
    public void testCustomThemeWithoutEngineModification() {
        // 화산/지옥 테마를 엔진 수정 없이 규칙만으로 구성
        List<StrataRule> volcanicRules = new ArrayList<>();
        volcanicRules.add(SimpleStrataRule.builder("minecraft:blackstone")
                .slopeRange(40.0, 90.0)
                .build());
        volcanicRules.add(SimpleStrataRule.builder("minecraft:magma_block")
                .depthRange(0, 1)
                .slopeRange(0.0, 20.0)
                .underwaterOnly()
                .build());
        volcanicRules.add(SimpleStrataRule.builder("minecraft:basalt")
                .depthRange(0, 2)
                .build());

        SurfacePainter volcanicPainter = new SurfacePainter(volcanicRules, "minecraft:netherrack");

        // 절벽 테스트
        assertEquals("minecraft:blackstone", volcanicPainter.paintBlock(0, 50, 0, 50, 0, 55.0, 40.0));
        // 기본 표면 테스트
        assertEquals("minecraft:basalt", volcanicPainter.paintBlock(0, 50, 0, 50, 1, 10.0, 40.0));
        // 깊은 지하 테스트
        assertEquals("minecraft:netherrack", volcanicPainter.paintBlock(0, 40, 0, 50, 10, 10.0, 40.0));
    }

    @Test
    public void testProceduralTerrainGeneratorRegion() {
        HeightfieldSpec spec = HeightfieldSpec.builder()
                .baseHeight(64.0)
                .amplitude(10.0)
                .scale(0.1)
                .seed(42L)
                .build();

        GenerativeHeightmap hm = new GenerativeHeightmap(spec);
        SurfacePainter painter = SurfacePainter.createDefaultNaturalPainter();
        double waterLevel = 62.0;

        ProceduralTerrainGenerator generator = new ProceduralTerrainGenerator(hm, painter, waterLevel);

        List<TerrainBrush.TerrainChange> changes = generator.generateRegion(0, 0, 3, 3, 58, 70);
        assertNotNull(changes);
        assertFalse(changes.isEmpty());

        boolean hasWater = false;
        boolean hasSolid = false;
        for (TerrainBrush.TerrainChange change : changes) {
            assertEquals(TerrainBrush.TerrainChange.ChangeType.PLACE, change.getType());
            if ("minecraft:water".equals(change.getBlockId())) {
                hasWater = true;
            } else {
                hasSolid = true;
            }
        }
        assertTrue(hasSolid, "Should have generated solid terrain blocks");
    }
}
