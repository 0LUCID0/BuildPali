package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.shape.ShapeRegistry;
import dev.buildpali.api.spi.BrushRegistry;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.ConfigAccess;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.spi.SelectionAccess;
import dev.buildpali.api.world.BlockPos3i;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@link CoreServices} implementation for {@code ai:mod-fabric-1_21_1}.
 * Bridges reflectively to {@code BuildPaliCoreFabricMod} and {@code CommandRegistryState}
 * when {@code buildpali-core} is present at runtime, and falls back to standalone
 * in-memory selection, clipboard, history, and command registries otherwise.
 */
public class FabricMcpCoreServices implements CoreServices {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-ai-mcp");

    private static final String CORE_MOD_CLASS =
            "dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod";
    private static final String CMD_STATE_CLASS =
            "dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState";

    private final Map<String, SelectionAccess> fallbackSelections = new ConcurrentHashMap<>();
    private final Map<String, ClipboardAccess> fallbackClipboards = new ConcurrentHashMap<>();
    private final InMemoryHistoryService fallbackHistory = new InMemoryHistoryService();
    private final InMemoryCommandRegistry commandRegistry = new InMemoryCommandRegistry();

    private volatile boolean bridgeResolved;
    private volatile Method getPlayerSelectionMethod;
    private volatile Method getPlayerClipboardMethod;
    private volatile Method setPlayerClipboardMethod;
    private volatile Method getHistoryServiceMethod;

    public FabricMcpCoreServices() {
        resolveCoreBridge();
    }

    @Override
    public SelectionAccess getSelection(String playerId) {
        String key = normalizePlayerId(playerId);
        resolveCoreBridge();
        if (getPlayerSelectionMethod != null) {
            try {
                Object selectionService = getPlayerSelectionMethod.invoke(null, key);
                if (selectionService != null) {
                    return new ReflectiveSelectionAccess(selectionService);
                }
            } catch (Throwable t) {
                LOG.debug("Core selection bridge lookup failed for {}: {}", key, t.toString());
            }
        }
        return fallbackSelections.computeIfAbsent(key, k -> new InMemorySelectionAccess());
    }

    @Override
    public ClipboardAccess getClipboard(String playerId) {
        String key = normalizePlayerId(playerId);
        resolveCoreBridge();
        if (getPlayerClipboardMethod != null && setPlayerClipboardMethod != null) {
            return new ReflectiveClipboardAccess(key, getPlayerClipboardMethod, setPlayerClipboardMethod);
        }
        return fallbackClipboards.computeIfAbsent(key, k -> new InMemoryClipboardAccess());
    }

    @Override
    public HistoryService getHistoryService() {
        resolveCoreBridge();
        if (getHistoryServiceMethod != null) {
            try {
                Object service = getHistoryServiceMethod.invoke(null);
                if (service instanceof HistoryService) {
                    return (HistoryService) service;
                }
            } catch (Throwable t) {
                LOG.debug("Core history bridge lookup failed: {}", t.toString());
            }
        }
        return fallbackHistory;
    }

    @Override
    public BatchQueue createBatchQueue(WorldAccess worldAccess) {
        return null;
    }

    @Override
    public CommandRegistry getCommandRegistry() {
        return commandRegistry;
    }

    @Override
    public BrushRegistry getBrushRegistry() {
        return null;
    }

    @Override
    public Scheduler getScheduler() {
        return null;
    }

    @Override
    public ConfigAccess getConfig() {
        return null;
    }

    @Override
    public ShapeRegistry getShapeRegistry() {
        return null;
    }

    public List<CommandSpec> listRegisteredCommands() {
        return commandRegistry.listSpecs();
    }

    private void resolveCoreBridge() {
        if (bridgeResolved) {
            return;
        }
        synchronized (this) {
            if (bridgeResolved) {
                return;
            }
            try {
                Class<?> coreClass = Class.forName(CORE_MOD_CLASS);
                getPlayerSelectionMethod = coreClass.getMethod("getPlayerSelection", String.class);
                getPlayerClipboardMethod = coreClass.getMethod("getPlayerClipboard", String.class);
                setPlayerClipboardMethod = coreClass.getMethod("setPlayerClipboard", String.class, Clipboard.class);
            } catch (Throwable t) {
                LOG.debug("buildpali-core mod bridge unavailable; using standalone selection/clipboard: {}", t.toString());
            }
            try {
                Class<?> cmdStateClass = Class.forName(CMD_STATE_CLASS);
                getHistoryServiceMethod = cmdStateClass.getMethod("getHistoryService");
            } catch (Throwable t) {
                LOG.debug("buildpali-core history state unavailable; using standalone history: {}", t.toString());
            }
            bridgeResolved = true;
        }
    }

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

