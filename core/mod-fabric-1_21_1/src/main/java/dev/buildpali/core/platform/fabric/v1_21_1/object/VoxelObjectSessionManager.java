package dev.buildpali.core.platform.fabric.v1_21_1.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer;
import dev.buildpali.core.logic.object.PlacementBatch;
import dev.buildpali.core.logic.object.VoxelObjectBaker;
import dev.buildpali.core.logic.object.VoxelObjectPlacement;
import java.util.function.Consumer;
import java.util.function.Function;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BlockUpdates;
import java.util.function.UnaryOperator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Each player's objects, the selected ones, and where each now stands (its placement, in one dimension), so edits re-bake losslessly.
 *
 * <p>Parts:
 * <ul>
 *   <li>what a player has: {@link #registerObjects}, {@link #registerArchiveObjects}, {@link #getObjects};</li>
 *   <li>which stand in the player's dimension: {@link #here}, {@link #elsewhere}; edits touch no others;</li>
 *   <li>which are selected: {@link #select}, {@link #selectNext}, {@link #findObjectAt};</li>
 *   <li>edits of the selected, each one undo step: {@link #edit}, {@link #place}, {@link #remove};</li>
 *   <li>undo: {@link #snapshot}, {@link #restore}.</li>
 * </ul>
 */
public final class VoxelObjectSessionManager {

    private static final VoxelObjectSessionManager INSTANCE = new VoxelObjectSessionManager();

    // Map: Player UUID -> Map: Object ID -> VoxelObject
    private final Map<String, Map<String, VoxelObject>> playerObjects = new ConcurrentHashMap<>();

    // Player UUID -> the keys of the selected objects, the main one first; no entry when none is
    private final Map<String, List<String>> selectedObjects = new ConcurrentHashMap<>();

    // Player UUID -> object key -> what the object last wrote and what lay beneath it
    private final Map<String, Map<String, VoxelObjectPlacement>> placements = new ConcurrentHashMap<>();

    private VoxelObjectSessionManager() {}

    public static VoxelObjectSessionManager getInstance() {
        return INSTANCE;
    }

    /** An object found in the world where it stands, with its bake; {@link #standing} makes one on any thread. */
    record Standing(VoxelObject object, VoxelObjectPlacement placement) {}

    /** {@code object} as it stands in {@code dimension}: its blocks are there, what lay beneath them is unknown (air). */
    static Standing standing(VoxelObject object, String dimension) {
        return new Standing(object, VoxelObjectPlacement.scanned(VoxelObjectBaker.bake(object, bakeOptions())).in(dimension));
    }

    /** The name a placement remembers {@code world} by, such as {@code minecraft:the_nether}. */
    static String dimension(World world) {
        return world.getRegistryKey().getValue().toString();
    }

    /** The dimension the object of this key stands in when that is not {@code player}'s, else null (also when it stands nowhere yet). */
    public String elsewhere(ServerPlayerEntity player, String key) {
        Map<String, VoxelObjectPlacement> placed = placements.get(player.getUuidAsString());
        VoxelObjectPlacement p = placed == null ? null : placed.get(key);
        return p == null || p.world() == null || p.world().equals(dimension(player.getWorld())) ? null : p.world();
    }

    /** The other dimension the first of these objects that stands in one is in, or null. */
    public String elsewhere(ServerPlayerEntity player, Collection<String> keys) {
        for (String key : keys) {
            String dimension = elsewhere(player, key);
            if (dimension != null) return dimension;
        }
        return null;
    }

    /** The player's objects without those that stand in another dimension. */
    public Map<String, VoxelObject> here(ServerPlayerEntity player) {
        Map<String, VoxelObject> here = new LinkedHashMap<>(getObjects(player.getUuidAsString()));
        here.keySet().removeIf(key -> elsewhere(player, key) != null);
        return here;
    }

    /**
     * Makes a scan's objects the player's, in place of those they had, and selects the first.
     */
    void registerObjects(String playerUuid, List<Standing> objects) {
        Map<String, VoxelObject> map = new LinkedHashMap<>();
        int index = 1;
        Map<String, VoxelObjectPlacement> placed = new ConcurrentHashMap<>();
        for (Standing found : objects) {
            String key = "obj-" + index++;
            map.put(key, found.object());
            placed.put(key, found.placement());
        }
        playerObjects.put(playerUuid, map);
        placements.put(playerUuid, placed);

        if (!map.isEmpty()) {
            selectedObjects.put(playerUuid, List.of(map.keySet().iterator().next()));
        } else {
            selectedObjects.remove(playerUuid);
        }
    }

    /**
     * Registers loaded archive objects for a player session, preserving original IDs where unique.
     */
    public void registerArchiveObjects(String playerUuid, List<VoxelObject> objects) {
        Map<String, VoxelObject> map = new LinkedHashMap<>();
        int fallbackIndex = 1;
        for (VoxelObject obj : objects) {
            if (obj == null) continue;
            String key = obj.id();
            if (key == null || key.trim().isEmpty() || map.containsKey(key)) {
                do {
                    key = "obj-" + fallbackIndex++;
                } while (map.containsKey(key));
            }
            map.put(key, obj);
        }
        playerObjects.put(playerUuid, map);
        placements.remove(playerUuid);   // loaded, not placed: the first edit places it

        if (!map.isEmpty()) {
            selectedObjects.put(playerUuid, List.of(map.keySet().iterator().next()));
        } else {
            selectedObjects.remove(playerUuid);
        }
    }

    /**
     * Returns all registered objects in the player's session in insertion order.
     */
    public List<VoxelObject> getObjectList(String playerUuid) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        return (map == null || map.isEmpty())
            ? Collections.emptyList()
            : new ArrayList<>(map.values());
    }

    /**
     * Gets all registered objects for the player.
     */
    public Map<String, VoxelObject> getObjects(String playerUuid) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        return map != null ? Collections.unmodifiableMap(map) : Collections.emptyMap();
    }

    /**
     * Selects an object by key or index.
     */
    public VoxelObject selectObject(String playerUuid, String keyOrIndex) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        if (map == null || map.isEmpty()) return null;

        // Try direct key
        if (map.containsKey(keyOrIndex)) {
            selectedObjects.put(playerUuid, List.of(keyOrIndex));
            return map.get(keyOrIndex);
        }

        // Try numeric index (1-based)
        try {
            int idx = Integer.parseInt(keyOrIndex) - 1;
            List<String> keys = new ArrayList<>(map.keySet());
            if (idx >= 0 && idx < keys.size()) {
                String targetKey = keys.get(idx);
                selectedObjects.put(playerUuid, List.of(targetKey));
                return map.get(targetKey);
            }
        } catch (NumberFormatException ignored) {}

        return null;
    }

    /**
     * Gets the currently selected object for the player.
     */
    public VoxelObject getSelectedObject(String playerUuid) {
        String selectedKey = getSelectedObjectId(playerUuid);
        if (selectedKey == null) return null;

        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        return map != null ? map.get(selectedKey) : null;
    }

    /** The key of the main selected object, or null. */
    public String getSelectedObjectId(String playerUuid) {
        List<String> keys = selectedObjects.get(playerUuid);
        return keys == null ? null : keys.get(0);
    }

    /** The keys of all selected objects, the main one first. */
    public List<String> getSelectedIds(String playerUuid) {
        return selectedObjects.getOrDefault(playerUuid, List.of());
    }

    /** Selects the objects of these keys; none given deselects. */
    public void select(String playerUuid, Collection<String> keys) {
        if (keys.isEmpty()) selectedObjects.remove(playerUuid);
        else selectedObjects.put(playerUuid, List.copyOf(keys));
    }

    public void deselect(String playerUuid) {
        selectedObjects.remove(playerUuid);
    }

    public Map.Entry<String, VoxelObject> selectNext(String playerUuid) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        if (map == null || map.isEmpty()) return null;
        List<String> keys = new ArrayList<>(map.keySet());
        String cur = getSelectedObjectId(playerUuid);
        int idx = cur != null ? keys.indexOf(cur) : -1;
        int nextIdx = (idx + 1) % keys.size();
        String nextKey = keys.get(nextIdx);
        selectedObjects.put(playerUuid, List.of(nextKey));
        return new AbstractMap.SimpleEntry<>(nextKey, map.get(nextKey));
    }

    public Map.Entry<String, VoxelObject> selectPrev(String playerUuid) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        if (map == null || map.isEmpty()) return null;
        List<String> keys = new ArrayList<>(map.keySet());
        String cur = getSelectedObjectId(playerUuid);
        int idx = cur != null ? keys.indexOf(cur) : 0;
        int prevIdx = (idx - 1 + keys.size()) % keys.size();
        String prevKey = keys.get(prevIdx);
        selectedObjects.put(playerUuid, List.of(prevKey));
        return new AbstractMap.SimpleEntry<>(prevKey, map.get(prevKey));
    }


    /** Bake options with the full Minecraft block-state rules; block-entity data is seen through its data key. */
    public static VoxelObjectBaker.Options bakeOptions() {
        return new VoxelObjectBaker.Options(MinecraftStateTransformer.INSTANCE, VoxelObjectBaker.ENTITY_DATA);
    }

    private VoxelObjectPlacement placementOf(String playerUuid, String key, VoxelObject obj) {
        Map<String, VoxelObjectPlacement> m = placements.get(playerUuid);
        VoxelObjectPlacement p = m != null ? m.get(key) : null;
        return p != null ? p : VoxelObjectPlacement.empty();
    }

    private void putPlacement(String playerUuid, String key, VoxelObjectPlacement p) {
        placements.computeIfAbsent(playerUuid, k -> new ConcurrentHashMap<>()).put(key, p);
    }

    /**
     * Finds which of the player's objects in their dimension is at or encompasses the given block position: first a
     * block it placed, then the box around its placement.
     */
    public Map.Entry<String, VoxelObject> findObjectAt(ServerPlayerEntity player, BlockPos targetPos) {
        String playerUuid = player.getUuidAsString();
        Map<String, VoxelObject> map = here(player);
        if (map.isEmpty()) return null;
        BlockPos3i target = BlockPos3i.of(targetPos.getX(), targetPos.getY(), targetPos.getZ());
        Map<String, Map<BlockPos3i, ClipboardBlockEntry>> placed = new LinkedHashMap<>();
        for (Map.Entry<String, VoxelObject> entry : map.entrySet()) {
            VoxelObjectPlacement p = placementOf(playerUuid, entry.getKey(), entry.getValue());
            Map<BlockPos3i, ClipboardBlockEntry> blocks = p.lastBake() != null ? p.lastBake().blocks()
                : VoxelObjectBaker.bake(entry.getValue(), bakeOptions()).blocks();
            if (blocks.containsKey(target)) return entry;
            placed.put(entry.getKey(), blocks);
        }
        for (Map.Entry<String, VoxelObject> entry : map.entrySet()) {
            int[] box = bounds(placed.get(entry.getKey()).keySet());
            if (box != null && target.getX() >= box[0] && target.getX() <= box[3] && target.getY() >= box[1]
                && target.getY() <= box[4] && target.getZ() >= box[2] && target.getZ() <= box[5]) {
                return entry;
            }
        }
        return null;
    }

    /** The world box (min x, y, z, max x, y, z) where the selected object now stands, or null. */
    public int[] placedBounds(String playerUuid, String key, VoxelObject obj) {
        VoxelObjectPlacement p = placementOf(playerUuid, key, obj);
        return bounds(p.lastBake() != null ? p.lastBake().blocks().keySet()
            : VoxelObjectBaker.bake(obj, bakeOptions()).blocks().keySet());
    }

    private static int[] bounds(Collection<BlockPos3i> cells) {
        if (cells.isEmpty()) return null;
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (BlockPos3i p : cells) {
            b[0] = Math.min(b[0], p.getX()); b[1] = Math.min(b[1], p.getY()); b[2] = Math.min(b[2], p.getZ());
            b[3] = Math.max(b[3], p.getX()); b[4] = Math.max(b[4], p.getY()); b[5] = Math.max(b[5], p.getZ());
        }
        return b;
    }

    /** What an object edit did, or why it wrote nothing. */
    public static final class EditResult {
        public enum Status { OK, NOTHING_SELECTED, ONE_ONLY, ELSEWHERE, DRIFT_REFUSED, DATA_REFUSED, PAIR_REFUSED }

        public final Status status;
        public final int written;
        public final int placed;
        public final int absorbed;
        public final int drifted;
        public final int dataDuplicates;
        public final int dataLosses;
        /** Two-block pairs (bed, double chest, door) the bake could not keep together. */
        public final int pairConflicts;
        /** The object edited, the first when there were several, or the one it was refused for. */
        public final VoxelObject object;
        /** How many objects were edited. */
        public int objects = 1;
        /** For {@link Status#ELSEWHERE}: the dimension a selected object stands in, not the player's. */
        public String dimension;
        /** The box whose block shapes (fence and pane connections, stair corners) are recomputed after the write. */
        BlockPos3i[] reshape;
        final java.util.concurrent.CompletableFuture<?> commit;

        EditResult(Status status, int written, int placed, int absorbed, int drifted, int dataDuplicates, int dataLosses,
                   VoxelObject object, java.util.concurrent.CompletableFuture<?> commit) {
            this(status, written, placed, absorbed, drifted, dataDuplicates, dataLosses, 0, object, commit);
        }

        EditResult(Status status, int written, int placed, int absorbed, int drifted, int dataDuplicates, int dataLosses,
                   int pairConflicts, VoxelObject object, java.util.concurrent.CompletableFuture<?> commit) {
            this.pairConflicts = pairConflicts;
            this.commit = commit;
            this.status = status;
            this.written = written;
            this.placed = placed;
            this.absorbed = absorbed;
            this.drifted = drifted;
            this.dataDuplicates = dataDuplicates;
            this.dataLosses = dataLosses;
            this.object = object;
        }

        static EditResult of(Status s) {
            return new EditResult(s, 0, 0, 0, 0, 0, 0, null, null);
        }
    }

    /** One player's objects, placements and selected key at a moment; all parts are immutable values. */
    private static final class ObjectState {
        final Map<String, VoxelObject> objects;
        final Map<String, VoxelObjectPlacement> placements;
        final List<String> selected;

        ObjectState(Map<String, VoxelObject> objects, Map<String, VoxelObjectPlacement> placements, List<String> selected) {
            this.objects = objects;
            this.placements = placements;
            this.selected = selected;
        }
    }

    /** The player's objects now, for an object edit's undo (see {@code UnifiedHistoryService.SelSnapshot}). */
    public Object snapshot(String playerUuid) {
        Map<String, VoxelObject> m = playerObjects.get(playerUuid);
        Map<String, VoxelObjectPlacement> p = placements.get(playerUuid);
        return new ObjectState(m != null ? new LinkedHashMap<>(m) : new LinkedHashMap<>(),
            p != null ? new HashMap<>(p) : new HashMap<>(), selectedObjects.get(playerUuid));
    }

    /** Puts back what {@link #snapshot} returned: the objects' transforms and placements match the undone world. */
    public void restore(String playerUuid, Object snapshot) {
        if (!(snapshot instanceof ObjectState)) return;
        ObjectState s = (ObjectState) snapshot;
        playerObjects.put(playerUuid, new LinkedHashMap<>(s.objects));
        placements.put(playerUuid, new ConcurrentHashMap<>(s.placements));
        if (s.selected != null) selectedObjects.put(playerUuid, s.selected);
        else selectedObjects.remove(playerUuid);
    }

    /**
     * Applies {@code edit} to each selected object and re-bakes them into the world, as one undoable edit that also
     * puts the objects back on undo; {@code report} gets the outcome once the job has run.
     *
     * <p>The job runs in the player's edit order, so it reads the world after their earlier edits. Order: world edits
     * inside an object's footprint since its last bake are absorbed into its source when that bake was a bijection,
     * otherwise nothing is written; then the edit; then the bake, refused if it would double or lose block-entity
     * data; then only the changed cells are written, ground the objects leave gets its underlay back. One object
     * refused, and none is written; one that stands in another dimension than the player is refused too. With {@code copy} the results are new objects and the originals stay.
     * {@code edit} gives null for an object it does not touch.
     *
     * @param several whether the edit makes sense on more than one object; without it, more than one is refused
     */
    public void edit(ServerPlayerEntity player, UnaryOperator<VoxelObject> edit, boolean copy, boolean several, Consumer<EditResult> report) {
        SessionEditRunner.inOrder(player, true, () -> {
            EditResult r = editNow(player, edit, copy, several);
            report.accept(r);
            if (r.reshape != null) BlockUpdates.update(player, false, r.reshape, true);   // runs after this write
            return r.commit;
        });
    }

    private EditResult editNow(ServerPlayerEntity player, UnaryOperator<VoxelObject> edit, boolean copy, boolean several) {
        String playerUuid = player.getUuidAsString();
        Map<String, VoxelObject> map = playerObjects.getOrDefault(playerUuid, Map.of());
        List<String> keys = new ArrayList<>(getSelectedIds(playerUuid));
        keys.retainAll(map.keySet());
        if (keys.isEmpty()) return EditResult.of(EditResult.Status.NOTHING_SELECTED);
        if (keys.size() > 1 && !several) return EditResult.of(EditResult.Status.ONE_ONLY);
        String elsewhere = elsewhere(player, keys);
        if (elsewhere != null) {
            EditResult refused = EditResult.of(EditResult.Status.ELSEWHERE);
            refused.dimension = elsewhere;
            return refused;
        }

        ServerWorld world = (ServerWorld) player.getWorld();
        Function<BlockPos3i, Block> reader = new FabricWorldAccess(world)::getBlock;
        List<String> edited = new ArrayList<>();
        List<VoxelObject> results = new ArrayList<>();
        List<VoxelObjectPlacement> from = new ArrayList<>();
        List<VoxelObjectBaker.Bake> to = new ArrayList<>();
        Set<BlockPos3i> trees = new HashSet<>();
        int absorbed = 0, placed = 0;
        boolean turned = false;
        for (String key : keys) {
            VoxelObject current = map.get(key);
            VoxelObjectPlacement placement = placementOf(playerUuid, key, current);
            if (!copy) {
                Map<BlockPos3i, Block> drift = placement.drift(reader);
                if (!drift.isEmpty()) {
                    VoxelObject taken = placement.absorb(current, drift, MinecraftStateTransformer.INSTANCE);
                    if (taken == null) {
                        return new EditResult(EditResult.Status.DRIFT_REFUSED, 0, 0, 0, drift.size(), 0, 0, current, null);
                    }
                    current = taken;
                    absorbed += drift.size();
                }
            }
            VoxelObject next = edit.apply(current);
            if (next == null) continue;
            VoxelObjectBaker.Bake bake = VoxelObjectBaker.bake(next, bakeOptions());
            if (bake.dataDuplicates() == 0 && bake.dataLosses() == 0 && bake.collisions() == 0 && bake.pairConflicts() > 0) {
                return new EditResult(EditResult.Status.PAIR_REFUSED, 0, 0, absorbed, 0, 0, 0, bake.pairConflicts(), current, null);
            }
            if (!bake.ok()) {
                return new EditResult(EditResult.Status.DATA_REFUSED, 0, 0, absorbed, 0, bake.dataDuplicates(),
                    bake.dataLosses(), current, null);
            }
            edited.add(key);
            results.add(next);
            to.add(bake);
            placed += bake.blocks().size();
            turned |= !next.transform().quarterTurnsOnly();
            if (copy) continue;
            from.add(placement);
            if (current.objectType() == VoxelObjectType.TREE) trees.addAll(placement.underlay().keySet());
        }
        if (edited.isEmpty()) return EditResult.of(EditResult.Status.NOTHING_SELECTED);

        PlacementBatch batch = PlacementBatch.of(from, to, reader);
        AsyncEditSession session = write(player, world, batch.writes(), trees);
        List<String> now = new ArrayList<>();
        for (int i = 0; i < edited.size(); i++) {
            String key = copy ? freeKey(map) : edited.get(i);
            map.put(key, results.get(i));
            putPlacement(playerUuid, key, batch.after().get(i).in(dimension(world)));
            now.add(key);
        }
        if (copy) select(playerUuid, now);
        EditResult done = new EditResult(EditResult.Status.OK, batch.writes().size(), placed, absorbed, 0, 0, 0,
            results.get(0), session.commit());
        done.objects = edited.size();
        // Sheared cells meet new neighbours: connection states (fences, panes, walls, stair corners) are recomputed
        // from the world. Quarter turns and moves turn them exactly with the block states.
        if (turned && !batch.writes().isEmpty()) done.reshape = grownBox(batch.writes().keySet());
        return done;
    }

    /** A session with {@code writes}, and grass where they take trees (standing in {@code trees}) off dirt; not yet committed. */
    private static AsyncEditSession write(ServerPlayerEntity player, ServerWorld world, Map<BlockPos3i, Block> writes, Set<BlockPos3i> trees) {
        AsyncEditSession session = SessionEditRunner.newSession(player);
        writes.forEach(session::setBlock);
        Map<BlockPos3i, Block> ofTrees = new HashMap<>();
        for (BlockPos3i p : trees) if (writes.containsKey(p)) ofTrees.put(p, writes.get(p));
        TreeFooting.regrown(world, ofTrees).forEach((p, grass) -> {
            if (!writes.containsKey(p)) session.setBlock(p, grass);
        });
        return session;
    }

    private static String freeKey(Map<String, VoxelObject> map) {
        String key = "obj-" + (map.size() + 1);
        while (map.containsKey(key)) key = key + "b";
        return key;
    }

    /**
     * Places {@code obj} as a new object next to the player's others and selects it (a shape kept with
     * {@code object=true}): what its cells held becomes its underlay, and the write is one undoable edit that also
     * takes the object away on undo. Unlike {@link #registerObjects} it keeps the objects already registered.
     */
    public void place(ServerPlayerEntity player, VoxelObject obj, Consumer<EditResult> report) {
        SessionEditRunner.inOrder(player, true, () -> {
            String playerUuid = player.getUuidAsString();
            FabricWorldAccess access = new FabricWorldAccess((ServerWorld) player.getWorld());
            VoxelObjectBaker.Bake bake = VoxelObjectBaker.bake(obj, bakeOptions());
            VoxelObjectPlacement.Plan plan = VoxelObjectPlacement.empty().replan(bake, access::getBlock);
            AsyncEditSession session = SessionEditRunner.newSession(player);
            plan.writes().forEach(session::setBlock);
            Map<String, VoxelObject> map = playerObjects.computeIfAbsent(playerUuid, k -> new LinkedHashMap<>());
            String key = freeKey(map);
            map.put(key, obj);
            selectedObjects.put(playerUuid, List.of(key));
            putPlacement(playerUuid, key, plan.after().in(dimension(player.getWorld())));
            EditResult r = new EditResult(EditResult.Status.OK, plan.writes().size(), bake.blocks().size(), 0, 0, 0, 0,
                obj, session.commit());
            report.accept(r);
            return r.commit;
        });
    }

    /** The box around {@code cells}, one block bigger each way (their neighbours' shapes change too). */
    private static BlockPos3i[] grownBox(Iterable<BlockPos3i> cells) {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (BlockPos3i p : cells) {
            b[0] = Math.min(b[0], p.getX()); b[1] = Math.min(b[1], p.getY()); b[2] = Math.min(b[2], p.getZ());
            b[3] = Math.max(b[3], p.getX()); b[4] = Math.max(b[4], p.getY()); b[5] = Math.max(b[5], p.getZ());
        }
        return new BlockPos3i[]{BlockPos3i.of(b[0] - 1, b[1] - 1, b[2] - 1), BlockPos3i.of(b[3] + 1, b[4] + 1, b[5] + 1)};
    }

    /** What {@link #remove} took away; {@code left}: blocks at the objects' places that somebody put there since. */
    public record Removed(int objects, int blocks, int left) {}

    /**
     * Takes the objects {@code which} picks (by key, among those in the player's dimension) out of the world: their
     * blocks give way to what lay beneath (air for a scanned object), as one undoable edit that also brings the objects
     * back, and they are unregistered. A block that is not the object's any more stays.
     */
    public void remove(ServerPlayerEntity player, Function<Map<String, VoxelObject>, Collection<String>> which, Consumer<Removed> report) {
        SessionEditRunner.inOrder(player, true, () -> {
            String playerUuid = player.getUuidAsString();
            Map<String, VoxelObject> map = playerObjects.getOrDefault(playerUuid, Map.of());
            List<VoxelObjectPlacement> from = new ArrayList<>();
            Set<BlockPos3i> trees = new HashSet<>();
            Set<String> gone = new LinkedHashSet<>();
            Map<String, VoxelObject> here = here(player);
            gone.addAll(here.keySet());
            gone.retainAll(new HashSet<>(which.apply(here)));
            for (String key : gone) {
                VoxelObjectPlacement p = placementOf(playerUuid, key, map.get(key));
                from.add(p);
                if (map.get(key).objectType() == VoxelObjectType.TREE) trees.addAll(p.underlay().keySet());
            }
            if (gone.isEmpty()) {
                report.accept(new Removed(0, 0, 0));
                return null;
            }
            ServerWorld world = (ServerWorld) player.getWorld();
            PlacementBatch batch = PlacementBatch.removal(from, new FabricWorldAccess(world)::getBlock);
            AsyncEditSession session = write(player, world, batch.writes(), trees);
            map.keySet().removeAll(gone);
            Map<String, VoxelObjectPlacement> placed = placements.get(playerUuid);
            if (placed != null) placed.keySet().removeAll(gone);
            List<String> left = new ArrayList<>(getSelectedIds(playerUuid));
            left.removeAll(gone);
            select(playerUuid, left);
            report.accept(new Removed(gone.size(), batch.writes().size(), batch.left()));
            return session.commit();
        });
    }
}
