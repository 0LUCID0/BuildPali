package dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;

/**
 * Dynamic suggestion provider for the /bp remap and /bp edit remap commands.
 */
public final class RemapSuggestionProvider {

    private static final Set<String> DYNAMIC_STEMS = new TreeSet<>();
    private static final Set<String> DYNAMIC_FULL_IDS = new TreeSet<>();
    private static volatile boolean initialized = false;

    private static final String[] FAMILY_MARKERS = {
        "_planks", "_log", "_wood", "_stairs", "_slab", "_fence", "_fence_gate",
        "_door", "_trapdoor", "_button", "_pressure_plate", "_sign", "_hanging_sign",
        "_leaves", "_sapling", "_wall", "_bricks", "_tiles", "_pillar",
        "_wool", "_carpet", "_concrete", "_terracotta", "_glazed_terracotta",
        "_stained_glass", "_stained_glass_pane",
        "_bed", "_candle", "_shulker_box", "_casing", "_mosaic"
    };

    private RemapSuggestionProvider() {}

    private static synchronized void ensureInitialized() {
        if (initialized) return;
        try {
            for (Identifier id : Registries.BLOCK.getIds()) {
                String path = id.getPath();
                String ns = id.getNamespace();
                String fullId = id.toString();

                DYNAMIC_FULL_IDS.add(fullId);

                for (String marker : FAMILY_MARKERS) {
                    int markerIdx = path.indexOf(marker);
                    if (markerIdx > 0) {
                        String stem = path.substring(0, markerIdx);
                        if (stem.startsWith("stripped_")) stem = stem.substring("stripped_".length());
                        if (stem.startsWith("waxed_")) stem = stem.substring("waxed_".length());
                        if (stem.startsWith("potted_")) stem = stem.substring("potted_".length());

                        if (!stem.isEmpty()) {
                            addStemAndPlural(stem);
                            if (!"minecraft".equals(ns)) {
                                addStemAndPlural(ns + ":" + stem);
                            }
                        }
                    }
                }
            }
            initialized = true;
        } catch (Throwable ignored) {
        }
    }

    private static void addStemAndPlural(String stem) {
        DYNAMIC_STEMS.add(stem);
        if (stem.endsWith("ch") || stem.endsWith("sh")) {
            DYNAMIC_STEMS.add(stem + "es");
        } else if (stem.endsWith("y")) {
            DYNAMIC_STEMS.add(stem.substring(0, stem.length() - 1) + "ies");
        } else if (!stem.endsWith("s")) {
            DYNAMIC_STEMS.add(stem + "s");
        }
    }

    public static CompletableFuture<Suggestions> suggest(CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        ensureInitialized();

        String rawInput = builder.getRemaining();
        String lowerInput = rawInput.toLowerCase(Locale.ROOT);

        int lastGt = rawInput.lastIndexOf('>');
        if (lastGt >= 0) {
            String query = rawInput.substring(lastGt + 1).trim().toLowerCase(Locale.ROOT);
            SuggestionsBuilder subBuilder = builder.createOffset(builder.getStart() + lastGt + 1);
            suggestCandidates(ctx.getSource(), query, subBuilder, false);
            return subBuilder.buildFuture();
        }

        int lastSpace = rawInput.lastIndexOf(' ');
        if (lastSpace >= 0) {
            String query = rawInput.substring(lastSpace + 1).trim().toLowerCase(Locale.ROOT);
            SuggestionsBuilder subBuilder = builder.createOffset(builder.getStart() + lastSpace + 1);
            suggestCandidates(ctx.getSource(), query, subBuilder, false);
            return subBuilder.buildFuture();
        }

        suggestCandidates(ctx.getSource(), lowerInput.trim(), builder, true);
        return builder.buildFuture();
    }

    private static void suggestCandidates(ServerCommandSource source, String query, SuggestionsBuilder builder, boolean isFromToken) {
        Set<String> suggested = new HashSet<>();
        int count = 0;
        final int limit = 60;

        try {
            ServerPlayerEntity player = source.getPlayer();
            if (player != null) {
                SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
                if (sel != null && sel.isComplete()) {
                    BlockPos3i p1 = sel.getPos1();
                    BlockPos3i p2 = sel.getPos2();
                    if (p1 != null && p2 != null) {
                        int minX = Math.min(p1.getX(), p2.getX());
                        int maxX = Math.max(p1.getX(), p2.getX());
                        int minY = Math.min(p1.getY(), p2.getY());
                        int maxY = Math.max(p1.getY(), p2.getY());
                        int minZ = Math.min(p1.getZ(), p2.getZ());
                        int maxZ = Math.max(p1.getZ(), p2.getZ());

                        int stepX = Math.max(1, (maxX - minX) / 4);
                        int stepY = Math.max(1, (maxY - minY) / 4);
                        int stepZ = Math.max(1, (maxZ - minZ) / 4);

                        for (int x = minX; x <= maxX; x += stepX) {
                            for (int y = minY; y <= maxY; y += stepY) {
                                for (int z = minZ; z <= maxZ; z += stepZ) {
                                    BlockState state = source.getWorld().getBlockState(new BlockPos(x, y, z));
                                    if (state.isAir()) continue;
                                    Identifier blockId = Registries.BLOCK.getId(state.getBlock());
                                    String idStr = blockId.toString();
                                    String path = blockId.getPath();

                                    for (String marker : FAMILY_MARKERS) {
                                        int mIdx = path.indexOf(marker);
                                        if (mIdx > 0) {
                                            String stem = path.substring(0, mIdx);
                                            if (stem.startsWith("stripped_")) stem = stem.substring("stripped_".length());
                                            if (stem.startsWith("waxed_")) stem = stem.substring("waxed_".length());
                                            if (stem.startsWith("potted_")) stem = stem.substring("potted_".length());
                                            if (!stem.isEmpty() && (query.isEmpty() || stem.startsWith(query)) && suggested.add(stem)) {
                                                builder.suggest(stem);
                                                if (isFromToken) builder.suggest(stem + ">");
                                                count++;
                                            }
                                        }
                                    }

                                    if ((query.isEmpty() || idStr.startsWith(query)) && suggested.add(idStr)) {
                                        builder.suggest(idStr);
                                        count++;
                                    }
                                    if (count >= 15) break;
                                }
                                if (count >= 15) break;
                            }
                            if (count >= 15) break;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}

        for (String stem : DYNAMIC_STEMS) {
            if (query.isEmpty() || stem.startsWith(query)) {
                if (suggested.add(stem)) {
                    builder.suggest(stem);
                    if (isFromToken && stem.equals(query)) {
                        builder.suggest(stem + ">");
                    }
                    if (++count >= limit) return;
                }
            }
        }

        if (!query.isEmpty()) {
            for (String fullId : DYNAMIC_FULL_IDS) {
                if (!fullId.startsWith("minecraft:") && fullId.startsWith(query)) {
                    if (suggested.add(fullId)) {
                        builder.suggest(fullId);
                        if (++count >= limit) return;
                    }
                }
            }
        }
    }
}
