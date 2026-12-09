package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import dev.buildpali.api.msg.InputException;
import java.util.function.Predicate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;

/**
 * Player-centred utility edits: drain, fluid fixing, bulk removal and recursive fill.
 *
 * <p>These were all registered under {@code /bp util …} but routed to
 * {@code executeShapeCommand("<name>")}, and no selection command with those ids
 * exists — so every one answered "Unknown command or invalid syntax". This supplies
 * the implementations.</p>
 *
 * <p>Every write goes through {@link SessionEditRunner}, so all of them are undoable
 * like the rest of the editor.</p>
 */
public final class UtilEditEngine {

    private static final String AIR = "minecraft:air";
    /** Bound on flood-fill expansion so a bad radius cannot run away. */
    private static final int MAX_FLOOD_VISITS = 500_000;

    private UtilEditEngine() {}

    // ---------------------------------------------------------------- fluids

    /** Removes every water/lava block within {@code radius} of the player. */
    public static int drain(ServerPlayerEntity player, int radius) {
        return drain(player, radius, null);
    }

    /** Removes every water/lava block within {@code radius} of {@code center} (or player if null). */
    public static int drain(ServerPlayerEntity player, int radius, BlockPos3i center) {
        return replaceSphere(player, radius, center, UtilEditEngine::isFluid, AIR);
    }

    /**
     * Turns flowing water back into still source blocks within {@code radius}.
     * Flowing fluid carries a non-zero {@code level}; rewriting the block without
     * that property leaves a source block.
     */
    public static int fixWater(ServerPlayerEntity player, int radius) {
        return fixWater(player, radius, null);
    }

    /** Same as {@link #fixWater(ServerPlayerEntity, int)}, centered at {@code center} (or player if null). */
    public static int fixWater(ServerPlayerEntity player, int radius, BlockPos3i center) {
        return replaceSphere(player, radius, center,
            b -> idOf(b).contains("water"), "minecraft:water");
    }

    /** Same as {@link #fixWater} for lava. */
    public static int fixLava(ServerPlayerEntity player, int radius) {
        return fixLava(player, radius, null);
    }

    /** Same as {@link #fixLava(ServerPlayerEntity, int)}, centered at {@code center} (or player if null). */
    public static int fixLava(ServerPlayerEntity player, int radius, BlockPos3i center) {
        return replaceSphere(player, radius, center,
            b -> idOf(b).contains("lava"), "minecraft:lava");
    }

    // --------------------------------------------------------------- removal

    /** Clears a {@code size}-wide column above the player, up to {@code height}. */
    public static int removeAbove(ServerPlayerEntity player, int size, int height) {
        return removeAbove(player, size, height, null);
    }

    /** Clears a {@code size}-wide column above {@code center} (or player if null), up to {@code height}. */
    public static int removeAbove(ServerPlayerEntity player, int size, int height, BlockPos3i center) {
        return removeColumn(player, size, height, true, center);
    }

    /** Clears a {@code size}-wide column below the player, down to {@code depth}. */
    public static int removeBelow(ServerPlayerEntity player, int size, int depth) {
        return removeBelow(player, size, depth, null);
    }

    /** Clears a {@code size}-wide column below {@code center} (or player if null), down to {@code depth}. */
    public static int removeBelow(ServerPlayerEntity player, int size, int depth, BlockPos3i center) {
        return removeColumn(player, size, depth, false, center);
    }

    /** Removes blocks matching {@code blockId} within {@code radius} of the player. */
    public static int removeNear(ServerPlayerEntity player, String blockId, int radius) {
        return removeNear(player, blockId, radius, null);
    }

    /** Removes blocks matching {@code blockId} within {@code radius} of {@code center} (or player if null). */
    public static int removeNear(ServerPlayerEntity player, String blockId, int radius, BlockPos3i center) {
        final String want = normalise(blockId);
        return replaceSphere(player, radius, center, b -> idOf(b).equals(want), AIR);
    }

    /** Replaces blocks matching {@code fromId} with {@code toId} within {@code radius}. */
    public static int replaceNear(ServerPlayerEntity player, String fromId, String toId, int radius) {
        return replaceNear(player, fromId, toId, radius, null);
    }

    /** Replaces blocks matching {@code fromId} with {@code toId} within {@code radius} of {@code center} (or player if null). */
    public static int replaceNear(ServerPlayerEntity player, String fromId, String toId, int radius, BlockPos3i center) {
        Predicate<String> matches = fromFilter(fromId);
        return replaceSphere(player, radius, center, b -> matches.test(idOf(b)), normalise(toId));
    }

