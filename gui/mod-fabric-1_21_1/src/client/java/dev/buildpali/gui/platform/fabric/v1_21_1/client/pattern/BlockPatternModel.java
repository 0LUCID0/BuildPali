package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.text.Text;
import java.util.Arrays;
import java.util.Locale;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.pattern.WorldEditPatterns;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 *  BE(베드락 에디터) 스타일 블록 패턴 데이터 모델.
 *
 * <p>다중 블록 가중치 리스트, 정규화(Normalize), 균등 분배(Equalize),
 * 내장 건축 프리셋 및 WorldEdit 호환 양방향 문자열 파싱/직렬화를 담당한다.</p>
 * <p>Parts: pattern type and per-type settings (gradient, noise, scatter, surface, linear) · weighted entries with
 * locks and share distribution · integer/percent modes, normalise and equalise · pattern string serialise and parse ·
 * change listeners
 */
public class BlockPatternModel {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-gui");

    private static final Pattern PATTERN_TOKEN = Pattern.compile("(?:([0-9]+(?:\\.[0-9]+)?)%)?([a-zA-Z0-9_:#\\[\\]=,]+)");
    private static final Pattern COMMA_PATTERN = Pattern.compile(",");

    public enum PatternType {
        RANDOM("gui.pattern.type.random"),
        GRADIENT("gui.pattern.type.gradient"),
        PERLIN("gui.pattern.type.perlin"),
        SIMPLEX("gui.pattern.type.simplex"),
        VORONOI("gui.pattern.type.voronoi"),
        LINEAR("gui.pattern.type.linear"),
        SCATTER("gui.pattern.type.scatter"),
        SURFACE("gui.pattern.type.surface");

        public final String labelKey;

        PatternType(String labelKey) {
            this.labelKey = labelKey;
        }
    }

    public enum DistributionMode {
        RANDOM_NOISE("gui.pattern.mode.random", "gui.pattern.mode.random.desc"),
        VERTICAL_GRADIENT("gui.pattern.mode.gradient", "gui.pattern.mode.gradient.desc"),
        LAYERED("gui.pattern.mode.layered", "gui.pattern.mode.layered.desc");

        public final String labelKey;
        public final String descKey;

        DistributionMode(String labelKey, String descKey) {
            this.labelKey = labelKey;
            this.descKey = descKey;
        }

        public Text getLabel() {
            return Text.translatable(labelKey);
        }

        public Text getDescription() {
            return Text.translatable(descKey);
        }
    }

    public static class PatternEntry {
        private String blockId;
        private double weight;
        private boolean locked;

        public PatternEntry(String blockId, double weight) {
            this.blockId = normalizeId(blockId);
            this.weight = Math.max(0.0, weight);
            this.locked = false;
        }

        public String getBlockId() {
            return blockId;
        }

        public void setBlockId(String blockId) {
            this.blockId = normalizeId(blockId);
        }

        public double getWeight() {
            return weight;
        }

        public void setWeight(double weight) {
            this.weight = Math.max(0.0, weight);
        }

        public boolean isLocked() {
            return locked;
        }

        public void setLocked(boolean locked) {
            this.locked = locked;
        }

        private static String normalizeId(String id) {
            if (id == null || id.isBlank()) return "stone";
            String trimmed = id.trim();
            return trimmed.startsWith("minecraft:") ? trimmed.substring(10) : trimmed;
        }
    }


    /**
     * How shares are counted: whole numbers ("3 : 1 : 1", any total) or percent (summing to 100, to 0.1). The weights are
     * the same either way to WorldEdit (relative); it changes what the bar writes and how a drag or a typed share moves.
     */
    public static boolean integerMode;

    /** After going to whole numbers: they only approximate the percent shares (no small ratio was close enough). */
    public boolean approx;

    private final List<PatternEntry> entries = new ArrayList<>();
    private DistributionMode distributionMode = DistributionMode.RANDOM_NOISE;
    private final List<Runnable> listeners = new ArrayList<>();

    private PatternType patternType = PatternType.RANDOM;
    private String gradientAxis = "y";
    private boolean gradientDither = false;
    private boolean gradientSmooth = false;
    private double noiseScale = 12.0;
    private double scatterDensity = 0.30;
    private int surfaceDepth = 1;
    private int linearDims = 1;
    private int linearScale = 1;
    private String rawSpecialPattern = null;

    public BlockPatternModel() {
        // 0(단일 블록)에서부터 시작
        entries.add(new PatternEntry("stone", 100.0));
    }

