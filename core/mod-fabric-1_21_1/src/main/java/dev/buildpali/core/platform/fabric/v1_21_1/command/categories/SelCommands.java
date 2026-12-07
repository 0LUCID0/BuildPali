package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelCommandExecutor;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelTransformHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.WandEventHandler;

/**
 * Registers /bp sel: selection modes, expanding and reshaping the selection, stored regions and selection undo/redo.
 */
public final class SelCommands {
    private SelCommands() {}

    private static final String[] DIRECTIONS = {"up", "down", "north", "south", "east", "west", "me"};

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> sel = CommandManager.literal("sel")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.sel", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "sel"));

        // ========== WAND ==========
        sel.then(CommandManager.literal("wand")
            .executes(SelCommandExecutor::executeWand));

        // ========== POS1 ==========
        sel.then(CommandManager.literal("pos1")
            .executes(SelCommandExecutor::executePos1AtPlayer)
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(SelCommandExecutor::executePos1WithCoords)))));

        // ========== POS2 ==========
        sel.then(CommandManager.literal("pos2")
            .executes(SelCommandExecutor::executePos2AtPlayer)
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(SelCommandExecutor::executePos2WithCoords)))));

        // ========== HPOS1/HPOS2 (raytrace) ==========
        sel.then(CommandManager.literal("hpos1")
            .executes(SelCommandExecutor::executeHPos1));

        sel.then(CommandManager.literal("hpos2")
            .executes(SelCommandExecutor::executeHPos2));

        // ========== INFO (selection info) ==========
        sel.then(CommandManager.literal("info")
            .executes(SelCommandExecutor::executeSelInfo));

        // ========== CLEAR ==========
        sel.then(CommandManager.literal("clear")
            .executes(SelCommandExecutor::executeSelClear));

        // ========== CHUNK ==========
        sel.then(CommandManager.literal("chunk")
            .executes(SelCommandExecutor::executeChunk)
            // tochunks=true: grow the selection to whole chunks (name only: -s means moveselection)
            .then(OptionsArgument.slot(OptionsArgument.declare("tochunks", CommandOptions.Kind.BOOLEAN),
                (ctx, o) -> o.flag("tochunks") ? SelCommandExecutor.executeChunkExpand(ctx) : SelCommandExecutor.executeChunk(ctx))));

        // ========== SIZE ==========
        sel.then(CommandManager.literal("size")
            .executes(SelCommandExecutor::executeSelInfo));

        // ========== UNDO ==========
        sel.then(CommandManager.literal("undo")
            .executes(SelCommandExecutor::executeSelUndo));

        // ========== REDO ==========
        sel.then(CommandManager.literal("redo")
            .executes(SelCommandExecutor::executeSelRedo));

        // ========== EXPAND ==========
        sel.then(CommandManager.literal("expand")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "expand"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeExpand(ctx, IntegerArgumentType.getInteger(ctx, "amount"), null))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> SelCommandExecutor.executeExpand(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        StringArgumentType.getString(ctx, "direction"))))));

        // ========== EXPAND VERT ==========
        sel.then(CommandManager.literal("expandvert")
            .executes(SelCommandExecutor::executeExpandVert));

        // ========== CONTRACT ==========
        // /bp sel toggleeditwand — WorldEdit's //toggleeditwand: the wooden axe stops (or starts) selecting
        sel.then(CommandManager.literal("toggleeditwand")
            .executes(ctx -> {
                ServerPlayerEntity player = ctx.getSource().getPlayer();
                if (player == null) return 0;
                boolean on = WandEventHandler.toggleWand(player);
                player.sendMessage(BuildPaliCoreFabricMod.msg(on ? "msg.sel.wand.on" : "msg.sel.wand.off"), false);
                return 1;
            }));

        // /bp sel chunkinfo, /bp sel listchunks — WorldEdit's /chunkinfo and /listchunks
        sel.then(CommandManager.literal("chunkinfo")
            .executes(SelTransformHandler::executeChunkInfo));
        sel.then(CommandManager.literal("listchunks")
            .executes(SelTransformHandler::executeListChunks));

        // /bp sel trim [mask] — WorldEdit's //trim: the smallest box around the matching blocks
        sel.then(CommandManager.literal("trim")
            .executes(ctx -> SelTransformHandler.executeTrim(ctx, "existing()"))
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(ctx -> SelTransformHandler.executeTrim(ctx, StringArgumentType.getString(ctx, "mask")))));

        sel.then(CommandManager.literal("contract")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "contract"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeContract(ctx, IntegerArgumentType.getInteger(ctx, "amount"), null))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> SelCommandExecutor.executeContract(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        StringArgumentType.getString(ctx, "direction"))))));

        // ========== SHIFT ==========
        sel.then(CommandManager.literal("shift")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "shift"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeShift(ctx, IntegerArgumentType.getInteger(ctx, "amount"), null))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> SelCommandExecutor.executeShift(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        StringArgumentType.getString(ctx, "direction"))))));

        // ========== INSET ==========
        sel.then(CommandManager.literal("inset")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "inset"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeInset(ctx, IntegerArgumentType.getInteger(ctx, "amount")))));

        // ========== OUTSET ==========
        sel.then(CommandManager.literal("outset")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "outset"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeOutset(ctx, IntegerArgumentType.getInteger(ctx, "amount")))));

        // ========== SMART FACE DETECTION ==========
        sel.then(CommandManager.literal("face")
            .executes(ctx -> SelCommandExecutor.executeSmartFace(ctx, 2000))
            .then(CommandManager.argument("maxBlocks", IntegerArgumentType.integer(1, 50000))
                .executes(ctx -> SelCommandExecutor.executeSmartFace(ctx,
                        IntegerArgumentType.getInteger(ctx, "maxBlocks")))));

        // ========== MULTI-REGION STORAGE ==========
        sel.then(CommandManager.literal("store")
            .executes(ctx -> SelCommandExecutor.executeStoreRegion(ctx, "region" + (System.currentTimeMillis() % 1000)))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> SelCommandExecutor.executeStoreRegion(ctx,
                        StringArgumentType.getString(ctx, "name")))));

        sel.then(CommandManager.literal("regions")
            .executes(SelCommandExecutor::executeListRegions));

        sel.then(CommandManager.literal("delregion")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "delregion"))
            .then(CommandManager.argument("nameOrIndex", StringArgumentType.word())
                .executes(ctx -> SelCommandExecutor.executeRemoveRegion(ctx,
                        StringArgumentType.getString(ctx, "nameOrIndex")))));

        sel.then(CommandManager.literal("clearregions")
            .executes(SelCommandExecutor::executeClearRegions));

        // ========== POLYGON / LASSO SELECTION ==========
        sel.then(CommandManager.literal("lasso")
            .executes(SelCommandExecutor::executeLassoInfo)
            .then(CommandManager.literal("add")
                .executes(ctx -> SelCommandExecutor.executeLassoAdd(ctx, null, null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(ctx -> SelCommandExecutor.executeLassoAdd(ctx,
                                IntegerArgumentType.getInteger(ctx, "x"),
                                IntegerArgumentType.getInteger(ctx, "z"))))))
            .then(CommandManager.literal("finish")
                .then(CommandManager.argument("minY", IntegerArgumentType.integer())
                    .then(CommandManager.argument("maxY", IntegerArgumentType.integer())
                        .executes(ctx -> SelCommandExecutor.executeLassoFinish(ctx,
                                IntegerArgumentType.getInteger(ctx, "minY"),
                                IntegerArgumentType.getInteger(ctx, "maxY"))))))
            .then(CommandManager.literal("clear")
                .executes(SelCommandExecutor::executeLassoClear)));

        // ========== 3D CONVEX HULL LASSO ==========
        sel.then(CommandManager.literal("lasso3d")
            .executes(SelCommandExecutor::executeLasso3dInfo)
            .then(CommandManager.literal("add")
                .executes(ctx -> SelCommandExecutor.executeLasso3dAdd(ctx, null, null, null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> SelCommandExecutor.executeLasso3dAdd(ctx,
                                    IntegerArgumentType.getInteger(ctx, "x"),
                                    IntegerArgumentType.getInteger(ctx, "y"),
                                    IntegerArgumentType.getInteger(ctx, "z")))))))
            .then(CommandManager.literal("finish")
                .executes(SelCommandExecutor::executeLasso3dFinish))
            .then(CommandManager.literal("clear")
                .executes(SelCommandExecutor::executeLasso3dClear)));

        // ========== SPHERE SELECTION ==========
        sel.then(CommandManager.literal("sphere")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "sphere"))
            .then(CommandManager.argument("cx", IntegerArgumentType.integer())
                .then(CommandManager.argument("cy", IntegerArgumentType.integer())
                    .then(CommandManager.argument("cz", IntegerArgumentType.integer())
                        .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 512))
                            .executes(ctx -> SelCommandExecutor.executeSelSphere(ctx,
                                IntegerArgumentType.getInteger(ctx, "cx"),
                                IntegerArgumentType.getInteger(ctx, "cy"),
                                IntegerArgumentType.getInteger(ctx, "cz"),
                                IntegerArgumentType.getInteger(ctx, "radius"))))))));

        // ========== CYLINDER SELECTION ==========
        sel.then(CommandManager.literal("cyl")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "cyl"))
            .then(CommandManager.argument("cx", IntegerArgumentType.integer())
                .then(CommandManager.argument("cy", IntegerArgumentType.integer())
                    .then(CommandManager.argument("cz", IntegerArgumentType.integer())
                        .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 512))
                            .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 512))
                                .executes(ctx -> SelCommandExecutor.executeSelCylinder(ctx,
                                    IntegerArgumentType.getInteger(ctx, "cx"),
                                    IntegerArgumentType.getInteger(ctx, "cy"),
                                    IntegerArgumentType.getInteger(ctx, "cz"),
                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                    IntegerArgumentType.getInteger(ctx, "height")))))))));

        // ========== FUZZY SELECTION ==========
        sel.then(CommandManager.literal("fuzzy")
            .executes(ctx -> SelCommandExecutor.executeSelFuzzy(ctx, 50_000))
            .then(CommandManager.argument("maxBlocks", IntegerArgumentType.integer(1, 500_000))
                .executes(ctx -> SelCommandExecutor.executeSelFuzzy(ctx,
                    IntegerArgumentType.getInteger(ctx, "maxBlocks")))));

        // ========== ELLIPSOID SELECTION ==========
        sel.then(CommandManager.literal("ellipsoid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "ellipsoid"))
            .then(CommandManager.argument("cx", IntegerArgumentType.integer())
                .then(CommandManager.argument("cy", IntegerArgumentType.integer())
                    .then(CommandManager.argument("cz", IntegerArgumentType.integer())
                        .then(CommandManager.argument("rx", IntegerArgumentType.integer(1, 512))
                            .then(CommandManager.argument("ry", IntegerArgumentType.integer(1, 512))
                                .then(CommandManager.argument("rz", IntegerArgumentType.integer(1, 512))
                                    .executes(ctx -> SelCommandExecutor.executeSelEllipsoid(ctx,
                                        IntegerArgumentType.getInteger(ctx, "cx"),
                                        IntegerArgumentType.getInteger(ctx, "cy"),
                                        IntegerArgumentType.getInteger(ctx, "cz"),
                                        IntegerArgumentType.getInteger(ctx, "rx"),
                                        IntegerArgumentType.getInteger(ctx, "ry"),
                                        IntegerArgumentType.getInteger(ctx, "rz"))))))))));

        // ========== GROW SELECTION ==========
        // /bp sel refine <op>: reshape the selection, whatever its shape (only the selection changes, not the blocks)
        int maxN = dev.buildpali.core.logic.edit.SelectionRefine.MAX_AMOUNT;
        sel.then(CommandManager.literal("refine")
            .then(CommandManager.literal("grow")
                .executes(ctx -> refine(ctx, "grow", 1, 0))
                .then(CommandManager.argument("amount", IntegerArgumentType.integer(1, maxN))
                    .executes(ctx -> refine(ctx, "grow", IntegerArgumentType.getInteger(ctx, "amount"), 0))))
            .then(CommandManager.literal("shrink")
                .executes(ctx -> refine(ctx, "shrink", 1, 0))
                .then(CommandManager.argument("amount", IntegerArgumentType.integer(1, maxN))
                    .executes(ctx -> refine(ctx, "shrink", IntegerArgumentType.getInteger(ctx, "amount"), 0))))
            .then(CommandManager.literal("smooth")
                .executes(ctx -> refine(ctx, "smooth", 2, 50))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, maxN))
                    .executes(ctx -> refine(ctx, "smooth", IntegerArgumentType.getInteger(ctx, "radius"), 50))
                    .then(CommandManager.argument("thresholdPercent", IntegerArgumentType.integer(1, 99))
                        .executes(ctx -> refine(ctx, "smooth", IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "thresholdPercent"))))))
            .then(CommandManager.literal("distort")
                .executes(ctx -> refine(ctx, "distort", 8, 2))
                .then(CommandManager.argument("size", IntegerArgumentType.integer(2, 64))
                    .executes(ctx -> refine(ctx, "distort", IntegerArgumentType.getInteger(ctx, "size"), 2))
                    .then(CommandManager.argument("strength", IntegerArgumentType.integer(1, maxN))
                        .executes(ctx -> refine(ctx, "distort", IntegerArgumentType.getInteger(ctx, "size"),
                            IntegerArgumentType.getInteger(ctx, "strength"))))))
            .then(CommandManager.literal("bbox").executes(ctx -> refine(ctx, "bbox", 0, 0)))
            .then(CommandManager.literal("hull").executes(ctx -> refine(ctx, "hull", 0, 0))));

        sel.then(CommandManager.literal("grow")
            .executes(ctx -> SelCommandExecutor.executeSelGrow(ctx, 1))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1, 64))
                .executes(ctx -> SelCommandExecutor.executeSelGrow(ctx,
                    IntegerArgumentType.getInteger(ctx, "amount")))));

        // ========== BOOLEAN OPERATIONS ==========
        sel.then(CommandManager.literal("union")
            .executes(ctx -> SelCommandExecutor.executeSelBoolean(ctx, "union")));

        sel.then(CommandManager.literal("intersect")
            .executes(ctx -> SelCommandExecutor.executeSelBoolean(ctx, "intersect")));

        sel.then(CommandManager.literal("subtract")
            .executes(ctx -> SelCommandExecutor.executeSelBoolean(ctx, "subtract")));

        // ========== INTERACTIVE SELECTION MODE ==========
        sel.then(CommandManager.literal("mode")
            .executes(ctx -> SelCommandExecutor.executeSelMode(ctx, null))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"cuboid","sphere","cylinder","ellipsoid","off"})
                        builder.suggest(t);
                    return builder.buildFuture();
                })
                .executes(ctx -> SelCommandExecutor.executeSelMode(ctx,
                    StringArgumentType.getString(ctx, "type")))));

        // Register the sel category
        parent.then(sel);
    }

    private static int refine(CommandContext<ServerCommandSource> ctx, String op, int a, int b) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        return dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionCombine.refine(player, op, a, b);
    }

    public static String getSelMode(String playerId) {
        return SelCommandExecutor.getSelMode(playerId);
    }

    public static boolean handleInteractiveClick(String playerId, BlockPos3i clickedPos, boolean isLeftClick, ServerPlayerEntity player) {
        return SelCommandExecutor.handleInteractiveClick(playerId, clickedPos, isLeftClick, player);
    }
}
