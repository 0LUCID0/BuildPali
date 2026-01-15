package dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import java.util.ArrayList;

/**
 * WorldEdit-style pattern suggestion provider.
 * Supports patterns like:
 * - minecraft:stone (full namespace)
 * - custommod:block (modded blocks)
 * - minecraft:stone,minecraft:dirt (mixed patterns)
 * - 50%minecraft:stone,30%minecraft:dirt,20%minecraft:grass_block (weighted patterns)
 */
public class PatternSuggestionProvider {

    /**
     * Returns a list of percentage suggestions based on the current pattern string.
     * - First element: exact remaining (100 - sum of existing percentages)
     * - Then standard percentages (descending) strictly less than remaining
     * Returns empty list if remaining <= 0.
     */
    public static List<String> getPercentageSuggestions(String currentPattern) {
        // Delegate to SmartCompletionService, which supports both '70%' and '%70' style parsing.
        return SmartCompletionService.getPercentageSuggestions(currentPattern);
    }

    /**
     * Provides suggestions for WorldEdit-style patterns
     */
    public static CompletableFuture<Suggestions> suggestPattern(
            CommandContext<ServerCommandSource> context,
            SuggestionsBuilder builder) {
        return suggestPattern(context.getSource(), builder);
    }

    public static CompletableFuture<Suggestions> suggestPattern(
            ServerCommandSource source,
            SuggestionsBuilder builder) {

        String input = builder.getRemaining().toLowerCase();

        // Find the last comma to determine what we're completing
        int lastComma = input.lastIndexOf(',');
        String prefix = lastComma >= 0 ? input.substring(0, lastComma + 1) : "";
        String currentPart = lastComma >= 0 ? input.substring(lastComma + 1) : input;

        // Remove percentage prefix if present (e.g., "50%minecraft:sto" -> "minecraft:sto")
        String blockNamePart = currentPart;
        int percentIndex = currentPart.indexOf('%');
        if (percentIndex >= 0) {
            blockNamePart = currentPart.substring(percentIndex + 1);
        }

        // Make variables final for lambda
        final String finalBlockNamePart = blockNamePart;
        final String finalPrefix = prefix;
        final int finalPercentIndex = percentIndex;
        final String finalCurrentPart = currentPart;

        // Check if user is typing a namespace (contains ":" but not at the end)
        boolean hasColon = finalBlockNamePart.contains(":");
        boolean endsWithColon = finalBlockNamePart.endsWith(":");

        // Step 1: Empty input - show percentage templates and common full block IDs
        if (currentPart.isEmpty()) {
            // Suggest percentage templates using SmartCompletionService (format '70%')
            List<String> perc = getPercentageSuggestions(finalPrefix + finalCurrentPart);
            for (String s : perc) builder.suggest(finalPrefix + s);

            // Suggest namespace prefix (common namespace first)
            builder.suggest(finalPrefix + "minecraft:");

            // Also suggest other namespaces (distinct) - limit to avoid flooding
            final Set<String> seenNamespaces = new HashSet<>();
            Registries.BLOCK.forEach(block -> {
                String ns = Registries.BLOCK.getId(block).getNamespace();
                if (ns != null && !seenNamespaces.contains(ns) && !"minecraft".equals(ns)) {
                    seenNamespaces.add(ns);
                }
            });
            int nsCount = 0;
            for (String ns : seenNamespaces) {
                if (nsCount++ >= 20) break; // cap
                builder.suggest(finalPrefix + ns + ":");
            }

            // Suggest a small curated list of common blocks (ordered)
            String[] commonBlocks = {
                "minecraft:stone", "minecraft:dirt", "minecraft:grass_block",
                "minecraft:oak_log", "minecraft:oak_planks", "minecraft:glass",
                "minecraft:sand", "minecraft:gravel", "minecraft:cobblestone",
                "minecraft:obsidian", "minecraft:bedrock"
            };
            for (String blockId : commonBlocks) {
                builder.suggest(finalPrefix + blockId);
            }
            return builder.buildFuture();
        }

        // Step 2: If only digits (for percentage), suggest percentage completion
        // Accept digits or leading '%' then digits (e.g., '%70' or '70')
        if (currentPart.matches("%?\\d+")) {
            // Offer typed-percentage completion plus smart suggestions
            String normalized = currentPart.startsWith("%") ? currentPart.substring(1) : currentPart;
            builder.suggest(finalPrefix + normalized + "%");
            List<String> percDigits = getPercentageSuggestions(finalPrefix + finalCurrentPart);
            for (String s : percDigits) {
                // only suggest those that start with the typed digits (without leading '%')
                if (s.startsWith(normalized) || s.startsWith(currentPart)) {
                    builder.suggest(finalPrefix + s);
                }
            }
            return builder.buildFuture();
        }

        // If the user started typing a percentage and hasn't reached a colon yet,
        // prioritize suggesting percentage forms and namespace.
        if (finalPercentIndex >= 0 && !hasColon) {
            String percentagePart = finalCurrentPart.substring(0, finalPercentIndex + 1);

            // Suggest smart percentage list first (remainder then descending standard) but prefixed by the typed percentage (percentagePart)
            List<String> smart = getPercentageSuggestions(finalPrefix + finalCurrentPart);
            for (String s : smart) {
                // if smart contains the leading '%' (e.g., "60%"), attach after prefix portion
                builder.suggest(finalPrefix + s);
            }

            // Suggest namespace prefix after percentages
            if (finalBlockNamePart.isEmpty() || "minecraft".startsWith(finalBlockNamePart)) {
                builder.suggest(finalPrefix + percentagePart + "minecraft:");
            }

            // Use fuzzy suggestions for block ids within SmartCompletionService, then prefix with the percentage part
            List<String> all = new ArrayList<>();
            Registries.BLOCK.forEach(block -> all.add(Registries.BLOCK.getId(block).toString()));
            List<String> fuzzy = SmartCompletionService.fuzzyBlockSuggestions(all, finalBlockNamePart, 5);
            for (String s : fuzzy) {
                builder.suggest(finalPrefix + percentagePart + s);
            }
            return builder.buildFuture();
        }

        // Step 4: No percentage - suggest namespace first then block IDs
        if (!hasColon) {
            // Suggest namespace prefix first (minecraft prioritized)
            if (finalBlockNamePart.isEmpty() || "minecraft".startsWith(finalBlockNamePart)) {
                builder.suggest(finalPrefix + "minecraft:");
            }

            // Also suggest other namespaces (distinct) that startWith prefix
            final Set<String> seenNamespaces = new HashSet<>();
            Registries.BLOCK.forEach(block -> {
                String ns = Registries.BLOCK.getId(block).getNamespace();
                if (ns != null && ns.startsWith(finalBlockNamePart) && !seenNamespaces.contains(ns)) {
                    seenNamespaces.add(ns);
                }
            });
            int nsCount = 0;
            for (String ns : seenNamespaces) {
                if (nsCount++ >= 20) break;
                builder.suggest(finalPrefix + ns + ":");
            }

            // Use SmartCompletionService fuzzy search for block ids
            List<String> all = new ArrayList<>();
            Registries.BLOCK.forEach(block -> all.add(Registries.BLOCK.getId(block).toString()));
            List<String> fuzzy = SmartCompletionService.fuzzyBlockSuggestions(all, finalBlockNamePart, 5);
            for (String s : fuzzy) builder.suggest(finalPrefix + s);
            return builder.buildFuture();
        }

        // Step 5: User typed "namespace:" - suggest all blocks from that namespace, with pretty tooltip
        if (endsWithColon && finalBlockNamePart.length() > 1) {
            String inputNamespace = finalBlockNamePart.substring(0, finalBlockNamePart.length() - 1);

            List<String> allNamespace = new ArrayList<>();
            Registries.BLOCK.forEach(block -> {
                String namespace = Registries.BLOCK.getId(block).getNamespace();
                String fullBlockId = Registries.BLOCK.getId(block).toString();
                if (namespace.equals(inputNamespace)) {
                    if (!allNamespace.contains(fullBlockId)) allNamespace.add(fullBlockId);
                }
            });
            // After collecting namespace candidates, suggest fuzzily
            List<String> fuzzyNs = SmartCompletionService.fuzzyBlockSuggestions(allNamespace, "", 5);
            for (String s : fuzzyNs) {
                if (finalPercentIndex >= 0) {
                    String percentagePart = finalCurrentPart.substring(0, finalPercentIndex + 1);
                    builder.suggest(finalPrefix + percentagePart + s);
                } else {
                    builder.suggest(finalPrefix + s);
                }
            }
        }
        // Step 6: User is typing after "namespace:" - filter by path
        else if (hasColon && !endsWithColon) {
            String[] parts = finalBlockNamePart.split(":", 2);
            if (parts.length == 2) {
                String inputNamespace = parts[0];
                String inputPath = parts[1];

                List<String> namespaceCandidates = new ArrayList<>();
                Registries.BLOCK.forEach(block -> {
                    String namespace = Registries.BLOCK.getId(block).getNamespace();
                    String fullBlockId = Registries.BLOCK.getId(block).toString();

                    if (namespace.equals(inputNamespace)) {
                        if (!namespaceCandidates.contains(fullBlockId)) namespaceCandidates.add(fullBlockId);
                    }
                });
                // Use fuzzy matching within namespace
                List<String> fuzzyNs2 = SmartCompletionService.fuzzyBlockSuggestions(namespaceCandidates, inputPath, 5);
                for (String s : fuzzyNs2) {
                    if (finalPercentIndex >= 0) {
                        String percentagePart = finalCurrentPart.substring(0, finalPercentIndex + 1);
                        builder.suggest(finalPrefix + percentagePart + s);
                    } else {
                        builder.suggest(finalPrefix + s);
                    }
                }
            }
        }

        return builder.buildFuture();
    }
}