    /** Re-initializes fields that may start null/0 after live SulfurFrame class redefinition. */
    private void ensureDefaults() {
        if (patternType == null) patternType = PatternType.RANDOM;
        if (gradientAxis == null || gradientAxis.isBlank()) gradientAxis = "y";
        if (noiseScale <= 0.0) noiseScale = 12.0;
        if (scatterDensity <= 0.0) scatterDensity = 0.30;
        if (surfaceDepth <= 0) surfaceDepth = 1;
        if (linearDims < 1 || linearDims > 3) linearDims = 1;
        if (linearScale <= 0) linearScale = 1;
    }

    public PatternType getPatternType() {
        ensureDefaults();
        return patternType;
    }

    public void setPatternType(PatternType type) {
        ensureDefaults();
        if (type != null && this.patternType != type) {
            this.patternType = type;
            this.rawSpecialPattern = null;
            notifyChanged();
        }
    }

    public boolean isWeightedType() {
        ensureDefaults();
        return patternType != PatternType.GRADIENT && patternType != PatternType.LINEAR;
    }

    public String getGradientAxis() {
        ensureDefaults();
        return gradientAxis;
    }

    public void setGradientAxis(String axis) {
        ensureDefaults();
        String norm = switch (axis == null ? "" : axis.trim().toLowerCase(Locale.ROOT)) {
            case "-y", "x", "z", "radial" -> axis.trim().toLowerCase(Locale.ROOT);
            default -> "y";
        };
        if (!norm.equals(this.gradientAxis)) {
            this.gradientAxis = norm;
            notifyChanged();
        }
    }

    public boolean isGradientDither() {
        ensureDefaults();
        return gradientDither;
    }

    public void setGradientDither(boolean dither) {
        ensureDefaults();
        if (this.gradientDither != dither) {
            this.gradientDither = dither;
            notifyChanged();
        }
    }

    public boolean isGradientSmooth() {
        ensureDefaults();
        return gradientSmooth;
    }

    public void setGradientSmooth(boolean smooth) {
        ensureDefaults();
        if (this.gradientSmooth != smooth) {
            this.gradientSmooth = smooth;
            notifyChanged();
        }
    }

    public double getNoiseScale() {
        ensureDefaults();
        return noiseScale;
    }

    public void setNoiseScale(double scale) {
        ensureDefaults();
        double clamped = Math.max(1.0, Math.min(64.0, scale));
        if (Math.abs(this.noiseScale - clamped) > 1e-6) {
            this.noiseScale = clamped;
            notifyChanged();
        }
    }

    public double getScatterDensity() {
        ensureDefaults();
        return scatterDensity;
    }

    public void setScatterDensity(double density) {
        ensureDefaults();
        double clamped = Math.max(0.05, Math.min(1.0, density));
        if (Math.abs(this.scatterDensity - clamped) > 1e-6) {
            this.scatterDensity = clamped;
            notifyChanged();
        }
    }

    public int getSurfaceDepth() {
        ensureDefaults();
        return surfaceDepth;
    }

    public void setSurfaceDepth(int depth) {
        ensureDefaults();
        int clamped = Math.max(1, Math.min(16, depth));
        if (this.surfaceDepth != clamped) {
            this.surfaceDepth = clamped;
            notifyChanged();
        }
    }

    public int getLinearDims() {
        ensureDefaults();
        return linearDims;
    }

    public void setLinearDims(int dims) {
        ensureDefaults();
        int clamped = Math.max(1, Math.min(3, dims));
        if (this.linearDims != clamped) {
            this.linearDims = clamped;
            notifyChanged();
        }
    }

    public int getLinearScale() {
        ensureDefaults();
        return linearScale;
    }

    public void setLinearScale(int scale) {
        ensureDefaults();
        int clamped = Math.max(1, Math.min(16, scale));
        if (this.linearScale != clamped) {
            this.linearScale = clamped;
            notifyChanged();
        }
    }

    public String getRawSpecialPattern() {
        ensureDefaults();
        return rawSpecialPattern;
    }

    public void setSpecialPattern(String token) {
        ensureDefaults();
        if (token == null || token.isBlank()) return;
        this.rawSpecialPattern = WorldEditPatterns.migrate(token.trim());
        this.patternType = PatternType.RANDOM;
        this.entries.clear();
        this.entries.add(new PatternEntry(this.rawSpecialPattern, integerMode ? 1 : 100.0));
        notifyChanged();
    }

    public void setSingleBlock(String blockId) {
        ensureDefaults();
        this.rawSpecialPattern = null;
        this.patternType = PatternType.RANDOM;
        this.entries.clear();
        this.entries.add(new PatternEntry(blockId, integerMode ? 1 : 100.0));
        notifyChanged();
    }

    public void replaceEntry(int index, String blockId) {
        ensureDefaults();
        if (index < 0 || index >= entries.size()) return;
        this.rawSpecialPattern = null;
        entries.get(index).setBlockId(blockId);
        notifyChanged();
    }

