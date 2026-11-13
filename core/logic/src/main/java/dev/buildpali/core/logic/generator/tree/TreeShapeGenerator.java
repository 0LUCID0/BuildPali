package dev.buildpali.core.logic.generator.tree;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Locale;

/**
 * 트리 생성기 — <b>vanilla Minecraft TreeFeature 알고리즘의 결정적 이식</b>.
 * <p>
 * <h3>설계 원리 (사용자 통찰 그대로)</h3>
 * <ol>
 *   <li>바닐라 알고리즘은 이미 자연스럽다 → <b>알고리즘 구조 자체를 그대로 이식</b>.</li>
 *   <li>바닐라의 예측 불가는 {@code RandomSource} 때문 → <b>모든 random 호출에 위치+타입
 *       기반 결정적 시드를 주입</b>.</li>
 *   <li>결과: vanilla 형태 다양성(gnarly/bent/forked/tall) + 100% 정확한 프리뷰.</li>
 * </ol>
 *
 * <h3>바닐라 대응 구조</h3>
 * <table>
 *   <tr><th>vanilla</th><th>이 파일</th></tr>
 *   <tr><td>{@code TrunkPlacer}</td><td>{@link TrunkPlacer}</td></tr>
 *   <tr><td>{@code FoliagePlacer}</td><td>{@link FoliagePlacer}</td></tr>
 *   <tr><td>{@code StraightTrunkPlacer}</td><td>{@link StraightTrunk}</td></tr>
 *   <tr><td>{@code ForkingTrunkPlacer}</td><td>{@link ForkingTrunk} (acacia 대각선 분기)</td></tr>
 *   <tr><td>{@code GiantTrunkPlacer}</td><td>{@link GiantTrunk} (2×2 mega)</td></tr>
 *   <tr><td>{@code DarkOakTrunkPlacer}</td><td>{@link DarkOakTrunk}</td></tr>
 *   <tr><td>{@code CherryTrunkPlacer}</td><td>{@link CherryTrunk} (굽은 가지)</td></tr>
 *   <tr><td>{@code BlobFoliagePlacer}</td><td>{@link BlobFoliage} (oak/birch)</td></tr>
 *   <tr><td>{@code SpruceFoliagePlacer}</td><td>{@link SpruceFoliage} (원뿔)</td></tr>
 *   <tr><td>{@code AcaciaFoliagePlacer}</td><td>{@link AcaciaFoliage}</td></tr>
 *   <tr><td>{@code DarkOakFoliagePlacer}</td><td>{@link DarkOakFoliage}</td></tr>
 *   <tr><td>{@code CherryFoliagePlacer}</td><td>{@link CherryFoliage} (hanging leaves)</td></tr>
 *   <tr><td>{@code MegaJungleFoliagePlacer}</td><td>{@link JungleFoliage}</td></tr>
 * </table>
 *
 * <p>결정적 시드 = {@link #computeSeed(int, int, int, Type)}. 같은 위치·같은 타입 →
 * 같은 시드 → 같은 결과 (서버·클라이언트 프리뷰 완전 일치).
 *
 * <p><b>주의</b>: pure Java 8, Minecraft 무의존. 좌표는 {@code int[]{x,y,z}} 로 반환.
 *
 * @since AXIOM Phase D2
 */
public final class TreeShapeGenerator {

    private TreeShapeGenerator() {}

    // ── 공개 API ───────────────────────────────────────────────────

    public enum Type {
        OAK, BIRCH, SPRUCE, JUNGLE, ACACIA, DARK_OAK, CHERRY, BAMBOO;

        public static Type from(String s) {
            if (s == null) return OAK;
            switch (s.toLowerCase(Locale.ROOT)) {
                case "oak":      return OAK;
                case "birch":    return BIRCH;
                case "spruce":   return SPRUCE;
                case "jungle":   return JUNGLE;
                case "acacia":   return ACACIA;
                case "dark_oak": return DARK_OAK;
                case "cherry":   return CHERRY;
                case "bamboo":   return BAMBOO;
                default:         return OAK;
            }
        }
    }

    public static final class Shape {
        public final List<int[]> trunk;
        public final List<int[]> leaves;
        public final int heightUsed;
        Shape(List<int[]> trunk, List<int[]> leaves, int h) {
            this.trunk = trunk; this.leaves = leaves; this.heightUsed = h;
        }
    }

