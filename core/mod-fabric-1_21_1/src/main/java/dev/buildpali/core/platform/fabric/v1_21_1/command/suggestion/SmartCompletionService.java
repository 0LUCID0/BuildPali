package dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


import java.util.*;

/**
 * Smart tab-completion helpers for BuildPali patterns.
 * - Percentage "filler" suggestions (integer percentages)
 * - Fuzzy block search + ranking + hierarchical collapse
 *
 * Java 8 compatible, zero-dependency.
 */
public final class SmartCompletionService {

    private SmartCompletionService() {}

    // Standard step values used for secondary suggestions
    private static final int[] STANDARD_STEPS = new int[] {1,2,5,10,15,20,25,30,33,40,50,60,70,75,80,90,95};
    private static final Pattern PERCENTAGE_TOKEN_PATTERN = Pattern.compile("(?:%\\s*)?(\\d+)\\s*%?");

    /**
     * Feature 1 (percentage suggestions) — accepts a current total (sum of existing integer percents).
     * Returns suggestions formatted as "%<int>" where the first element is the exact remainder
     * (100 - currentTotal), followed by descending standard steps strictly less than remaining.
     */
    public static List<String> getPercentageSuggestions(int currentTotal) {
        int remaining = 100 - currentTotal;
        if (remaining <= 0) return Collections.emptyList();

        List<Integer> steps = new ArrayList<>();
        for (int v : STANDARD_STEPS) steps.add(v);
        Collections.sort(steps, Collections.reverseOrder());

        List<String> out = new ArrayList<>();
        out.add(remaining + "%"); // priority #1: the filler (format '70%')
        for (int s : steps) {
            if (s < remaining) out.add(s + "%");
        }
        return out;
    }

