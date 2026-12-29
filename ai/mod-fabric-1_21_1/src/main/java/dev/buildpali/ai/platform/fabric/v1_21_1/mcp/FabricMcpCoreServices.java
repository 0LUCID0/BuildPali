package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.shape.ShapeRegistry;
import dev.buildpali.api.spi.BrushRegistry;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.ConfigAccess;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.spi.SelectionAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The core's selections, clipboards and history as the MCP tools read and change them, so that an assistant works on the
 * same ones as the player.
 */
public class FabricMcpCoreServices implements CoreServices {

    private final InMemoryCommandRegistry commandRegistry = new InMemoryCommandRegistry();

    @Override
    public SelectionAccess getSelection(String playerId) {
        return BuildPaliCoreFabricMod.getPlayerSelection(normalizePlayerId(playerId));
    }

    @Override
    public ClipboardAccess getClipboard(String playerId) {
        return new PlayerClipboard(normalizePlayerId(playerId));
    }

    @Override
    public HistoryService getHistoryService() {
        return CommandRegistryState.getHistoryService();
    }

    @Override public BatchQueue createBatchQueue(WorldAccess worldAccess) { return null; }
    @Override public CommandRegistry getCommandRegistry() { return commandRegistry; }
    @Override public BrushRegistry getBrushRegistry() { return null; }
    @Override public Scheduler getScheduler() { return null; }
    @Override public ConfigAccess getConfig() { return null; }
    @Override public ShapeRegistry getShapeRegistry() { return null; }

    private static String normalizePlayerId(String playerId) {
        return (playerId == null || playerId.trim().isEmpty()) ? "mcp-default" : playerId;
    }

    private static Map<BlockPos3i, String> clipboardToMap(Clipboard clipboard) {
        if (clipboard == null) {
            return Collections.emptyMap();
        }
        Map<BlockPos3i, String> map = new LinkedHashMap<>();
        clipboard.streamBlocks().forEach((ClipboardBlockEntry entry) -> {
            if (entry != null && entry.position() != null && entry.block() != null) {
                map.put(entry.position(), entry.block().getId());
            }
        });
        return map;
    }

    private static Map<BlockPos3i, String> rotateMap(
            Map<BlockPos3i, String> data, BlockPos3i origin, int angleDegrees) {
        if (data == null || data.isEmpty()) {
            return Collections.emptyMap();
        }
        int steps = Math.floorMod(angleDegrees / 90, 4);
        if (steps == 0) {
            return new LinkedHashMap<>(data);
        }
        int ox = origin != null ? origin.getX() : 0;
        int oy = origin != null ? origin.getY() : 0;
        int oz = origin != null ? origin.getZ() : 0;
        Map<BlockPos3i, String> rotated = new LinkedHashMap<>();
        for (Map.Entry<BlockPos3i, String> entry : data.entrySet()) {
            int dx = entry.getKey().getX() - ox;
            int dy = entry.getKey().getY() - oy;
            int dz = entry.getKey().getZ() - oz;
            int rx = dx;
            int rz = dz;
            for (int i = 0; i < steps; i++) {
                int nextX = -rz;
                int nextZ = rx;
                rx = nextX;
                rz = nextZ;
            }
            rotated.put(BlockPos3i.of(ox + rx, oy + dy, oz + rz), entry.getValue());
        }
        return rotated;
    }

    private static Map<BlockPos3i, String> flipMap(
            Map<BlockPos3i, String> data, BlockPos3i origin, String axis) {
        if (data == null || data.isEmpty() || axis == null) {
            return data == null ? Collections.emptyMap() : new LinkedHashMap<>(data);
        }
        String norm = axis.trim().toLowerCase(java.util.Locale.ROOT);
        int ox = origin != null ? origin.getX() : 0;
        int oy = origin != null ? origin.getY() : 0;
        int oz = origin != null ? origin.getZ() : 0;
        Map<BlockPos3i, String> flipped = new LinkedHashMap<>();
        for (Map.Entry<BlockPos3i, String> entry : data.entrySet()) {
            int dx = entry.getKey().getX() - ox;
            int dy = entry.getKey().getY() - oy;
            int dz = entry.getKey().getZ() - oz;
            if ("x".equals(norm) || "east".equals(norm) || "west".equals(norm)) {
                dx = -dx;
            } else if ("y".equals(norm) || "up".equals(norm) || "down".equals(norm)) {
                dy = -dy;
            } else if ("z".equals(norm) || "north".equals(norm) || "south".equals(norm)) {
                dz = -dz;
            }
            flipped.put(BlockPos3i.of(ox + dx, oy + dy, oz + dz), entry.getValue());
        }
        return flipped;
    }

    private static final class PlayerClipboard implements ClipboardAccess {
        private final String playerId;

        private PlayerClipboard(String playerId) {
            this.playerId = playerId;
        }

        @Override
        public Map<BlockPos3i, String> getData() {
            return clipboardToMap(toClipboard());
        }

        @Override
        public BlockPos3i getOrigin() {
            Clipboard cb = toClipboard();
            return cb != null ? cb.getOrigin() : null;
        }

        @Override
        public int setData(Map<BlockPos3i, String> data, BlockPos3i origin) {
            Map<BlockPos3i, String> copy = data != null ? data : Collections.emptyMap();
            BlockPos3i safeOrigin = origin != null ? origin : BlockPos3i.ZERO;
            Clipboard cb = SimpleClipboard.fromBlockIds(copy, safeOrigin);
            fromClipboard(cb);
            return cb.getBlockCount();
        }

        @Override
        public int getSize() {
            Clipboard cb = toClipboard();
            return cb != null ? cb.getBlockCount() : 0;
        }

        @Override
        public void rotate(int angleDegrees) {
            Clipboard cb = toClipboard();
            if (cb == null) {
                return;
            }
            Map<BlockPos3i, String> rotated = rotateMap(clipboardToMap(cb), cb.getOrigin(), angleDegrees);
            setData(rotated, cb.getOrigin());
        }

        @Override
        public void flip(String axis) {
            Clipboard cb = toClipboard();
            if (cb == null) {
                return;
            }
            Map<BlockPos3i, String> flipped = flipMap(clipboardToMap(cb), cb.getOrigin(), axis);
            setData(flipped, cb.getOrigin());
        }

        @Override
        public void clear() {
            fromClipboard(null);
        }

        @Override
        public Clipboard toClipboard() {
            return BuildPaliCoreFabricMod.getPlayerClipboard(playerId);
        }

        @Override
        public void fromClipboard(Clipboard clipboard) {
            BuildPaliCoreFabricMod.setPlayerClipboard(playerId, clipboard);
        }
    }

    private static final class InMemoryCommandRegistry implements CommandRegistry {
        private final Map<String, CommandSpec> specs = new ConcurrentHashMap<>();
        private final Map<String, CommandHandler> handlers = new ConcurrentHashMap<>();

        @Override
        public void register(CommandSpec spec, CommandHandler handler) {
            Objects.requireNonNull(spec, "spec");
            String name = spec.getMeta().getName();
            specs.put(name, spec);
            if (handler != null) {
                handlers.put(name, handler);
            } else {
                handlers.remove(name);
            }
        }

        @Override public CommandSpec getCommand(String name) { return specs.get(name); }
        @Override public CommandHandler getHandler(String name) { return handlers.get(name); }
        @Override public boolean hasCommand(String name) { return specs.containsKey(name); }

        @Override
        public void unregister(String name) {
            specs.remove(name);
            handlers.remove(name);
        }
    }
}
