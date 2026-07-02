package dev.buildpali.core.logic.generator.tree;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 트리 실루엣 및 실제 배치 좌표를 계산하는 <b>단일 진리원(Single Source of Truth)</b>.
 * <p>
 * <h3>설계 목적</h3>
 * 서버({@code WorldEditCommands.placeTree})와 클라이언트({@code GhostBlockRenderer.
 * buildTreeSilhouette}) 양쪽이 <b>동일한 코드</b>를 호출해서, 클라이언트 프리뷰가
 * 서버 배치 결과와 <b>수학적으로 100% 일치</b>하도록 보장한다.
 *
 * <h3>결정적 시드(Deterministic Seed)</h3>
 * 위치({@code x, y, z}) + 타입 기반 해시로 시드를 생성하므로:
 * <ul>
 *   <li>같은 위치·같은 타입 → 항상 같은 나무 (예측 가능)</li>
 *   <li>다른 위치 → 자연스러운 다양성 (높이/캐노피 지터)</li>
 *   <li>서버·클라이언트가 같은 시드 사용 → 완전 일치</li>
 * </ul>
 *
 * <h3>vanilla 대비 특성</h3>
 * <table>
 *   <tr><th>항목</th><th>이 클래스</th><th>vanilla {@code TreeFeature}</th></tr>
 *   <tr><td>결정성</td><td>시드 기반 결정적</td><td>{@code RandomSource} 매번 다름</td></tr>
 *   <tr><td>프리뷰 정확도</td><td>100%</td><td>불가능</td></tr>
 *   <tr><td>형태 다양성</td><td>높이 ±1~3, 캐노피 지터</td><td>매우 높음 (10+ Placer)</td></tr>
 * </table>
 *
 * <p><b>주의:</b> 이 클래스는 pure Java 8 로 작성되어 Minecraft 클래스에 의존하지 않는다.
 * 좌표는 {@code int[3]{x,y,z}} 로 반환하며 호출자가 {@code BlockPos} 로 변환한다.
 *
 * @since AXIOM Phase D
 */
public final class TreeShapeGenerator {

    private TreeShapeGenerator() {}

    /** 지원 트리 타입. 알 수 없는 값은 {@link #OAK} 로 폴백. */
    public enum Type {
        OAK, BIRCH, SPRUCE, JUNGLE, ACACIA, DARK_OAK, CHERRY, BAMBOO;

        public static Type from(String s) {
            if (s == null) return OAK;
            String v = s.toLowerCase();
            switch (v) {
                case "oak":      return OAK;
                case "birch":    return BIRCH;
                case "spruce":   return SPRUCE;
                case "jungle":   return JUNGLE;
                case "acacia":   return ACACIA;
                case "dark_oak": return DARK_OAK;
                case "cherry":   return CHERRY;
                case "bamboo":   return BAMBOO;
                // 서버가 지원하지 않는 vanilla 타입 (mangrove, azalea, big_oak, mega_*)
                // 은 oak 로 폴백 (WorldEditCommands.placeTree default 브랜치와 동일)
                default:         return OAK;
            }
        }
    }

    /** 트리 배치 결과. {@code trunk} 와 {@code leaves} 는 각각 {@code int[]{x,y,z}} 리스트. */
    public static final class Shape {
        public final List<int[]> trunk;
        public final List<int[]> leaves;
        public final int heightUsed;

        Shape(List<int[]> trunk, List<int[]> leaves, int heightUsed) {
            this.trunk = trunk;
            this.leaves = leaves;
            this.heightUsed = heightUsed;
        }
    }

    // ── 시드 계산 ────────────────────────────────────────────────

    /**
     * 위치+타입 기반 결정적 시드. 같은 인자 → 항상 같은 값.
     * <p>Minecraft {@code LinearCongruentialGenerator} 스타일의 mixing 상수 사용.
     */
    public static long computeSeed(int x, int y, int z, Type type) {
        long h = 1442695040888963407L; // 초기값
        h = h * 6364136223846793005L + (long) x * 341873128712L;
        h = h * 6364136223846793005L + (long) y * 132897987541L;
        h = h * 6364136223846793005L + (long) z * 15731L;
        h = h * 6364136223846793005L + type.ordinal() * 2654435761L;
        // avalanche
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return h;
    }

    // ── 메인 진입점 ──────────────────────────────────────────────

    /**
     * 트리 실루엣/배치 좌표를 계산한다.
     * @param type 트리 타입
     * @param bx   밑동 X
     * @param by   밑동 Y (첫 log 블록의 Y)
     * @param bz   밑동 Z
     * @return 기둥+잎사귀 좌표 리스트
     */
    public static Shape generate(Type type, int bx, int by, int bz) {
        long seed = computeSeed(bx, by, bz, type);
        return generate(type, bx, by, bz, seed);
    }