    public void moveEntry(int from, int to) {
        ensureDefaults();
        if (from < 0 || from >= entries.size() || to < 0 || to >= entries.size() || from == to) return;
        PatternEntry e = entries.remove(from);
        entries.add(to, e);
        notifyChanged();
    }

    public List<PatternEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public void addEntry(String blockId, double weight) {
        ensureDefaults();
        if (rawSpecialPattern != null && entries.size() == 1 && entries.get(0).getBlockId().equals(rawSpecialPattern)) {
            entries.clear();
        }
        rawSpecialPattern = null;
        entries.add(new PatternEntry(blockId, weight));
        notifyChanged();
    }

    public void removeEntry(int index) {
        ensureDefaults();
        if (index >= 0 && index < entries.size() && entries.size() > 1) {
            rawSpecialPattern = null;
            entries.remove(index);
            if (!integerMode) {
                int totalTenths = (int) Math.round((100.0 - lockedSum(-1)) * 10.0);
                if (areUnlockedEssentiallyEqual()) {
                    distributeEvenly(totalTenths);
                } else {
                    distributeLargestRemainder(totalTenths);
                }
            }
            notifyChanged();
        }
    }

    private double lockedSum(int except) {
        double sum = 0;
        for (int i = 0; i < entries.size(); i++) if (i != except && entries.get(i).isLocked()) sum += entries.get(i).getWeight();
        return sum;
    }

    private boolean areUnlockedEssentiallyEqual() {
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        int count = 0;
        for (PatternEntry e : entries) {
            if (!e.isLocked()) {
                min = Math.min(min, e.getWeight());
                max = Math.max(max, e.getWeight());
                count++;
            }
        }
        return count <= 1 || (max - min) <= 0.15;
    }

    private void distributeEvenly(int totalTenths) {
        int n = countUnlocked();
        if (n <= 0) return;
        int base = totalTenths / n;
        int rem = totalTenths % n;
        int idx = 0;
        for (PatternEntry e : entries) {
            if (e.isLocked()) continue;
            int tenths = base + (idx < rem ? 1 : 0);
            e.setWeight(tenths / 10.0);
            idx++;
        }
    }

    private void distributeLargestRemainder(int targetTenths) {
        List<PatternEntry> unlocked = new ArrayList<>();
        double currentSum = 0;
        for (PatternEntry e : entries) {
            if (!e.isLocked()) {
                unlocked.add(e);
                currentSum += e.getWeight();
            }
        }
        if (unlocked.isEmpty()) return;
        if (currentSum <= 1e-6) {
            distributeEvenly(targetTenths);
            return;
        }

        int n = unlocked.size();
        int[] allocated = new int[n];
        double[] remainders = new double[n];
        Integer[] order = new Integer[n];
        int sumAllocated = 0;

        for (int i = 0; i < n; i++) {
            order[i] = i;
            double exact = (unlocked.get(i).getWeight() / currentSum) * targetTenths;
            allocated[i] = Math.max(1, (int) exact);
            remainders[i] = exact - allocated[i];
            sumAllocated += allocated[i];
        }

        int deficit = targetTenths - sumAllocated;
        if (deficit > 0) {
            Arrays.sort(order, (a, b) -> Double.compare(remainders[b], remainders[a]));
            for (int i = 0; i < deficit && i < n; i++) {
                allocated[order[i]]++;
            }
        } else if (deficit < 0) {
            Arrays.sort(order, (a, b) -> Double.compare(remainders[a], remainders[b]));
            for (int i = 0; i < -deficit && i < n; i++) {
                if (allocated[order[i]] > 1) {
                    allocated[order[i]]--;
                }
            }
        }

        for (int i = 0; i < n; i++) {
            unlocked.get(i).setWeight(allocated[i] / 10.0);
        }
    }

