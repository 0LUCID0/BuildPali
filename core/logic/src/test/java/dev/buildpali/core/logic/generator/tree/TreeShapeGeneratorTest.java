package dev.buildpali.core.logic.generator.tree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TreeShapeGenerator 의 결정성(determinism) 및 형태 검증.
 * <p>
 * 핵심 계약: <b>같은 (type, x, y, z) → 항상 같은 Shape</b>.
 * 서버와 클라이언트가 이 계약에 의존하므로 어기면 프리뷰가 실제와 어긋난다.
 */
class TreeShapeGeneratorTest {

    @Test
    void determinism_samePositionSameTypeYieldsIdenticalShape() {
        for (TreeShapeGenerator.Type type : TreeShapeGenerator.Type.values()) {
            TreeShapeGenerator.Shape a = TreeShapeGenerator.generate(type, 100, 64, 200);
            TreeShapeGenerator.Shape b = TreeShapeGenerator.generate(type, 100, 64, 200);
            assertEquals(a.trunk.size(), b.trunk.size(),  type + " trunk count");
            assertEquals(a.leaves.size(), b.leaves.size(), type + " leaves count");
            assertEquals(a.heightUsed, b.heightUsed,      type + " heightUsed");
            for (int i = 0; i < a.trunk.size(); i++) {
                assertArrayEquals(a.trunk.get(i), b.trunk.get(i), type + " trunk[" + i + "]");
            }
            for (int i = 0; i < a.leaves.size(); i++) {
                assertArrayEquals(a.leaves.get(i), b.leaves.get(i), type + " leaves[" + i + "]");
            }
        }
    }

    @Test
    void diversity_differentPositionsYieldDifferentShapes() {
        // 두 서로 다른 위치의 oak 는 (거의 확실히) 다른 실루엣을 낸다.
        // 실패하면 시드 해싱이 너무 약한 것.
        TreeShapeGenerator.Shape a = TreeShapeGenerator.generate(TreeShapeGenerator.Type.OAK, 0, 64, 0);
        TreeShapeGenerator.Shape b = TreeShapeGenerator.generate(TreeShapeGenerator.Type.OAK, 1, 64, 0);
        TreeShapeGenerator.Shape c = TreeShapeGenerator.generate(TreeShapeGenerator.Type.OAK, 0, 64, 1);
        // trunk 수는 랜덤 높이라 다를 수 있음. 캐노피 크기도 지터로 다를 수 있음.
        // 셋 중 최소 2개는 서로 다른 결과여야 함.
        boolean differ = (a.heightUsed != b.heightUsed) ||
                         (a.heightUsed != c.heightUsed) ||
                         (a.leaves.size() != b.leaves.size()) ||
                         (a.leaves.size() != c.leaves.size());
        assertTrue(differ, "인접한 세 위치 oak 가 모두 같은 형태 → 시드 해싱이 너무 약함");
    }

    @Test
    void heightRanges_matchDocumentedBounds() {
        // 각 타입이 문서화된 높이 범위를 벗어나지 않는지 다양한 위치에서 표본.
        int samples = 200;
        int[][] bounds = {
                {4, 6},   // OAK
                {5, 7},   // BIRCH
                {7, 10},  // SPRUCE
                {10, 14}, // JUNGLE
                {4, 6},   // ACACIA
                {6, 8},   // DARK_OAK
                {6, 8},   // CHERRY
                {8, 14},  // BAMBOO
        };
        TreeShapeGenerator.Type[] types = TreeShapeGenerator.Type.values();
        for (int t = 0; t < types.length; t++) {
            int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
            for (int i = 0; i < samples; i++) {
                TreeShapeGenerator.Shape s = TreeShapeGenerator.generate(types[t], i * 7, 64, i * 13);
                if (s.heightUsed < min) min = s.heightUsed;
                if (s.heightUsed > max) max = s.heightUsed;
            }
            assertTrue(min >= bounds[t][0], types[t] + " min height=" + min + " < 하한 " + bounds[t][0]);
            assertTrue(max <= bounds[t][1], types[t] + " max height=" + max + " > 상한 " + bounds[t][1]);
        }
    }

    @Test
    void nonEmpty_allTypesProduceTrunkAndLeaves() {
        for (TreeShapeGenerator.Type type : TreeShapeGenerator.Type.values()) {
            TreeShapeGenerator.Shape s = TreeShapeGenerator.generate(type, 0, 64, 0);
            assertFalse(s.trunk.isEmpty(), type + " 는 기둥이 최소 1블록 있어야 함");
            if (type != TreeShapeGenerator.Type.BAMBOO) {
                assertFalse(s.leaves.isEmpty(), type + " 는 캐노피가 최소 1블록 있어야 함");
            }
        }
    }

    @Test
    void from_unknownStringFallsBackToOak() {
        assertSame(TreeShapeGenerator.Type.OAK, TreeShapeGenerator.Type.from("mangrove"));
        assertSame(TreeShapeGenerator.Type.OAK, TreeShapeGenerator.Type.from("azalea"));
        assertSame(TreeShapeGenerator.Type.OAK, TreeShapeGenerator.Type.from("big_oak"));
        assertSame(TreeShapeGenerator.Type.OAK, TreeShapeGenerator.Type.from(null));
        assertSame(TreeShapeGenerator.Type.OAK, TreeShapeGenerator.Type.from(""));
    }

    @Test
    void computeSeed_isDeterministic() {
        long a = TreeShapeGenerator.computeSeed(1, 2, 3, TreeShapeGenerator.Type.OAK);
        long b = TreeShapeGenerator.computeSeed(1, 2, 3, TreeShapeGenerator.Type.OAK);
        assertEquals(a, b, "computeSeed 는 결정적이어야 함");

        long c = TreeShapeGenerator.computeSeed(1, 2, 3, TreeShapeGenerator.Type.BIRCH);
        assertNotEquals(a, c, "다른 타입은 다른 시드");

        long d = TreeShapeGenerator.computeSeed(2, 2, 3, TreeShapeGenerator.Type.OAK);
        assertNotEquals(a, d, "다른 x 는 다른 시드");
    }
}

