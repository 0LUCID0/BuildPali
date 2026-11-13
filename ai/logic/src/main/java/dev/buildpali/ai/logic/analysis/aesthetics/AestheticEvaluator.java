package dev.buildpali.ai.logic.analysis.aesthetics;

import dev.buildpali.ai.logic.analysis.BlockVariantDeriver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;

/**
 * 복셀 데이터만으로 건축물의 미적 품질을 정량 측정하는 평가기.
 * <p>
 * 하드코딩 0 원칙: 특정 양식·재질·형태를 정답으로 가정하지 않습니다. 외벽 깊이감, 개구부 비율과 리듬,
 * 실루엣, 상부 마감, 재질 계열 구성, 수직 위계, 블록 단위 디테일 밀도를 측정하고,
 * {@link AestheticCriteria}의 허용 구간과 비교해 "무엇이 부족/과잉인지"만 보고합니다.
 * 수정 방법(어떤 블록을 쓸지)은 LLM이 결정합니다.
 * </p>
 */
public final class AestheticEvaluator {

    /** 평가에 필요한 최소 블록 수. */
    public static final int MIN_BLOCKS = 8;

    /**
     * 지배 벽면보다 이 깊이를 초과해 들어간 첫 충돌은 "벽의 후퇴"가 아니라 관통 개구부(뒤쪽 벽이 보이는 구멍)로 간주합니다.
     */
    public static final int MAX_RECESS_DEPTH = 2;

    /** 기단/상부 밴드로 볼 높이 비율. */
    public static final double BAND_FRACTION = 0.2;

    /** 재질 계열로 집계할 최소 점유율 (단발성 소품 노이즈 제외). */
    public static final double MIN_FAMILY_SHARE = 0.01;

    private enum Face { NORTH, SOUTH, WEST, EAST }

    private static final class FaceStats {
        final Face face;
        int silhouetteCells;
        int openingCells;
        int wallCells;
        int nonModalWallCells;
        double profileVariation = -1;
        double rhythmCv = -1;

        FaceStats(Face face) { this.face = face; }

        String label() { return face.name().toLowerCase(Locale.ROOT) + " facade"; }
    }

    public AestheticReport evaluate(Map<String, String> voxels) {
        return evaluate(voxels, AestheticCriteria.defaults());
    }

    public AestheticReport evaluate(Map<String, String> voxels, AestheticCriteria criteria) {
        AestheticCriteria c = criteria != null ? criteria : AestheticCriteria.defaults();
        Map<Long, String> grid = new HashMap<Long, String>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        if (voxels != null) {
            for (Map.Entry<String, String> e : voxels.entrySet()) {
                String id = e.getValue();
                if (id == null || "air".equals(BlockVariantDeriver.path(id))) continue;
                String[] p = e.getKey().split(",");
                if (p.length != 3) continue;
                int x, y, z;
                try {
                    x = Integer.parseInt(p[0].trim());
                    y = Integer.parseInt(p[1].trim());
                    z = Integer.parseInt(p[2].trim());
                } catch (NumberFormatException ex) {
                    continue;
                }
                grid.put(pack(x, y, z), id);
                minX = Math.min(minX, x); minY = Math.min(minY, y); minZ = Math.min(minZ, z);
                maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); maxZ = Math.max(maxZ, z);
            }
        }

        int count = grid.size();
        if (count < MIN_BLOCKS) {
            return AestheticReport.notEvaluable("Only " + count + " blocks; at least " + MIN_BLOCKS + " required.", c.targetScore(), count);
        }
        int sx = maxX - minX + 1, sy = maxY - minY + 1, sz = maxZ - minZ + 1;
        if (sy < 2 || (sx < 2 && sz < 2)) {
            return AestheticReport.notEvaluable("Structure is too flat or thin for facade analysis.", c.targetScore(), count);
        }

        int[] b = {minX, minY, minZ, maxX, maxY, maxZ};
        List<FaceStats> faces = new ArrayList<FaceStats>();
        for (Face f : Face.values()) {
            faces.add(scanFace(grid, b, f));
        }

        Map<AestheticMetric, AestheticReport.MetricResult> results = new EnumMap<AestheticMetric, AestheticReport.MetricResult>(AestheticMetric.class);

