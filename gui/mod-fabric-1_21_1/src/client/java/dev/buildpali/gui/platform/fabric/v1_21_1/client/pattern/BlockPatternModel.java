package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.text.Text;
import java.util.Arrays;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 *  BE(베드락 에디터) 스타일 블록 패턴 데이터 모델.
 *
 * <p>다중 블록 가중치 리스트, 정규화(Normalize), 균등 분배(Equalize),
 * 내장 건축 프리셋 및 WorldEdit 호환 양방향 문자열 파싱/직렬화를 담당한다.</p>
 */
public class BlockPatternModel {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-gui");

    private static final Pattern PATTERN_TOKEN = Pattern.compile("(?:([0-9]+(?:\\.[0-9]+)?)%)?([a-zA-Z0-9_:#\\[\\]=,]+)");
    private static final Pattern COMMA_PATTERN = Pattern.compile(",");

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

    public BlockPatternModel() {
        // 0(단일 블록)에서부터 시작
        entries.add(new PatternEntry("stone", 100.0));
    }

    public List<PatternEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public void addEntry(String blockId, double weight) {
        entries.add(new PatternEntry(blockId, weight));
        notifyChanged();
    }

    public void removeEntry(int index) {
        if (index >= 0 && index < entries.size() && entries.size() > 1) {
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
        if (index < 0 || index >= entries.size()) return;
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


    /**
     * WorldEdit 호환 문자열로 직렬화 (예: 60%stone,30%cobblestone,10%mossy_cobblestone)
     */
    public String toPatternString() {
        if (entries.isEmpty()) return "stone";
        if (entries.size() == 1) return entries.get(0).getBlockId();

        StringBuilder sb = new StringBuilder();
        for (PatternEntry e : entries) {
            if (e.getWeight() <= 0.0) continue;
            if (!sb.isEmpty()) sb.append(",");
            double w = e.getWeight();
            if (Math.abs(w - Math.round(w)) < 0.05 && Math.round(w) > 0) {
                sb.append(Math.round(w)).append("%").append(e.getBlockId());
            } else {
                sb.append(String.format(Locale.ROOT, "%.1f%%%s", w, e.getBlockId()));
            }
        }
        return sb.isEmpty() ? "stone" : sb.toString();
    }

    /**
     * WorldEdit 패턴 문자열을 파싱하여 모델에 로드한다.
     */
    public boolean loadFromPatternString(String str) {
        if (str == null || str.isBlank()) return false;
        String[] tokens = COMMA_PATTERN.split(str);
        List<PatternEntry> parsed = new ArrayList<>();

        for (String rawToken : tokens) {
            String token = rawToken.trim();
            if (token.isEmpty()) continue;
            Matcher m = PATTERN_TOKEN.matcher(token);
            if (m.find()) {
                String weightStr = m.group(1);
                String blockId = m.group(2);
                double weight = 100.0;
                if (weightStr != null && !weightStr.isBlank()) {
                    try {
                        weight = Double.parseDouble(weightStr);
                    } catch (NumberFormatException ignored) {}
                }
                parsed.add(new PatternEntry(blockId, weight));
            } else {
                parsed.add(new PatternEntry(token, 100.0));
            }
        }

        if (!parsed.isEmpty()) {
            entries.clear();
            entries.addAll(parsed);
            if (!integerMode && entries.size() > 1 && Math.abs(getTotalWeight() - 100.0) > 1.0) {
                normalize();
            }
            notifyChanged();
            return true;
        }
        return false;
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