    /**
     * Adds {@code blockId} with a fair share: one unit counting whole numbers; in percent an equal part (1/n), taken from
     * the unlocked others by their shares.
     */
    public void addShare(String blockId) {
        ensureDefaults();
        if (rawSpecialPattern != null && entries.size() == 1 && entries.get(0).getBlockId().equals(rawSpecialPattern)) {
            rawSpecialPattern = null;
            entries.clear();
            entries.add(new PatternEntry(blockId, integerMode ? 1 : 100.0));
            notifyChanged();
            return;
        }
        rawSpecialPattern = null;
        if (integerMode) {
            entries.add(new PatternEntry(blockId, 1));
            notifyChanged();
            return;
        }
        int totalTenths = (int) Math.round((100.0 - lockedSum(-1)) * 10.0);
        boolean wasEqual = areUnlockedEssentiallyEqual();
        PatternEntry newEntry = new PatternEntry(blockId, 0.1);
        entries.add(newEntry);
        int n = countUnlocked();
        if (wasEqual) {
            distributeEvenly(totalTenths);
        } else {
            int shareTenths = Math.max(1, Math.min(totalTenths - (n - 1), totalTenths / n));
            newEntry.setWeight(shareTenths / 10.0);
            int remainingTenths = totalTenths - shareTenths;
            List<PatternEntry> prevUnlocked = new ArrayList<>();
            double prevSum = 0;
            for (int i = 0; i < entries.size() - 1; i++) {
                PatternEntry e = entries.get(i);
                if (!e.isLocked()) {
                    prevUnlocked.add(e);
                    prevSum += e.getWeight();
                }
            }
            if (!prevUnlocked.isEmpty() && prevSum > 1e-6) {
                int pN = prevUnlocked.size();
                int[] allocated = new int[pN];
                double[] remainders = new double[pN];
                Integer[] order = new Integer[pN];
                int sumAlloc = 0;
                for (int i = 0; i < pN; i++) {
                    order[i] = i;
                    double exact = (prevUnlocked.get(i).getWeight() / prevSum) * remainingTenths;
                    allocated[i] = Math.max(1, (int) exact);
                    remainders[i] = exact - allocated[i];
                    sumAlloc += allocated[i];
                }
                int deficit = remainingTenths - sumAlloc;
                if (deficit > 0) {
                    Arrays.sort(order, (a, b) -> Double.compare(remainders[b], remainders[a]));
                    for (int i = 0; i < deficit && i < pN; i++) allocated[order[i]]++;
                } else if (deficit < 0) {
                    Arrays.sort(order, (a, b) -> Double.compare(remainders[a], remainders[b]));
                    for (int i = 0; i < -deficit && i < pN; i++) {
                        if (allocated[order[i]] > 1) allocated[order[i]]--;
                    }
                }
                for (int i = 0; i < pN; i++) {
                    prevUnlocked.get(i).setWeight(allocated[i] / 10.0);
                }
            }
        }
        notifyChanged();
    }

    private int countUnlocked() {
        int n = 0;
        for (PatternEntry e : entries) if (!e.isLocked()) n++;
        return n;
    }

    /**
     * Entry {@code index}'s share set to {@code value}: whole units, or percent with the unlocked others taking up the
     * rest by their shares (so the bar stays 100%).
     */
    public void setShare(int index, double value) {
        ensureDefaults();
        if (index < 0 || index >= entries.size()) return;
        rawSpecialPattern = null;
        PatternEntry target = entries.get(index);
        if (integerMode) {
            target.setWeight(Math.max(1, Math.round(value)));
            notifyChanged();
            return;
        }
        double locked = lockedSum(index);
        double v = Math.max(0.1, Math.min(100.0 - locked - 0.1 * (countUnlocked() - (target.isLocked() ? 0 : 1)), value));
        v = Math.round(v * 10.0) / 10.0;
        double others = 0;
        for (int i = 0; i < entries.size(); i++) if (i != index && !entries.get(i).isLocked()) others += entries.get(i).getWeight();
        double rest = 100.0 - locked - v;
        for (int i = 0; i < entries.size(); i++) {
            if (i == index || entries.get(i).isLocked()) continue;
            double w = others > 0 ? entries.get(i).getWeight() / others * rest : rest / Math.max(1, countUnlocked() - 1);
            entries.get(i).setWeight(Math.max(0.1, Math.round(w * 10.0) / 10.0));
        }
        target.setWeight(v);
        fixTotal(index);
        notifyChanged();
    }

    /** Puts the rounding left over on the last unlocked entry other than {@code keep}, so percent shares sum to 100. */
    private void fixTotal(int keep) {
        double diff = Math.round((100.0 - getTotalWeight()) * 10.0) / 10.0;
        if (Math.abs(diff) < 0.05) return;
        for (int i = entries.size() - 1; i >= 0; i--) {
            PatternEntry e = entries.get(i);
            if (i == keep || e.isLocked()) continue;
            if (e.getWeight() + diff >= 0.1) {
                e.setWeight(Math.round((e.getWeight() + diff) * 10.0) / 10.0);
                return;
            }
        }
    }