    /** 시드를 명시적으로 지정하는 버전 (테스트용). */
    public static Shape generate(Type type, int bx, int by, int bz, long seed) {
        Random rng = new Random(seed);
        List<int[]> trunk = new ArrayList<>();
        List<int[]> leaves = new ArrayList<>();
        int h;
        switch (type) {
            case BIRCH:
                h = 5 + rng.nextInt(3);        // 5-7 (vanilla 5-7)
                buildThin(trunk, leaves, bx, by, bz, h, 2, rng);
                break;
            case SPRUCE:
                h = 7 + rng.nextInt(4);        // 7-10 (vanilla 6-9)
                buildSpruce(trunk, leaves, bx, by, bz, h, rng);
                break;
            case JUNGLE:
                h = 10 + rng.nextInt(5);       // 10-14 (vanilla 4-14, 여기선 tall 위주)
                buildJungle(trunk, leaves, bx, by, bz, h, rng);
                break;
            case ACACIA:
                h = 4 + rng.nextInt(3);        // 4-6 (vanilla 5-7)
                buildAcacia(trunk, leaves, bx, by, bz, h, rng);
                break;
            case DARK_OAK:
                h = 6 + rng.nextInt(3);        // 6-8 (vanilla 6-8)
                buildDarkOak(trunk, leaves, bx, by, bz, h, rng);
                break;
            case CHERRY:
                h = 6 + rng.nextInt(3);        // 6-8 (vanilla 7-13, 축소)
                buildOak(trunk, leaves, bx, by, bz, h, rng); // 서버가 cherry 를 oak 형태로 처리
                break;
            case BAMBOO:
                h = 8 + rng.nextInt(7);        // 8-14 (기존 서버 동일)
                buildBamboo(trunk, bx, by, bz, h);
                break;
            case OAK:
            default:
                h = 4 + rng.nextInt(3);        // 4-6 (vanilla 4-6)
                buildOak(trunk, leaves, bx, by, bz, h, rng);
                break;
        }
        return new Shape(trunk, leaves, h);
    }

    // ── 타입별 알고리즘 ──────────────────────────────────────────
    //
    // 각 메서드는 기존 WorldEditCommands.place*Tree 알고리즘을 기반으로 하되,
    // RNG 를 받아 자연스러운 변형을 추가한다:
    //   - 캐노피 코너 잎 15~25% 확률로 스킵 → 자연스러운 실루엣
    //   - 원형 대칭이 아닌 살짝 비뚤어진 형태
    // 시드가 고정이므로 매번 같은 결과를 낸다.

