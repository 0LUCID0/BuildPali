package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.region.CompositeRegions;
import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The one way a selection is combined with another (new, union, subtract, intersect), for every tool: the box select
 * (box or shape), the magic select, lasso and freehand (sets of blocks), and the set commands. It was three: the
 * block tools merged block sets (a box counted as its non-air blocks, no intersect), the box select made shape
 * composites, the commands combined two boxes from a region stored by hand.
 *
 * <p>Two sets of blocks merge into one set (a freehand stroke adds a dab at a time: one flat set, not a chain of
 * unions); anything with a shape or a box combines as a composite region, so a sphere stays a sphere in it.</p>
 */
public final class SelectionCombine {

    private static final Map<String, Region> BASE = new ConcurrentHashMap<>();

    private SelectionCombine() {}

    /** The selection as a region: its shape, else its box; null with none. */
    public static Region current(SelectionService sel) {
        if (sel == null || !sel.isComplete()) return null;
        Region r = sel.getActiveRegion();
        return r != null ? r : new CuboidRegion(sel.getPos1(), sel.getPos2());
    }

    /** Keeps the player's selection now, for the next {@link #combine} (a box select pressed in a set mode). */
    public static void keepBase(ServerPlayerEntity player) {
        String id = player.getUuidAsString();
        Region base = current(BuildPaliCoreFabricMod.getPlayerSelection(id));
        if (base == null) BASE.remove(id);
        else BASE.put(id, base);
    }

    /** The selection now combined ({@code mode}) with the one kept by {@link #keepBase} (the box select let go). */
    public static void combine(ServerPlayerEntity player, String mode) {
        String id = player.getUuidAsString();
        Region base = BASE.remove(id);
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
        Region now = current(sel);
        if (base == null || now == null) return;
        apply(player, sel, base, now, mode);
    }

    /**
     * {@code addend} combined ({@code mode}: new, union, subtract, intersect) with the selection there is (a tool's result:
     * a magic select, a lasso loop, a freehand dab). {@code history}: the selection before is kept for undo.
     */
    public static void combineInto(ServerPlayerEntity player, Region addend, String mode, boolean history) {
        String id = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
        if (sel == null || addend == null) return;
        String m = mode == null ? "new" : mode;
        if (history) dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelCommandExecutor.recordSelectionHistory(id);
        Region base = "new".equals(m) ? null : current(sel);
        if (base == null) {
            if ("subtract".equals(m) || "intersect".equals(m)) return;   // nothing to take from or keep within
            set(player, sel, addend);
            return;
        }
        apply(player, sel, base, addend, m);
    }

    /**
     * The selection reshaped ({@code /bp selection refine}): {@code op} on the selection there is, whatever its shape; the
     * selection before kept for undo. Says how many blocks it has now, or why it did not.
     */
    public static int refine(ServerPlayerEntity player, String op, int a, double b) {
        String id = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
        Region now = current(sel);
        if (now == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
            return 0;
        }
        Region out;
        try {
            out = switch (op) {
                case "grow" -> dev.buildpali.core.logic.edit.SelectionRefine.grow(now, a);
                case "shrink" -> dev.buildpali.core.logic.edit.SelectionRefine.shrink(now, a);
                case "smooth" -> dev.buildpali.core.logic.edit.SelectionRefine.smooth(now, a, b);
                case "distort" -> dev.buildpali.core.logic.edit.SelectionRefine.distort(now, a, (int) b, player.getRandom().nextLong());
                case "bbox" -> dev.buildpali.core.logic.edit.SelectionRefine.boundingBox(now);
                case "hull" -> dev.buildpali.core.logic.edit.SelectionRefine.convexHull(now);
                default -> now;
            };
        } catch (dev.buildpali.core.logic.edit.SelectionRefine.TooBigException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.refine.too_big",
                "max", String.format(java.util.Locale.ROOT, "%,d", dev.buildpali.core.logic.edit.SelectionRefine.MAX_CELLS)), false);
            return 0;
        }
        if (out == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.refine.empty"), false);
            return 0;
        }
        dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelCommandExecutor.recordSelectionHistory(id);
        set(player, sel, out);
        long n = 0;
        for (var ignored : out.positions()) n++;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.refine.done", "op", op,
            "blocks", String.format(java.util.Locale.ROOT, "%,d", n)), true);
        return 1;
    }

    /** {@code base} with {@code other} by {@code mode}: the shared rule (RegionSetOps), as the editor's previews use. */
    public static Region merge(Region base, Region other, String mode) {
        return dev.buildpali.api.region.RegionSetOps.merge(base, other, mode);
    }

    private static void apply(ServerPlayerEntity player, SelectionService sel, Region base, Region other, String mode) {
        Region result = merge(base, other, mode == null ? "" : mode);
        if (dev.buildpali.api.region.RegionSetOps.emptyBounds(result)) {   // none left, or nothing in common
            if ("subtract".equals(mode)) {   // all of it taken out: no selection, as clearing it
                var server = player.getServer();
                if (server != null) server.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp selection clear");
                return;
            }
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.combine.empty"), true);
            set(player, sel, base);   // nothing in common: the selection before stays
            return;
        }
        set(player, sel, result);
    }

    /** {@code r} as the selection: its box as the corners, then the shape (new corners clear it; a box has none). */
    private static void set(ServerPlayerEntity player, SelectionService sel, Region r) {
        String id = player.getUuidAsString();
        BuildPaliCoreFabricMod.setPlayerPos1(id, r.getMinimumPoint());
        BuildPaliCoreFabricMod.setPlayerPos2(id, r.getMaximumPoint());
        sel.setActiveRegion(r instanceof CuboidRegion ? null : r);
    }
}