        // 1. Facade depth
        measureAcrossFaces(results, c, AestheticMetric.FACADE_DEPTH, faces, new FaceValue() {
            public double value(FaceStats s) {
                return s.wallCells > 0 ? (double) s.nonModalWallCells / s.wallCells : -1;
            }
        });

        // 2. Opening ratio
        measureAcrossFaces(results, c, AestheticMetric.OPENING_RATIO, faces, new FaceValue() {
            public double value(FaceStats s) {
                return s.silhouetteCells > 0 ? (double) s.openingCells / s.silhouetteCells : -1;
            }
        });

        // 3. Opening rhythm
        measureAcrossFaces(results, c, AestheticMetric.OPENING_RHYTHM, faces, new FaceValue() {
            public double value(FaceStats s) { return s.rhythmCv; }
        });

        // 4. Silhouette
        measureAcrossFaces(results, c, AestheticMetric.SILHOUETTE, faces, new FaceValue() {
            public double value(FaceStats s) { return s.profileVariation; }
        });

        // 5. Crown taper
        if (sy >= 3) {
            Map<Integer, Set<Long>> layerCols = new HashMap<Integer, Set<Long>>();
            for (Long key : grid.keySet()) {
                int[] xyz = unpack(key);
                Set<Long> cols = layerCols.get(xyz[1]);
                if (cols == null) { cols = new HashSet<Long>(); layerCols.put(xyz[1], cols); }
                cols.add(pack(xyz[0], 0, xyz[2]));
            }
            int maxArea = 0;
            for (Set<Long> s : layerCols.values()) maxArea = Math.max(maxArea, s.size());
            int band = Math.max(1, (int) Math.ceil(sy * BAND_FRACTION));
            double topSum = 0;
            for (int y = maxY - band + 1; y <= maxY; y++) {
                Set<Long> s = layerCols.get(y);
                topSum += s != null ? s.size() : 0;
            }
            double taper = maxArea > 0 ? (topSum / band) / maxArea : 0;
            record(results, c, AestheticMetric.CROWN_TAPER, taper, "top " + band + " layers");
        }

        // 6/7. Material families & dominant share
        Map<String, Integer> familyCounts = new HashMap<String, Integer>();
        int materialTotal = 0;
        int shaped = 0;
        for (String id : grid.values()) {
            if (BlockVariantDeriver.isShapedVariant(id)) shaped++;
            if (isOpening(id)) continue;
            String stem = BlockVariantDeriver.materialStem(id);
            Integer n = familyCounts.get(stem);
            familyCounts.put(stem, n == null ? 1 : n + 1);
            materialTotal++;
        }
        if (materialTotal > 0) {
            int families = 0;
            int dominant = 0;
            String dominantStem = "";
            for (Map.Entry<String, Integer> e : familyCounts.entrySet()) {
                if ((double) e.getValue() / materialTotal >= MIN_FAMILY_SHARE) families++;
                if (e.getValue() > dominant) { dominant = e.getValue(); dominantStem = e.getKey(); }
            }
            record(results, c, AestheticMetric.MATERIAL_FAMILIES, families, "");
            record(results, c, AestheticMetric.DOMINANT_SHARE, (double) dominant / materialTotal, "family '" + dominantStem + "'");
        }

        // 8. Vertical hierarchy
        if (sy >= 5) {
            int band = Math.max(1, (int) Math.ceil(sy * BAND_FRACTION));
            Map<String, Integer> base = new HashMap<String, Integer>();
            Map<String, Integer> body = new HashMap<String, Integer>();
            Map<String, Integer> crown = new HashMap<String, Integer>();
            for (Map.Entry<Long, String> e : grid.entrySet()) {
                if (isOpening(e.getValue())) continue;
                int y = unpack(e.getKey())[1];
                Map<String, Integer> target = y < minY + band ? base : (y > maxY - band ? crown : body);
                String stem = BlockVariantDeriver.materialStem(e.getValue());
                Integer n = target.get(stem);
                target.put(stem, n == null ? 1 : n + 1);
            }
            if (!body.isEmpty() && (!base.isEmpty() || !crown.isEmpty())) {
                double sum = 0;
                int parts = 0;
                if (!base.isEmpty()) { sum += 1.0 - cosine(base, body); parts++; }
                if (!crown.isEmpty()) { sum += 1.0 - cosine(crown, body); parts++; }
                record(results, c, AestheticMetric.VERTICAL_HIERARCHY, sum / parts, "base/crown vs body");
            }
        }

