package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import com.mojang.brigadier.suggestion.SuggestionProvider;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.AxisArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.DirectionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ExpressionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.FlipDirectionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import java.util.Map;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.util.function.Function;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditOperations;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.RemapSuggestionProvider;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BlockUpdates;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter;
import dev.buildpali.core.platform.fabric.v1_21_1.service.RegenEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SnowSmoothing;
import net.minecraft.command.CommandSource;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.EditCommandExecutors.*;

/**
 * Edit commands - operations that require a selection.
 * Structure: /bp edit <subcommand> ...
 *
 * All commands in this category operate on the player's current selection.
 * Optional {@code box=x1,y1,z1..x2,y2,z2} can override the selection inline.
 */
public final class EditCommands {
    private EditCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> edit = CommandManager.literal("edit")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.edit", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "edit"));

        // ========== BASIC BLOCK OPERATIONS ==========

        // /bp edit set <pattern> [mask=<mask>] [box=x1,y1,z1..x2,y2,z2]
        edit.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "set"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeSet(ctx, o))));

        // /bp edit replace <from> <to> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("replace")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "replace"))
            .then(CommandManager.argument("from", PatternArgumentType.pattern())
                .executes(ctx -> executeReplaceNonAir(ctx))
                .then(OptionsArgument.attach(CommandManager.argument("to", PatternArgumentType.pattern()),
                    OptionsArgument.EDIT, (ctx, o) -> executeReplace(ctx, o)))));

        // ========== STRUCTURE EDGES ==========

        // /bp edit walls <pattern> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("walls")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "walls"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeWalls(ctx, o))));

        // /bp edit faces <pattern> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("faces")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "faces"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeFaces(ctx, o))));

        // /bp edit center <pattern> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("center")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "center"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeCenter(ctx, o))));

        // /bp edit line <pattern> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("line")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "line"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeLine(ctx, o))));

        // /bp edit hollow [thickness] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("hollow")
            .executes(ctx -> executeHollow(ctx, 1, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10)),
                OptionsArgument.EDIT, (ctx, o) -> executeHollow(ctx, IntegerArgumentType.getInteger(ctx, "thickness"), o)))
            .then(OptionsArgument.slot(OptionsArgument.EDIT, (ctx, o) -> executeHollow(ctx, 1, o))));

        // ========== TERRAIN EDITING ==========

        // /bp edit smooth [iterations] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("smooth")
            .executes(ctx -> executeSmooth(ctx, 1, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10)),
                OptionsArgument.EDIT, (ctx, o) -> executeSmooth(ctx, IntegerArgumentType.getInteger(ctx, "iterations"), o)))
            .then(OptionsArgument.slot(OptionsArgument.EDIT, (ctx, o) -> executeSmooth(ctx, 1, o))));

        // /bp edit naturalize [mask=<mask>] [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("naturalize"),
            OptionsArgument.EDIT, (ctx, o) -> executeNaturalize(ctx, o)));

        // /bp edit overlay <pattern> [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("overlay")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "overlay"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeOverlay(ctx, o))));

        // ========== NATURE EFFECTS ==========

        // /bp edit flora [density] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("flora")
            .executes(ctx -> executeFlora(ctx, 10, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("density", IntegerArgumentType.integer(1, 100)),
                OptionsArgument.EDIT, (ctx, o) -> executeFlora(ctx, IntegerArgumentType.getInteger(ctx, "density"), o)))
            .then(OptionsArgument.slot(OptionsArgument.EDIT, (ctx, o) -> executeFlora(ctx, 10, o))));

        // /bp edit forest [type] [density] [box=<...>] — WorldEdit's //forest: trees on the selection's ground
        edit.then(CommandManager.literal("forest")
            .executes(ctx -> executeForest(ctx, "tree", 5, CommandOptions.none()))
            .then(OptionsArgument.attach(
                CommandManager.argument("type", StringArgumentType.word())
                    .suggests((ctx, builder) -> CommandSource.suggestMatching(
                        FeatureScatter.treeTypes(), builder))
                    .then(OptionsArgument.attach(CommandManager.argument("density", DoubleArgumentType.doubleArg(0, 100)),
                        OptionsArgument.BOX, (ctx, o) -> executeForest(ctx,
                            StringArgumentType.getString(ctx, "type"),
                            DoubleArgumentType.getDouble(ctx, "density"), o))),
                OptionsArgument.BOX, (ctx, o) -> executeForest(ctx, StringArgumentType.getString(ctx, "type"), 5, o)))
            .then(OptionsArgument.slot(OptionsArgument.BOX, (ctx, o) -> executeForest(ctx, "tree", 5, o))));

        // /bp edit green [mask=<mask>] [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("green"),
            OptionsArgument.EDIT, (ctx, o) -> executeGreen(ctx, o)));

        // /bp edit snow [mask=<mask>] [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("snow"),
            OptionsArgument.EDIT, (ctx, o) -> executeSnow(ctx, o)));

        // /bp edit thaw [mask=<mask>] [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("thaw"),
            OptionsArgument.EDIT, (ctx, o) -> executeThaw(ctx, o)));

        // ========== MOVE/STACK ==========

        Map<String, CommandOptions.Kind> moveOpts = OptionsArgument.declare(
            "moveselection", CommandOptions.Kind.BOOLEAN,
            "skipair", CommandOptions.Kind.BOOLEAN,
            "mask", CommandOptions.Kind.VALUE,
            "box", CommandOptions.Kind.VALUE);
        Map<String, CommandOptions.Kind> stackOrCloneOpts = OptionsArgument.declare(
            "moveselection", CommandOptions.Kind.BOOLEAN,
            "mask", CommandOptions.Kind.VALUE,
            "box", CommandOptions.Kind.VALUE);

        // /bp edit move <count> [direction] [-s] [-a] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("move")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "move"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", CommandOptions.none()))
                // [moveselection=true|-s] [skipair=true|-a]: -a leaves the selection's air behind
                .then(OptionsArgument.attach(CommandManager.argument("direction", DirectionArgumentType.direction()),
                    moveOpts,
                    (ctx, o) -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        DirectionArgumentType.getDirection(ctx, "direction"), o)))
                .then(OptionsArgument.slot(moveOpts,
                    (ctx, o) -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", o)))));

        // /bp edit stack <count> [direction] [moveselection=true|-s] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("stack")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "stack"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("direction", DirectionArgumentType.direction()),
                    stackOrCloneOpts,
                    (ctx, o) -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        DirectionArgumentType.getDirection(ctx, "direction"), o)))
                .then(OptionsArgument.slot(stackOrCloneOpts,
                    (ctx, o) -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", o)))));

        // /bp edit clone <count> [direction] [moveselection=true|-s] [mask=<mask>] [box=<...>] — non-destructive
        // to the "count" (a single copy placed at count*direction, source untouched).
        edit.then(CommandManager.literal("clone")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "clone"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("direction", DirectionArgumentType.direction()),
                    stackOrCloneOpts,
                    (ctx, o) -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        DirectionArgumentType.getDirection(ctx, "direction"), o)))
                .then(OptionsArgument.slot(stackOrCloneOpts,
                    (ctx, o) -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", o)))));

        // /bp edit rotate <angle> [axis] [box=<...>] — rotate the selection in place about its centre
        edit.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "rotate"))
            .then(CommandManager.argument("angle", IntegerArgumentType.integer(-360, 360))
                .suggests((ctx, builder) -> {
                    builder.suggest("90").suggest("180").suggest("270").suggest("-90");
                    return builder.buildFuture();
                })
                .executes(ctx -> executeInPlaceRotate(ctx, IntegerArgumentType.getInteger(ctx, "angle"), "y", CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("axis", AxisArgumentType.axis()),
                    OptionsArgument.BOX, (ctx, o) -> executeInPlaceRotate(ctx,
                        IntegerArgumentType.getInteger(ctx, "angle"),
                        AxisArgumentType.getAxis(ctx, "axis"), o)))
                .then(OptionsArgument.slot(OptionsArgument.BOX, (ctx, o) -> executeInPlaceRotate(ctx,
                    IntegerArgumentType.getInteger(ctx, "angle"), "y", o)))));

        // /bp edit flip [direction] [box=<...>] — mirror the selection in place (defaults to player facing)
        edit.then(CommandManager.literal("flip")
            .executes(ctx -> executeInPlaceFlip(ctx, "me", CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("direction", FlipDirectionArgumentType.flipDirection()),
                OptionsArgument.BOX, (ctx, o) -> executeInPlaceFlip(ctx, FlipDirectionArgumentType.getDirection(ctx, "direction"), o)))
            .then(OptionsArgument.slot(OptionsArgument.BOX, (ctx, o) -> executeInPlaceFlip(ctx, "me", o))));

        // /bp edit extrude <amount> [direction] [box=<...>] — push a face out (or carve it in when negative)
        edit.then(CommandManager.literal("extrude")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "extrude"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(-64, 64))
                .executes(ctx -> executeExtrude(ctx, IntegerArgumentType.getInteger(ctx, "amount"), "me", CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("direction", DirectionArgumentType.direction()),
                    OptionsArgument.BOX, (ctx, o) -> executeExtrude(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        DirectionArgumentType.getDirection(ctx, "direction"), o)))
                .then(OptionsArgument.slot(OptionsArgument.BOX,
                    (ctx, o) -> executeExtrude(ctx, IntegerArgumentType.getInteger(ctx, "amount"), "me", o)))));

        // /bp edit regen [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("regen"),
            OptionsArgument.BOX, EditCommandExecutors::executeRegen));

        // /bp edit lay <pattern> [mask=<mask>] [box=<...>] — FastAsyncWorldEdit's //lay: column top becomes pattern
        edit.then(CommandManager.literal("lay")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "lay"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeWithOptions(ctx, "lay " + PatternArgumentType.getPattern(ctx, "pattern"), o))));
        // /bp edit fall [mask=<mask>] [box=<...>] — FastAsyncWorldEdit's //fall: floating blocks in selection fall
        edit.then(OptionsArgument.attach(CommandManager.literal("fall"),
            OptionsArgument.EDIT, (ctx, o) -> executeWithOptions(ctx, "fall", o)));
        // /bp edit air [mask=<mask>] [box=<...>] — FastAsyncWorldEdit's //air: the selection becomes air
        edit.then(OptionsArgument.attach(CommandManager.literal("air"),
            OptionsArgument.EDIT, (ctx, o) -> executeWithOptions(ctx, "set air", o)));

        // /bp edit snowsmooth [iterations] [maxStack] [box=<...>] — WorldEdit's //snowsmooth
        edit.then(CommandManager.literal("snowsmooth")
            .executes(ctx -> executeSnowSmooth(ctx, 1, 1, CommandOptions.none()))
            .then(OptionsArgument.attach(
                CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10))
                    .then(OptionsArgument.attach(CommandManager.argument("maxStack", IntegerArgumentType.integer(0, 8)),
                        OptionsArgument.BOX, (ctx, o) -> executeSnowSmooth(ctx,
                            IntegerArgumentType.getInteger(ctx, "iterations"),
                            IntegerArgumentType.getInteger(ctx, "maxStack"), o))),
                OptionsArgument.BOX, (ctx, o) -> executeSnowSmooth(ctx,
                    IntegerArgumentType.getInteger(ctx, "iterations"), 1, o)))
            .then(OptionsArgument.slot(OptionsArgument.BOX, (ctx, o) -> executeSnowSmooth(ctx, 1, 1, o))));

        // /bp edit update [shapes|physics] [box=<...>] — WorldEdit's //update
        edit.then(CommandManager.literal("update")
            .executes(ctx -> executeUpdate(ctx, false, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.literal("shapes"),
                OptionsArgument.BOX, (ctx, o) -> executeUpdate(ctx, false, o)))
            .then(OptionsArgument.attach(CommandManager.literal("physics"),
                OptionsArgument.BOX, (ctx, o) -> executeUpdate(ctx, true, o)))
            .then(OptionsArgument.slot(OptionsArgument.BOX, (ctx, o) -> executeUpdate(ctx, false, o))));

        // /bp edit light [box=<...>] - 주변 light 업데이트
        edit.then(OptionsArgument.attach(CommandManager.literal("light"),
            OptionsArgument.BOX, EditCommandExecutors::executeLight));

        // ========== SWAP/REMAP ==========

        // /bp edit swap <block1> <block2> [mask=<mask>] [box=<...>] - 두 블록 종류를 서로 교환
        edit.then(CommandManager.literal("swap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "swap"))
            .then(CommandManager.argument("block1", PatternArgumentType.pattern())
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "swap"))
                .then(OptionsArgument.attach(CommandManager.argument("block2", PatternArgumentType.pattern()),
                    OptionsArgument.EDIT, (ctx, o) -> executeSwap(ctx, o)))));

        // /bp edit remap <from_material> [to_material] [mask=<mask>] [box=<...>]
        // 예: /bp edit remap oaks birches or /bp edit remap oaks>birches
        edit.then(CommandManager.literal("remap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "remap"))
            .then(OptionsArgument.attach(
                CommandManager.argument("from", PatternArgumentType.pattern())
                    .suggests(RemapSuggestionProvider::suggest)
                    .then(OptionsArgument.attach(
                        CommandManager.argument("to", StringArgumentType.word())
                            .suggests(RemapSuggestionProvider::suggest),
                        OptionsArgument.EDIT, EditCommandExecutors::executeRemapPair)),
                OptionsArgument.EDIT, EditCommandExecutors::executeRemapSingle)));

        // ========== DEFORM ==========

        // /bp edit deform <expression> [raw=true] [origin=true|-o] [mask=<mask>] [box=<...>] - 표현식 기반 영역 변형
        // 예: /bp edit deform "y+=sin(x/5)*3" 또는 /bp edit deform y-=2 raw=true
        edit.then(CommandManager.literal("deform")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "deform"))
            .then(OptionsArgument.attach(
                CommandManager.argument("expression", ExpressionArgumentType.expression()),
                OptionsArgument.declare(
                    "raw", CommandOptions.Kind.BOOLEAN,
                    "origin", CommandOptions.Kind.BOOLEAN,
                    "mask", CommandOptions.Kind.VALUE,
                    "box", CommandOptions.Kind.VALUE),
                EditCommandExecutors::executeDeform)));









        // Register the edit category
        parent.then(edit);
    }
}


