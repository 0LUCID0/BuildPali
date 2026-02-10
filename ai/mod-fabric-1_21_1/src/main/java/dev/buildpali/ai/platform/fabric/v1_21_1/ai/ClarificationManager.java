package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages pending clarification suggestions for each player
 */
public class ClarificationManager {
    private static final Map<String, List<PromptClarification.Suggestion>> pendingSuggestions = new ConcurrentHashMap<>();
    private static final Map<String, String> originalPrompts = new ConcurrentHashMap<>();

    /**
     * Store suggestions for a player
     */
    public static void storeSuggestions(String playerId, String originalPrompt, List<PromptClarification.Suggestion> suggestions) {
        pendingSuggestions.put(playerId, suggestions);
        originalPrompts.put(playerId, originalPrompt);
    }

    /**
     * Get suggestions for a player
     */
    public static List<PromptClarification.Suggestion> getSuggestions(String playerId) {
        return pendingSuggestions.get(playerId);
    }

    /**
     * Get original prompt for a player
     */
    public static String getOriginalPrompt(String playerId) {
        return originalPrompts.get(playerId);
    }

    /**
     * Clear suggestions for a player
     */
    public static void clearSuggestions(String playerId) {
        pendingSuggestions.remove(playerId);
        originalPrompts.remove(playerId);
    }

    /**
     * Check if player has pending suggestions
     */
    public static boolean hasPendingSuggestions(String playerId) {
        return pendingSuggestions.containsKey(playerId);
    }

    /**
     * Get a specific suggestion by ID
     */
    public static PromptClarification.Suggestion getSuggestion(String playerId, int id) {
        List<PromptClarification.Suggestion> suggestions = pendingSuggestions.get(playerId);
        if (suggestions == null) {
            return null;
        }

        for (PromptClarification.Suggestion s : suggestions) {
            if (s.getId() == id) {
                return s;
            }
        }

        return null;
    }
}