    private static final class ReflectiveSelectionAccess implements SelectionAccess {
        private final Object delegate;
        private final Method getPos1Method;
        private final Method getPos2Method;
        private final Method setPos1Method;
        private final Method setPos2Method;
        private final Method isCompleteMethod;
        private final Method getMinMethod;
        private final Method getMaxMethod;
        private final Method clearMethod;

        private ReflectiveSelectionAccess(Object delegate) throws NoSuchMethodException {
            this.delegate = delegate;
            Class<?> cls = delegate.getClass();
            this.getPos1Method = cls.getMethod("getPos1");
            this.getPos2Method = cls.getMethod("getPos2");
            this.setPos1Method = cls.getMethod("setPos1", BlockPos3i.class);
            this.setPos2Method = cls.getMethod("setPos2", BlockPos3i.class);
            this.isCompleteMethod = cls.getMethod("isComplete");
            this.getMinMethod = cls.getMethod("getMin");
            this.getMaxMethod = cls.getMethod("getMax");
            this.clearMethod = cls.getMethod("clear");
        }

        @Override public BlockPos3i getPos1() { return (BlockPos3i) invoke(getPos1Method); }
        @Override public BlockPos3i getPos2() { return (BlockPos3i) invoke(getPos2Method); }
        @Override public void setPos1(BlockPos3i pos) { invoke(setPos1Method, pos); }
        @Override public void setPos2(BlockPos3i pos) { invoke(setPos2Method, pos); }
        @Override public boolean isComplete() { return Boolean.TRUE.equals(invoke(isCompleteMethod)); }
        @Override public BlockPos3i getMin() { return (BlockPos3i) invoke(getMinMethod); }
        @Override public BlockPos3i getMax() { return (BlockPos3i) invoke(getMaxMethod); }
        @Override public void clear() { invoke(clearMethod); }

        private Object invoke(Method method, Object... args) {
            try {
                return method.invoke(delegate, args);
            } catch (Exception e) {
                throw new IllegalStateException("Failed invoking core SelectionService." + method.getName(), e);
            }
        }
    }

    private static final class InMemorySelectionAccess implements SelectionAccess {
        private BlockPos3i pos1;
        private BlockPos3i pos2;

        @Override public synchronized BlockPos3i getPos1() { return pos1; }
        @Override public synchronized BlockPos3i getPos2() { return pos2; }
        @Override public synchronized void setPos1(BlockPos3i pos) { this.pos1 = pos; }
        @Override public synchronized void setPos2(BlockPos3i pos) { this.pos2 = pos; }
        @Override public synchronized boolean isComplete() { return pos1 != null && pos2 != null; }

        @Override
        public synchronized BlockPos3i getMin() {
            if (!isComplete()) {
                return null;
            }
            return BlockPos3i.of(
                    Math.min(pos1.getX(), pos2.getX()),
                    Math.min(pos1.getY(), pos2.getY()),
                    Math.min(pos1.getZ(), pos2.getZ()));
        }

        @Override
        public synchronized BlockPos3i getMax() {
            if (!isComplete()) {
                return null;
            }
            return BlockPos3i.of(
                    Math.max(pos1.getX(), pos2.getX()),
                    Math.max(pos1.getY(), pos2.getY()),
                    Math.max(pos1.getZ(), pos2.getZ()));
        }

        @Override
        public synchronized void clear() {
            pos1 = null;
            pos2 = null;
        }
    }

    private static final class ReflectiveClipboardAccess implements ClipboardAccess {
        private final String playerId;
        private final Method getter;
        private final Method setter;

        private ReflectiveClipboardAccess(String playerId, Method getter, Method setter) {
            this.playerId = playerId;
            this.getter = getter;
            this.setter = setter;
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
            try {
                return (Clipboard) getter.invoke(null, playerId);
            } catch (Exception e) {
                throw new IllegalStateException("Failed reading core clipboard", e);
            }
        }

        @Override
        public void fromClipboard(Clipboard clipboard) {
            try {
                setter.invoke(null, playerId, clipboard);
            } catch (Exception e) {
                throw new IllegalStateException("Failed writing core clipboard", e);
            }
        }
    }

    private static final class InMemoryClipboardAccess implements ClipboardAccess {
        private Map<BlockPos3i, String> blocks = Collections.emptyMap();
        private BlockPos3i origin;