    /** Counts in whole numbers: the smallest ratio within half a percent of every share ("33.3/33.3/33.4" -> 1:1:1). */
    public void toIntegerMode() {
        integerMode = true;
        double total = getTotalWeight();
        if (entries.isEmpty() || total <= 0) return;
        int bestN = 100;
        double bestErr = Double.MAX_VALUE;
        long[] best = null;
        for (int n = 1; n <= 100; n++) {
            long[] w = new long[entries.size()];
            long sum = 0;
            for (int i = 0; i < w.length; i++) {
                double share = entries.get(i).getWeight() / total;
                w[i] = share > 0 ? Math.max(1, Math.round(share * n)) : 0;
                sum += w[i];
            }
            if (sum == 0) continue;
            double err = 0;
            for (int i = 0; i < w.length; i++) err = Math.max(err, Math.abs((double) w[i] / sum - entries.get(i).getWeight() / total) * 100);
            if (err < bestErr - 1e-9) {
                bestErr = err;
                best = w;
                bestN = n;
            }
            if (err < 0.5) break;
        }
        if (best != null) for (int i = 0; i < best.length; i++) entries.get(i).setWeight(best[i]);
        approx = bestErr >= 0.05;
        notifyChanged();
    }

    /** Counts in percent: the shares as percent of 100. */
    public void toPercentMode() {
        integerMode = false;
        approx = false;
        normalize();
    }

    public void clear() {
        ensureDefaults();
        rawSpecialPattern = null;
        patternType = PatternType.RANDOM;
        gradientAxis = "y";
        gradientDither = false;
        gradientSmooth = false;
        entries.clear();
        entries.add(new PatternEntry("stone", 100.0));
        notifyChanged();
    }

    public void setDistributionMode(DistributionMode mode) {
        if (mode != null && this.distributionMode != mode) {
            this.distributionMode = mode;
            notifyChanged();
        }
    }

    public DistributionMode getDistributionMode() {
        return distributionMode;
    }

    public double getTotalWeight() {
        double sum = 0;
        for (PatternEntry e : entries) {
            sum += e.getWeight();
        }
        return sum;
    }

    /**
     * 모든 블록의 가중치 합이 100%가 되도록 비례 정규화한다.
     */
    public void normalize() {
        if (entries.isEmpty()) return;
        if (integerMode) {
            // whole numbers: the same ratio in its smallest terms
            long g = 0;
            for (PatternEntry e : entries) g = gcd(g, Math.round(e.getWeight()));
            if (g > 1) for (PatternEntry e : entries) e.setWeight(Math.round(e.getWeight()) / g);
            notifyChanged();
            return;
        }
        int totalTenths = (int) Math.round((100.0 - lockedSum(-1)) * 10.0);
        if (areUnlockedEssentiallyEqual()) {
            distributeEvenly(totalTenths);
        } else {
            distributeLargestRemainder(totalTenths);
        }
        notifyChanged();
    }

    /**
     * 모든 블록에 100%를 N등분하여 균등하게 분배한다.
     */
    private static long gcd(long a, long b) {
        return b == 0 ? Math.abs(a) : gcd(b, a % b);
    }

    public void equalize() {
        if (entries.isEmpty()) return;
        if (integerMode) {
            for (PatternEntry e : entries) e.setWeight(1);
            notifyChanged();
            return;
        }
        int totalTenths = (int) Math.round((100.0 - lockedSum(-1)) * 10.0);
        distributeEvenly(totalTenths);
        notifyChanged();
    }

    private String serializeWeightedEntries() {
        if (entries.isEmpty()) return "stone";
        if (entries.size() == 1) return entries.get(0).getBlockId();

        StringBuilder sb = new StringBuilder();
        for (PatternEntry e : entries) {
            if (e.getWeight() <= 0.0) continue;
            if (!sb.isEmpty()) sb.append(",");
            double w = e.getWeight();
            if (Math.abs(w - 1.0) < 1e-6) {
                sb.append(e.getBlockId());
            } else {
                String wStr = (Math.abs(w - Math.round(w)) < 0.05 && Math.round(w) > 0)
                    ? Long.toString(Math.round(w))
                    : String.format(Locale.ROOT, "%.1f", w);
                sb.append("weight(").append(wStr).append(',').append(e.getBlockId()).append(')');
            }
        }
        return sb.isEmpty() ? "stone" : sb.toString();
    }

    private String serializePlainBlockList() {
        if (entries.isEmpty()) return "stone";
        StringBuilder sb = new StringBuilder();
        for (PatternEntry e : entries) {
            String id = e.getBlockId();
            if (id == null || id.isBlank()) continue;
            if (!sb.isEmpty()) sb.append(",");
            sb.append(id);
        }
        return sb.isEmpty() ? "stone" : sb.toString();
    }

    private static String fmtDec(double v) {
        String s = String.format(Locale.ROOT, "%.3f", v);
        int dot = s.indexOf('.');
        if (dot < 0) return s;
        int end = s.length();
        while (end > dot + 2 && s.charAt(end - 1) == '0') end--;
        return s.substring(0, end);
    }

