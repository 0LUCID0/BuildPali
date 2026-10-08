package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import com.mojang.brigadier.suggestion.SuggestionProvider;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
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
 * Optional coordinates [x1 y1 z1 x2 y2 z2] can override the selection.
 */
public final class EditCommands {
    private EditCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> edit = CommandManager.literal("edit")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.edit", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "edit"));

        // ========== BASIC BLOCK OPERATIONS ==========

        // /bp edit set <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "set"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommandExecutors::executeSet)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "set " + pattern);
                }))));

        // /bp edit replace <from> <to> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("replace")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "replace"))
            .then(CommandManager.argument("from", PatternArgumentType.pattern())
                .executes(ctx -> executeReplaceNonAir(ctx))
                .then(CommandManager.argument("to", PatternArgumentType.pattern())
                    .executes(EditCommandExecutors::executeReplace)
                    .then(coordsArgument(ctx2 -> {
                        String from = PatternArgumentType.getPattern(ctx2, "from");
                        String to = PatternArgumentType.getPattern(ctx2, "to");
                        return executeWithCoords(ctx2, "replace " + from + " " + to);
                    })))));

        // ========== STRUCTURE EDGES ==========

        // /bp edit walls <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("walls")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "walls"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommandExecutors::executeWalls)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "walls " + pattern);
                }))));

        // /bp edit faces <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("faces")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "faces"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommandExecutors::executeFaces)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "faces " + pattern);
                }))));

        // /bp edit outline <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("outline")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "outline"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommandExecutors::executeOutline)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "outline " + pattern);
                }))));

        // /bp edit center <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("center")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "center"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommandExecutors::executeCenter)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "center " + pattern);
                }))));

        // /bp edit line <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("line")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "line"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommandExecutors::executeLine)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "line " + pattern);
                }))));

        // /bp edit hollow [thickness]
        edit.then(CommandManager.literal("hollow")
            .executes(ctx -> executeHollow(ctx, 1))
            .then(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> executeHollow(ctx, IntegerArgumentType.getInteger(ctx, "thickness")))));

        // ========== TERRAIN EDITING ==========

        // /bp edit smooth [iterations]
        edit.then(CommandManager.literal("smooth")
            .executes(ctx -> executeSmooth(ctx, 1))
            .then(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> executeSmooth(ctx, IntegerArgumentType.getInteger(ctx, "iterations")))));

        // /bp edit naturalize
        edit.then(CommandManager.literal("naturalize")
            .executes(EditCommandExecutors::executeNaturalize));

        // /bp edit overlay <pattern>
        edit.then(CommandManager.literal("overlay")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "overlay"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommandExecutors::executeOverlay)));

        // ========== NATURE EFFECTS ==========

        // /bp edit flora [density]
        edit.then(CommandManager.literal("flora")
            .executes(ctx -> executeFlora(ctx, 10))
            .then(CommandManager.argument("density", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeFlora(ctx, IntegerArgumentType.getInteger(ctx, "density")))));

        // /bp edit forest [type] [density] — WorldEdit's //forest: trees on the selection's ground
        edit.then(CommandManager.literal("forest")
            .executes(ctx -> executeForest(ctx, "tree", 5))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> CommandSource.suggestMatching(
                    FeatureScatter.treeTypes(), builder))
                .executes(ctx -> executeForest(ctx, StringArgumentType.getString(ctx, "type"), 5))
                .then(CommandManager.argument("density", DoubleArgumentType.doubleArg(0, 100))
                    .executes(ctx -> executeForest(ctx, StringArgumentType.getString(ctx, "type"),
                        DoubleArgumentType.getDouble(ctx, "density"))))));

        // /bp edit green
        edit.then(CommandManager.literal("green")
            .executes(EditCommandExecutors::executeGreen));

        // /bp edit snow
        edit.then(CommandManager.literal("snow")
            .executes(EditCommandExecutors::executeSnow));

        // /bp edit thaw
        edit.then(CommandManager.literal("thaw")
            .executes(EditCommandExecutors::executeThaw));

        // ========== MOVE/STACK ==========

        // /bp edit move <count> [direction] [-s]
        edit.then(CommandManager.literal("move")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "move"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", false, false))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        StringArgumentType.getString(ctx, "direction"), false, false))
                    .then(CommandManager.literal("-s")
                        .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                            StringArgumentType.getString(ctx, "direction"), true, false))
                        .then(CommandManager.literal("-a")   // the selection's air stays behind
                            .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                                StringArgumentType.getString(ctx, "direction"), true, true))))
                    .then(CommandManager.literal("-a")
                        .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                            StringArgumentType.getString(ctx, "direction"), false, true))))));

        // /bp edit stack <count> [direction] [-s]
        edit.then(CommandManager.literal("stack")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "stack"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", false))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        StringArgumentType.getString(ctx, "direction"), false))
                    .then(CommandManager.literal("-s")
                        .executes(ctx -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                            StringArgumentType.getString(ctx, "direction"), true))))));

        // /bp edit clone <count> [direction] [-s] — like stack, but non-destructive
        // to the "count" (a single copy placed at count*direction, source untouched).
        edit.then(CommandManager.literal("clone")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "clone"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", false))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        StringArgumentType.getString(ctx, "direction"), false))
                    .then(CommandManager.literal("-s")
                        .executes(ctx -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                            StringArgumentType.getString(ctx, "direction"), true))))));

        // /bp edit rotate <degrees> — rotate the selection in place about its centre
        edit.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "rotate"))
            .then(CommandManager.argument("degrees", IntegerArgumentType.integer(-270, 270))
                .executes(ctx -> executeInPlace(ctx, IntegerArgumentType.getInteger(ctx, "degrees"), null))));

        // /bp edit flip <x|y|z> — mirror the selection in place
        edit.then(CommandManager.literal("flip")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "flip"))
            .then(CommandManager.argument("axis", StringArgumentType.word())
                .suggests((ctx, b) -> { b.suggest("x"); b.suggest("y"); b.suggest("z"); return b.buildFuture(); })
                .executes(ctx -> executeInPlace(ctx, 0, StringArgumentType.getString(ctx, "axis")))));

        // /bp edit extrude <amount> <direction> — push a face out (or carve it in when negative)
        edit.then(CommandManager.literal("extrude")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "extrude"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(-64, 64))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, b) -> { for (String dir : DIRECTIONS) if (!"me".equals(dir)) b.suggest(dir); return b.buildFuture(); })
                    .executes(ctx -> executeExtrude(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        StringArgumentType.getString(ctx, "direction"))))));

        // /bp edit regen
        edit.then(CommandManager.literal("regen")
            .executes(EditCommandExecutors::executeRegen));

        // /bp edit lay <pattern> — FastAsyncWorldEdit's //lay: each column's top block becomes the pattern
        edit.then(CommandManager.literal("lay")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "lay"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> executeCommand(ctx, "lay " + PatternArgumentType.getPattern(ctx, "pattern")))));
        // /bp edit fall — FastAsyncWorldEdit's //fall: floating blocks in the selection fall
        edit.then(CommandManager.literal("fall")
            .executes(ctx -> executeCommand(ctx, "fall")));
        // /bp edit air — FastAsyncWorldEdit's //air: the selection becomes air
        edit.then(CommandManager.literal("air")
            .executes(ctx -> executeCommand(ctx, "set air")));
        // /bp edit fixblocks — FastAsyncWorldEdit's //fixblocks: the shapes and connections (edit update)
        edit.then(CommandManager.literal("fixblocks")
            .executes(ctx -> executeUpdate(ctx, false)));

        // /bp edit snowsmooth [iterations] [maxStack] — WorldEdit's //snowsmooth
        edit.then(CommandManager.literal("snowsmooth")
            .executes(ctx -> executeSnowSmooth(ctx, 1, 1))
            .then(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> executeSnowSmooth(ctx, IntegerArgumentType.getInteger(ctx, "iterations"), 1))
                .then(CommandManager.argument("maxStack", IntegerArgumentType.integer(0, 8))
                    .executes(ctx -> executeSnowSmooth(ctx, IntegerArgumentType.getInteger(ctx, "iterations"),
                        IntegerArgumentType.getInteger(ctx, "maxStack"))))));

        // /bp edit update [shapes|physics] — WorldEdit's //update
        edit.then(CommandManager.literal("update")
            .executes(ctx -> executeUpdate(ctx, false))
            .then(CommandManager.literal("shapes").executes(ctx -> executeUpdate(ctx, false)))
            .then(CommandManager.literal("physics").executes(ctx -> executeUpdate(ctx, true))));

        // /bp edit light - 주변 light 업데이트
        edit.then(CommandManager.literal("light")
            .executes(EditCommandExecutors::executeLight));

        // ========== SWAP/REMAP ==========

        // /bp edit swap <block1> <block2> - 두 블록 종류를 서로 교환
        edit.then(CommandManager.literal("swap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "swap"))
            .then(CommandManager.argument("block1", PatternArgumentType.pattern())
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "swap"))
                .then(CommandManager.argument("block2", PatternArgumentType.pattern())
                    .executes(EditCommandExecutors::executeSwap))));

        // /bp edit remap <from_material> <to_material> or /bp edit remap <mapping>
        // 예: /bp edit remap oaks birches or /bp edit remap oaks>birches
        edit.then(CommandManager.literal("remap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "remap"))
            .then(CommandManager.argument("mapping", StringArgumentType.greedyString())
                .suggests(RemapSuggestionProvider::suggest)
                .executes(EditCommandExecutors::executeRemap)));

        // ========== DEFORM ==========

        // /bp edit deform <expression> - 표현식 기반 영역 변형
        // 표현식: x, y, z 좌표를 변형하는 수식
        // 예: /bp edit deform "y+=sin(x/5)*3" - 사인파 지형
        edit.then(CommandManager.literal("deform")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "deform"))
            .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                .executes(EditCommandExecutors::executeDeform)));









        // Register the edit category
        parent.then(edit);
    }
}