    /** 위치+타입 기반 결정적 시드. LCG mixing + finalizer avalanche. */
    public static long computeSeed(int x, int y, int z, Type type) {
        long h = 1442695040888963407L;
        h = h * 6364136223846793005L + (long) x * 341873128712L;
        h = h * 6364136223846793005L + (long) y * 132897987541L;
        h = h * 6364136223846793005L + (long) z * 15731L;
        h = h * 6364136223846793005L + type.ordinal() * 2654435761L;
        h ^= h >>> 33; h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33; h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return h;
    }

    public static Shape generate(Type type, int bx, int by, int bz) {
        return generate(type, bx, by, bz, 0L);
    }

    /**
     * salt 지정 버전. <b>같은 (x,y,z,type) 라도 salt 가 다르면 다른 나무</b>.
     * <p>바닐라는 재심을 때마다 다른 나무가 나오지만 우리 시스템은 결정적이므로
     * (x,y,z,type) 만으로는 재심을 무한 반복해도 같은 나무만 나온다.
     * salt 를 도입하면:
     * <ul>
     *   <li>클라 UI "재추첨" 버튼 → salt 갱신 → 프리뷰가 새 형태로 즉시 갱신</li>
     *   <li>월드 좌클릭 시 salt 를 명령에 포함 → 서버도 같은 salt 사용 → 실제 결과 일치</li>
     *   <li>salt=0 (기본) 이면 위치·타입 기반 결정적 → 프리뷰 없이도 예측 가능</li>
     * </ul>
     * <p>서버·클라 프리뷰 계약: 같은 (x, y, z, type, salt) → 항상 같은 Shape.
     */
    public static Shape generate(Type type, int bx, int by, int bz, long salt) {
        long baseSeed = computeSeed(bx, by, bz, type);
        long finalSeed = mixSeedWithSalt(baseSeed, salt);
        Random rng = new Random(finalSeed);
        List<int[]> trunk = new ArrayList<>();
        List<int[]> leaves = new ArrayList<>();
        int h = dispatch(type, bx, by, bz, trunk, leaves, rng);
        return new Shape(trunk, leaves, h);
    }

    /** salt 와 base seed 를 avalanche mixing 으로 결합. salt=0 이면 base seed 그대로. */
    private static long mixSeedWithSalt(long base, long salt) {
        if (salt == 0L) return base;
        long h = base ^ (salt * 0x9E3779B97F4A7C15L); // golden ratio prime
        h ^= h >>> 33; h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33; h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return h;
    }

    // ══ 타입별 (TrunkPlacer + FoliagePlacer) 페어링 ══════════════
    // 파라미터는 vanilla TreeConfiguredFeatures.java 값을 참조.