    /**
     * Native pattern serialization (single block, weighted list, gradient, noise, linear, scatter, surface layer, special call).
     */
    public String toPatternString() {
        ensureDefaults();
        if (rawSpecialPattern != null && !rawSpecialPattern.isBlank() && entries.size() <= 1) {
            return rawSpecialPattern;
        }
        String weightedList = serializeWeightedEntries();
        String plainList = serializePlainBlockList();
        String wrappedWeighted = entries.size() > 1 ? "(" + weightedList + ")" : weightedList;
        String sizeStr = MaskFunctions.formatNum(noiseScale);
        return switch (patternType) {
            case RANDOM -> weightedList;
            case GRADIENT -> "gradient(" + gradientAxis + "," + plainList
                + (gradientDither ? ",dither=true" : "")
                + (gradientSmooth ? ",curve=smooth" : "") + ")";
            case PERLIN -> "noise(perlin," + weightedList + ",size=" + sizeStr + ")";
            case SIMPLEX -> "noise(simplex," + weightedList + ",size=" + sizeStr + ")";
            case VORONOI -> "noise(voronoi," + weightedList + ",size=" + sizeStr + ")";
            case LINEAR -> linearDims == 2
                ? "linear2d(" + plainList + ",x=" + linearScale + ",z=" + linearScale + ")"
                : linearDims == 3
                    ? "linear3d(" + plainList + ",x=" + linearScale + ",y=" + linearScale + ",z=" + linearScale + ")"
                    : "linear(" + plainList + ")";
            case SCATTER -> "scatter(" + fmtDec(scatterDensity) + "," + wrappedWeighted + ")";
            case SURFACE -> "surfacelayer(" + surfaceDepth + "," + wrappedWeighted + ")";
        };
    }

    /**
     * Parses either BuildPali native pattern syntax or legacy WorldEdit/FAWE pattern strings
     * (migrated automatically via {@link WorldEditPatterns#migrate}) into this model.
     */
    public boolean loadFromPatternString(String str) {
        ensureDefaults();
        if (str == null || str.isBlank()) return false;
        String canonical = WorldEditPatterns.migrate(str.trim());
        String lower = canonical.toLowerCase(Locale.ROOT);

        rawSpecialPattern = null;
        patternType = PatternType.RANDOM;

        if (isAtomicSpecialPattern(canonical, lower)) {
            rawSpecialPattern = canonical;
            entries.clear();
            entries.add(new PatternEntry(canonical, integerMode ? 1 : 100.0));
            notifyChanged();
            return true;
        }

        if (lower.startsWith("gradient(") && canonical.endsWith(")")) {
            List<String> args = splitTopLevelCommas(canonical.substring("gradient(".length(), canonical.length() - 1));
            if (args.size() >= 2) {
                patternType = PatternType.GRADIENT;
                setAxisQuiet(args.get(0));
                gradientDither = false;
                gradientSmooth = false;
                StringBuilder stops = new StringBuilder();
                for (int i = 1; i < args.size(); i++) {
                    String a = args.get(i).trim();
                    String al = a.toLowerCase(Locale.ROOT);
                    if (al.startsWith("dither=")) {
                        String dv = al.substring("dither=".length()).trim();
                        gradientDither = !"false".equals(dv) && !"0".equals(dv);
                    } else if (al.startsWith("curve=")) {
                        gradientSmooth = "smooth".equals(al.substring("curve=".length()).trim());
                    } else if (al.startsWith("from=") || al.startsWith("to=") || al.startsWith("cut=")) {
                        // named range/cut modifiers are ignored by the simple bar model
                    } else {
                        if (!stops.isEmpty()) stops.append(',');
                        stops.append(a);
                    }
                }
                if (!stops.isEmpty()) return loadEntryList(stops.toString());
            }
        }

        if (lower.startsWith("noise(") && canonical.endsWith(")")) {
            List<String> args = splitTopLevelCommas(canonical.substring("noise(".length(), canonical.length() - 1));
            if (args.size() >= 2) {
                String kind = args.get(0).trim().toLowerCase(Locale.ROOT);
                PatternType target = "simplex".equals(kind) ? PatternType.SIMPLEX
                    : "voronoi".equals(kind) ? PatternType.VORONOI : PatternType.PERLIN;
                StringBuilder list = new StringBuilder();
                for (int i = 1; i < args.size(); i++) {
                    String a = args.get(i).trim();
                    String al = a.toLowerCase(Locale.ROOT);
                    if (al.startsWith("size=")) {
                        try {
                            double v = Double.parseDouble(al.substring("size=".length()).trim());
                            if (v > 0 && v < 1.0) v = 1.0 / v;
                            noiseScale = Math.max(1.0, Math.min(64.0, v));
                        } catch (NumberFormatException ignored) {}
                    } else {
                        if (!list.isEmpty()) list.append(',');
                        list.append(a);
                    }
                }
                if (!list.isEmpty()) {
                    patternType = target;
                    return loadEntryList(list.toString());
                }
            }
        }

        if ((lower.startsWith("linear(") || lower.startsWith("linear2d(") || lower.startsWith("linear3d("))
                && canonical.endsWith(")")) {
            int open = canonical.indexOf('(');
            List<String> args = splitTopLevelCommas(canonical.substring(open + 1, canonical.length() - 1));
            if (!args.isEmpty()) {
                patternType = PatternType.LINEAR;
                linearDims = lower.startsWith("linear3d(") ? 3 : lower.startsWith("linear2d(") ? 2 : 1;
                StringBuilder list = new StringBuilder();
                for (String rawArg : args) {
                    String a = rawArg.trim();
                    String al = a.toLowerCase(Locale.ROOT);
                    if (al.startsWith("x=") || al.startsWith("y=") || al.startsWith("z=")) {
                        try {
                            linearScale = Math.max(1, Math.min(16, Integer.parseInt(al.substring(2).trim())));
                        } catch (NumberFormatException ignored) {}
                    } else {
                        if (!list.isEmpty()) list.append(',');
                        list.append(a);
                    }
                }
                if (!list.isEmpty()) return loadEntryList(list.toString());
            }
        }

        if (lower.startsWith("scatter(") && canonical.endsWith(")")) {
            List<String> args = splitTopLevelCommas(canonical.substring("scatter(".length(), canonical.length() - 1));
            if (args.size() == 2) {
                try {
                    scatterDensity = Math.max(0.05, Math.min(1.0, MaskFunctions.num(
                        args.get(0).trim(), MaskFunctions.Quantity.FRACTION, canonical)));
                } catch (RuntimeException ignored) {}
                String inner = stripOuterParens(args.get(1).trim());
                if (!inner.isEmpty()) {
                    patternType = PatternType.SCATTER;
                    return loadEntryList(inner);
                }
            }
        }

        if (lower.startsWith("surfacelayer(") && canonical.endsWith(")")) {
            List<String> args = splitTopLevelCommas(canonical.substring("surfacelayer(".length(), canonical.length() - 1));
            if (args.size() == 2) {
                try {
                    surfaceDepth = Math.max(1, Math.min(16, Integer.parseInt(args.get(0).trim())));
                } catch (NumberFormatException ignored) {}
                String inner = stripOuterParens(args.get(1).trim());
                if (!inner.isEmpty()) {
                    patternType = PatternType.SURFACE;
                    return loadEntryList(inner);
                }
            }
        }

        return loadEntryList(canonical);
    }

