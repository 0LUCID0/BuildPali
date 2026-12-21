package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.CompositeMask;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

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
        return drain(player, radius, null, null);
    }

    /** Removes every water/lava block within {@code radius} of {@code center} (or player if null). */
    public static int drain(ServerPlayerEntity player, int radius, BlockPos3i center) {
        return drain(player, radius, center, null);
    }

    /** Removes every water/lava block within {@code radius} of {@code center}, respecting {@code maskExpr} and global mask. */
    public static int drain(ServerPlayerEntity player, int radius, BlockPos3i center, String maskExpr) {
        return replaceSphere(player, radius, center, (p, id) -> id.contains("water") || id.contains("lava"), id -> AIR, maskExpr);
    }

    /**
     * Turns flowing water back into still source blocks within {@code radius}.
     * Flowing fluid carries a non-zero {@code level}; rewriting the block without
     * that property leaves a source block.
     */
    public static int fixWater(ServerPlayerEntity player, int radius) {
        return fixWater(player, radius, null, null);
    }

    /** Same as {@link #fixWater(ServerPlayerEntity, int)}, centered at {@code center} (or player if null). */
    public static int fixWater(ServerPlayerEntity player, int radius, BlockPos3i center) {
        return fixWater(player, radius, center, null);
    }

    /** Same as {@link #fixWater(ServerPlayerEntity, int, BlockPos3i)}, respecting {@code maskExpr} and global mask. */
    public static int fixWater(ServerPlayerEntity player, int radius, BlockPos3i center, String maskExpr) {
        return replaceSphere(player, radius, center, (p, id) -> id.contains("water"), id -> "minecraft:water", maskExpr);
    }

    /** Same as {@link #fixWater} for lava. */
    public static int fixLava(ServerPlayerEntity player, int radius) {
        return fixLava(player, radius, null, null);
    }

    /** Same as {@link #fixLava(ServerPlayerEntity, int)}, centered at {@code center} (or player if null). */
    public static int fixLava(ServerPlayerEntity player, int radius, BlockPos3i center) {
        return fixLava(player, radius, center, null);
    }

    /** Same as {@link #fixLava(ServerPlayerEntity, int, BlockPos3i)}, respecting {@code maskExpr} and global mask. */
    public static int fixLava(ServerPlayerEntity player, int radius, BlockPos3i center, String maskExpr) {
        return replaceSphere(player, radius, center, (p, id) -> id.contains("lava"), id -> "minecraft:lava", maskExpr);
    }

    /** Turns flowing water and lava back into still source blocks within {@code radius}. */
    public static int fixLiquid(ServerPlayerEntity player, int radius, BlockPos3i center, String maskExpr) {
        return replaceSphere(player, radius, center,
            (p, id) -> id.contains("water") || id.contains("lava"),
            id -> id.contains("lava") ? "minecraft:lava" : "minecraft:water",
            maskExpr);
    }

    // --------------------------------------------------------------- removal

    /** Clears a {@code size}-wide column above the player, up to {@code height}. */
    public static int removeAbove(ServerPlayerEntity player, int size, int height) {
        return removeAbove(player, size, height, null, null);
    }

    /** Clears a {@code size}-wide column above {@code center} (or player if null), up to {@code height}. */
    public static int removeAbove(ServerPlayerEntity player, int size, int height, BlockPos3i center) {
        return removeAbove(player, size, height, center, null);
    }

    /** Clears a {@code size}-wide column above {@code center}, respecting {@code maskExpr} and global mask. */
    public static int removeAbove(ServerPlayerEntity player, int size, int height, BlockPos3i center, String maskExpr) {
        return removeColumn(player, size, height, true, center, maskExpr);
    }

    /** Clears a {@code size}-wide column below the player, down to {@code depth}. */
    public static int removeBelow(ServerPlayerEntity player, int size, int depth) {
        return removeBelow(player, size, depth, null, null);
    }

    /** Clears a {@code size}-wide column below {@code center} (or player if null), down to {@code depth}. */
    public static int removeBelow(ServerPlayerEntity player, int size, int depth, BlockPos3i center) {
        return removeBelow(player, size, depth, center, null);
    }

    /** Clears a {@code size}-wide column below {@code center}, respecting {@code maskExpr} and global mask. */
    public static int removeBelow(ServerPlayerEntity player, int size, int depth, BlockPos3i center, String maskExpr) {
        return removeColumn(player, size, depth, false, center, maskExpr);
    }

    /** Removes blocks matching {@code maskExprArg} within {@code radius} of the player. */
    public static int removeNear(ServerPlayerEntity player, String maskExprArg, int radius) {
        return removeNear(player, maskExprArg, radius, null, null);
    }

    /** Removes blocks matching {@code maskExprArg} within {@code radius} of {@code center} (or player if null). */
    public static int removeNear(ServerPlayerEntity player, String maskExprArg, int radius, BlockPos3i center) {
        return removeNear(player, maskExprArg, radius, center, null);
    }

    /** Removes blocks matching {@code maskExprArg} within {@code radius} of {@code center}, respecting {@code maskExpr} and global mask. */
    public static int removeNear(ServerPlayerEntity player, String maskExprArg, int radius, BlockPos3i center, String maskExpr) {
        return replaceSphere(player, radius, center, fromFilter(maskExprArg), id -> AIR, maskExpr);
    }

    /** Replaces blocks matching {@code fromId} with {@code toId} within {@code radius}. */
    public static int replaceNear(ServerPlayerEntity player, String fromId, String toId, int radius) {
        return replaceNear(player, fromId, toId, radius, null, null);
    }

    /** Replaces blocks matching {@code fromId} with {@code toId} within {@code radius} of {@code center} (or player if null). */
    public static int replaceNear(ServerPlayerEntity player, String fromId, String toId, int radius, BlockPos3i center) {
        return replaceNear(player, fromId, toId, radius, center, null);
    }

    /** Replaces blocks matching {@code fromId} with {@code toId} within {@code radius} of {@code center}, respecting {@code maskExpr} and global mask. */
    public static int replaceNear(ServerPlayerEntity player, String fromId, String toId, int radius, BlockPos3i center, String maskExpr) {
        final String targetId = normalise(toId);
        return replaceSphere(player, radius, center, fromFilter(fromId), id -> targetId, maskExpr);
    }

    /** Compiles the source mask before visiting any blocks, including every alternative in a list. */
    static Mask fromFilter(String fromId) {
        String trimmed = fromId == null ? "" : fromId.trim();
        List<String> parts = MaskParser.splitTop(trimmed, ',', false);
        if (parts.size() == 1) parts = MaskParser.splitTop(trimmed, '|', true);
        if (parts.size() > 1) {
            List<Mask> alternatives = new ArrayList<>();
            for (String part : parts) {
                if (!part.isBlank()) alternatives.add(fromFilter(part));
            }
            return CompositeMask.or(alternatives.toArray(new Mask[0]));
        }
        if (trimmed.equals("*")) {
            throw new InputException("msg.near.replace.star_filter", "Use existing() to match non-air blocks.");
        }
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("existing()") || trimmed.equalsIgnoreCase("!air()")
                || trimmed.equalsIgnoreCase("#existing") || trimmed.equalsIgnoreCase("!#air")) {
            return (p, id) -> !Block.isAirId(id);
        }
        if (trimmed.equalsIgnoreCase("air()") || trimmed.equalsIgnoreCase("#air")) return (p, id) -> Block.isAirId(id);
        return MaskParser.parse(trimmed);
    }

    // ------------------------------------------------------------------ fill

    /**
     * Flood-fills horizontally and downward up to {@code depth} layers from the player through air, bounded by {@code radius}.
     */
    public static int fill(ServerPlayerEntity player, String blockId, int radius, int depth) {
        return fill(player, blockId, radius, depth, null, null);
    }

    /**
     * Flood-fills horizontally and downward up to {@code depth} layers from {@code center} (or player when null) through air.
     */
    public static int fill(ServerPlayerEntity player, String patternExpr, int radius, int depth, BlockPos3i center) {
        return fill(player, patternExpr, radius, depth, center, null);
    }

    /**
     * Flood-fills horizontally and downward up to {@code depth} layers from {@code center}, respecting {@code maskExpr} and global mask.
     */
    public static int fill(ServerPlayerEntity player, String patternExpr, int radius, int depth, BlockPos3i center, String maskExpr) {
        if (player == null || radius < 1 || depth < 1) return 0;
        Pattern pattern = PatternParser.parse(patternExpr, ShapeBlockResolver::resolveBlock);
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);
        BlockPos3i start = center != null ? center : playerPos(player);
        // read and written as the player's next job, after the edits issued before this one
        return SessionEditRunner.applyReading(player, session -> {
            Mask playerMask = resolvePlayerMask(player, access, start, maskExpr, SessionEditRunner.seedFor(player.getUuidAsString()));
            int minY = Math.max(world.getBottomY(), start.getY() - depth + 1);

            Set<BlockPos3i> filled = new HashSet<>();
            Deque<BlockPos3i> queue = new ArrayDeque<>();
            queue.add(start);
            int visits = 0;
            long r2 = BlockSampling.reachSquared(radius);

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
            if (playerMask != null) filled.removeIf(p -> !playerMask.test(p, idOf(access.getBlock(p))));
            if (filled.isEmpty()) return 0;

            for (BlockPos3i p : filled) session.setBlockWithPattern(p, pattern);
            return filled.size();
        });
    }

    /**
     * Flood-fills outward from the player through air, bounded by {@code radius}.
     * Expansion is 6-connected and stops at any solid block, which is what makes
     * this useful for filling a cave or a room without touching its walls.
     */
    public static int fillRecursive(ServerPlayerEntity player, String blockId, int radius) {
        return fillRecursive(player, blockId, radius, null, null);
    }

    /**
     * Flood-fills outward from {@code center} (or player when null) through air, bounded by {@code radius}.
     */
    public static int fillRecursive(ServerPlayerEntity player, String blockId, int radius, BlockPos3i center) {
        return fillRecursive(player, blockId, radius, center, null);
    }

    /**
     * Flood-fills outward from {@code center} through air, bounded by {@code radius} and respecting {@code maskExpr} and global mask.
     */
    public static int fillRecursive(ServerPlayerEntity player, String patternExpr, int radius, BlockPos3i center, String maskExpr) {
        if (player == null || radius < 1) return 0;
        Pattern pattern = PatternParser.parse(patternExpr, ShapeBlockResolver::resolveBlock);
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);
        BlockPos3i start = center != null ? center : playerPos(player);
        // read and written as the player's next job, after the edits issued before this one
        return SessionEditRunner.applyReading(player, session -> {
            Mask playerMask = resolvePlayerMask(player, access, start, maskExpr, SessionEditRunner.seedFor(player.getUuidAsString()));

            Set<BlockPos3i> filled = new HashSet<>();
            Deque<BlockPos3i> queue = new ArrayDeque<>();
            queue.add(start);
            int visits = 0;
            long r2 = BlockSampling.reachSquared(radius);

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
            if (playerMask != null) filled.removeIf(p -> !playerMask.test(p, idOf(access.getBlock(p))));
            if (filled.isEmpty()) return 0;

            for (BlockPos3i p : filled) session.setBlockWithPattern(p, pattern);
            return filled.size();
        });
    }

    // --------------------------------------------------------------- helpers

    /**
     * Resolves and binds the intersection of a per-command {@code maskExpr} and the player's global mask, or
     * returns {@code null} when neither is set.
     */
    public static Mask resolvePlayerMask(ServerPlayerEntity player, WorldAccess world, BlockPos3i centre,
                                         String maskExpr, long seed) {
        if (player == null) return null;
        String playerId = player.getUuidAsString();
        String localExpr = (maskExpr != null && !maskExpr.isBlank()) ? maskExpr.trim() : null;
        var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        String gmaskExpr = sel != null ? sel.getGlobalMaskExpression() : null;
        if (gmaskExpr != null && gmaskExpr.isBlank()) gmaskExpr = null;
        if (localExpr == null && gmaskExpr == null) return null;

        Mask m1 = localExpr != null ? MaskParser.parse(localExpr) : null;
        Mask m2 = gmaskExpr != null ? MaskParser.parse(gmaskExpr) : null;
        Mask combined = (m1 != null && m2 != null) ? CompositeMask.and(m1, m2) : (m1 != null ? m1 : m2);
        boolean hasSel = sel != null && sel.isComplete();
        return MaskBinding.bind(combined, world,
            hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null, centre, playerId, seed);
    }

    private record PendingWrite(BlockPos3i pos, String blockId) {}

    /** Rewrites every matching block in a sphere around {@code customCentre} (or player if null). */
    private static int replaceSphere(ServerPlayerEntity player, int radius, BlockPos3i customCentre,
                                     Mask matcher, Function<String, String> replacer, String maskExpr) {
        if (player == null || radius < 1) return 0;
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);
        BlockPos3i centre = customCentre != null ? customCentre : playerPos(player);
        // read and written as the player's next job, after the edits issued before this one
        return SessionEditRunner.applyReading(player, session -> {
            String playerId = player.getUuidAsString();
            long seed = SessionEditRunner.seedFor(playerId);

            Mask playerMask = resolvePlayerMask(player, access, centre, maskExpr, seed);
            Mask combined = playerMask != null ? CompositeMask.and(matcher, playerMask) : matcher;
            var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
            boolean hasSel = sel != null && sel.isComplete();
            Mask bound = MaskBinding.bind(combined, access,
                hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null, centre, playerId, seed);
            List<PendingWrite> hits = new ArrayList<>();
            long r2 = BlockSampling.reachSquared(radius);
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
                        if (b == null) continue;
                        String id = idOf(b);
                        if (bound.test(p, id)) hits.add(new PendingWrite(p, replacer.apply(id)));
                    }
                }
            }
            if (hits.isEmpty()) return 0;

            for (PendingWrite w : hits) session.setBlock(w.pos(), new FabricBlockImpl(w.blockId()));
            return hits.size();
        });
    }

    private static int removeColumn(ServerPlayerEntity player, int size, int extent, boolean above,
                                    BlockPos3i customCentre, String maskExpr) {
        if (player == null || size < 1) return 0;
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);
        BlockPos3i centre = customCentre != null ? customCentre : playerPos(player);
        // read and written as the player's next job, after the edits issued before this one
        return SessionEditRunner.applyReading(player, session -> {
            Mask playerMask = resolvePlayerMask(player, access, centre, maskExpr, SessionEditRunner.seedFor(player.getUuidAsString()));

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
                        Block b = access.getBlock(p);
                        String id = idOf(b);
                        if (Block.isAirId(id)) continue;
                        if (playerMask != null && !playerMask.test(p, id)) continue;
                        hits.add(p);
                    }
                }
            }
            if (hits.isEmpty()) return 0;

            Block air = new FabricBlockImpl(AIR);
            for (BlockPos3i p : hits) session.setBlock(p, air);
            return hits.size();
        });
    }

    private static BlockPos3i playerPos(ServerPlayerEntity player) {
        return BlockPos3i.of((int) Math.floor(player.getX()),
                             (int) Math.floor(player.getY()),
                             (int) Math.floor(player.getZ()));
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