        @Override public synchronized Map<BlockPos3i, String> getData() { return new LinkedHashMap<>(blocks); }
        @Override public synchronized BlockPos3i getOrigin() { return origin; }

        @Override
        public synchronized int setData(Map<BlockPos3i, String> data, BlockPos3i origin) {
            this.blocks = data != null ? new LinkedHashMap<>(data) : Collections.emptyMap();
            this.origin = origin != null ? origin : BlockPos3i.ZERO;
            return this.blocks.size();
        }

        @Override public synchronized int getSize() { return blocks.size(); }

        @Override
        public synchronized void rotate(int angleDegrees) {
            if (!blocks.isEmpty()) {
                this.blocks = rotateMap(blocks, origin, angleDegrees);
            }
        }

        @Override
        public synchronized void flip(String axis) {
            if (!blocks.isEmpty()) {
                this.blocks = flipMap(blocks, origin, axis);
            }
        }

        @Override
        public synchronized void clear() {
            this.blocks = Collections.emptyMap();
            this.origin = null;
        }

        @Override
        public synchronized Clipboard toClipboard() {
            if (blocks.isEmpty() && origin == null) {
                return null;
            }
            return SimpleClipboard.fromBlockIds(blocks, origin != null ? origin : BlockPos3i.ZERO);
        }

        @Override
        public synchronized void fromClipboard(Clipboard clipboard) {
            if (clipboard == null) {
                clear();
                return;
            }
            this.origin = clipboard.getOrigin();
            this.blocks = clipboardToMap(clipboard);
        }
    }

    private static final class InMemoryHistoryService implements HistoryService {
        private final Map<String, Deque<ChangeSet>> undoBySource = new ConcurrentHashMap<>();
        private final Map<String, Deque<ChangeSet>> redoBySource = new ConcurrentHashMap<>();

        @Override
        public synchronized void record(String sourceId, ChangeSet changeSet) {
            Objects.requireNonNull(sourceId, "sourceId");
            Objects.requireNonNull(changeSet, "changeSet");
            undoBySource.computeIfAbsent(sourceId, k -> new ArrayDeque<>()).push(changeSet);
            redoBySource.remove(sourceId);
        }

        @Override
        public synchronized int undo(String sourceId, int times, WorldAccess world) {
            Deque<ChangeSet> undo = undoBySource.get(sourceId);
            if (undo == null || undo.isEmpty()) {
                return 0;
            }
            Deque<ChangeSet> redo = redoBySource.computeIfAbsent(sourceId, k -> new ArrayDeque<>());
            int count = 0;
            while (count < times && !undo.isEmpty()) {
                ChangeSet cs = undo.pop();
                cs.revert(world);
                redo.push(cs);
                count++;
            }
            return count;
        }

        @Override
        public synchronized int redo(String sourceId, int times, WorldAccess world) {
            Deque<ChangeSet> redo = redoBySource.get(sourceId);
            if (redo == null || redo.isEmpty()) {
                return 0;
            }
            Deque<ChangeSet> undo = undoBySource.computeIfAbsent(sourceId, k -> new ArrayDeque<>());
            int count = 0;
            while (count < times && !redo.isEmpty()) {
                ChangeSet cs = redo.pop();
                cs.apply(world);
                undo.push(cs);
                count++;
            }
            return count;
        }

        @Override
        public synchronized void clearHistory(String sourceId) {
            undoBySource.remove(sourceId);
            redoBySource.remove(sourceId);
        }

        @Override
        public synchronized List<ChangeSet> undoList(String sourceId, int max) {
            return slice(undoBySource.get(sourceId), max);
        }

        @Override
        public synchronized List<ChangeSet> redoList(String sourceId, int max) {
            return slice(redoBySource.get(sourceId), max);
        }

        @Override
        public synchronized Set<String> sources() {
            Set<String> all = new LinkedHashSet<>(undoBySource.keySet());
            all.addAll(redoBySource.keySet());
            return Collections.unmodifiableSet(all);
        }

        private static List<ChangeSet> slice(Deque<ChangeSet> deque, int max) {
            if (deque == null || deque.isEmpty() || max <= 0) {
                return Collections.emptyList();
            }
            List<ChangeSet> out = new ArrayList<>();
            for (ChangeSet cs : deque) {
                if (out.size() >= max) {
                    break;
                }
                out.add(cs);
            }
            return out;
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

        private List<CommandSpec> listSpecs() {
            return new ArrayList<>(specs.values());
        }
    }
}
