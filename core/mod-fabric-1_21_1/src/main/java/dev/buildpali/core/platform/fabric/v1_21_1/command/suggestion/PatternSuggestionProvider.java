package dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.core.logic.edit.pattern.PatternCompletion;
import dev.buildpali.core.logic.edit.pattern.PatternFunctions;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

/**
 * Tab completion for pattern arguments: block ids and namespaces for the item being typed, and the canonical
 * weighted form for a number ({@code 60} → {@code weight(60,}), so it never offers a spelling the parser refuses.
 */
public class PatternSuggestionProvider {

    private static final int MAX_NAMESPACES = 20;
    private static final int MAX_BLOCKS = 15;
    private static final String[] FALLBACK_BLOCKS = {
        "minecraft:stone", "minecraft:dirt", "minecraft:grass_block", "minecraft:oak_planks", "minecraft:glass",
        "minecraft:sand", "minecraft:cobblestone"
    };

    // Block ids, filled once the registry is available.
    private static final List<String> CACHED_BLOCK_IDS = new CopyOnWriteArrayList<>();

    private static synchronized void ensureCachePopulated() {
        if (!CACHED_BLOCK_IDS.isEmpty()) return;
        try {
            Registries.BLOCK.forEach(block -> CACHED_BLOCK_IDS.add(Registries.BLOCK.getId(block).toString()));
        } catch (Throwable t) {
            // registry not ready: the fallback list is used
        }
    }

    public static CompletableFuture<Suggestions> suggestPattern(
            CommandContext<ServerCommandSource> context, SuggestionsBuilder builder) {
        return suggestPattern(context.getSource(), builder);
    }

    public static CompletableFuture<Suggestions> suggestPattern(ServerCommandSource source, SuggestionsBuilder builder) {
        PatternCompletion.Point point = PatternCompletion.at(builder.getRemaining().toLowerCase(Locale.ROOT));
        String head = point.head;
        String word = point.word;

        for (String template : PatternCompletion.numberTemplates(point)) builder.suggest(head + template);
        for (String fn : PatternCompletion.functions(word)) {
            String key = fn.substring(0, fn.indexOf('('));
            String usage = PatternFunctions.USAGE.get(key);
            if (usage != null) builder.suggest(head + fn, Text.literal(usage));
            else builder.suggest(head + fn);
        }

        return suggestBlocks(builder, head, word);
    }

    /** The block ids (and namespaces) for {@code word}, each written after {@code head}; masks complete blocks this way too. */
    public static CompletableFuture<Suggestions> suggestBlocks(SuggestionsBuilder builder, String head, String word) {
        ensureCachePopulated();
        if (CACHED_BLOCK_IDS.isEmpty()) {
            for (String id : FALLBACK_BLOCKS) {
                if (word.isEmpty() || id.startsWith(word)
                        || (id.startsWith("minecraft:") && id.substring("minecraft:".length()).startsWith(word))) {
                    builder.suggest(head + id);
                }
            }
            return builder.buildFuture();
        }

        int colon = word.indexOf(':');
        if (colon < 0) {
            // namespaces first, then blocks matching the bare path
            Set<String> namespaces = new LinkedHashSet<>();
            if ("minecraft".startsWith(word)) namespaces.add("minecraft");
            for (String id : CACHED_BLOCK_IDS) {
                String ns = id.substring(0, id.indexOf(':'));
                if (ns.startsWith(word)) namespaces.add(ns);
                if (namespaces.size() >= MAX_NAMESPACES) break;
            }
            for (String ns : namespaces) builder.suggest(head + ns + ":");
            List<String> allIds = new ArrayList<>(CACHED_BLOCK_IDS);
            List<String> blocks = word.isEmpty() ? allIds : BlockIdSearch.fuzzyBlockSuggestions(allIds, word, 5);
            int count = 0;
            for (String id : blocks) {
                builder.suggest(head + id);
                if (++count >= MAX_BLOCKS) break;
            }
            return builder.buildFuture();
        }

        // "namespace:path" - blocks of that namespace matching the path
        String namespace = word.substring(0, colon);
        String path = word.substring(colon + 1);
        List<String> inNamespace = new ArrayList<>();
        for (String id : CACHED_BLOCK_IDS) if (id.startsWith(namespace + ":")) inNamespace.add(id);
        for (String id : BlockIdSearch.fuzzyBlockSuggestions(inNamespace, path, 5)) builder.suggest(head + id);
        return builder.buildFuture();
    }
}
