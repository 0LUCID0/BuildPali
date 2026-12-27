package dev.buildpali.api.command.syntax;

import java.util.Locale;

/** Decides which known name a mistyped one was most likely meant to be, for the hint in a refusal. */
public final class ClosestName {

    private ClosestName() {}

    /** The candidate within two edits (and half the length) of {@code typed}, ignoring case, or null when none is close. */
    public static String of(String typed, Iterable<String> candidates) {
        if (typed == null || typed.isEmpty() || candidates == null) return null;
        String needle = typed.toLowerCase(Locale.ROOT);
        String best = null;
        int bestDist = Integer.MAX_VALUE;
        for (String cand : candidates) {
            String lc = cand.toLowerCase(Locale.ROOT);
            if (cand.equals(typed)) continue;
            int d = distance(needle, lc);
            int maxLen = Math.max(needle.length(), lc.length());
            if (d <= 2 && d * 2 <= maxLen && d < bestDist) {
                bestDist = d;
                best = cand;
            }
        }
        return best;
    }

    /** Levenshtein distance. */
    private static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] curr = new int[b.length() + 1];
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            prev = curr;
        }
        return prev[b.length()];
    }
}
