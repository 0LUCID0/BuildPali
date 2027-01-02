package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.ClipboardPattern;
import dev.buildpali.core.logic.edit.pattern.HandPattern;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.core.logic.edit.pattern.HotbarPattern;
import dev.buildpali.core.logic.edit.PlayerEditState;
import java.util.ArrayList;
import java.util.List;

/**
 * Binds what per-player patterns read before an edit: the block in hand ({@code hand},
 * {@code #hand}), the inventory ({@code slot(5)}) and the clipboard ({@code #clipboard}, {@code #copy}). Nothing bound them,
 * so those patterns kept every block as it was. The clipboard is tiled over world
 * coordinates, as WorldEdit does: the block at (x, y, z) is the clipboard's at (x, y, z)
 * modulo its size.
 */
public final class PatternBindings {

    private static final Block AIR = new PlatformBlock("minecraft:air", Collections.emptyMap(), null);
    /** Last clipboard tiled per player, reused while the player's clipboard is the same object. */
    private static final Map<String, Tiled> TILED = new ConcurrentHashMap<>();

    private PatternBindings() {}

    public static void bindFor(ServerPlayerEntity player) {
        bindFor(player, firstCorner(player));
    }

    /** The first corner {@code player}'s selection has now: an edit takes it when it is issued, as it may start later. */
    public static BlockPos3i firstCorner(ServerPlayerEntity player) {
        SelectionService sel = player == null ? null : BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        return sel == null ? null : sel.getPos1();
    }

    /** {@link #bindFor(ServerPlayerEntity)} for an edit issued when the selection's first corner was {@code pos1}. */
    public static void bindFor(ServerPlayerEntity player, BlockPos3i pos1) {
        if (player == null) return;
        String id = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
        Map<HandPattern.Source, Block> held = new EnumMap<>(HandPattern.Source.class);
        if (player.getMainHandStack().getItem() instanceof BlockItem b) held.put(HandPattern.Source.HAND, blockOf(b));
        if (player.getOffHandStack().getItem() instanceof BlockItem b) held.put(HandPattern.Source.OFFHAND, blockOf(b));
        PatternBiomes.writesFor(player);
        HandPattern.bind(id, held);
        HandPattern.bindCorner(id, pos1);
        Map<Integer, Block> slots = new HashMap<>();
        for (int slot = 0; slot < HandPattern.SLOTS; slot++) {
            if (player.getInventory().getStack(slot).getItem() instanceof BlockItem b) slots.put(slot, blockOf(b));
        }
        HandPattern.bindSlots(id, slots);
        // FAWE's #hotbar: the blocks in the nine hotbar slots
        List<String> hotbar = new ArrayList<>();
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getStack(slot).getItem() instanceof BlockItem hb) {
                hotbar.add(Registries.BLOCK.getId(hb.getBlock()).toString());
            }
        }
        HotbarPattern.bind(id, hotbar);
        // #gradient runs across the selection box
        if (sel != null && sel.isComplete()) PlayerEditState.bindSelection(id, sel.getMin(), sel.getMax());
        else PlayerEditState.bindSelection(id, null, null);

        Tiled tiled = current(id);
        if (tiled == null) ClipboardPattern.unbind(id);
        else ClipboardPattern.bind(id, tiled, BlockPos3i.ORIGIN);
    }

    /** The current copy in world coordinates, even when no pattern has been used since copying. */
    public static java.util.function.Function<BlockPos3i, Block> clipboardAtOrigin(String id) {
        Tiled tiled = current(id);
        return tiled == null ? null : tiled.inPlace();
    }

    private static Tiled current(String id) {
        Clipboard cb = BuildPaliCoreFabricMod.getPlayerClipboard(id);
        if (cb == null || cb.getBlockCount() == 0) {
            TILED.remove(id);
            return null;
        }
        return TILED.compute(id, (key, old) -> old != null && old.source == cb ? old : new Tiled(cb));
    }

    private static Block blockOf(BlockItem item) {
        return new PlatformBlock(Registries.BLOCK.getId(item.getBlock()).toString());
    }

    /**
     * The clipboard tiled over world coordinates. The block map is built on the first read, so
     * commands that never use {@code #clipboard} (a paste, a set) don't copy the clipboard.
     */
    private static final class Tiled implements ClipboardPattern.ClipboardAccessor {
        final Clipboard source;
        private volatile Map<Long, Block> blocks;
        private int sizeX, sizeY, sizeZ, lowX, lowY, lowZ;

        Tiled(Clipboard cb) {
            this.source = cb;
        }

        private Map<Long, Block> blocks() {
            Map<Long, Block> b = blocks;
            if (b == null) {
                synchronized (this) {
                    b = blocks;
                    if (b == null) blocks = b = build();
                }
            }
            return b;
        }

        private Map<Long, Block> build() {
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            List<ClipboardBlockEntry> entries = new ArrayList<>();
            source.streamBlocks().forEach(entries::add);
            for (var e : entries) {
                BlockPos3i p = e.position();
                if (p == null || e.block() == null) continue;
                minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
                minY = Math.min(minY, p.getY()); maxY = Math.max(maxY, p.getY());
                minZ = Math.min(minZ, p.getZ()); maxZ = Math.max(maxZ, p.getZ());
            }
            lowX = minX;
            lowY = minY;
            lowZ = minZ;
            sizeX = Math.max(1, maxX - minX + 1);
            sizeY = Math.max(1, maxY - minY + 1);
            sizeZ = Math.max(1, maxZ - minZ + 1);
            Map<Long, Block> map = new HashMap<>(entries.size() * 2);
            for (var e : entries) {
                BlockPos3i p = e.position();
                if (p == null || e.block() == null) continue;
                map.put(key(p.getX() - minX, p.getY() - minY, p.getZ() - minZ), e.block());
            }
            return map;
        }

        /** The block copied from a world position, null outside what was copied. */
        java.util.function.Function<BlockPos3i, Block> inPlace() {
            BlockPos3i from = source.getOrigin() == null ? BlockPos3i.ORIGIN : source.getOrigin();
            return p -> {
                Map<Long, Block> map = blocks();
                int x = p.getX() - from.getX() - lowX, y = p.getY() - from.getY() - lowY, z = p.getZ() - from.getZ() - lowZ;
                return x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ ? null : map.get(key(x, y, z));
            };
        }

        private static long key(int x, int y, int z) {
            return ((long) x << 42) ^ ((long) y << 21) ^ z;
        }

        @Override
        public Block getFullBlockAt(BlockPos3i rel) {
            Map<Long, Block> map = blocks();
            Block b = map.get(key(Math.floorMod(rel.getX(), sizeX), Math.floorMod(rel.getY(), sizeY),
                Math.floorMod(rel.getZ(), sizeZ)));
            return b != null ? b : AIR;   // a cell the clipboard didn't keep was air
        }

        @Override
        public String getBlockAt(BlockPos3i rel) {
            return getFullBlockAt(rel).getId();
        }
    }
}