    private void setAxisQuiet(String axis) {
        String norm = switch (axis == null ? "" : axis.trim().toLowerCase(Locale.ROOT)) {
            case "-y", "x", "z", "radial" -> axis.trim().toLowerCase(Locale.ROOT);
            case "r" -> "radial";
            default -> "y";
        };
        gradientAxis = norm;
    }

    private static boolean isAtomicSpecialPattern(String trimmed, String lower) {
        if (!splitTopLevelCommas(trimmed).isEmpty() && splitTopLevelCommas(trimmed).size() > 1) return false;
        if (trimmed.startsWith("#") || trimmed.startsWith("$")) return true;
        return lower.equals("existing()") || lower.equals("hand()") || lower.equals("hotbar()")
            || lower.equals("biomesurface()") || lower.equals("darken()") || lower.equals("lighten()")
            || lower.equals("anglecolor()")
            || lower.startsWith("clipboard(") || lower.startsWith("biome(") || lower.startsWith("color(")
            || lower.startsWith("desaturate(") || lower.startsWith("saturate(") || lower.startsWith("averagecolor(")
            || lower.startsWith("if(") || lower.startsWith("offset(") || lower.startsWith("relative(")
            || lower.startsWith("typeswap(") || lower.startsWith("spread(") || lower.startsWith("solidspread(")
            || lower.startsWith("surfacespread(") || lower.startsWith("buffer(") || lower.startsWith("buffer2d(")
            || lower.startsWith("noaxis(") || lower.startsWith("keep(") || lower.startsWith("anystate(");
    }

    private static String stripOuterParens(String s) {
        String cur = s;
        while (cur.length() >= 2 && cur.startsWith("(") && cur.endsWith(")")) {
            int depth = 0;
            boolean wrapped = true;
            for (int i = 0; i < cur.length(); i++) {
                char c = cur.charAt(i);
                if (c == '(' || c == '[') depth++;
                else if (c == ')' || c == ']') {
                    depth--;
                    if (depth == 0 && i < cur.length() - 1) {
                        wrapped = false;
                        break;
                    }
                }
            }
            if (!wrapped || depth != 0) break;
            cur = cur.substring(1, cur.length() - 1).trim();
        }
        return cur;
    }

