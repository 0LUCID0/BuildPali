package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.RatioArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PointArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.DirectionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.edit.ConnectedSelector;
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
 * Registers /bp selection: selection modes, expanding and reshaping the selection, and stored regions.
 */
public final class SelCommands {

    private static final java.util.Map<String, CommandOptions.Kind> NAMED_DIRS = declareDirections();

    private static java.util.Map<String, CommandOptions.Kind> declareDirections() {
        java.util.Map<String, CommandOptions.Kind> map = new java.util.LinkedHashMap<>();
        for (net.minecraft.util.math.Direction d : net.minecraft.util.math.Direction.values()) {
            map.put(d.getName(), CommandOptions.Kind.VALUE);
        }
        return map;
    }

    private static String namedOffsets(CommandOptions o) {
        StringBuilder sb = new StringBuilder();
        for (net.minecraft.util.math.Direction d : net.minecraft.util.math.Direction.values()) {
            String key = d.getName();
            String val = o.value(key, null);
            if (val != null) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(key).append('=').append(val);
            }
        }
        return sb.toString();
    }

    private static final java.util.Map<String, CommandOptions.Kind> CONNECTED = OptionsArgument.declare(
        "connect", CommandOptions.Kind.VALUE, "match", CommandOptions.Kind.VALUE);
    private static final java.util.Map<String, String[]> CONNECTED_VALUES = java.util.Map.of(
        "connect", new String[]{"face", "edge", "corner"}, "match", new String[]{"block", "state", "solid", "any"});
    private SelCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> sel = CommandManager.literal("selection")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.selection", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "selection"));

        // ========== WAND ==========
        sel.then(CommandManager.literal("wand")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "selection wand"))
            .then(CommandManager.literal("on").executes(ctx -> setWandActive(ctx, true)))
            .then(CommandManager.literal("off").executes(ctx -> setWandActive(ctx, false)))
            .then(CommandManager.literal("mode")
                .executes(ctx -> SelCommandExecutor.executeSelMode(ctx, null))
                .then(CommandManager.argument("type", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String t : new String[]{"cuboid","sphere","cylinder","ellipsoid","chunk","off"})
                            builder.suggest(t);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> SelCommandExecutor.executeSelMode(ctx,
                        StringArgumentType.getString(ctx, "type"))))));

        // ========== POS1 ==========
        sel.then(CommandManager.literal("pos1")
            .executes(ctx -> SelCommandExecutor.executePos(ctx, true, PointArgumentType.me()))
            .then(CommandManager.argument("point", PointArgumentType.point())
                .executes(ctx -> SelCommandExecutor.executePos(ctx, true, ctx.getArgument("point", PointArgumentType.Point.class)))));

        // ========== POS2 ==========
        sel.then(CommandManager.literal("pos2")
            .executes(ctx -> SelCommandExecutor.executePos(ctx, false, PointArgumentType.me()))
            .then(CommandManager.argument("point", PointArgumentType.point())
                .executes(ctx -> SelCommandExecutor.executePos(ctx, false, ctx.getArgument("point", PointArgumentType.Point.class)))));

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

        // ========== EXPAND ==========
        sel.then(CommandManager.literal("expand")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "expand"))
            .then(CommandManager.literal("max")
                .executes(ctx -> SelCommandExecutor.executeExpandMax(ctx, "vertical"))
                .then(CommandManager.literal("up")
                    .executes(ctx -> SelCommandExecutor.executeExpandMax(ctx, "up")))
                .then(CommandManager.literal("down")
                    .executes(ctx -> SelCommandExecutor.executeExpandMax(ctx, "down")))
                .then(CommandManager.literal("vertical")
                    .executes(ctx -> SelCommandExecutor.executeExpandMax(ctx, "vertical"))))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeExpand(ctx, IntegerArgumentType.getInteger(ctx, "amount"), null))
                .then(CommandManager.argument("dir", DirectionArgumentType.direction())
                    .executes(ctx -> SelCommandExecutor.executeExpand(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        DirectionArgumentType.getDirection(ctx, "dir")))))
            .then(OptionsArgument.slot(NAMED_DIRS, (ctx, o) -> SelTransformHandler.executeExpandNamed(ctx, namedOffsets(o)))));

        // ========== CONTRACT ==========

        sel.then(CommandManager.literal("chunks")
            .executes(SelTransformHandler::executeListChunks));

        // /bp selection trim [mask] — WorldEdit's //trim: the smallest box around the matching blocks
        sel.then(CommandManager.literal("trim")
            .executes(ctx -> SelTransformHandler.executeTrim(ctx, "existing()"))
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .executes(ctx -> SelTransformHandler.executeTrim(ctx, StringArgumentType.getString(ctx, "mask")))));

        sel.then(CommandManager.literal("contract")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "contract"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeContract(ctx, IntegerArgumentType.getInteger(ctx, "amount"), null))
                .then(CommandManager.argument("dir", DirectionArgumentType.direction())
                    .executes(ctx -> SelCommandExecutor.executeContract(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        DirectionArgumentType.getDirection(ctx, "dir")))))
            .then(OptionsArgument.slot(NAMED_DIRS, (ctx, o) -> SelTransformHandler.executeContractNamed(ctx, namedOffsets(o)))));

        // ========== SHIFT ==========
        sel.then(CommandManager.literal("shift")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "shift"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeShift(ctx, IntegerArgumentType.getInteger(ctx, "amount"), null))
                .then(CommandManager.argument("dir", DirectionArgumentType.direction())
                    .executes(ctx -> SelCommandExecutor.executeShift(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        DirectionArgumentType.getDirection(ctx, "dir"))))));

        // ========== INSET ==========
        sel.then(CommandManager.literal("inset")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "inset"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeInset(ctx, IntegerArgumentType.getInteger(ctx, "amount")))
                .then(CommandManager.argument("sides", StringArgumentType.word())
                    .executes(ctx -> {
                        String s = StringArgumentType.getString(ctx, "sides");
                        if (s.startsWith("sides=")) s = s.substring("sides=".length());
                        return SelTransformHandler.executeInset(ctx, IntegerArgumentType.getInteger(ctx, "amount"), s);
                    }))));

        // ========== OUTSET ==========
        sel.then(CommandManager.literal("outset")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "outset"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> SelCommandExecutor.executeOutset(ctx, IntegerArgumentType.getInteger(ctx, "amount")))
                .then(CommandManager.argument("sides", StringArgumentType.word())
                    .executes(ctx -> {
                        String s = StringArgumentType.getString(ctx, "sides");
                        if (s.startsWith("sides=")) s = s.substring("sides=".length());
                        return SelTransformHandler.executeOutset(ctx, IntegerArgumentType.getInteger(ctx, "amount"), s);
                    }))));

        // ========== SMART FACE DETECTION ==========
        sel.then(CommandManager.literal("face")
            .executes(ctx -> SelCommandExecutor.executeSmartFace(ctx, 2000))
            .then(CommandManager.argument("limit", IntegerArgumentType.integer(1, 50000))
                .executes(ctx -> SelCommandExecutor.executeSmartFace(ctx,
                        IntegerArgumentType.getInteger(ctx, "limit")))));

        // ========== MULTI-REGION STORAGE ==========
        sel.then(CommandManager.literal("region")
            .executes(SelCommandExecutor::executeListRegions)
            .then(CommandManager.literal("save")
                .executes(ctx -> SelCommandExecutor.executeStoreRegion(ctx, "region" + (System.currentTimeMillis() % 1000)))
                .then(CommandManager.argument("name", StringArgumentType.word())
                    .executes(ctx -> SelCommandExecutor.executeStoreRegion(ctx,
                            StringArgumentType.getString(ctx, "name")))))
            .then(CommandManager.literal("list")
                .executes(SelCommandExecutor::executeListRegions))
            .then(CommandManager.literal("delete")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "region delete"))
                .then(CommandManager.argument("name", StringArgumentType.word())
                    .executes(ctx -> SelCommandExecutor.executeRemoveRegion(ctx,
                            StringArgumentType.getString(ctx, "name")))))
            .then(CommandManager.literal("clear")
                .executes(SelCommandExecutor::executeClearRegions)));

        // ========== POLYGON / LASSO SELECTION ==========
        sel.then(CommandManager.literal("lasso")
            .executes(SelCommandExecutor::executeLassoInfo)
            .then(CommandManager.literal("add")
                .executes(ctx -> SelCommandExecutor.executeLassoAdd(ctx, null, null))
                .then(CommandManager.argument("point", PointArgumentType.point())
                    .executes(ctx -> {
                        net.minecraft.util.math.BlockPos p = PointArgumentType.get(ctx, "point");
                        return p == null ? 0 : SelCommandExecutor.executeLassoAdd(ctx, p.getX(), p.getZ());
                    })))
            .then(CommandManager.literal("finish")
                .then(CommandManager.argument("min_y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("max_y", IntegerArgumentType.integer())
                        .executes(ctx -> SelCommandExecutor.executeLassoFinish(ctx,
                                IntegerArgumentType.getInteger(ctx, "min_y"),
                                IntegerArgumentType.getInteger(ctx, "max_y"))))))
            .then(CommandManager.literal("clear")
                .executes(SelCommandExecutor::executeLassoClear)));

        // ========== 3D CONVEX HULL LASSO ==========
        sel.then(CommandManager.literal("lasso3d")
            .executes(SelCommandExecutor::executeLasso3dInfo)
            .then(CommandManager.literal("add")
                .executes(ctx -> SelCommandExecutor.executeLasso3dAdd(ctx, null, null, null))
                .then(CommandManager.argument("point", PointArgumentType.point())
                    .executes(ctx -> {
                        net.minecraft.util.math.BlockPos p = PointArgumentType.get(ctx, "point");
                        return p == null ? 0 : SelCommandExecutor.executeLasso3dAdd(ctx, p.getX(), p.getY(), p.getZ());
                    })))
            .then(CommandManager.literal("finish")
                .executes(SelCommandExecutor::executeLasso3dFinish))
            .then(CommandManager.literal("clear")
                .executes(SelCommandExecutor::executeLasso3dClear)));

        // ========== SPHERE SELECTION ==========
        sel.then(CommandManager.literal("sphere")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "sphere"))
            .then(OptionsArgument.attach(
                CommandManager.argument("radius", NumberArguments.workloadRadius()),
                OptionsArgument.AT, (ctx, o) -> {
                    int[] pos = resolveSelCenter(ctx, o);
                    return pos == null ? 0 : SelCommandExecutor.executeSelSphere(ctx,
                        pos[0], pos[1], pos[2], NumberArguments.workloadRadius(ctx, "radius"));
                })));

        // ========== CYLINDER SELECTION ==========
        sel.then(CommandManager.literal("cylinder")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "cylinder"))
            .then(CommandManager.argument("radius", NumberArguments.workloadRadius())
                .then(OptionsArgument.attach(
                    CommandManager.argument("height", NumberArguments.height()),
                    OptionsArgument.AT, (ctx, o) -> {
                        int[] pos = resolveSelCenter(ctx, o);
                        return pos == null ? 0 : SelCommandExecutor.executeSelCylinder(ctx,
                            pos[0], pos[1], pos[2],
                            NumberArguments.workloadRadius(ctx, "radius"),
                            NumberArguments.height(ctx, "height"));
                    }))));

        // ========== CONNECTED SELECTION ==========
        sel.then(CommandManager.literal("connected")
            .executes(ctx -> selectConnected(ctx, 50_000, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("limit", IntegerArgumentType.integer(1, 500_000)),
                CONNECTED, CONNECTED_VALUES, (ctx, o) -> selectConnected(ctx, IntegerArgumentType.getInteger(ctx, "limit"), o)))
            .then(OptionsArgument.slot(CONNECTED, CONNECTED_VALUES, (ctx, o) -> selectConnected(ctx, 50_000, o))));

        // ========== ELLIPSOID SELECTION ==========
        sel.then(CommandManager.literal("ellipsoid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "ellipsoid"))
            .then(CommandManager.argument("rx", NumberArguments.workloadRadius())
                .then(CommandManager.argument("ry", NumberArguments.workloadRadius())
                    .then(OptionsArgument.attach(
                        CommandManager.argument("rz", NumberArguments.workloadRadius()),
                        OptionsArgument.AT, (ctx, o) -> {
                            int[] pos = resolveSelCenter(ctx, o);
                            return pos == null ? 0 : SelCommandExecutor.executeSelEllipsoid(ctx,
                                pos[0], pos[1], pos[2],
                                NumberArguments.workloadRadius(ctx, "rx"),
                                NumberArguments.workloadRadius(ctx, "ry"),
                                NumberArguments.workloadRadius(ctx, "rz"));
                        })))));

        // ========== GROW SELECTION ==========
        // /bp selection refine <op>: reshape the selection, whatever its shape (only the selection changes, not the blocks)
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
                .executes(ctx -> refine(ctx, "smooth", 2, 0.5))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, maxN))
                    .executes(ctx -> refine(ctx, "smooth", IntegerArgumentType.getInteger(ctx, "radius"), 0.5))
                    .then(CommandManager.argument("threshold", RatioArgumentType.ratio())
                        .executes(ctx -> refine(ctx, "smooth", IntegerArgumentType.getInteger(ctx, "radius"),
                            RatioArgumentType.getRatio(ctx, "threshold"))))))
            .then(CommandManager.literal("distort")
                .executes(ctx -> refine(ctx, "distort", 8, 2))
                .then(CommandManager.argument("size", IntegerArgumentType.integer(2, 64))
                    .executes(ctx -> refine(ctx, "distort", IntegerArgumentType.getInteger(ctx, "size"), 2))
                    .then(CommandManager.argument("amount", IntegerArgumentType.integer(1, maxN))
                        .executes(ctx -> refine(ctx, "distort", IntegerArgumentType.getInteger(ctx, "size"),
                            IntegerArgumentType.getInteger(ctx, "amount"))))))
            .then(CommandManager.literal("box").executes(ctx -> refine(ctx, "bbox", 0, 0)))
            .then(CommandManager.literal("convex").executes(ctx -> refine(ctx, "hull", 0, 0))));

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

        // Register the sel category
        parent.then(sel);
    }

    private static int setWandActive(CommandContext<ServerCommandSource> ctx, boolean active) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        WandEventHandler.setWandActive(player, active);
        player.sendMessage(BuildPaliCoreFabricMod.msg(active ? "msg.sel.wand.on" : "msg.sel.wand.off"), false);
        return 1;
    }

    /** /bp selection connected [limit] [connect=face|edge|corner] [match=block|state|solid|any] */
    private static int selectConnected(CommandContext<ServerCommandSource> ctx, int limit, CommandOptions options) {
        String connect = OptionsArgument.choice(ctx, options, "connect", "face", CONNECTED_VALUES.get("connect"));
        String match = OptionsArgument.choice(ctx, options, "match", "block", CONNECTED_VALUES.get("match"));
        if (connect == null || match == null) return 0;
        var how = new ConnectedSelector.Options();
        how.maxBlocks = limit;
        how.connect = ConnectedSelector.Connect.valueOf(connect.toUpperCase(java.util.Locale.ROOT));
        how.compare = ConnectedSelector.Compare.valueOf(match.toUpperCase(java.util.Locale.ROOT));
        return SelCommandExecutor.executeSelConnected(ctx, how);
    }

    private static int[] resolveSelCenter(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        int[] pos = OptionsArgument.at(ctx, options);
        if (pos == OptionsArgument.INVALID_POS) return null;
        if (pos != null) return pos;
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return null;
        return new int[]{player.getBlockX(), player.getBlockY(), player.getBlockZ()};
    }

    private static int refine(CommandContext<ServerCommandSource> ctx, String op, int a, double b) {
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