    private static int dispatch(Type type, int bx, int by, int bz,
                                List<int[]> trunk, List<int[]> leaves, Random rng) {
        switch (type) {
            case BAMBOO: {
                int h = 8 + rng.nextInt(7);
                new StraightTrunk(h, 0, 0).place(bx, by, bz, trunk, rng, h);
                return h;
            }
            case OAK: {
                // vanilla: StraightTrunkPlacer(4,2,0) + BlobFoliagePlacer(2,0,3)
                StraightTrunk tp = new StraightTrunk(4, 2, 0);
                int h = tp.pickHeight(rng);
                int[] att = tp.place(bx, by, bz, trunk, rng, h);
                new TreeFoliagePlacer.BlobFoliage(2, 0, 3).place(att[0], att[1], att[2], false, leaves, rng);
                return h;
            }
            case BIRCH: {
                // vanilla: StraightTrunkPlacer(5,2,0) + BlobFoliagePlacer(2,0,3)
                StraightTrunk tp = new StraightTrunk(5, 2, 0);
                int h = tp.pickHeight(rng);
                int[] att = tp.place(bx, by, bz, trunk, rng, h);
                new TreeFoliagePlacer.BlobFoliage(2, 0, 3).place(att[0], att[1], att[2], false, leaves, rng);
                return h;
            }
            case SPRUCE: {
                // vanilla: StraightTrunkPlacer(5,2,1) + SpruceFoliagePlacer(2,1,trunkHeight=1..2)
                StraightTrunk tp = new StraightTrunk(5, 2, 1);
                int h = tp.pickHeight(rng);
                int[] att = tp.place(bx, by, bz, trunk, rng, h);
                int trunkHeight = 1 + rng.nextInt(2);
                new TreeFoliagePlacer.SpruceFoliage(2, 1, trunkHeight).place(att[0], att[1], att[2], false, leaves, rng);
                return h;
            }
            case JUNGLE: {
                // vanilla mega jungle: GiantTrunkPlacer(10,2,19) + MegaJungleFoliagePlacer(2,0,2)
                GiantTrunk tp = new GiantTrunk(10, 2, 19);
                int h = tp.pickHeight(rng);
                int[] att = tp.place(bx, by, bz, trunk, rng, h);
                new TreeFoliagePlacer.JungleFoliage(2, -1, 2).place(att[0], att[1], att[2], true, leaves, rng);
                return h;
            }
            case ACACIA: {
                // vanilla: ForkingTrunkPlacer(5,2,2) + AcaciaFoliagePlacer(2,0)
                ForkingTrunk tp = new ForkingTrunk(5, 2, 2);
                int h = tp.pickHeight(rng);
                List<int[]> atts = new ArrayList<>();
                tp.place(bx, by, bz, trunk, rng, h, atts);
                for (int[] a : atts) {
                    new TreeFoliagePlacer.AcaciaFoliage(2, 0).place(a[0], a[1], a[2], false, leaves, rng);
                }
                return h;
            }
            case DARK_OAK: {
                // vanilla: DarkOakTrunkPlacer(6,2,1) + DarkOakFoliagePlacer(0,0)
                DarkOakTrunk tp = new DarkOakTrunk(6, 2, 1);
                int h = tp.pickHeight(rng);
                int[] att = tp.place(bx, by, bz, trunk, rng, h);
                new TreeFoliagePlacer.DarkOakFoliage(0, 0).place(att[0], att[1], att[2], true, leaves, rng);
                return h;
            }
            case CHERRY: {
                // vanilla: CherryTrunkPlacer(7,1,0,...) + CherryFoliagePlacer(4,-3,5,0.25,0.25,...)
                CherryTrunk tp = new CherryTrunk(7, 1, 0);
                int h = tp.pickHeight(rng);
                List<int[]> atts = new ArrayList<>();
                tp.place(bx, by, bz, trunk, rng, h, atts);
                for (int[] a : atts) {
                    new TreeFoliagePlacer.CherryFoliage(4, -3, 5, 0.25, 0.25).place(a[0], a[1], a[2], false, leaves, rng);
                }
                return h;
            }
        }
        return 0;
    }

    // ══ TrunkPlacer 계열 ══════════════════════════════════════════

    /** vanilla {@code TrunkPlacer}. */
    static abstract class TrunkPlacer {
        final int baseHeight, r1, r2;
        TrunkPlacer(int b, int r1, int r2) { baseHeight = b; this.r1 = r1; this.r2 = r2; }
        /** vanilla {@code getHeight}: base + rng.nextInt(r1+1) + rng.nextInt(r2+1). */
        int pickHeight(Random rng) { return baseHeight + rng.nextInt(r1 + 1) + rng.nextInt(r2 + 1); }
    }

    /** vanilla {@code StraightTrunkPlacer}. */
    static final class StraightTrunk extends TrunkPlacer {
        StraightTrunk(int b, int r1, int r2) { super(b, r1, r2); }
        int[] place(int bx, int by, int bz, List<int[]> trunk, Random rng, int freeHeight) {
            for (int y = 0; y < freeHeight; y++) trunk.add(new int[]{bx, by + y, bz});
            return new int[]{bx, by + freeHeight, bz};
        }
    }

    /**
     * vanilla {@code ForkingTrunkPlacer} — 직선 기둥 top 에서 2-4 개 대각선 branch,
     * 각각을 FoliageAttachment 로 만들어 각자 위에 잎사귀 배치.
     * <p>acacia 의 특징적인 넓게 퍼진 여러 캐노피 모양이 여기서 나온다.
     */
    static final class ForkingTrunk extends TrunkPlacer {
        ForkingTrunk(int b, int r1, int r2) { super(b, r1, r2); }
        void place(int bx, int by, int bz, List<int[]> trunk, Random rng, int freeHeight,
                   List<int[]> attachments) {
            for (int y = 0; y < freeHeight; y++) trunk.add(new int[]{bx, by + y, bz});
            int tx = bx, ty = by + freeHeight, tz = bz;
            attachments.add(new int[]{tx, ty, tz});
            int branches = 2 + rng.nextInt(3); // 2..4
            EnumSet<Dir4> used = EnumSet.noneOf(Dir4.class);
            for (int i = 0; i < branches; i++) {
                Dir4 d;
                int spins = 0;
                do { d = Dir4.values()[rng.nextInt(4)]; spins++; }
                while (used.contains(d) && spins < 16);
                used.add(d);
                int len = 1 + rng.nextInt(2); // 1..2
                int cx = tx, cy = ty, cz = tz;
                for (int s = 0; s < len; s++) {
                    cx += d.dx; cz += d.dz; cy += 1;
                    trunk.add(new int[]{cx, cy, cz});
                }
                attachments.add(new int[]{cx, cy, cz});
            }
        }
    }

