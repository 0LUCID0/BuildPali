package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BiomeEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * The biomes of a copied box: read at the copy ({@code biomes=true}) and painted after a paste's blocks. The game keeps
 * one biome for 4x4x4 blocks, so a paste paints every such cell its box reaches, by the block nearest the cell's middle.
 */
final class ClipboardBiomes {

    private ClipboardBiomes() {}

    /** The biome at each cell of {@code clipboard}'s box; null when it was copied without them. */
    static Function<BlockPos3i, String> of(Clipboard clipboard) {
        return clipboard instanceof ClipboardImpl impl ? impl.biomes() : null;
    }

    /** min..max's biomes as they are now, by position from min. */
    static Function<BlockPos3i, String> read(ServerWorld world, BlockPos3i min, BlockPos3i max) {
        FabricWorldAccess access = new FabricWorldAccess(world);
        Map<BlockPos3i, String> cells = new HashMap<>();
        for (int x = min.getX() >> 2; x <= max.getX() >> 2; x++)
            for (int y = min.getY() >> 2; y <= max.getY() >> 2; y++)
                for (int z = min.getZ() >> 2; z <= max.getZ() >> 2; z++) {
                    BlockPos3i cell = BlockPos3i.of(x, y, z);
                    cells.put(cell, access.cellBiome(x, y, z));
                }
        return p -> cells.get(BlockPos3i.of((min.getX() + p.getX()) >> 2, (min.getY() + p.getY()) >> 2, (min.getZ() + p.getZ()) >> 2));
    }

    /** Paints them where {@code clipboard} went, as a step of the player's history; not where their land protection forbids. */
    static void paste(ServerPlayerEntity player, Clipboard clipboard, BlockPos3i target) {
        Function<BlockPos3i, String> biomes = of(clipboard);
        if (biomes == null) return;
        ServerWorld world = player.getServerWorld();
        var land = FabricLandProtectionService.checkerFor(world, player);
        ClipboardBounds box = ((ClipboardImpl) clipboard).biomeBox();
        BlockPos3i low = box.getMin(), high = box.getMax();
        int x0 = target.getX() + low.getX(), y0 = target.getY() + low.getY(), z0 = target.getZ() + low.getZ();
        int x1 = target.getX() + high.getX(), y1 = target.getY() + high.getY(), z1 = target.getZ() + high.getZ();
        Map<BlockPos3i, String> painted = new HashMap<>();
        for (int qx = x0 >> 2; qx <= x1 >> 2; qx++)
            for (int qy = y0 >> 2; qy <= y1 >> 2; qy++)
                for (int qz = z0 >> 2; qz <= z1 >> 2; qz++) {
                    int x = middle(qx, x0, x1), y = middle(qy, y0, y1), z = middle(qz, z0, z1);
                    if (!land.canModify(x, y, z)) continue;
                    String biome = biomes.apply(BlockPos3i.of(x - target.getX(), y - target.getY(), z - target.getZ()));
                    if (biome != null) painted.put(BlockPos3i.of(x, y, z), biome);
                }
        var change = BiomeEdits.paintAt(world, player.getUuidAsString(), painted);
        var history = CommandServices.getHistoryService();
        if (change != null && history != null) history.record(player.getUuidAsString(), change);
    }

    private static int middle(int cell, int from, int to) {
        return Math.max(from, Math.min(to, (cell << 2) + 2));
    }
}