    /** Oak: 4-layer rounded canopy with jitter. */
    private static void buildOak(List<int[]> trunk, List<int[]> leaves,
                                 int bx, int by, int bz, int h, Random rng) {
        for (int y = 0; y < h; y++) trunk.add(new int[]{bx, by + y, bz});
        int top = by + h;
        int[][] layers = {{2, 0}, {2, 1}, {1, 2}, {0, 2}};
        for (int[] ld : layers) {
            int r = ld[0], dy = ld[1];
            int rSq = r * r;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int distSq = dx * dx + dz * dz;
                    if (distSq > rSq + 1) continue;
                    // 코너 지터: 최외곽 코너(4개) 는 25% 확률로 스킵
                    if (distSq >= rSq && r > 0 && rng.nextInt(4) == 0) continue;
                    leaves.add(new int[]{bx + dx, top + dy - 1, bz + dz});
                }
            }
        }
    }

    /** Birch / thin: narrow canopy with jitter. */
    private static void buildThin(List<int[]> trunk, List<int[]> leaves,
                                  int bx, int by, int bz, int h, int canopyR, Random rng) {
        for (int y = 0; y < h; y++) trunk.add(new int[]{bx, by + y, bz});
        int top = by + h;
        for (int dy = -1; dy <= 1; dy++) {
            int r = (dy == 0) ? canopyR : Math.max(1, canopyR - 1);
            int rSq = r * r;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int distSq = dx * dx + dz * dz;
                    if (distSq > rSq + 1) continue;
                    if (distSq >= rSq && r > 0 && rng.nextInt(5) == 0) continue;
                    leaves.add(new int[]{bx + dx, top + dy, bz + dz});
                }
            }
        }
    }

    /** Spruce: conical layered canopy — layer 개수를 h 비례로 (기존 고정 7 → 가변). */
    private static void buildSpruce(List<int[]> trunk, List<int[]> leaves,
                                    int bx, int by, int bz, int h, Random rng) {
        for (int y = 0; y < h; y++) trunk.add(new int[]{bx, by + y, bz});
        int top = by + h;
        // 층 수: h 의 약 70% (예: h=9 → 6층)
        int layerCount = Math.max(4, (h * 7) / 10);
        for (int i = 0; i < layerCount && i <= h; i++) {
            // 위→아래로 반경 증가, 중간에 좁아지는 살짝 웨이브 패턴
            int r;
            if (i == 0) r = 0;
            else if (i == 1) r = 1;
            else if (i == layerCount - 1) r = Math.min(3, 1 + i / 2);
            else r = 2 + ((i % 3 == 0) ? 1 : 0); // wave: r=3,2,2,3,2,2...
            int ly = top - i;
            int rSq = r * r;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int distSq = dx * dx + dz * dz;
                    if (distSq > rSq + 1) continue;
                    if (distSq >= rSq && r > 0 && rng.nextInt(5) == 0) continue;
                    leaves.add(new int[]{bx + dx, ly, bz + dz});
                }
            }
        }
    }

    /** Jungle: 2×2 trunk, ellipsoid canopy with jitter. */
    private static void buildJungle(List<int[]> trunk, List<int[]> leaves,
                                    int bx, int by, int bz, int h, Random rng) {
        for (int y = 0; y < h; y++) {
            trunk.add(new int[]{bx, by + y, bz});
            trunk.add(new int[]{bx + 1, by + y, bz});
            trunk.add(new int[]{bx, by + y, bz + 1});
            trunk.add(new int[]{bx + 1, by + y, bz + 1});
        }
        int top = by + h;
        int r = 4;
        int thresh = r * r * 2;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    int d = dx * dx + (dy * 2) * (dy * 2) + dz * dz;
                    if (d > thresh) continue;
                    if (d >= thresh - 4 && rng.nextInt(4) == 0) continue; // 외곽 25% 지터
                    leaves.add(new int[]{bx + dx, top + dy, bz + dz});
                }
            }
        }
    }

    /** Acacia: forked trunk (2-4 randomly), flat canopy per fork. */
    private static void buildAcacia(List<int[]> trunk, List<int[]> leaves,
                                    int bx, int by, int bz, int h, Random rng) {
        for (int y = 0; y < h - 1; y++) trunk.add(new int[]{bx, by + y, bz});
        int fy = by + h - 1;
        int[][] allForks = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        // 2-4 개 fork 를 랜덤 선택
        int forkCount = 2 + rng.nextInt(3);
        boolean[] used = new boolean[4];
        int placed = 0;
        while (placed < forkCount) {
            int idx = rng.nextInt(4);
            if (used[idx]) continue;
            used[idx] = true;
            placed++;
            int[] fArr = allForks[idx];
            trunk.add(new int[]{bx + fArr[0], fy, bz + fArr[1]});
            trunk.add(new int[]{bx + fArr[0], fy + 1, bz + fArr[1]});
            int cx2 = bx + fArr[0] * 2, cz2 = bz + fArr[1] * 2;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    // 캐노피 코너 지터
                    if (Math.abs(dx) == 1 && Math.abs(dz) == 1 && rng.nextInt(3) == 0) continue;
                    leaves.add(new int[]{cx2 + dx, fy + 2, cz2 + dz});
                }
            }
        }
    }

    /** Dark oak: 2×2 trunk, diamond flat canopy with jitter. */
    private static void buildDarkOak(List<int[]> trunk, List<int[]> leaves,
                                     int bx, int by, int bz, int h, Random rng) {
        for (int y = 0; y < h; y++) {
            trunk.add(new int[]{bx, by + y, bz});
            trunk.add(new int[]{bx + 1, by + y, bz});
            trunk.add(new int[]{bx, by + y, bz + 1});
            trunk.add(new int[]{bx + 1, by + y, bz + 1});
        }
        int top = by + h;
        for (int dx = -3; dx <= 4; dx++) {
            for (int dz = -3; dz <= 4; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    int md = Math.abs(dx) + Math.abs(dz);
                    if (md > 5) continue;
                    if (md == 5 && rng.nextInt(3) == 0) continue; // 다이아몬드 외곽 33% 지터
                    leaves.add(new int[]{bx + dx, top + dy, bz + dz});
                }
            }
        }
    }

    /** Bamboo: 단일 세로 기둥. */
    private static void buildBamboo(List<int[]> trunk, int bx, int by, int bz, int h) {
        for (int y = 0; y < h; y++) trunk.add(new int[]{bx, by + y, bz});
    }
}

