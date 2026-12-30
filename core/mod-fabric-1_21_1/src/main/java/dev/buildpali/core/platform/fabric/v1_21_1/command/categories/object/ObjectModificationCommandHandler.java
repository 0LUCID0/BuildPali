package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.core.logic.object.TreeSpecies;
import dev.buildpali.core.logic.object.VoxelObjectModifier;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager.EditResult;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.formatCount;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.say;

/**
 * Turns object commands into edits of the selected object's transform or source and reports what the re-bake did.
 */
public final class ObjectModificationCommandHandler {

    private ObjectModificationCommandHandler() {}

    /**
     * Runs {@code edit} through the session manager as the player's next edit; once it has run, tells the player why
     * nothing was written or hands the result to {@code done}.
     */
    private static int run(CommandContext<ServerCommandSource> ctx, UnaryOperator<VoxelObject> edit, boolean copy, boolean several,
                           Consumer<EditResult> done) {
        ServerCommandSource src = ctx.getSource();
        return run(ctx, edit, copy, several, done, () -> say(src, "msg.object.nothing_selected"));
    }

    private static int run(CommandContext<ServerCommandSource> ctx, UnaryOperator<VoxelObject> edit, boolean copy, boolean several,
                           Consumer<EditResult> done, Runnable nothing) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        ServerCommandSource src = ctx.getSource();
        VoxelObjectSessionManager.getInstance().edit(player, edit, copy, several, r -> {
                switch (r.status) {
                    case NOTHING_SELECTED:
                        nothing.run();
                        break;
                    case ONE_ONLY:
                        say(src, "msg.object.one_only");
                        break;
                    case ELSEWHERE:
                        say(src, "msg.object.elsewhere", "dimension", r.dimension);
                        break;
                    case DRIFT_REFUSED:
                        say(src, "msg.object.drift_refused", "count", formatCount(r.drifted));
                        break;
                    case PAIR_REFUSED:
                        say(src, "msg.object.pair_refused", "count", formatCount(r.pairConflicts));
                        break;
                    case DATA_REFUSED:
                        say(src, "msg.object.data_refused", "dup", r.dataDuplicates, "lost", r.dataLosses);
                        break;
                    default:
                        if (r.objects > 1) say(src, "msg.object.several", "count", formatCount(r.objects));
                        if (r.absorbed > 0) say(src, "msg.object.absorbed", "count", formatCount(r.absorbed));
                        done.accept(r);
                }
        });
        return 1;
    }

    private static Transform3d.Axis axisOf(String word) {
        String w = word == null ? "y" : word.trim().toLowerCase(Locale.ROOT);
        return "x".equals(w) ? Transform3d.Axis.X : "z".equals(w) ? Transform3d.Axis.Z : Transform3d.Axis.Y;
    }

    private static String number(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : String.format(Locale.ROOT, "%.3f", v).replaceAll("0+$", "");
    }

    public static int executeMove(CommandContext<ServerCommandSource> ctx, int dx, int dy, int dz, boolean isCopy) {
        ServerCommandSource src = ctx.getSource();
        return run(ctx, o -> VoxelObjectModifier.translate(o, dx, dy, dz), isCopy, true, r -> {
            Transform3d t = r.object.transform();
            say(src, isCopy ? "msg.object.cloned" : "msg.object.moved",
                "offset", String.format(Locale.ROOT, "%+d, %+d, %+d", dx, dy, dz), "count", formatCount(r.placed),
                "pivot", String.format(Locale.ROOT, "%s, %s, %s", number(r.object.pivot().x() + t.offsetX()),
                    number(r.object.pivot().y() + t.offsetY()), number(r.object.pivot().z() + t.offsetZ())));
        });
    }

    /**
     * {@code object rotate <angle> [axis] [mode=shear|smooth]}: adds the angle to the object's turn about that axis.
     * The mode is kept on the object, so later bakes turn the same way.
     */
    public static int executeRotate(CommandContext<ServerCommandSource> ctx, double deg, String axisStr, CommandOptions o) {
        ServerCommandSource src = ctx.getSource();
        String mode = OptionsArgument.choice(ctx, o, "mode", "", "", "shear", "smooth");
        if (mode == null) return 0;
        Transform3d.Axis axis = axisOf(axisStr);
        return run(ctx, obj -> {
            VoxelObject m = mode.isEmpty() ? obj
                : obj.withRotationMode("smooth".equals(mode) ? RotationMode.NEAREST : RotationMode.SHEAR);
            return VoxelObjectModifier.rotate(m, deg, axis);
        }, false, false, r -> {
            say(src, "msg.object.rotated", "deg", number(deg), "axis", axis.name(),
                "total", number(r.object.transform().angle(axis)), "count", formatCount(r.placed), "written", formatCount(r.written));
        });
    }

    public static int executeScale(CommandContext<ServerCommandSource> ctx, double x, double y, double z) {
        ServerCommandSource src = ctx.getSource();
        return run(ctx, o -> VoxelObjectModifier.scale(o, x, y, z), false, false, r -> {
            say(src, "msg.object.scaled", "x", number(x), "y", number(y), "z", number(z), "count", formatCount(r.placed));
        });
    }

    public static int executeReset(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        return run(ctx, VoxelObjectModifier::reset, false, true, r -> {
            say(src, "msg.object.reset", "count", formatCount(r.placed));
        });
    }

    /** {@code object bake}: the current placement becomes the source; refused when it would double or lose data. */
    public static int executeBake(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        return run(ctx, o -> {
            VoxelObject baked = VoxelObjectModifier.bake(o, VoxelObjectSessionManager.bakeOptions());
            return baked != null ? baked : o;   // a refused bake is reported by the re-bake's own data check
        }, false, true, r -> {
            say(src, "msg.object.baked", "count", formatCount(r.placed));
        });
    }

    public static int executeFlip(CommandContext<ServerCommandSource> ctx, String axis) {
        ServerCommandSource src = ctx.getSource();
        Transform3d.Axis a = axisOf(axis);
        return run(ctx, o -> VoxelObjectModifier.flip(o, a), false, false, r -> {
            say(src, "msg.object.flipped", "axis", a.name(), "count", formatCount(r.placed));
        });
    }

    /** {@code object delete}: the selected objects; none when one of them stands in another dimension. */
    public static int executeDelete(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        ServerCommandSource src = ctx.getSource();
        VoxelObjectSessionManager all = VoxelObjectSessionManager.getInstance();
        String[] elsewhere = {null};
        all.remove(player, objects -> {
            List<String> selected = all.getSelectedIds(player.getUuidAsString());
            elsewhere[0] = all.elsewhere(player, selected);
            return elsewhere[0] == null ? selected : List.of();
        }, gone -> {
            if (elsewhere[0] != null) say(src, "msg.object.elsewhere", "dimension", elsewhere[0]);
            else if (gone.objects() == 0) say(src, "msg.object.nothing_selected");
            else say(src, "msg.object.deleted", "objects", formatCount(gone.objects()), "count", formatCount(gone.blocks()));
            sayLeft(src, gone);
        });
        return 1;
    }

    /** Tells how many blocks a removal left because somebody changed them after the scan. */
    static void sayLeft(ServerCommandSource to, VoxelObjectSessionManager.Removed gone) {
        if (gone.left() > 0) say(to, "msg.object.left_changed", "count", formatCount(gone.left()));
    }

    /** The species the blocks of this game make up, the mods' too. */
    public static Map<String, TreeSpecies> species() {
        Set<String> blocks = new HashSet<>();
        Registries.BLOCK.getIds().forEach(id -> blocks.add(id.toString()));
        return TreeSpecies.of(blocks);
    }

    /** {@code object species <name>}: the trees among the selected objects become this species. */
    public static int executeSpecies(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource src = ctx.getSource();
        String word = name.startsWith("minecraft:") ? name.substring("minecraft:".length()) : name;
        TreeSpecies to = species().get(word);
        if (to == null) {
            say(src, "msg.object.species_unknown", "name", word, "names", String.join(", ", species().keySet()));
            return 0;
        }
        boolean[] any = {false};
        return run(ctx, o -> {
            if (o.objectType() != VoxelObjectType.TREE) return null;
            any[0] = true;
            return to.apply(o);
        }, false, true, r -> say(src, "msg.object.species", "name", to.name(), "objects", formatCount(r.objects), "count", formatCount(r.written)),
            () -> say(src, any[0] ? "msg.object.nothing_selected" : "msg.object.species_no_tree"));
    }

    public static int executeReplace(CommandContext<ServerCommandSource> ctx, String fromArg, String toArg) {
        ServerCommandSource src = ctx.getSource();
        String from = fromArg.contains(":") ? fromArg : "minecraft:" + fromArg;
        String to = toArg.contains(":") ? toArg : "minecraft:" + toArg;
        return run(ctx, o -> VoxelObjectModifier.replaceMaterial(o, from, to), false, true, r -> {
            say(src, "msg.object.replaced", "from", from, "to", to, "count", formatCount(r.placed));
        });
    }

    public static int executeRecipeRepeat(CommandContext<ServerCommandSource> ctx, int repeatCount) {
        ServerCommandSource src = ctx.getSource();
        return run(ctx, o -> VoxelObjectModifier.extendShapeGrammar(o, repeatCount), false, false, r -> {
            say(src, "msg.object.recipe_extended", "repeat", repeatCount, "count", formatCount(r.placed));
        });
    }

    public static int executeAnalyze(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            say(source, "error.player_only");
            return 0;
        }

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        BlockPos3i p1 = sel != null ? sel.getPos1() : null;
        BlockPos3i p2 = sel != null ? sel.getPos2() : null;

        if (p1 == null || p2 == null) {
            say(source, "msg.object.no_selection");
            return 0;
        }

        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxX = Math.max(p1.getX(), p2.getX());
        int maxY = Math.max(p1.getY(), p2.getY());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        int w = maxX - minX + 1;
        int h = maxY - minY + 1;
        int d = maxZ - minZ + 1;

        say(source, "msg.object.analyze", "w", w, "h", h, "d", d, "voxels", formatCount((long) w * h * d));

        return 1;
    }
}
