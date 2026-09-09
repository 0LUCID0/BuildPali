package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 🧱 BE(베드락 에디터) 스타일 블록 패턴 데이터 모델.
 *
 * <p>다중 블록 가중치 리스트, 정규화(Normalize), 균등 분배(Equalize),
 * 내장 건축 프리셋 및 WorldEdit 호환 양방향 문자열 파싱/직렬화를 담당한다.</p>
 */
public class BlockPatternModel {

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

        public net.minecraft.text.Text getLabel() {
            return net.minecraft.text.Text.translatable(labelKey);
        }

        public net.minecraft.text.Text getDescription() {
            return net.minecraft.text.Text.translatable(descKey);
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


    private final List<PatternEntry> entries = new ArrayList<>();
    private DistributionMode distributionMode = DistributionMode.RANDOM_NOISE;
    private final List<Runnable> listeners = new ArrayList<>();

    public BlockPatternModel() {
        // 기본 2개 블록
        entries.add(new PatternEntry("stone", 70.0));
        entries.add(new PatternEntry("cobblestone", 30.0));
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
            normalize(); // 제거 후 자동 정규화
            notifyChanged();
        }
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
        double sum = getTotalWeight();
        if (sum <= 0.0001) {
            equalize();
            return;
        }

        double ratio = 100.0 / sum;
        double newSum = 0;
        for (int i = 0; i < entries.size() - 1; i++) {
            PatternEntry e = entries.get(i);
            double rounded = Math.round(e.getWeight() * ratio * 10.0) / 10.0;
            e.setWeight(rounded);
            newSum += rounded;
        }
        // 마지막 항목은 100% 보정
        entries.get(entries.size() - 1).setWeight(Math.max(0.0, Math.round((100.0 - newSum) * 10.0) / 10.0));
        notifyChanged();
    }

    /**
     * 모든 블록에 100%를 N등분하여 균등하게 분배한다.
     */
    public void equalize() {
        if (entries.isEmpty()) return;
        double share = Math.round((100.0 / entries.size()) * 10.0) / 10.0;
        double newSum = 0;
        for (int i = 0; i < entries.size() - 1; i++) {
            entries.get(i).setWeight(share);
            newSum += share;
        }
        entries.get(entries.size() - 1).setWeight(Math.max(0.0, Math.round((100.0 - newSum) * 10.0) / 10.0));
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
            int wInt = (int) Math.round(e.getWeight());
            if (wInt > 0) {
                sb.append(wInt).append("%").append(e.getBlockId());
            } else {
                sb.append(String.format("%.1f%%%s", e.getWeight(), e.getBlockId()));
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
            if (entries.size() > 1 && Math.abs(getTotalWeight() - 100.0) > 1.0) {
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
            } catch (Exception ignored) {}
        }
    }
}
