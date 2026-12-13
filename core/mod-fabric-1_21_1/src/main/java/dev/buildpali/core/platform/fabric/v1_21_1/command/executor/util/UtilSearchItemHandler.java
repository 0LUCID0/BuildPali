package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /bp system searchitem <query> [page]} handler (WorldEdit {@code /searchitem} equivalent).
 */
public final class UtilSearchItemHandler {

    public static final int PAGE_SIZE = 10;

    private UtilSearchItemHandler() {}

    public record SearchEntry(String id, boolean block, boolean item) {
        public String barePath() {
            int colon = id.indexOf(':');
            return colon >= 0 ? id.substring(colon + 1) : id;
        }
    }

    public record SearchPage(String query, List<SearchEntry> entries, int page, int totalPages, int totalMatches) {}

    public static int executeSearchItem(CommandContext<ServerCommandSource> ctx, String query, int page) {
        ServerCommandSource source = ctx.getSource();
        List<SearchEntry> catalog = buildRegistryCatalog();
        List<SearchEntry> matches = search(catalog, query);
        if (matches.isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.searchitem.empty", "query", query), false);
            return Command.SINGLE_SUCCESS;
        }

        SearchPage result = paginate(matches, query, page, PAGE_SIZE);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.searchitem.header",
            "query", result.query(),
            "total", String.valueOf(result.totalMatches()),
            "page", String.valueOf(result.page()),
            "pages", String.valueOf(result.totalPages())), false);

        for (SearchEntry entry : result.entries()) {
            String kindKey = entry.block() && entry.item()
                ? "msg.searchitem.kind.block_item"
                : (entry.block() ? "msg.searchitem.kind.block" : "msg.searchitem.kind.item");
            String kind = BuildPaliCoreFabricMod.getLocalizedString(kindKey);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.searchitem.entry",
                "id", entry.id(), "kind", kind), false);
        }

        if (result.page() < result.totalPages()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.searchitem.next",
                "query", result.query(),
                "next", String.valueOf(result.page() + 1)), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static List<SearchEntry> search(Collection<SearchEntry> catalog, String rawQuery) {
        if (catalog == null || catalog.isEmpty() || rawQuery == null) {
            return Collections.emptyList();
        }
        String trimmed = rawQuery.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return Collections.emptyList();
        }

        boolean blocksOnly = false;
        boolean itemsOnly = false;
        if (trimmed.startsWith("-b ")) {
            blocksOnly = true;
            trimmed = trimmed.substring(3).trim();
        } else if (trimmed.startsWith("-i ")) {
            itemsOnly = true;
            trimmed = trimmed.substring(3).trim();
        }
        if (trimmed.isEmpty()) {
            return Collections.emptyList();
        }

        String[] tokens = trimmed.split("\\s+");
        final String needle = trimmed;
        List<SearchEntry> out = new ArrayList<>();
        for (SearchEntry entry : catalog) {
            if (blocksOnly && !entry.block()) continue;
            if (itemsOnly && !entry.item()) continue;
            String idLower = entry.id().toLowerCase(Locale.ROOT);
            String pathSpaced = entry.barePath().toLowerCase(Locale.ROOT).replace('_', ' ');
            boolean allMatch = true;
            for (String token : tokens) {
                if (!idLower.contains(token) && !pathSpaced.contains(token)) {
                    allMatch = false;
                    break;
                }
            }
            if (allMatch) {
                out.add(entry);
            }
        }

        out.sort(Comparator
            .comparingInt((SearchEntry e) -> rank(e, needle))
            .thenComparing(SearchEntry::id));
        return out;
    }

    public static SearchPage paginate(List<SearchEntry> matches, String query, int requestedPage, int pageSize) {
        int safeSize = Math.max(1, pageSize);
        int total = matches == null ? 0 : matches.size();
        int totalPages = Math.max(1, (total + safeSize - 1) / safeSize);
        int page = Math.max(1, Math.min(requestedPage, totalPages));
        if (total == 0) {
            return new SearchPage(query, Collections.emptyList(), 1, 1, 0);
        }
        int from = (page - 1) * safeSize;
        int to = Math.min(total, from + safeSize);
        return new SearchPage(query, new ArrayList<>(matches.subList(from, to)), page, totalPages, total);
    }

    private static int rank(SearchEntry entry, String needle) {
        String bare = entry.barePath().toLowerCase(Locale.ROOT);
        String full = entry.id().toLowerCase(Locale.ROOT);
        if (bare.equals(needle) || full.equals(needle)) return 0;
        if (bare.startsWith(needle) || full.startsWith(needle)) return 1;
        return 2;
    }

    private static List<SearchEntry> buildRegistryCatalog() {
        Map<String, boolean[]> flags = new LinkedHashMap<>();
        for (Identifier id : Registries.BLOCK.getIds()) {
            flags.computeIfAbsent(id.toString(), k -> new boolean[2])[0] = true;
        }
        for (Identifier id : Registries.ITEM.getIds()) {
            flags.computeIfAbsent(id.toString(), k -> new boolean[2])[1] = true;
        }
        List<SearchEntry> entries = new ArrayList<>(flags.size());
        for (Map.Entry<String, boolean[]> e : flags.entrySet()) {
            entries.add(new SearchEntry(e.getKey(), e.getValue()[0], e.getValue()[1]));
        }
        return entries;
    }
}