    private boolean loadEntryList(String spec) {
        List<String> tokens = splitTopLevelCommas(stripOuterParens(spec.trim()));
        List<PatternEntry> parsed = new ArrayList<>();

        for (String rawToken : tokens) {
            String token = rawToken.trim();
            if (token.isEmpty()) continue;
            double weight = 1.0;
            String blockId = token;
            if (token.toLowerCase(Locale.ROOT).startsWith("weight(") && token.endsWith(")")) {
                List<String> wArgs = splitTopLevelCommas(token.substring("weight(".length(), token.length() - 1));
                if (wArgs.size() == 2) {
                    try {
                        weight = MaskFunctions.num(wArgs.get(0).trim(), MaskFunctions.Quantity.FRACTION, token);
                        blockId = stripOuterParens(wArgs.get(1).trim());
                    } catch (RuntimeException ignored) {}
                }
            } else {
                int pct = token.indexOf('%');
                if (pct > 0) {
                    try {
                        weight = Double.parseDouble(token.substring(0, pct).trim());
                        blockId = token.substring(pct + 1).trim();
                    } catch (NumberFormatException ignored) {}
                } else {
                    int colon = findTrailingRatioColon(token);
                    if (colon > 0) {
                        try {
                            double r = Double.parseDouble(token.substring(colon + 1).trim());
                            if (r > 0 && !Double.isNaN(r) && !Double.isInfinite(r)) {
                                weight = r;
                                blockId = token.substring(0, colon).trim();
                            }
                        } catch (NumberFormatException ignored) {}
                    } else {
                        Matcher m = PATTERN_TOKEN.matcher(token);
                        if (m.find() && token.indexOf('[') < 0) {
                            String weightStr = m.group(1);
                            blockId = m.group(2);
                            if (weightStr != null && !weightStr.isBlank()) {
                                try {
                                    weight = Double.parseDouble(weightStr);
                                } catch (NumberFormatException ignored) {}
                            }
                        }
                    }
                }
            }
            parsed.add(new PatternEntry(blockId, weight));
        }

        if (!parsed.isEmpty()) {
            entries.clear();
            entries.addAll(parsed);
            if (!integerMode && Math.abs(getTotalWeight() - 100.0) > 1.0) {
                normalize();
            }
            notifyChanged();
            return true;
        }
        return false;
    }

    private static List<String> splitTopLevelCommas(String s) {
        List<String> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        int depth = 0;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '[' || c == '(' || c == '{') depth++;
            else if ((c == ']' || c == ')' || c == '}') && depth > 0) depth--;
            else if (c == ',' && depth == 0) {
                out.add(s.substring(start, i));
                start = i + 1;
            }
        }
        out.add(s.substring(start));
        return out;
    }

    private static int findTrailingRatioColon(String part) {
        int bDepth = 0;
        int cDepth = 0;
        int lastColon = -1;
        for (int i = 0; i < part.length(); i++) {
            char c = part.charAt(i);
            if (c == '[') bDepth++;
            else if (c == ']' && bDepth > 0) bDepth--;
            else if (c == '{') cDepth++;
            else if (c == '}' && cDepth > 0) cDepth--;
            else if (c == ':' && bDepth == 0 && cDepth == 0) lastColon = i;
        }
        if (lastColon <= 0 || lastColon >= part.length() - 1) return -1;
        String suffix = part.substring(lastColon + 1).trim();
        for (int i = 0; i < suffix.length(); i++) {
            char ch = suffix.charAt(i);
            if (!(Character.isDigit(ch) || ch == '.')) return -1;
        }
        return lastColon;
    }

    private static List<String> extractBracketArgs(String s, int startIdx) {
        List<String> out = new ArrayList<>();
        if (startIdx < 0 || startIdx >= s.length()) return out;
        int i = startIdx;
        while (i < s.length() && s.charAt(i) == '[') {
            int depth = 1;
            int contentStart = i + 1;
            int j = contentStart;
            while (j < s.length() && depth > 0) {
                char c = s.charAt(j);
                if (c == '[') depth++;
                else if (c == ']') depth--;
                j++;
            }
            if (depth != 0) break;
            out.add(s.substring(contentStart, j - 1));
            i = j;
        }
        return out;
    }

    private static String extractParenContent(String s) {
        int open = s.indexOf('(');
        if (open < 0) return null;
        int depth = 1;
        for (int i = open + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') {
                depth--;
                if (depth == 0) return s.substring(open + 1, i);
            }
        }
        return null;
    }

    public void addListener(Runnable listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    public void notifyChanged() {
        for (Runnable l : listeners) {
            try {
                l.run();
            } catch (Exception failure) {
                LOG.debug("A pattern listener failed", failure);
            }
        }
    }
}