    /** Compiles the source filter before visiting any blocks, including every alternative in a list. */
    static Predicate<String> fromFilter(String fromId) {
        String trimmed = fromId == null ? "" : fromId.trim();
        if (trimmed.indexOf(',') >= 0 || trimmed.indexOf('|') >= 0) {
            List<Predicate<String>> alternatives = new ArrayList<>();
            for (String part : trimmed.split("[,|]")) {
                if (!part.isBlank()) alternatives.add(fromFilter(part));
            }
            return id -> {
                for (Predicate<String> alternative : alternatives) {
                    if (alternative.test(id)) return true;
                }
                return false;
            };
        }
        if (trimmed.equals("*")) {
            throw new InputException("msg.near.replace.star_filter", "Use existing() to match non-air blocks.");
        }
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("existing()") || trimmed.equalsIgnoreCase("!air()")
                || trimmed.equalsIgnoreCase("#existing") || trimmed.equalsIgnoreCase("!#air")) {
            return id -> !Block.isAirId(id);
        }
        if (trimmed.equalsIgnoreCase("air()") || trimmed.equalsIgnoreCase("#air")) return Block::isAirId;
        return normalise(trimmed)::equals;
    }

    // ------------------------------------------------------------------ fill

    /**
     * Flood-fills horizontally and downward up to {@code depth} layers from the player through air, bounded by {@code radius}.
     */
    public static int fill(ServerPlayerEntity player, String blockId, int radius, int depth) {
        return fill(player, blockId, radius, depth, null);
    }

    /**
     * Flood-fills horizontally and downward up to {@code depth} layers from {@code center} (or player when null) through air.
     */
    public static int fill(ServerPlayerEntity player, String patternExpr, int radius, int depth, BlockPos3i center) {
        if (player == null || radius < 1 || depth < 1) return 0;
        Pattern pattern = PatternParser.parse(patternExpr, ShapeBlockResolver::resolveBlock);
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);
        BlockPos3i start = center != null ? center : playerPos(player);
        int minY = Math.max(world.getBottomY(), start.getY() - depth + 1);

        Set<BlockPos3i> filled = new HashSet<>();
        Deque<BlockPos3i> queue = new ArrayDeque<>();
        queue.add(start);
        int visits = 0;
        long r2 = (long) radius * radius;

        while (!queue.isEmpty() && visits < MAX_FLOOD_VISITS) {
            BlockPos3i p = queue.poll();
            visits++;
            if (filled.contains(p)) continue;
            if (p.getY() < minY || p.getY() > start.getY()) continue;
            long dx = p.getX() - start.getX();
            long dz = p.getZ() - start.getZ();
            if (dx * dx + dz * dz > r2) continue;
            if (!isAirAt(access, p)) continue;

            filled.add(p);
            queue.add(BlockPos3i.of(p.getX() + 1, p.getY(), p.getZ()));
            queue.add(BlockPos3i.of(p.getX() - 1, p.getY(), p.getZ()));
            queue.add(BlockPos3i.of(p.getX(), p.getY() - 1, p.getZ()));
            queue.add(BlockPos3i.of(p.getX(), p.getY(), p.getZ() + 1));
            queue.add(BlockPos3i.of(p.getX(), p.getY(), p.getZ() - 1));
        }
        if (filled.isEmpty()) return 0;

        SessionEditRunner.apply(player, session -> {
            for (BlockPos3i p : filled) session.setBlockWithPattern(p, pattern);
        });
        return filled.size();
    }

    /**
     * Flood-fills outward from the player through air, bounded by {@code radius}.
     * Expansion is 6-connected and stops at any solid block, which is what makes
     * this useful for filling a cave or a room without touching its walls.
     */
    public static int fillRecursive(ServerPlayerEntity player, String blockId, int radius) {
        return fillRecursive(player, blockId, radius, null);
    }

    /**
     * Flood-fills outward from {@code center} (or player when null) through air, bounded by {@code radius}.
     */
    public static int fillRecursive(ServerPlayerEntity player, String blockId, int radius, BlockPos3i center) {
        if (player == null || radius < 1) return 0;
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);
        BlockPos3i start = center != null ? center : playerPos(player);

        Set<BlockPos3i> filled = new HashSet<>();
        Deque<BlockPos3i> queue = new ArrayDeque<>();
        queue.add(start);
        int visits = 0;
        long r2 = (long) radius * radius;

        while (!queue.isEmpty() && visits < MAX_FLOOD_VISITS) {
            BlockPos3i p = queue.poll();
            visits++;
            if (filled.contains(p)) continue;
            if (distSq(p, start) > r2) continue;
            if (!isAirAt(access, p)) continue;

            filled.add(p);
            queue.add(BlockPos3i.of(p.getX() + 1, p.getY(), p.getZ()));
            queue.add(BlockPos3i.of(p.getX() - 1, p.getY(), p.getZ()));
            queue.add(BlockPos3i.of(p.getX(), p.getY() + 1, p.getZ()));
            queue.add(BlockPos3i.of(p.getX(), p.getY() - 1, p.getZ()));
            queue.add(BlockPos3i.of(p.getX(), p.getY(), p.getZ() + 1));
            queue.add(BlockPos3i.of(p.getX(), p.getY(), p.getZ() - 1));
        }
        if (filled.isEmpty()) return 0;

        final String id = normalise(blockId);
        SessionEditRunner.apply(player, session -> {
            Block block = new FabricBlockImpl(id);
            for (BlockPos3i p : filled) session.setBlock(p, block);
        });
        return filled.size();
    }

    // --------------------------------------------------------------- helpers

    private interface BlockMatcher { boolean matches(Block block); }

    /** Rewrites every matching block in a sphere around the player. */
    private static int replaceSphere(ServerPlayerEntity player, int radius,
                                     BlockMatcher matcher, String replacementId) {
        return replaceSphere(player, radius, null, matcher, replacementId);
    }

    /** Rewrites every matching block in a sphere around {@code customCentre} (or player if null). */
    private static int replaceSphere(ServerPlayerEntity player, int radius, BlockPos3i customCentre,
                                     BlockMatcher matcher, String replacementId) {
        if (player == null || radius < 1) return 0;
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);
        BlockPos3i centre = customCentre != null ? customCentre : playerPos(player);

        List<BlockPos3i> hits = new ArrayList<>();
        int r2 = radius * radius;
        int bottom = world.getBottomY();
        int top = world.getTopY() - 1;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                int y = centre.getY() + dy;
                if (y < bottom || y > top) continue;
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r2) continue;
                    BlockPos3i p = BlockPos3i.of(centre.getX() + dx, y, centre.getZ() + dz);
                    Block b = access.getBlock(p);
                    if (b != null && matcher.matches(b)) hits.add(p);
                }
            }
        }
        if (hits.isEmpty()) return 0;

        SessionEditRunner.apply(player, session -> {
            Block replacement = new FabricBlockImpl(replacementId);
            for (BlockPos3i p : hits) session.setBlock(p, replacement);
        });
        return hits.size();
    }

    private static int removeColumn(ServerPlayerEntity player, int size, int extent, boolean above, BlockPos3i customCentre) {
        if (player == null || size < 1) return 0;
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);
        BlockPos3i centre = customCentre != null ? customCentre : playerPos(player);

        // WorldEdit's convention: size is a radius-ish half-width around the player.
        int half = Math.max(0, size - 1);
        int bottom = world.getBottomY();
        int top = world.getTopY() - 1;
        int from = above ? centre.getY() : Math.max(bottom, centre.getY() - extent);
        int to   = above ? Math.min(top, centre.getY() + extent) : centre.getY();

        List<BlockPos3i> hits = new ArrayList<>();
        for (int x = centre.getX() - half; x <= centre.getX() + half; x++) {
            for (int z = centre.getZ() - half; z <= centre.getZ() + half; z++) {
                for (int y = from; y <= to; y++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    if (!isAirAt(access, p)) hits.add(p);
                }
            }
        }
        if (hits.isEmpty()) return 0;

        SessionEditRunner.apply(player, session -> {
            Block air = new FabricBlockImpl(AIR);
            for (BlockPos3i p : hits) session.setBlock(p, air);
        });
        return hits.size();
    }

    private static BlockPos3i playerPos(ServerPlayerEntity player) {
        return BlockPos3i.of((int) Math.floor(player.getX()),
                             (int) Math.floor(player.getY()),
                             (int) Math.floor(player.getZ()));
    }

    private static boolean isFluid(Block b) {
        String id = idOf(b);
        return id.contains("water") || id.contains("lava");
    }

    private static boolean isAirAt(WorldAccess access, BlockPos3i p) {
        Block b = access.getBlock(p);
        return b == null || Block.isAirId(idOf(b));
    }

    private static String idOf(Block b) {
        String id = b == null ? null : b.getId();
        return id == null ? AIR : id;
    }

    private static String normalise(String id) {
        if (id == null || id.isEmpty()) return AIR;
        String t = id.trim();
        return t.indexOf(':') >= 0 ? t : "minecraft:" + t;
    }

    private static int distSq(BlockPos3i a, BlockPos3i b) {
        int dx = a.getX() - b.getX(), dy = a.getY() - b.getY(), dz = a.getZ() - b.getZ();
        return dx * dx + dy * dy + dz * dz;
    }
}