    /**
     * Convenience: parse a pattern fragment (e.g. "40%stone,20%dirt") to extract integer sum
     * and return percentage suggestions. Only integer percentages are considered.
     */
    public static List<String> getPercentageSuggestions(String patternFragment) {
        if (patternFragment == null) patternFragment = "";
        int sum = 0;
        // Accept both '70%' and '%70' token styles. Capture digits regardless of leading/trailing '%'.
        Matcher m = PERCENTAGE_TOKEN_PATTERN.matcher(patternFragment);
        while (m.find()) {
            try {
                sum += Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {}
        }
        return getPercentageSuggestions(sum);
    }

    // --- Feature 2: Block fuzzy search ---

    /**
     * Comparator that ranks block ids by relevance to the raw input.
     * Ranking rules:
     *  1) Prefix (startsWith) highest
     *  2) Word boundary (contains '_' + input or ':' + input)
     *  3) General contains
     * Tie-breakers: shorter first, then lexicographic
     */
    public static Comparator<String> getBlockRanker(final String inputRaw) {
         final String input = inputRaw == null ? "" : inputRaw.toLowerCase(Locale.ROOT);
         final String inputPath = input.contains(":") ? input.substring(input.indexOf(':') + 1) : input;
          return new Comparator<String>() {
              @Override
              public int compare(String a, String b) {
                 if (a == null) a = "";
                 if (b == null) b = "";
                 String s1 = a.toLowerCase(Locale.ROOT);
                 String s2 = b.toLowerCase(Locale.ROOT);

                // Also consider the path (after ':') for matching so inputs like "acacia" match "minecraft:acacia_*"
                String s1Path = s1.contains(":") ? s1.substring(s1.indexOf(':') + 1) : s1;
                String s2Path = s2.contains(":") ? s2.substring(s2.indexOf(':') + 1) : s2;

                // 1) prefix - check full id and path prefix, also consider inputPath (namespace stripped)
                boolean p1 = s1.startsWith(input) || s1Path.startsWith(input) || (!inputPath.isEmpty() && s1Path.startsWith(inputPath));
                boolean p2 = s2.startsWith(input) || s2Path.startsWith(input) || (!inputPath.isEmpty() && s2Path.startsWith(inputPath));
                 if (p1 != p2) return p1 ? -1 : 1;

                // 2) word boundary - check path boundaries as well
                boolean w1 = containsWordBoundary(s1, input) || s1Path.contains('_' + input) || s1Path.startsWith(input) || (!inputPath.isEmpty() && (s1Path.contains('_' + inputPath) || s1Path.startsWith(inputPath)));
                boolean w2 = containsWordBoundary(s2, input) || s2Path.contains('_' + input) || s2Path.startsWith(input) || (!inputPath.isEmpty() && (s2Path.contains('_' + inputPath) || s2Path.startsWith(inputPath)));
                if (w1 != w2) return w1 ? -1 : 1;

                // 3) general contains - check path contains as well
                boolean c1 = s1.contains(input) || s1Path.contains(input) || (!inputPath.isEmpty() && s1Path.contains(inputPath));
                boolean c2 = s2.contains(input) || s2Path.contains(input) || (!inputPath.isEmpty() && s2Path.contains(inputPath));
                 if (c1 != c2) return c1 ? -1 : 1;

                 // Tie-breaker: shorter first
                 int lenCmp = Integer.compare(s1.length(), s2.length());
                 if (lenCmp != 0) return lenCmp;

                 // Finally alphabetical
                 return s1.compareTo(s2);
             }

             private boolean containsWordBoundary(String hay, String needle) {
                 if (needle.isEmpty()) return false;
                 return hay.contains('_' + needle) || hay.contains(':' + needle);
             }
         };
     }

    /**
     * Produce fuzzy suggestions from a candidate pool (e.g., Registries.BLOCK ids as strings).
     * - Uses contains-based filtering (case-insensitive)
     * - Ranks using getBlockRanker
     * - Performs hierarchical collapse for grouped prefixes (if more than collapseThreshold matches
     *   share the same prefix up to the first '_' then suggest the prefix instead of all items)
     *
     * @param candidates pool of block ids (e.g., "minecraft:stained_glass_pane")
     * @param input user input fragment (may be partial name, may include namespace)
     * @param collapseThreshold if a prefix group has > threshold members, collapse it (suggest prefix)
     * @return ordered list of suggestions (strings to insert)
     */
    public static List<String> fuzzyBlockSuggestions(Collection<String> candidates, String input, int collapseThreshold) {
        if (candidates == null || candidates.isEmpty()) return Collections.emptyList();
        final String raw = input == null ? "" : input.toLowerCase(Locale.ROOT);
        final String rawPath = raw.contains(":") ? raw.substring(raw.indexOf(':') + 1) : raw;

        // 1) Filter by contains (case-insensitive)
        List<String> matched = new ArrayList<>();
        for (String c : candidates) {
            if (c == null) continue;
            if (c.toLowerCase(Locale.ROOT).contains(raw)) matched.add(c);
        }
        if (matched.isEmpty()) return Collections.emptyList();

        // Quick path: if any candidate's path starts with the raw input (e.g., 'acacia' -> 'minecraft:acacia_log'),
        // prefer and return those immediately (ranked) to avoid group collapsing hiding direct-prefix matches.
        if (!raw.isEmpty()) {
            List<String> starts = new ArrayList<>();
            // scan full candidate pool (not only matched) to be robust when matched filtering misses prefix items
            for (String c : candidates) {
                if (c == null) continue;
                String lower = c.toLowerCase(Locale.ROOT);
                String path = lower.contains(":") ? lower.substring(lower.indexOf(':') + 1) : lower;
                if ((!raw.isEmpty() && (lower.startsWith(raw) || path.startsWith(raw))) || (!rawPath.isEmpty() && path.startsWith(rawPath))) {
                    starts.add(c);
                }
            }
             if (!starts.isEmpty()) {
                 Comparator<String> cmp = getBlockRanker(raw);
                 Collections.sort(starts, cmp);
                 int max = 200;
                 if (starts.size() > max) return new ArrayList<>(starts.subList(0, max));
                 return starts;
             }
         }

        // 2) Hierarchical grouping: compute groupKey for each candidate: namespace + ':' + prefixUpToFirstUnderscore+
        Map<String, List<String>> groups = new HashMap<>();
        for (String s : matched) {
            String key = computeGroupKey(s);
            List<String> list = groups.get(key);
            if (list == null) { list = new ArrayList<>(); groups.put(key, list); }
            list.add(s);
        }

        // 3) Build final suggestions list: if a group's size > collapseThreshold and the group key contains the input
        //    then suggest the groupKey (without expanding); otherwise add members (to be ranked).
        List<String> toRank = new ArrayList<>();
        Set<String> added = new HashSet<>();

        for (Map.Entry<String, List<String>> e : groups.entrySet()) {
             String groupKey = e.getKey();
             List<String> members = e.getValue();
            if (groupKey != null && members.size() > collapseThreshold) {
                 // Determine whether the user's raw input specifically targets this group key.
                 String gLower = groupKey.toLowerCase(Locale.ROOT);
                 boolean rawTargetsGroup = false;
                 if (!raw.isEmpty()) {
                    // If user typed the full group key (e.g., "minecraft:wool_") or typed a prefix that ends with '_', treat as targeting the group
                    if (raw.equals(gLower) || raw.endsWith("_") && gLower.startsWith(raw)) {
                        rawTargetsGroup = true;
                    }

                    // If the groupKey contains a namespace but the user typed only the path
                    // (e.g., user typed "acacia" and groupKey is "minecraft:acacia_"), then treat this as targeting the group too (i.e., do NOT collapse) so members are shown.
                    if (!raw.contains(":") && gLower.contains(":")) {
                        int colonIdx = gLower.indexOf(":");
                        String afterNs = gLower.substring(colonIdx + 1);
                        if (afterNs.startsWith(raw)) {
                            rawTargetsGroup = true;
                        }
                    }

                    // If the user typed a namespace-qualified fragment that matches the start of groupKey
                    // (e.g., input "minecraft:acacia" and groupKey "minecraft:acacia_") then also treat as targeting
                    if (raw.contains(":") && gLower.startsWith(raw)) {
                        rawTargetsGroup = true;
                    }
                 }

                // Additional heuristic: if any member's path or full id starts with the raw input,
                // we should treat the group as targeted (expand members) to show those items.
                for (String member : members) {
                    String mLower = member.toLowerCase(Locale.ROOT);
                    String mPath = mLower.contains(":") ? mLower.substring(mLower.indexOf(':') + 1) : mLower;
                    if (mLower.startsWith(raw) || mPath.startsWith(raw)) {
                        rawTargetsGroup = true;
                        break;
                    }
                }

                 // Only collapse when the group is relevant but NOT explicitly targeted by the user's input.
                 if ((gLower.contains(raw) || raw.isEmpty()) && !rawTargetsGroup) {
                     if (!added.contains(groupKey)) { toRank.add(groupKey); added.add(groupKey); }
                     continue; // don't expand members
                 }
            }
            // Otherwise add members for ranking
            for (String mbr : members) {
                if (!added.contains(mbr)) { toRank.add(mbr); added.add(mbr); }
            }
        }

        // 4) Sort using comparator
        Comparator<String> cmp = getBlockRanker(raw);
        Collections.sort(toRank, cmp);

        // Promote explicit prefix matches (path or full id startsWith raw or rawPath) to the front so 'acacia' shows acacia_* items first
        if (!raw.isEmpty() || !rawPath.isEmpty()) {
            List<String> prefixMatches = new ArrayList<>();
            for (String s : matched) {
                String lower = s.toLowerCase(Locale.ROOT);
                String path = lower.contains(":") ? lower.substring(lower.indexOf(':') + 1) : lower;
                if ((!raw.isEmpty() && (lower.startsWith(raw) || path.startsWith(raw))) || (!rawPath.isEmpty() && path.startsWith(rawPath))) {
                    if (!prefixMatches.contains(s)) prefixMatches.add(s);
                }
            }
            if (!prefixMatches.isEmpty()) {
                // Remove any prefixMatches from toRank and re-add at front in ranked order
                Collections.sort(prefixMatches, cmp);
                List<String> newList = new ArrayList<>();
                for (String p : prefixMatches) {
                    if (toRank.remove(p)) {
                        newList.add(p);
                    }
                }
                // Prepend
                if (!newList.isEmpty()) {
                    Collections.reverse(newList);
                    for (String p : newList) toRank.add(0, p);
                }
            }
        }

         // 5) Final trim: optionally limit overall suggestions (e.g., 100)
         int max = 200;
         if (toRank.size() > max) return new ArrayList<>(toRank.subList(0, max));
         return toRank;
     }

    private static String computeGroupKey(String id) {
        if (id == null) return null;
        String lower = id.toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        String path = colon >= 0 ? lower.substring(colon + 1) : lower;
        int us = path.indexOf('_');
        if (us >= 0) {
            // return original case prefix up to underscore (preserve original casing as in id)
            int realColon = id.indexOf(':');
            String origNs = realColon >= 0 ? id.substring(0, realColon) : "";
            String origPath = realColon >= 0 ? id.substring(realColon + 1) : id;
            String prefix = origPath.substring(0, us + 1); // include underscore
            return (origNs.isEmpty() ? "" : (origNs + ":")) + prefix;
        }
        // fallback: return namespace only (no underscore)
        int realColon = id.indexOf(':');
        return realColon >= 0 ? id.substring(0, realColon + 1) : id + ":";
    }
}
