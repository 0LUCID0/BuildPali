package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.AxisArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.FlipDirectionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectArchiveCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectModificationCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectSelectionCommandHandler;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * World Objectification commands (/bp object scan, select, target, move, rotate, flip, clone, delete, replace, recipe, info).
 * Registers command structure and delegates to specialized subcategory handlers.
 */
public final class ObjectCommands {
    private ObjectCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> obj = CommandManager.literal("object")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "object"));

        // /bp object scan [radius] [at=x,y,z]: round the player, or round the block given (the editor's scan clicks one)
        obj.then(CommandManager.literal("scan")
            .executes(ctx -> ObjectScanCommandHandler.executeScan(ctx, 15))
            .then(OptionsArgument.attach(CommandManager.argument("radius", IntegerArgumentType.integer(5, 50)),
                OptionsArgument.AT, (ctx, o) -> {
                    int[] pos = OptionsArgument.at(ctx, o);
                    if (pos == OptionsArgument.INVALID_POS) return 0;
                    net.minecraft.util.math.BlockPos bp = pos == null ? null : new net.minecraft.util.math.BlockPos(pos[0], pos[1], pos[2]);
                    return ObjectScanCommandHandler.executeScan(ctx, IntegerArgumentType.getInteger(ctx, "radius"), bp);
                }))
            .then(OptionsArgument.slot(OptionsArgument.AT, (ctx, o) -> {
                int[] pos = OptionsArgument.at(ctx, o);
                if (pos == OptionsArgument.INVALID_POS) return 0;
                net.minecraft.util.math.BlockPos bp = pos == null ? null : new net.minecraft.util.math.BlockPos(pos[0], pos[1], pos[2]);
                return ObjectScanCommandHandler.executeScan(ctx, 15, bp);
            })));

        // /bp object list
        obj.then(CommandManager.literal("list")
            .executes(ObjectSelectionCommandHandler::executeList));

        // /bp object select <id>
        obj.then(CommandManager.literal("select")
            .then(CommandManager.argument("id", StringArgumentType.string())
                .executes(ctx -> ObjectSelectionCommandHandler.executeSelect(ctx, StringArgumentType.getString(ctx, "id")))));

        // /bp object target
        obj.then(CommandManager.literal("target")
            .executes(ObjectSelectionCommandHandler::executeTarget));

        // /bp object next
        obj.then(CommandManager.literal("next")
            .executes(ObjectSelectionCommandHandler::executeNext));

        // /bp object prev
        obj.then(CommandManager.literal("prev")
            .executes(ObjectSelectionCommandHandler::executePrev));

        // /bp object deselect
        obj.then(CommandManager.literal("deselect")
            .executes(ObjectSelectionCommandHandler::executeDeselect));

        // /bp object info
        obj.then(CommandManager.literal("info")
            .executes(ObjectSelectionCommandHandler::executeInfo));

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

        // /bp object rotate <angle> [axis]
        obj.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "object", "rotate"))
            .then(CommandManager.argument("angle", IntegerArgumentType.integer(-360, 360))
                .suggests((ctx, builder) -> {
                    builder.suggest("90").suggest("180").suggest("270").suggest("-90");
                    return builder.buildFuture();
                })
                .executes(ctx -> ObjectModificationCommandHandler.executeRotate(ctx,
                    IntegerArgumentType.getInteger(ctx, "angle"), "y"))
                .then(CommandManager.argument("axis", AxisArgumentType.axis())
                    .executes(ctx -> ObjectModificationCommandHandler.executeRotate(ctx,
                        IntegerArgumentType.getInteger(ctx, "angle"),
                        AxisArgumentType.getAxis(ctx, "axis"))))));

        // /bp object flip [direction]
        obj.then(CommandManager.literal("flip")
            .executes(ctx -> ObjectModificationCommandHandler.executeFlip(ctx, "me"))
            .then(CommandManager.argument("direction", FlipDirectionArgumentType.flipDirection())
                .executes(ctx -> ObjectModificationCommandHandler.executeFlip(ctx, FlipDirectionArgumentType.getDirection(ctx, "direction")))));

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

        // /bp object delete
        obj.then(CommandManager.literal("delete")
            .executes(ObjectModificationCommandHandler::executeDelete));

        // /bp object replace <from> <to>
        obj.then(CommandManager.literal("replace")
            .then(CommandManager.argument("from", PatternArgumentType.pattern())
                .then(CommandManager.argument("to", PatternArgumentType.pattern())
                    .executes(ctx -> ObjectModificationCommandHandler.executeReplace(ctx,
                            PatternArgumentType.getPattern(ctx, "from"),
                            PatternArgumentType.getPattern(ctx, "to"))))));

        // /bp object recipe repeat <count>
        obj.then(CommandManager.literal("recipe")
            .then(CommandManager.literal("repeat")
                .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                    .executes(ctx -> ObjectModificationCommandHandler.executeRecipeRepeat(ctx, IntegerArgumentType.getInteger(ctx, "count"))))));

        // /bp object analyze
        obj.then(CommandManager.literal("analyze")
            .executes(ObjectModificationCommandHandler::executeAnalyze));

        // /bp object archive (save|load|paste|list|info|delete)
        LiteralArgumentBuilder<ServerCommandSource> archive = CommandManager.literal("archive")
            .executes(ObjectArchiveCommandHandler::executeList);

        archive.then(CommandManager.literal("save")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> ObjectArchiveCommandHandler.executeSave(ctx, StringArgumentType.getString(ctx, "name")))));

        archive.then(CommandManager.literal("load")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(ObjectArchiveCommandHandler::suggestNames)
                .executes(ctx -> ObjectArchiveCommandHandler.executeLoad(ctx, StringArgumentType.getString(ctx, "name")))));

        archive.then(CommandManager.literal("paste")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(ObjectArchiveCommandHandler::suggestNames)
                .executes(ctx -> ObjectArchiveCommandHandler.executePaste(ctx, StringArgumentType.getString(ctx, "name"), false))
                // hidden=true also pastes the blocks hidden inside the object
                .then(OptionsArgument.slot(OptionsArgument.declare("hidden", CommandOptions.Kind.BOOLEAN),
                    (ctx, o) -> ObjectArchiveCommandHandler.executePaste(ctx, StringArgumentType.getString(ctx, "name"), o.flag("hidden"))))));

        archive.then(CommandManager.literal("list")
            .executes(ObjectArchiveCommandHandler::executeList));

        archive.then(CommandManager.literal("info")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(ObjectArchiveCommandHandler::suggestNames)
                .executes(ctx -> ObjectArchiveCommandHandler.executeSummary(ctx, StringArgumentType.getString(ctx, "name")))));

        archive.then(CommandManager.literal("delete")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(ObjectArchiveCommandHandler::suggestNames)
                .executes(ctx -> ObjectArchiveCommandHandler.executeDelete(ctx, StringArgumentType.getString(ctx, "name")))));

        obj.then(archive);

        parent.then(obj);
    }
}
