package dev.buildpali.core.logic.command;

import java.util.Locale;
import java.util.Objects;

/**
 * Per-player chat and action-bar output preferences for alias expansion, result detail, repeating-line coalescing, job progress, and error hints.
 */
public final class OutputPolicy {

    /** When to echo the canonical command expanded from an alias. */
    public enum AliasExpand {
        FIRST, ALWAYS, OFF;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static AliasExpand parse(String raw) {
            if (raw == null) return null;
            String k = raw.trim().toLowerCase(Locale.ROOT);
            for (AliasExpand v : values()) {
                if (v.id().equals(k)) return v;
            }
            return null;
        }
    }

    /** Detail level for completed edit result lines. */
    public enum ResultDetail {
        SUMMARY, VERBOSE, OFF;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static ResultDetail parse(String raw) {
            if (raw == null) return null;
            String k = raw.trim().toLowerCase(Locale.ROOT);
            for (ResultDetail v : values()) {
                if (v.id().equals(k)) return v;
            }
            return null;
        }
    }

    /** Where asynchronous job progress updates appear. */
    public enum ProgressDisplay {
        ACTIONBAR, CHAT, OFF;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static ProgressDisplay parse(String raw) {
            if (raw == null) return null;
            String k = raw.trim().toLowerCase(Locale.ROOT);
            for (ProgressDisplay v : values()) {
                if (v.id().equals(k)) return v;
            }
            return null;
        }
    }

    public static final int FIRST_ALIAS_HINTS = 3;
    public static final long COALESCE_WINDOW_MS = 1200L;
    public static final OutputPolicy DEFAULT = new OutputPolicy(
        AliasExpand.FIRST, ResultDetail.SUMMARY, true, ProgressDisplay.ACTIONBAR, true);

    private final AliasExpand aliasExpand;
    private final ResultDetail result;
    private final boolean coalesce;
    private final ProgressDisplay progress;
    private final boolean errorHints;

    public OutputPolicy(AliasExpand aliasExpand, ResultDetail result, boolean coalesce,
                        ProgressDisplay progress, boolean errorHints) {
        this.aliasExpand = Objects.requireNonNull(aliasExpand, "aliasExpand");
        this.result = Objects.requireNonNull(result, "result");
        this.coalesce = coalesce;
        this.progress = Objects.requireNonNull(progress, "progress");
        this.errorHints = errorHints;
    }

    public AliasExpand aliasExpand() { return aliasExpand; }
    public ResultDetail result() { return result; }
    public boolean coalesce() { return coalesce; }
    public ProgressDisplay progress() { return progress; }
    public boolean errorHints() { return errorHints; }

    public OutputPolicy withAliasExpand(AliasExpand next) {
        return new OutputPolicy(next, result, coalesce, progress, errorHints);
    }

    public OutputPolicy withResult(ResultDetail next) {
        return new OutputPolicy(aliasExpand, next, coalesce, progress, errorHints);
    }

    public OutputPolicy withCoalesce(boolean next) {
        return new OutputPolicy(aliasExpand, result, next, progress, errorHints);
    }

    public OutputPolicy withProgress(ProgressDisplay next) {
        return new OutputPolicy(aliasExpand, result, coalesce, next, errorHints);
    }

    public OutputPolicy withErrorHints(boolean next) {
        return new OutputPolicy(aliasExpand, result, coalesce, progress, next);
    }

    /** Whether to echo an alias expansion given how many times this player has already seen that alias expand. */
    public boolean shouldShowAliasExpansion(int seenCount) {
        if (aliasExpand == AliasExpand.ALWAYS) return true;
        if (aliasExpand == AliasExpand.OFF) return false;
        return seenCount < FIRST_ALIAS_HINTS;
    }

    /** Whether a repeated result of the same category within {@link #COALESCE_WINDOW_MS} should go to the action bar. */
    public boolean shouldCoalesce(String category, long nowMs, String lastCategory, long lastAtMs) {
        if (!coalesce || category == null || !category.equals(lastCategory)) return false;
        long delta = nowMs - lastAtMs;
        return delta >= 0L && delta < COALESCE_WINDOW_MS;
    }

    /** Highest milestone (25, 50, or 75) newly crossed below 100%, or {@code -1} when none was crossed. */
    public int chatMilestone(double progressPercent, int lastMilestone) {
        if (progressPercent >= 100.0) return -1;
        int[] milestones = {75, 50, 25};
        for (int m : milestones) {
            if (progressPercent >= m && lastMilestone < m) {
                return m;
            }
        }
        return -1;
    }

    public String describe() {
        return "alias_expand=" + aliasExpand.id()
            + " result=" + result.id()
            + " coalesce=" + (coalesce ? "on" : "off")
            + " progress=" + progress.id()
            + " error_hints=" + (errorHints ? "on" : "off");
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof OutputPolicy)) return false;
        OutputPolicy other = (OutputPolicy) obj;
        return coalesce == other.coalesce
            && errorHints == other.errorHints
            && aliasExpand == other.aliasExpand
            && result == other.result
            && progress == other.progress;
    }

    @Override
    public int hashCode() {
        return Objects.hash(aliasExpand, result, coalesce, progress, errorHints);
    }
}
