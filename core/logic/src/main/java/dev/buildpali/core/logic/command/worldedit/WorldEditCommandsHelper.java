package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommand;
import dev.buildpali.core.logic.command.worldedit.shape.ShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.ShapeCommandContext;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.edit.pattern.PatternParser;


import dev.buildpali.api.shape.Shape;
import dev.buildpali.core.logic.edit.pattern.SingleBlockPattern;
import dev.buildpali.core.logic.shape.SdfShape;
import dev.buildpali.core.logic.shape.ShapeTransform;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.mask.Mask;

import java.util.concurrent.CompletableFuture;
import java.util.function.IntFunction;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Helper class containing common logic, noise generation, and utility methods
 * for ShapeCommand and SelectionCommand implementations.
 */
public class WorldEditCommandsHelper {

    public static CompletableFuture<CommandResult> applyShape(
            ShapeCommandContext context,
            Shape shape,
            Pattern pattern,
            IntFunction<String> successMessageFn) {
        try {
            Mask activeMask = context.getActiveMask();
            Mask globalMask = context.getGlobalMask();
            if (shape instanceof SdfShape && context.getTransform().isIdentity()
                    && activeMask == null && globalMask == null
                    && pattern instanceof SingleBlockPattern && !pattern.readsCurrentBlock()) {
                Block single = ((SingleBlockPattern) pattern).getBlock();
                if (single != null && ((SdfShape) shape).submitDirect(context.getSession(), single) >= 0) {
                    return context.getSession().commit().thenApply(result ->
                        new CommandResult(true, successMessageFn.apply(result.getSuccessCount())));
                }
            }

            List<BlockPos3i> positions = shape.generatePositions()
                    .collect(Collectors.toList());
            try {
                positions = context.getTransform().apply(positions, context.getAnchor());
            } catch (IllegalStateException tooBig) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.shape_too_big",
                    "cells", tooBig.getMessage(), "limit", String.valueOf(ShapeTransform.MAX_CELLS)));
            }

            for (BlockPos3i pos : positions) {
                if (activeMask != null || globalMask != null) {
                    Block cur = context.getWorldAccess().getBlock(pos);
                    String curId = cur != null ? cur.getId() : "minecraft:air";
                    if (activeMask != null && !activeMask.test(pos, curId)) continue;
                    if (globalMask != null && !globalMask.test(pos, curId)) continue;
                }
                context.getSession().setBlockWithPattern(pos, pattern);
            }

            return context.getSession().commit().thenApply(result ->
                    new CommandResult(true, successMessageFn.apply(result.getSuccessCount()))
            );
        } catch (Exception e) {
            CompletableFuture<CommandResult> failed = new CompletableFuture<>();
            failed.completeExceptionally(e);
            return failed;
        }
    }

    // ========== New Selection Command API ==========

    public static class SelectionParseResult {
        private final Pattern pattern;
        private final CompletableFuture<CommandResult> error;

        private SelectionParseResult(Pattern pattern, CompletableFuture<CommandResult> error) {
            this.pattern = pattern;
            this.error = error;
        }

        public static SelectionParseResult ok(Pattern pattern) {
            return new SelectionParseResult(pattern, null);
        }

        public static SelectionParseResult error(String key, Object... args) {
            return new SelectionParseResult(null, CompletableFuture.completedFuture(CommandResult.refused(key, args)));
        }

        public boolean ok() { return pattern != null; }
        public Pattern pattern() { return pattern; }
        public CompletableFuture<CommandResult> error() { return error; }
    }

    /**
     * Parse a block pattern string safely.
     */
    public static SelectionParseResult parseSelectionPattern(String raw, BlockProvider blockProvider) {
        try {
            Pattern pattern = PatternParser.parse(
                raw,
                blockProvider::getBlock
            );
            return SelectionParseResult.ok(pattern);
        } catch (IllegalArgumentException e) {
            return SelectionParseResult.error("msg.engine.bad_pattern", "detail", e);
        }
    }

    // ========== Block Checks ==========

    public static boolean isAir(Block block) {
        if (block == null) return true;
        String id = block.getId();
        return Block.isAirId(id);
    }

    public static boolean isLiquid(Block block) {
        if (block == null) return false;
        String id = block.getId();
        return id.contains("water") || id.contains("lava");
    }

    public static boolean isDirtLike(Block block) {
        if (block == null) return false;
        String id = block.getId();
        return id.contains("dirt") || id.contains("grass_path") || id.contains("podzol") || id.contains("mycelium") || id.contains("farmland");
    }

    // ========== Block Resolving ==========

    public static Block resolveBlock(BlockProvider blockProvider, String id) {
        Block b = blockProvider.getBlock(id);
        if (b == null && !id.contains(":")) b = blockProvider.getBlock("minecraft:" + id);
        if (b == null && id.startsWith("minecraft:")) b = blockProvider.getBlock(id.substring(10));
        return b;
    }

    // ========== Block Placing Helpers ==========

    public static int findTopSolidY(WorldAccess worldAccess, int x, int z, int minY, int maxY) {
        for (int y = maxY; y >= minY; y--) {
            Block b = worldAccess.getBlockSnapshot(x, y, z);
            if (!isAir(b)) {
                return y;
            }
        }
        return minY - 1;
    }

    public static void setBlockIfWithin(AsyncEditSession session, WorldAccess worldAccess,
                                        Mask activeMask, Mask globalMask, BlockPos3i pos, Block block) {
        if (activeMask != null || globalMask != null) {
            Block cur = worldAccess.getBlockSnapshot(pos.getX(), pos.getY(), pos.getZ());
            String curId = cur != null ? cur.getId() : "minecraft:air";
            if (activeMask != null && !activeMask.test(pos, curId)) return;
            if (globalMask != null && !globalMask.test(pos, curId)) return;
        }
        session.setBlock(pos, block);
    }

    // ========== Noise Generation Helpers ==========

    /** Constructs the seeded field once per operation, then samples by coordinate in any order. */
    public static java.util.function.DoubleBinaryOperator noiseField(String type, long seed, String rng) {
        final long fieldSeed;
        switch (rng) {
            case "java": fieldSeed = new java.util.Random(seed).nextLong(); break;
            case "splitmix64": fieldSeed = new java.util.SplittableRandom(seed).nextLong(); break;
            default: throw new IllegalArgumentException("Unknown rng: " + rng);
        }
        dev.buildpali.core.logic.edit.NoiseKind kind = dev.buildpali.core.logic.edit.NoiseKind.of(type);
        if (kind == null) throw new IllegalArgumentException("Unknown noise: " + type);
        return kind.field(fieldSeed);
    }

    public static double sampleNoise(String type, double x, double z, long seed) {
        return noiseField(type, seed, "java").applyAsDouble(x, z);
    }

    public static double sampleNoise3D(double x, double y, double z, long seed) {
        double total = 0, amp = 1, freq = 1, maxAmp = 0;
        for (int i = 0; i < 3; i++) {
            total += valueNoise3D(x * freq, y * freq, z * freq, seed + i * 1000) * amp;
            maxAmp += amp; amp *= 0.5; freq *= 2.0;
        }
        return total / maxAmp;
    }

    public static double valueNoise2D(double x, double z, long seed) {
        int xi = (int)Math.floor(x), zi = (int)Math.floor(z);
        double xf = x - xi, zf = z - zi;
        double u = fade(xf), v = fade(zf);
        double n00 = hash2D(xi,   zi,   seed);
        double n10 = hash2D(xi+1, zi,   seed);
        double n01 = hash2D(xi,   zi+1, seed);
        double n11 = hash2D(xi+1, zi+1, seed);
        return lerp(v, lerp(u, n00, n10), lerp(u, n01, n11));
    }

    public static double valueNoise3D(double x, double y, double z, long seed) {
        int xi = (int)Math.floor(x), yi = (int)Math.floor(y), zi = (int)Math.floor(z);
        double xf = x - xi, yf = y - yi, zf = z - zi;
        double u = fade(xf), v = fade(yf), w = fade(zf);
        double n000 = hash3D(xi,   yi,   zi,   seed), n100 = hash3D(xi+1, yi,   zi,   seed);
        double n010 = hash3D(xi,   yi+1, zi,   seed), n110 = hash3D(xi+1, yi+1, zi,   seed);
        double n001 = hash3D(xi,   yi,   zi+1, seed), n101 = hash3D(xi+1, yi,   zi+1, seed);
        double n011 = hash3D(xi,   yi+1, zi+1, seed), n111 = hash3D(xi+1, yi+1, zi+1, seed);
        return lerp(w, lerp(v, lerp(u, n000, n100), lerp(u, n010, n110)),
                       lerp(v, lerp(u, n001, n101), lerp(u, n011, n111)));
    }

    public static double voronoiNoise2D(double x, double z, long seed) {
        int xi = (int)Math.floor(x), zi = (int)Math.floor(z);
        double minDist = Double.MAX_VALUE;
        for (int cx = xi - 1; cx <= xi + 1; cx++)
            for (int cz = zi - 1; cz <= zi + 1; cz++) {
                double px = cx + (hash2D(cx, cz, seed) * 0.5 + 0.5);
                double pz = cz + (hash2D(cx, cz, seed + 9973) * 0.5 + 0.5);
                double d = (x - px) * (x - px) + (z - pz) * (z - pz);
                if (d < minDist) minDist = d;
            }
        return Math.min(1.0, Math.sqrt(minDist)) * 2.0 - 1.0;
    }

    public static double hash2D(int x, int z, long seed) {
        long n = seed ^ (x * 374761393L) ^ (z * 668265263L);
        n = (n ^ (n >> 13)) * 1274126177L;
        return (double)((n ^ (n >> 16)) & 0xFFFFFFL) / 0x800000L - 1.0;
    }

    public static double hash3D(int x, int y, int z, long seed) {
        long n = seed ^ (x * 374761393L) ^ (y * 1013904223L) ^ (z * 668265263L);
        n = (n ^ (n >> 13)) * 1274126177L;
        return (double)((n ^ (n >> 16)) & 0xFFFFFFL) / 0x800000L - 1.0;
    }

    public static double fade(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }
    public static double lerp(double t, double a, double b) { return a + t * (b - a); }
}
