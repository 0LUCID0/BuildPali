package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.logic.clipboard.EntityFilter;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.service.DisplayEdits;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

/**
 * Takes the entities of a selection along with an edit that moves or repeats its blocks ({@code /bp edit move|stack|clone
 * entities=true}), blocks and entities being one undo.
 */
public final class EntitiesAlong {

    /** Which way and how far each copy goes, from the size of what is repeated. */
    public interface Offsets {
        List<int[]> of(int sizeX, int sizeY, int sizeZ);
    }

    private EntitiesAlong() {}

    /**
     * Runs {@code blocks} (it issues the block edit) with the entities of {@code box}, or of the selection without one.
     *
     * @param move the originals go to the first offset and stay the same entities; otherwise they stay and new ones come
     */
    public static int run(ServerPlayerEntity player, BlockPos3i[] box, boolean move, String description, Offsets offsets, IntSupplier blocks) {
        return run(player, box, move, description, offsets, blocks, EntityFilter.ALL);
    }

    public static int run(ServerPlayerEntity player, BlockPos3i[] box, boolean move, String description, Offsets offsets, IntSupplier blocks, EntityFilter filter) {
        if (filter == null || filter == EntityFilter.OFF) return blocks.getAsInt();
        var sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (box == null && (sel == null || !sel.isComplete())) return blocks.getAsInt();   // it says what is missing
        BlockPos3i a = box == null ? sel.getMin() : box[0], b = box == null ? sel.getMax() : box[1];
        BlockPos3i min = BlockPos3i.of(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        BlockPos3i max = BlockPos3i.of(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        Region shape = box == null ? sel.getActiveRegion() : null;
        List<BlockPos3i> targets = new ArrayList<>();
        for (int[] o : offsets.of(max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1)) {
            targets.add(BlockPos3i.of(min.getX() + o[0], min.getY() + o[1], min.getZ() + o[2]));
        }
        long coming = (long) EntityCopies.find(player.getServerWorld(), min, max, shape, filter).size() * targets.size();
        if (coming > DisplayEdits.MAX_ROTATED_DISPLAYS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.entity.too_many", "count", coming, "max", DisplayEdits.MAX_ROTATED_DISPLAYS));
            return 0;
        }
        List<ClipboardEntity> held = new ArrayList<>();
        try (var edit = PlayerWorkQueue.getOrCreate(player.getUuidAsString()).oneEdit(description)) {
            // before the blocks go: a painting whose wall has gone drops
            SessionEditRunner.uncounted(player, () -> {
                held.addAll(move ? EntityCopies.take(player, min, max, shape, description, filter)
                    : EntityCopies.allowed(player, EntityCopies.read(player.getServerWorld(), min, max, shape, filter)));
                return null;
            });
            int done = blocks.getAsInt();
            // and after they have come; a move the engine refused puts the entities back where they stood
            SessionEditRunner.uncounted(player, () -> {
                int placed = done == 0 && !move ? 0
                    : EntityCopies.place(player, held, done == 0 ? List.of(min) : targets, description);
                if (done != 0) player.sendMessage(BuildPaliCoreFabricMod.msg("msg.edit.entities", "count", placed));
                return null;
            });
            return done;
        }
    }
}
