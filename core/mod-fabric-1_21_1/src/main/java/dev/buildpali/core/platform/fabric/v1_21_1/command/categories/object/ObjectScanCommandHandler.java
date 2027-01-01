package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object;

import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;
import dev.buildpali.api.object.ObjectOrigin;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.object.ObjectScanService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionCombine;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Locale;

/**
 * Runs /bp object scan: which area it means, and what the player is told of the objects found.
 */
public final class ObjectScanCommandHandler {

    /** How many objects are named in chat; {@code object list} names all. */
    private static final int LISTED = 5;
    /** Under this the classifier is guessing, and the list says so. */
    private static final double SURE = 0.5;

    private ObjectScanCommandHandler() {}

    public static String formatCount(long count) {
        return String.format(Locale.ROOT, "%,d", count);
    }

    public static void say(ServerCommandSource source, String key, Object... kv) {
        source.sendMessage(BuildPaliCoreFabricMod.msg(key, kv));
    }

    /** The scan with nothing said of where: the selection, or round the player when there is none. */
    public static int executeScan(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        var region = player == null ? null
            : SelectionCombine.current(BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString()));
        if (region == null) return executeScan(ctx, Math.min(15, EditLimits.of(ctx.getSource()).maxSearchRadius()), null);
        BlockPos3i a = region.getMinimumPoint(), b = region.getMaximumPoint();
        say(ctx.getSource(), "msg.object.scanning_selection");
        return scan(ctx.getSource(), player, new ObjectScanService.Area(
            new int[] {a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()}, region::contains, player.getBlockPos(), false));
    }

    public static int executeScan(CommandContext<ServerCommandSource> ctx, int radius) {
        return executeScan(ctx, radius, null);
    }

    /** The scan round {@code at} (null: round the player). */
    public static int executeScan(CommandContext<ServerCommandSource> ctx, int radius, BlockPos at) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            say(source, "error.player_only");
            return 0;
        }
        say(source, "msg.object.scanning", "radius", radius);
        return scan(source, player, ObjectScanService.Area.round(at != null ? at : player.getBlockPos(), radius));
    }

    private static int scan(ServerCommandSource source, ServerPlayerEntity player, ObjectScanService.Area area) {
        ObjectScanService.scan(player, area, r -> report(source, r));
        return 1;
    }

    private static void report(ServerCommandSource source, ObjectScanService.Outcome r) {
        if (r == null) {
            say(source, "msg.object.scan_failed");
            return;
        }
        if (r.tooLarge()) {
            say(source, "msg.object.scan_too_large");
            return;
        }
        List<ObjectScanService.Found> found = r.found();
        say(source, "msg.object.scanned", "blocks", formatCount(r.blocks()), "ground", formatCount(r.ground()),
            "objects", found.size(), "kinds", kinds(found.stream().map(ObjectScanService.Found::object).toList()), "ms", String.format(Locale.ROOT, "%.0f", r.totalNanos() / 1e6));
        for (int i = 0; i < Math.min(LISTED, found.size()); i++) {
            var o = found.get(i).object();
            say(source, "msg.object.scan_entry", "n", i + 1, "id", "obj-" + (i + 1), "name", o.name(),
                "blocks", formatCount(o.blockCount()), "pivot", o.pivot(), "type", typeName(o.objectType()),
                "note", note(o));
        }
        if (found.size() > LISTED) say(source, "msg.object.scan_more", "count", found.size() - LISTED);
        if (r.cut() > 0) say(source, "msg.object.scan_cut", "count", r.cut());
        if (!found.isEmpty()) say(source, "msg.object.auto_selected");
    }

    /** The type in the player's language. */
    public static String typeName(VoxelObjectType type) {
        return BuildPaliCoreFabricMod.msg("msg.object.type." + type.id()).getString();
    }

    /** How many of each type, the most first: {@code 나무 12 (만든 것 2), 건물 3}. */
    static String kinds(List<VoxelObject> objects) {
        Map<VoxelObjectType, Integer> n = new EnumMap<>(VoxelObjectType.class);
        int built = 0;
        for (VoxelObject o : objects) {
            n.merge(o.objectType(), 1, Integer::sum);
            if (o.objectType() == VoxelObjectType.TREE && o.metadata().origin() == ObjectOrigin.BUILT) built++;
        }
        String ofThem = built == 0 ? "" : " (" + BuildPaliCoreFabricMod.msg("msg.object.origin.built").getString() + " " + formatCount(built) + ")";
        return n.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue())
            .map(e -> typeName(e.getKey()) + " " + formatCount(e.getValue()) + (e.getKey() == VoxelObjectType.TREE ? ofThem : ""))
            .collect(Collectors.joining(", "));
    }

    /** Who made a tree, and of anything whether the classifier is only guessing; empty when there is nothing to say. */
    static String note(VoxelObject o) {
        List<String> notes = new ArrayList<>();
        if (o.metadata().origin() != ObjectOrigin.UNKNOWN && o.objectType() == VoxelObjectType.TREE) {
            notes.add(BuildPaliCoreFabricMod.msg(o.metadata().origin() == ObjectOrigin.BUILT
                ? "msg.object.origin.built" : "msg.object.origin.natural").getString());
        }
        if (o.metadata().confidence() < SURE) notes.add(BuildPaliCoreFabricMod.msg("msg.object.unsure").getString());
        return notes.isEmpty() ? "" : " (" + String.join(", ", notes) + ")";
    }
}
