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
        assertTrue(differ, "Adjacent three oak positions all have identical shape -> seed hashing is too weak");
    }

    @Test
    void heightRanges_matchDocumentedBounds() {
        // 각 타입이 문서화된 높이 범위(vanilla 기준)를 벗어나지 않는지 다양한 위치에서 표본.
        // 상한은 vanilla TreeConfiguredFeatures 의 (base + r1 + r2) 이론적 최대치.
        int samples = 200;
        int[][] bounds = {
                {4, 6},   // OAK       StraightTrunk(4,2,0) → 4..6
                {5, 7},   // BIRCH     StraightTrunk(5,2,0) → 5..7
                {5, 8},   // SPRUCE    StraightTrunk(5,2,1) → 5..8
                {10, 31}, // JUNGLE    GiantTrunk(10,2,19) → 10..31 (mega)
                {5, 9},   // ACACIA    ForkingTrunk(5,2,2) → 5..9
                {6, 9},   // DARK_OAK  DarkOakTrunk(6,2,1) → 6..9
                {7, 8},   // CHERRY    CherryTrunk(7,1,0) → 7..8
                {8, 14},  // BAMBOO    직접 8 + rng.nextInt(7) → 8..14
        };
        TreeShapeGenerator.Type[] types = TreeShapeGenerator.Type.values();
        for (int t = 0; t < types.length; t++) {
            int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
            for (int i = 0; i < samples; i++) {
                TreeShapeGenerator.Shape s = TreeShapeGenerator.generate(types[t], i * 7, 64, i * 13);
                if (s.heightUsed < min) min = s.heightUsed;
                if (s.heightUsed > max) max = s.heightUsed;
            }
            assertTrue(min >= bounds[t][0], types[t] + " min height=" + min + " < lower bound " + bounds[t][0]);
            assertTrue(max <= bounds[t][1], types[t] + " max height=" + max + " > upper bound " + bounds[t][1]);
        }
    }

    @Test
    void nonEmpty_allTypesProduceTrunkAndLeaves() {
        for (TreeShapeGenerator.Type type : TreeShapeGenerator.Type.values()) {
            TreeShapeGenerator.Shape s = TreeShapeGenerator.generate(type, 0, 64, 0);
            assertFalse(s.trunk.isEmpty(), type + " trunk must have at least 1 block");
            if (type != TreeShapeGenerator.Type.BAMBOO) {
                assertFalse(s.leaves.isEmpty(), type + " canopy must have at least 1 block");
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
        assertEquals(a, b, "computeSeed must be deterministic");

        long c = TreeShapeGenerator.computeSeed(1, 2, 3, TreeShapeGenerator.Type.BIRCH);
        assertNotEquals(a, c, "different types must yield different seeds");

        long d = TreeShapeGenerator.computeSeed(2, 2, 3, TreeShapeGenerator.Type.OAK);
        assertNotEquals(a, d, "different x must yield different seeds");
    }

    @Test
    void salt_zeroReproducesBaselineShape() {
        // salt=0 은 salt 인자 없는 버전과 완전 동일해야 한다 (하위 호환성).
        for (TreeShapeGenerator.Type type : TreeShapeGenerator.Type.values()) {
            TreeShapeGenerator.Shape base = TreeShapeGenerator.generate(type, 50, 64, 50);
            TreeShapeGenerator.Shape s0   = TreeShapeGenerator.generate(type, 50, 64, 50, 0L);
            assertEquals(base.trunk.size(), s0.trunk.size(),   type + " trunk salt=0 hz");
            assertEquals(base.leaves.size(), s0.leaves.size(), type + " leaves salt=0 hz");
            assertEquals(base.heightUsed, s0.heightUsed,       type + " height salt=0 hz");
        }
    }

    @Test
    void salt_differentSaltYieldsDifferentShape() {
        // 사용자 통찰 대응: salt 를 바꾸면 같은 위치라도 다른 나무가 나온다.
        // (재추첨 기능의 핵심)
        int diffCount = 0;
        int total = 0;
        for (TreeShapeGenerator.Type type : TreeShapeGenerator.Type.values()) {
            if (type == TreeShapeGenerator.Type.BAMBOO) continue; // bamboo 는 단순 컬럼
            TreeShapeGenerator.Shape s1 = TreeShapeGenerator.generate(type, 100, 64, 100, 1L);
            TreeShapeGenerator.Shape s2 = TreeShapeGenerator.generate(type, 100, 64, 100, 2L);
            TreeShapeGenerator.Shape s3 = TreeShapeGenerator.generate(type, 100, 64, 100, 999999L);
            total += 3;
            if (s1.heightUsed != s2.heightUsed || s1.leaves.size() != s2.leaves.size()) diffCount++;
            if (s1.heightUsed != s3.heightUsed || s1.leaves.size() != s3.leaves.size()) diffCount++;
            if (s2.heightUsed != s3.heightUsed || s2.leaves.size() != s3.leaves.size()) diffCount++;
        }
        // 최소 절반은 달라야 (salt 가 실제로 결과에 영향)
        assertTrue(diffCount * 2 >= total,
                "salt changes must actually affect shape (diff " + diffCount + "/" + total + ")");
    }

    @Test
    void salt_sameSaltIsDeterministic() {
        // 같은 (x,y,z,type,salt) → 같은 Shape (재추첨 후 좌클릭 시 프리뷰-실제 일치 보장)
        long salt = 0xDEADBEEFCAFEBABEL;
        for (TreeShapeGenerator.Type type : TreeShapeGenerator.Type.values()) {
            TreeShapeGenerator.Shape a = TreeShapeGenerator.generate(type, 10, 20, 30, salt);
            TreeShapeGenerator.Shape b = TreeShapeGenerator.generate(type, 10, 20, 30, salt);
            assertEquals(a.trunk.size(),  b.trunk.size(),  type + " trunk determinism");
            assertEquals(a.leaves.size(), b.leaves.size(), type + " leaves determinism");
            assertEquals(a.heightUsed,    b.heightUsed,    type + " height determinism");
            for (int i = 0; i < a.trunk.size(); i++) {
                assertArrayEquals(a.trunk.get(i), b.trunk.get(i), type + " trunk[" + i + "]");
            }
        }
    }
}

