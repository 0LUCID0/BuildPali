package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.AxisArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectGroupCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectModificationCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectSelectionCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectSelectionCommandHandler.inTurn;

/**
 * World Objectification commands (/bp object scan, use, target, move, rotate, scale, flip, reset, bake, clone, delete, keep, species, replace, repeat, analyze, info).
 * Registers command structure and delegates to specialized subcategory handlers.
 */
public final class ObjectCommands {
    private ObjectCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> obj = CommandManager.literal("object")
            .requires(source -> PermissionService.hasPermission(source, "buildpali.edit", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "object"));

        // /bp object scan [radius] [at=x,y,z]: the selection; with a radius round the player, or round the block given (the editor's scan clicks one)
        obj.then(CommandManager.literal("scan")
            .executes(ObjectScanCommandHandler::executeScan)
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.searchRadius()),
                OptionsArgument.AT, (ctx, o) -> {
                    int radius = NumberArguments.searchRadius(ctx, "radius");
                    int[] pos = OptionsArgument.at(ctx, o);
                    if (pos == OptionsArgument.INVALID_POS) return 0;
                    net.minecraft.util.math.BlockPos bp = pos == null ? null : new net.minecraft.util.math.BlockPos(pos[0], pos[1], pos[2]);
                    return ObjectScanCommandHandler.executeScan(ctx, radius, bp);
                }))
            .then(OptionsArgument.slot(OptionsArgument.AT, (ctx, o) -> {
                int[] pos = OptionsArgument.at(ctx, o);
                if (pos == OptionsArgument.INVALID_POS) return 0;
                net.minecraft.util.math.BlockPos bp = pos == null ? null : new net.minecraft.util.math.BlockPos(pos[0], pos[1], pos[2]);
                return ObjectScanCommandHandler.executeScan(ctx, Math.min(15, EditLimits.of(ctx.getSource()).maxSearchRadius()), bp);
            })));

        // /bp object list
        obj.then(CommandManager.literal("list")
            .executes(ctx -> inTurn(ctx, () -> ObjectSelectionCommandHandler.executeList(ctx))));

        // /bp object use <id>, or /bp object use <type> [kind=] [made=] [unsure=]: every object of that type
        obj.then(CommandManager.literal("use")
            .then(OptionsArgument.attach(CommandManager.argument("id", StringArgumentType.string()).suggests(ObjectGroupCommandHandler::suggestTypes),
                ObjectGroupCommandHandler.WHICH, ObjectGroupCommandHandler.VALUES,
                (ctx, o) -> ObjectGroupCommandHandler.use(ctx, StringArgumentType.getString(ctx, "id"), o))));

        // /bp object target
        obj.then(CommandManager.literal("target")
            .executes(ObjectSelectionCommandHandler::executeTarget));

        // /bp object next
        obj.then(CommandManager.literal("next")
            .executes(ctx -> inTurn(ctx, () -> ObjectSelectionCommandHandler.executeNext(ctx))));

        // /bp object prev
        obj.then(CommandManager.literal("prev")
            .executes(ctx -> inTurn(ctx, () -> ObjectSelectionCommandHandler.executePrev(ctx))));

        // /bp object clear
        obj.then(CommandManager.literal("clear")
            .executes(ctx -> inTurn(ctx, () -> ObjectSelectionCommandHandler.executeDeselect(ctx))));

        // /bp object info
        obj.then(CommandManager.literal("info")
            .executes(ctx -> inTurn(ctx, () -> ObjectSelectionCommandHandler.executeInfo(ctx))));

        // /bp object move <dx> <dy> <dz> [copy=true|-c]
        obj.then(CommandManager.literal("move")
            .then(CommandManager.argument("dx", IntegerArgumentType.integer(-256, 256))
                .then(CommandManager.argument("dy", IntegerArgumentType.integer(-256, 256))
                    .then(CommandManager.argument("dz", IntegerArgumentType.integer(-256, 256))
                        .executes(ctx -> ObjectModificationCommandHandler.executeMove(ctx,
                                IntegerArgumentType.getInteger(ctx, "dx"),
                                IntegerArgumentType.getInteger(ctx, "dy"),
                                IntegerArgumentType.getInteger(ctx, "dz"), false))

                        .then(OptionsArgument.slot(OptionsArgument.declare("copy", CommandOptions.Kind.BOOLEAN),

                            (ctx, o) -> ObjectModificationCommandHandler.executeMove(ctx,
                                IntegerArgumentType.getInteger(ctx, "dx"),
                                IntegerArgumentType.getInteger(ctx, "dy"),
                                IntegerArgumentType.getInteger(ctx, "dz"), o.flag("copy"))))))));

        // /bp object rotate <angle> [axis] [mode=shear|smooth]: any angle; only the transform changes, the world is re-baked
        var rotateOpts = OptionsArgument.declare("mode", CommandOptions.Kind.VALUE);
        obj.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "object", "rotate"))
            .then(CommandManager.argument("angle", DoubleArgumentType.doubleArg(-360, 360))
                .suggests((ctx, builder) -> {
                    builder.suggest("90").suggest("180").suggest("270").suggest("-90").suggest("22.5");
                    return builder.buildFuture();
                })
                .executes(ctx -> ObjectModificationCommandHandler.executeRotate(ctx,
                    DoubleArgumentType.getDouble(ctx, "angle"), "y", CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("axis", AxisArgumentType.axis()),
                    rotateOpts, (ctx, o) -> ObjectModificationCommandHandler.executeRotate(ctx,
                        DoubleArgumentType.getDouble(ctx, "angle"), AxisArgumentType.getAxis(ctx, "axis"), o)))
                .then(OptionsArgument.slot(rotateOpts, (ctx, o) -> ObjectModificationCommandHandler.executeRotate(ctx,
                    DoubleArgumentType.getDouble(ctx, "angle"), "y", o)))));

        // /bp object scale <factor> [y z]: 0.25..4 per axis relative to the source, nearest block
        obj.then(CommandManager.literal("scale")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "object", "scale"))
            .then(CommandManager.argument("x", DoubleArgumentType.doubleArg(0.25, 4.0))
                .executes(ctx -> ObjectModificationCommandHandler.executeScale(ctx, DoubleArgumentType.getDouble(ctx, "x"),
                    DoubleArgumentType.getDouble(ctx, "x"), DoubleArgumentType.getDouble(ctx, "x")))
                .then(CommandManager.argument("y", DoubleArgumentType.doubleArg(0.25, 4.0))
                    .then(CommandManager.argument("z", DoubleArgumentType.doubleArg(0.25, 4.0))
                        .executes(ctx -> ObjectModificationCommandHandler.executeScale(ctx, DoubleArgumentType.getDouble(ctx, "x"),
                            DoubleArgumentType.getDouble(ctx, "y"), DoubleArgumentType.getDouble(ctx, "z")))))));

        // /bp object reset: back to the source as scanned or loaded
        obj.then(CommandManager.literal("reset")
            .executes(ObjectModificationCommandHandler::executeReset));

        // /bp object bake: writes the current placement into the source (the one lossy object edit)
        obj.then(CommandManager.literal("bake")
            .executes(ObjectModificationCommandHandler::executeBake));

        // /bp object flip [axis]
        obj.then(CommandManager.literal("flip")
            .executes(ctx -> ObjectModificationCommandHandler.executeFlip(ctx, AxisArgumentType.look(ctx)))
            .then(CommandManager.argument("axis", AxisArgumentType.axis())
                .executes(ctx -> ObjectModificationCommandHandler.executeFlip(ctx, AxisArgumentType.getAxis(ctx, "axis")))));

        // /bp object clone [dx] [dy] [dz]
        obj.then(CommandManager.literal("clone")
            .executes(ctx -> ObjectModificationCommandHandler.executeMove(ctx, 0, 0, 0, true))
            .then(CommandManager.argument("dx", IntegerArgumentType.integer(-256, 256))
                .then(CommandManager.argument("dy", IntegerArgumentType.integer(-256, 256))
                    .then(CommandManager.argument("dz", IntegerArgumentType.integer(-256, 256))
                        .executes(ctx -> ObjectModificationCommandHandler.executeMove(ctx,
                                IntegerArgumentType.getInteger(ctx, "dx"),
                                IntegerArgumentType.getInteger(ctx, "dy"),
                                IntegerArgumentType.getInteger(ctx, "dz"), true))))));

        // /bp object delete: the selected; /bp object delete <type> [kind=] [made=] [unsure=]: every object of that type
        obj.then(CommandManager.literal("delete")
            .executes(ObjectModificationCommandHandler::executeDelete)
            .then(OptionsArgument.attach(CommandManager.argument("type", StringArgumentType.word()).suggests(ObjectGroupCommandHandler::suggestTypes),
                ObjectGroupCommandHandler.WHICH, ObjectGroupCommandHandler.VALUES,
                (ctx, o) -> ObjectGroupCommandHandler.delete(ctx, StringArgumentType.getString(ctx, "type"), o))));

        // /bp object keep <type> [kind=] [made=] [unsure=]: takes the other objects away
        obj.then(CommandManager.literal("keep")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "object", "keep"))
            .then(OptionsArgument.attach(CommandManager.argument("type", StringArgumentType.word()).suggests(ObjectGroupCommandHandler::suggestTypes),
                ObjectGroupCommandHandler.WHICH, ObjectGroupCommandHandler.VALUES,
                (ctx, o) -> ObjectGroupCommandHandler.keep(ctx, StringArgumentType.getString(ctx, "type"), o))));

        // /bp object species <name>: the selected trees as another species
        obj.then(CommandManager.literal("species")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "object", "species"))
            .then(CommandManager.argument("species", IdentifierArgumentType.identifier())
                .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestMatching(ObjectModificationCommandHandler.species().keySet(), b))
                .executes(ctx -> ObjectModificationCommandHandler.executeSpecies(ctx, IdentifierArgumentType.getIdentifier(ctx, "species").toString()))));

        // /bp object replace <from> <to>
        obj.then(CommandManager.literal("replace")
            .then(CommandManager.argument("from", MaskArgumentType.mask())
                .then(CommandManager.argument("to", PatternArgumentType.pattern())
                    .executes(ctx -> ObjectModificationCommandHandler.executeReplace(ctx,
                            PatternArgumentType.getPattern(ctx, "from"),
                            PatternArgumentType.getPattern(ctx, "to"))))));

        // /bp object repeat <count>
        obj.then(CommandManager.literal("repeat")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "object", "repeat"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> ObjectModificationCommandHandler.executeRecipeRepeat(ctx, IntegerArgumentType.getInteger(ctx, "count")))));

        // /bp object analyze
        obj.then(CommandManager.literal("analyze")
            .executes(ObjectModificationCommandHandler::executeAnalyze));

        parent.then(obj);
    }
}