    /** vanilla {@code GiantTrunkPlacer} — 2×2 mega tree. */
    static final class GiantTrunk extends TrunkPlacer {
        GiantTrunk(int b, int r1, int r2) { super(b, r1, r2); }
        int[] place(int bx, int by, int bz, List<int[]> trunk, Random rng, int freeHeight) {
            for (int y = 0; y < freeHeight; y++) {
                trunk.add(new int[]{bx,     by + y, bz});
                trunk.add(new int[]{bx + 1, by + y, bz});
                trunk.add(new int[]{bx,     by + y, bz + 1});
                trunk.add(new int[]{bx + 1, by + y, bz + 1});
            }
            return new int[]{bx, by + freeHeight, bz};
        }
    }

    /** vanilla {@code DarkOakTrunkPlacer} — 2×2. */
    static final class DarkOakTrunk extends TrunkPlacer {
        DarkOakTrunk(int b, int r1, int r2) { super(b, r1, r2); }
        int[] place(int bx, int by, int bz, List<int[]> trunk, Random rng, int freeHeight) {
            for (int y = 0; y < freeHeight; y++) {
                trunk.add(new int[]{bx,     by + y, bz});
                trunk.add(new int[]{bx + 1, by + y, bz});
                trunk.add(new int[]{bx,     by + y, bz + 1});
                trunk.add(new int[]{bx + 1, by + y, bz + 1});
            }
            return new int[]{bx, by + freeHeight, bz};
        }
    }

    /**
     * vanilla {@code CherryTrunkPlacer} — 직선 기둥 + 2-3 개 굽은 branch
     * (수평으로 나가다가 후반부에 위로 굽음). vanilla 파라미터:
     * branchStart=1..3, branchEnd=2..4, horizLen=2..4.
     */
    static final class CherryTrunk extends TrunkPlacer {
        CherryTrunk(int b, int r1, int r2) { super(b, r1, r2); }
        void place(int bx, int by, int bz, List<int[]> trunk, Random rng, int freeHeight,
                   List<int[]> attachments) {
            for (int y = 0; y < freeHeight; y++) trunk.add(new int[]{bx, by + y, bz});
            int tx = bx, ty = by + freeHeight, tz = bz;
            attachments.add(new int[]{tx, ty, tz});
            int branchCount = 2 + rng.nextInt(2); // 2..3
            List<Dir4> dirs = new ArrayList<>();
            Collections.addAll(dirs, Dir4.values());
            Collections.shuffle(dirs, rng);
            for (int i = 0; i < branchCount && i < 4; i++) {
                Dir4 d = dirs.get(i);
                int startOffset = 1 + rng.nextInt(3);   // 1..3
                int horizLen    = 2 + rng.nextInt(3);   // 2..4
                int endYOffset  = 2 + rng.nextInt(3);   // 2..4
                int startY = ty - startOffset;
                int endY   = ty + endYOffset - startOffset;
                int cx = tx, cz = tz, cy = startY;
                for (int s = 1; s <= horizLen; s++) {
                    cx += d.dx; cz += d.dz;
                    if (s > horizLen / 2) cy++;
                    trunk.add(new int[]{cx, cy, cz});
                }
                while (cy < endY) {
                    cy++;
                    trunk.add(new int[]{cx, cy, cz});
                }
                attachments.add(new int[]{cx, cy, cz});
            }
        }
    }

    // FoliagePlacers are extracted to TreeFoliagePlacer.java


    // ══ 유틸 ══════════════════════════════════════════════════════

    private enum Dir4 {
        NORTH(0, -1), SOUTH(0, 1), EAST(1, 0), WEST(-1, 0);
        final int dx, dz;
        Dir4(int dx, int dz) { this.dx = dx; this.dz = dz; }
    }
}