        // 9. Detail density
        record(results, c, AestheticMetric.DETAIL_DENSITY, (double) shaped / count, "");

        // Overall & issues
        double weighted = 0, weightSum = 0;
        List<AestheticReport.Issue> issues = new ArrayList<AestheticReport.Issue>();
        for (AestheticReport.MetricResult r : results.values()) {
            double w = c.weight(r.metric());
            weighted += w * r.score();
            weightSum += w;
            if (r.score() < 100) {
                String hint = r.isBelowBand() ? r.metric().hintWhenLow() : r.metric().hintWhenHigh();
                if (hint != null && !hint.isEmpty()) {
                    issues.add(new AestheticReport.Issue(r.metric(), r.value(), r.where(), hint, r.score()));
                }
            }
        }
        Collections.sort(issues, new Comparator<AestheticReport.Issue>() {
            public int compare(AestheticReport.Issue a, AestheticReport.Issue b2) {
                return Integer.compare(a.score(), b2.score());
            }
        });
        int overall = weightSum > 0 ? (int) Math.round(weighted / weightSum) : 0;
        return new AestheticReport(true, overall, c.targetScore(), count, new int[]{sx, sy, sz}, results, issues, "");
    }

    // ------------------------------------------------------------------
    // Facade scanning
    // ------------------------------------------------------------------

    private FaceStats scanFace(Map<Long, String> grid, int[] b, Face face) {
        FaceStats stats = new FaceStats(face);
        int minX = b[0], minY = b[1], minZ = b[2], maxX = b[3], maxY = b[4], maxZ = b[5];
        boolean alongX = face == Face.NORTH || face == Face.SOUTH;
        int uMin = alongX ? minX : minZ;
        int uMax = alongX ? maxX : maxZ;
        int depthMax = alongX ? (maxZ - minZ + 1) : (maxX - minX + 1);
        int cols = uMax - uMin + 1;
        int rows = maxY - minY + 1;

        int[][] depth = new int[cols][rows];
        String[][] hit = new String[cols][rows];
        Map<Integer, Integer> depthHistogram = new HashMap<Integer, Integer>();

        for (int ui = 0; ui < cols; ui++) {
            int u = uMin + ui;
            for (int vi = 0; vi < rows; vi++) {
                int y = minY + vi;
                depth[ui][vi] = -1;
                for (int d = 0; d < depthMax; d++) {
                    int x, z;
                    switch (face) {
                        case NORTH: x = u; z = minZ + d; break;
                        case SOUTH: x = u; z = maxZ - d; break;
                        case WEST: x = minX + d; z = u; break;
                        default: x = maxX - d; z = u; break;
                    }
                    String id = grid.get(pack(x, y, z));
                    if (id != null) {
                        depth[ui][vi] = d;
                        hit[ui][vi] = id;
                        if (!isOpening(id)) {
                            Integer n = depthHistogram.get(d);
                            depthHistogram.put(d, n == null ? 1 : n + 1);
                        }
                        break;
                    }
                }
            }
        }

        int modal = -1, modalCount = 0;
        for (Map.Entry<Integer, Integer> e : depthHistogram.entrySet()) {
            if (e.getValue() > modalCount || (e.getValue() == modalCount && e.getKey() < modal)) {
                modal = e.getKey();
                modalCount = e.getValue();
            }
        }

        boolean[] openingColumn = new boolean[cols];
        int[] top = new int[cols];
        for (int ui = 0; ui < cols; ui++) {
            top[ui] = -1;
            for (int vi = 0; vi < rows; vi++) {
                if (depth[ui][vi] < 0) continue;
                stats.silhouetteCells++;
                top[ui] = vi;
                boolean throughVoid = modal >= 0 && depth[ui][vi] > modal + MAX_RECESS_DEPTH;
                if (isOpening(hit[ui][vi]) || throughVoid) {
                    stats.openingCells++;
                    openingColumn[ui] = true;
                } else {
                    stats.wallCells++;
                    if (depth[ui][vi] != modal) stats.nonModalWallCells++;
                }
            }
        }

        // Roofline profile variation
        int pairs = 0, changes = 0;
        for (int ui = 1; ui < cols; ui++) {
            if (top[ui] < 0 || top[ui - 1] < 0) continue;
            pairs++;
            if (top[ui] != top[ui - 1]) changes++;
        }
        if (pairs >= 2) stats.profileVariation = (double) changes / pairs;

        // Opening rhythm (spacing regularity of opening column runs)
        List<Integer> starts = new ArrayList<Integer>();
        for (int ui = 0; ui < cols; ui++) {
            if (openingColumn[ui] && (ui == 0 || !openingColumn[ui - 1])) starts.add(ui);
        }
        if (starts.size() >= 3) {
            double mean = 0;
            int gaps = starts.size() - 1;
            for (int i = 1; i < starts.size(); i++) mean += starts.get(i) - starts.get(i - 1);
            mean /= gaps;
            double var = 0;
            for (int i = 1; i < starts.size(); i++) {
                double g = starts.get(i) - starts.get(i - 1) - mean;
                var += g * g;
            }
            stats.rhythmCv = mean > 0 ? Math.sqrt(var / gaps) / mean : 0;
        }
        return stats;
    }

    private interface FaceValue {
        double value(FaceStats s);
    }

    private void measureAcrossFaces(Map<AestheticMetric, AestheticReport.MetricResult> results, AestheticCriteria c,
                                    AestheticMetric metric, List<FaceStats> faces, FaceValue fn) {
        if (c.isIgnored(metric)) return;
        double sum = 0;
        int n = 0;
        int worstScore = Integer.MAX_VALUE;
        String worstWhere = "";
        for (FaceStats s : faces) {
            double v = fn.value(s);
            if (v < 0) continue;
            sum += v;
            n++;
            int sc = bandScore(v, c.low(metric), c.high(metric));
            if (sc < worstScore) {
                worstScore = sc;
                worstWhere = s.label();
            }
        }
        if (n == 0) return;
        double avg = sum / n;
        int score = bandScore(avg, c.low(metric), c.high(metric));
        results.put(metric, new AestheticReport.MetricResult(metric, avg, c.low(metric), c.high(metric), score,
                score < 100 || worstScore < 100 ? worstWhere : ""));
    }

    private void record(Map<AestheticMetric, AestheticReport.MetricResult> results, AestheticCriteria c,
                        AestheticMetric metric, double value, String where) {
        if (c.isIgnored(metric)) return;
        int score = bandScore(value, c.low(metric), c.high(metric));
        results.put(metric, new AestheticReport.MetricResult(metric, value, c.low(metric), c.high(metric), score, where));
    }

    /** 허용 구간 안이면 100, 벗어나면 거리 비례로 선형 감점. */
    static int bandScore(double v, double low, double high) {
        if (v >= low && v <= high) return 100;
        double s;
        if (v < low) {
            s = low > 0 ? 100.0 * v / low : 0;
        } else {
            double span = high > 0 ? high : 1.0;
            s = 100.0 * Math.max(0.0, 1.0 - (v - high) / span);
        }
        return (int) Math.round(Math.max(0, Math.min(100, s)));
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /** 시야가 통과하는 개구부 블록 (유리, 판유리, 문, 창살) 여부 - 게임 명명 규칙 기반. */
    static boolean isOpening(String blockId) {
        String p = BlockVariantDeriver.path(blockId);
        return p.contains("glass") || p.endsWith("_bars") || (p.endsWith("_door") && !p.endsWith("trapdoor"));
    }

    private static double cosine(Map<String, Integer> a, Map<String, Integer> b) {
        double dot = 0, na = 0, nb = 0;
        for (Map.Entry<String, Integer> e : a.entrySet()) {
            Integer o = b.get(e.getKey());
            if (o != null) dot += (double) e.getValue() * o;
            na += (double) e.getValue() * e.getValue();
        }
        for (Integer v : b.values()) nb += (double) v * v;
        if (na == 0 || nb == 0) return 0;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private static long pack(int x, int y, int z) {
        return (((long) x & 0x1FFFFFL) << 42) | (((long) y & 0x1FFFFFL) << 21) | ((long) z & 0x1FFFFFL);
    }

    private static int[] unpack(long key) {
        int x = (int) ((key >> 42) & 0x1FFFFFL);
        int y = (int) ((key >> 21) & 0x1FFFFFL);
        int z = (int) (key & 0x1FFFFFL);
        if (x >= 0x100000) x -= 0x200000;
        if (y >= 0x100000) y -= 0x200000;
        if (z >= 0x100000) z -= 0x200000;
        return new int[]{x, y, z};
    }
}
