package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UnifiedHistoryService;
import dev.buildpali.api.region.CompositeRegions;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.region.EllipsoidRegion;
import dev.buildpali.api.region.CylinderRegion;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.core.logic.edit.FuzzySelector;

/**
 * Selection commands with full argument support.
 * Structure: /bp sel <subcommand> ...
 * Subcommands: wand, pos1, pos2, hpos1, hpos2, info, clear, expand, contract, shift, inset, outset
 */
public final class SelCommands {
    private SelCommands() {}

    private static final String[] DIRECTIONS = {"up", "down", "north", "south", "east", "west", "me"};
    private static final String PLAYER_ONLY = "error.player_only";

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> sel = CommandManager.literal("sel")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.sel", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "sel"));

        // ========== WAND ==========
        // /bp sel wand
        sel.then(CommandManager.literal("wand")
            .executes(SelCommands::executeWand));

        // ========== POS1 ==========
        // /bp sel pos1 [x y z]
        sel.then(CommandManager.literal("pos1")
            .executes(SelCommands::executePos1AtPlayer)
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(SelCommands::executePos1WithCoords)))));

        // ========== POS2 ==========
        // /bp sel pos2 [x y z]
        sel.then(CommandManager.literal("pos2")
            .executes(SelCommands::executePos2AtPlayer)
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(SelCommands::executePos2WithCoords)))));

        // ========== HPOS1/HPOS2 (raytrace) ==========
        sel.then(CommandManager.literal("hpos1")
            .executes(SelCommands::executeHPos1));

        sel.then(CommandManager.literal("hpos2")
            .executes(SelCommands::executeHPos2));

        // ========== INFO (selection info) ==========
        // /bp sel info
        sel.then(CommandManager.literal("info")
            .executes(SelCommands::executeSelInfo));

        // ========== CLEAR ==========
        // /bp sel clear
        sel.then(CommandManager.literal("clear")
            .executes(SelCommands::executeSelClear));

        // ========== CHUNK ==========
        // /bp sel chunk       - select current chunk
        // /bp sel chunk -s    - expand selection to cover all chunks within it
        sel.then(CommandManager.literal("chunk")
            .executes(SelCommands::executeChunk)
            .then(CommandManager.literal("-s")
                .executes(SelCommands::executeChunkExpand)));

        // ========== SIZE ==========
        // /bp sel size - show selection size (alias for info)
        sel.then(CommandManager.literal("size")
            .executes(SelCommands::executeSelInfo));

        // ========== UNDO ==========
        // /bp sel undo - undo last selection change
        sel.then(CommandManager.literal("undo")
            .executes(SelCommands::executeSelUndo));

        // ========== REDO ==========
        // /bp sel redo - redo selection change
        sel.then(CommandManager.literal("redo")
            .executes(SelCommands::executeSelRedo));

        // ========== EXPAND ==========
        // /bp sel expand <amount> [direction]
        sel.then(CommandManager.literal("expand")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "expand"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> executeExpand(ctx, IntegerArgumentType.getInteger(ctx, "amount"), null))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeExpand(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        StringArgumentType.getString(ctx, "direction"))))));

        // ========== CONTRACT ==========
        // /bp sel contract <amount> [direction]
        sel.then(CommandManager.literal("contract")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "contract"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> executeContract(ctx, IntegerArgumentType.getInteger(ctx, "amount"), null))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeContract(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        StringArgumentType.getString(ctx, "direction"))))));

        // ========== SHIFT ==========
        // /bp sel shift <amount> [direction]
        sel.then(CommandManager.literal("shift")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "shift"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> executeShift(ctx, IntegerArgumentType.getInteger(ctx, "amount"), null))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeShift(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        StringArgumentType.getString(ctx, "direction"))))));

        // ========== INSET ==========
        // /bp sel inset <amount>
        sel.then(CommandManager.literal("inset")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "inset"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> executeInset(ctx, IntegerArgumentType.getInteger(ctx, "amount")))));

        // ========== OUTSET ==========
        // /bp sel outset <amount>
        sel.then(CommandManager.literal("outset")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "outset"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> executeOutset(ctx, IntegerArgumentType.getInteger(ctx, "amount")))));

        // ========== SMART FACE DETECTION ==========
        // /bp sel face [maxBlocks]  — flood-fill select connected coplanar same-type face
        sel.then(CommandManager.literal("face")
            .executes(ctx -> executeSmartFace(ctx, 2000))
            .then(CommandManager.argument("maxBlocks", IntegerArgumentType.integer(1, 50000))
                .executes(ctx -> executeSmartFace(ctx,
                        IntegerArgumentType.getInteger(ctx, "maxBlocks")))));

        // ========== MULTI-REGION STORAGE ==========

        // /bp sel store [name]  — save current selection as a named region
        sel.then(CommandManager.literal("store")
            .executes(ctx -> executeStoreRegion(ctx, "region" +
                    (System.currentTimeMillis() % 1000)))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> executeStoreRegion(ctx,
                        StringArgumentType.getString(ctx, "name")))));

        // /bp sel regions  — list stored regions
        sel.then(CommandManager.literal("regions")
            .executes(SelCommands::executeListRegions));

        // /bp sel delregion <name|index>  — remove a stored region
        sel.then(CommandManager.literal("delregion")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "delregion"))
            .then(CommandManager.argument("nameOrIndex", StringArgumentType.word())
                .executes(ctx -> executeRemoveRegion(ctx,
                        StringArgumentType.getString(ctx, "nameOrIndex")))));

        // /bp sel clearregions  — clear all stored regions
        sel.then(CommandManager.literal("clearregions")
            .executes(SelCommands::executeClearRegions));

        // ========== POLYGON / LASSO SELECTION ==========

        // /bp sel lasso add [x z]
        sel.then(CommandManager.literal("lasso")
            .executes(SelCommands::executeLassoInfo)
            .then(CommandManager.literal("add")
                .executes(ctx -> executeLassoAdd(ctx, null, null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(ctx -> executeLassoAdd(ctx,
                                IntegerArgumentType.getInteger(ctx, "x"),
                                IntegerArgumentType.getInteger(ctx, "z"))))))
            .then(CommandManager.literal("finish")
                .then(CommandManager.argument("minY", IntegerArgumentType.integer())
                    .then(CommandManager.argument("maxY", IntegerArgumentType.integer())
                        .executes(ctx -> executeLassoFinish(ctx,
                                IntegerArgumentType.getInteger(ctx, "minY"),
                                IntegerArgumentType.getInteger(ctx, "maxY"))))))
            .then(CommandManager.literal("clear")
                .executes(SelCommands::executeLassoClear)));

        // ========== 3D CONVEX HULL LASSO ==========
        // /bp sel lasso3d add [x y z]   — add 3D point (≥4 needed)
        // /bp sel lasso3d finish         — compute convex hull and activate
        // /bp sel lasso3d clear
        sel.then(CommandManager.literal("lasso3d")
            .executes(SelCommands::executeLasso3dInfo)
            .then(CommandManager.literal("add")
                .executes(ctx -> executeLasso3dAdd(ctx, null, null, null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> executeLasso3dAdd(ctx,
                                    IntegerArgumentType.getInteger(ctx, "x"),
                                    IntegerArgumentType.getInteger(ctx, "y"),
                                    IntegerArgumentType.getInteger(ctx, "z")))))))
            .then(CommandManager.literal("finish")
                .executes(SelCommands::executeLasso3dFinish))
            .then(CommandManager.literal("clear")
                .executes(SelCommands::executeLasso3dClear)));

        // ========== SPHERE SELECTION ==========
        // /bp sel sphere <cx> <cy> <cz> <radius>
        // — sets pos1/pos2 to the axis-aligned bounding box of the sphere
        sel.then(CommandManager.literal("sphere")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "sphere"))
            .then(CommandManager.argument("cx", IntegerArgumentType.integer())
                .then(CommandManager.argument("cy", IntegerArgumentType.integer())
                    .then(CommandManager.argument("cz", IntegerArgumentType.integer())
                        .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 512))
                            .executes(ctx -> executeSelSphere(ctx,
                                IntegerArgumentType.getInteger(ctx, "cx"),
                                IntegerArgumentType.getInteger(ctx, "cy"),
                                IntegerArgumentType.getInteger(ctx, "cz"),
                                IntegerArgumentType.getInteger(ctx, "radius"))))))));

        // ========== CYLINDER SELECTION ==========
        // /bp sel cyl <cx> <cy> <cz> <radius> <height>
        // — sets pos1/pos2 to the axis-aligned bounding box of the cylinder
        sel.then(CommandManager.literal("cyl")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "cyl"))
            .then(CommandManager.argument("cx", IntegerArgumentType.integer())
                .then(CommandManager.argument("cy", IntegerArgumentType.integer())
                    .then(CommandManager.argument("cz", IntegerArgumentType.integer())
                        .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 512))
                            .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 512))
                                .executes(ctx -> executeSelCylinder(ctx,
                                    IntegerArgumentType.getInteger(ctx, "cx"),
                                    IntegerArgumentType.getInteger(ctx, "cy"),
                                    IntegerArgumentType.getInteger(ctx, "cz"),
                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                    IntegerArgumentType.getInteger(ctx, "height")))))))));

        // ========== FUZZY SELECTION ==========
        // /bp sel fuzzy [maxBlocks]
        // — flood-fill from crosshair target, selecting all 6-connected same-type blocks
        sel.then(CommandManager.literal("fuzzy")
            .executes(ctx -> executeSelFuzzy(ctx, 50_000))
            .then(CommandManager.argument("maxBlocks", IntegerArgumentType.integer(1, 500_000))
                .executes(ctx -> executeSelFuzzy(ctx,
                    IntegerArgumentType.getInteger(ctx, "maxBlocks")))));

        // ========== ELLIPSOID SELECTION ==========
        // /bp sel ellipsoid <cx> <cy> <cz> <rx> <ry> <rz>
        sel.then(CommandManager.literal("ellipsoid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sel", "ellipsoid"))
            .then(CommandManager.argument("cx", IntegerArgumentType.integer())
                .then(CommandManager.argument("cy", IntegerArgumentType.integer())
                    .then(CommandManager.argument("cz", IntegerArgumentType.integer())
                        .then(CommandManager.argument("rx", IntegerArgumentType.integer(1, 512))
                            .then(CommandManager.argument("ry", IntegerArgumentType.integer(1, 512))
                                .then(CommandManager.argument("rz", IntegerArgumentType.integer(1, 512))
                                    .executes(ctx -> executeSelEllipsoid(ctx,
                                        IntegerArgumentType.getInteger(ctx, "cx"),
                                        IntegerArgumentType.getInteger(ctx, "cy"),
                                        IntegerArgumentType.getInteger(ctx, "cz"),
                                        IntegerArgumentType.getInteger(ctx, "rx"),
                                        IntegerArgumentType.getInteger(ctx, "ry"),
                                        IntegerArgumentType.getInteger(ctx, "rz"))))))))));

        // ========== GROW SELECTION ==========
        // /bp sel grow [amount]  — expand selection outward by flood-filling adjacent non-air
        sel.then(CommandManager.literal("grow")
            .executes(ctx -> executeSelGrow(ctx, 1))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1, 64))
                .executes(ctx -> executeSelGrow(ctx,
                    IntegerArgumentType.getInteger(ctx, "amount")))));

        // ========== BOOLEAN OPERATIONS ==========
        // /bp sel union        — expand current selection to include stored region
        sel.then(CommandManager.literal("union")
            .executes(ctx -> executeSelBoolean(ctx, "union")));

        // /bp sel intersect    — shrink current selection to only the overlap with stored region
        sel.then(CommandManager.literal("intersect")
            .executes(ctx -> executeSelBoolean(ctx, "intersect")));

        // /bp sel subtract     — remove stored region from current selection
        sel.then(CommandManager.literal("subtract")
            .executes(ctx -> executeSelBoolean(ctx, "subtract")));

        // ========== INTERACTIVE SELECTION MODE ==========
        // /bp sel mode <type>  — 다음 Wand 클릭을 특정 선택 모드로 해석
        // cuboid (기본), sphere, cylinder, ellipsoid, off
        sel.then(CommandManager.literal("mode")
            .executes(ctx -> executeSelMode(ctx, null))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"cuboid","sphere","cylinder","ellipsoid","off"})
                        builder.suggest(t);
                    return builder.buildFuture();
                })
                .executes(ctx -> executeSelMode(ctx,
                    StringArgumentType.getString(ctx, "type")))));

        // Register the sel category
        parent.then(sel);
    }

    // ========== Wand ==========

    // ── Interactive Selection Mode ────────────────────────────────────────────
    // Tracks each player's current wand interaction mode.
    // cuboid = default, sphere = click sets center then radius, etc.
    private static final java.util.Map<String, String> PLAYER_SEL_MODE =
        new java.util.concurrent.ConcurrentHashMap<>();
    // For sphere/cylinder: stores the first click (center)
    private static final java.util.Map<String, BlockPos3i> PENDING_CENTER =
        new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Returns the current selection mode for a player ("cuboid" is the default).
     */
    public static String getSelMode(String playerId) {
        return PLAYER_SEL_MODE.getOrDefault(playerId, "cuboid");
    }

    /**
     * /bp sel mode <type>
     * Sets the interactive selection mode.  In sphere/cylinder mode, the first
     * Wand click sets the center and the second click sets the radius
     * (distance from center to clicked block).
     */
    private static int executeSelMode(CommandContext<ServerCommandSource> ctx, String type) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        if (type == null || type.equalsIgnoreCase("off")
                || type.equalsIgnoreCase("cuboid")) {
            PLAYER_SEL_MODE.remove(playerId);
            PENDING_CENTER.remove(playerId);
            player.sendMessage(net.minecraft.text.Text.literal(
                "§a[BuildPali] §r선택 모드: §b직육면체 (기본)§r 으로 변경."), false);
            return 1;
        }

        String normalized = type.toLowerCase();
        switch (normalized) {
            case "sphere", "cylinder", "ellipsoid" -> {
                PLAYER_SEL_MODE.put(playerId, normalized);
                PENDING_CENTER.remove(playerId);
                player.sendMessage(net.minecraft.text.Text.literal(
                    "§a[BuildPali] §r선택 모드: §b" + normalized + "§r\n"
                    + "  §7첫 번째 Wand 클릭 = 중심, 두 번째 클릭 = 반지름/크기"), false);
            }
            default -> {
                player.sendMessage(net.minecraft.text.Text.literal(
                    "§c[BuildPali] §r알 수 없는 모드: §e" + type
                    + "§r. 사용 가능: §7cuboid, sphere, cylinder, ellipsoid"), false);
                return 0;
            }
        }
        return 1;
    }

    /**
     * Called by {@link dev.buildpali.core.platform.fabric.v1_21_1.event.WandEventHandler}
     * when a wand click occurs.  Handles the multi-click interactive modes.
     *
     * @return {@code true} if the click was handled by the interactive mode
     *         (caller should skip normal pos1/pos2 assignment).
     */
    public static boolean handleInteractiveClick(String playerId,
                                                  BlockPos3i clickedPos,
                                                  boolean isLeftClick,
                                                  net.minecraft.server.network.ServerPlayerEntity player) {
        String mode = PLAYER_SEL_MODE.getOrDefault(playerId, "cuboid");
        if ("cuboid".equals(mode)) return false; // normal handling

        BlockPos3i pending = PENDING_CENTER.get(playerId);

        if (pending == null) {
            // First click — store as center
            PENDING_CENTER.put(playerId, clickedPos);
            player.sendMessage(net.minecraft.text.Text.literal(
                "§a[BuildPali] §r중심 §e(" + clickedPos.getX() + ","
                + clickedPos.getY() + "," + clickedPos.getZ() + ")§r 설정.\n"
                + "  §7두 번째 클릭으로 반지름/크기를 결정하세요."), false);
            return true;
        }

        // Second click — compute radius/size and apply
        PENDING_CENTER.remove(playerId);
        int cx = pending.getX(), cy = pending.getY(), cz = pending.getZ();
        int tx = clickedPos.getX(), ty = clickedPos.getY(), tz = clickedPos.getZ();

        switch (mode) {
            case "sphere" -> {
                int r = (int) Math.round(Math.sqrt(
                    (double)(tx-cx)*(tx-cx) + (double)(ty-cy)*(ty-cy) + (double)(tz-cz)*(tz-cz)));
                r = Math.max(1, r);
                BlockPos3i p1 = new BlockPos3i(cx-r, cy-r, cz-r);
                BlockPos3i p2 = new BlockPos3i(cx+r, cy+r, cz+r);
                BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
                BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);
                SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                if (selSvc != null) selSvc.setActiveRegion(
                    new SphereRegion(pending, r));
                player.sendMessage(net.minecraft.text.Text.literal(
                    "§a[BuildPali] §r구형 선택: 중심 §e(" + cx + "," + cy + "," + cz
                    + ")§r 반지름 §e" + r), false);
            }
            case "cylinder" -> {
                int r = (int) Math.round(Math.sqrt(
                    (double)(tx-cx)*(tx-cx) + (double)(tz-cz)*(tz-cz)));
                r = Math.max(1, r);
                int h = Math.max(1, Math.abs(ty - cy) + 1);
                int baseY = Math.min(cy, ty);
                BlockPos3i p1 = new BlockPos3i(cx-r, baseY, cz-r);
                BlockPos3i p2 = new BlockPos3i(cx+r, baseY+h-1, cz+r);
                BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
                BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);
                SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                if (selSvc != null) selSvc.setActiveRegion(
                    new CylinderRegion(
                        new BlockPos3i(cx, baseY, cz), r, h));
                player.sendMessage(net.minecraft.text.Text.literal(
                    "§a[BuildPali] §r원통 선택: 중심 §e(" + cx + "," + cy + "," + cz
                    + ")§r 반지름 §e" + r + "§r 높이 §e" + h), false);
            }
            case "ellipsoid" -> {
                int rx = Math.max(1, Math.abs(tx - cx));
                int ry = Math.max(1, Math.abs(ty - cy));
                int rz = Math.max(1, Math.abs(tz - cz));
                BlockPos3i p1 = new BlockPos3i(cx-rx, cy-ry, cz-rz);
                BlockPos3i p2 = new BlockPos3i(cx+rx, cy+ry, cz+rz);
                BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
                BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);
                SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                if (selSvc != null) selSvc.setActiveRegion(
                    new EllipsoidRegion(pending, rx, ry, rz));
                player.sendMessage(net.minecraft.text.Text.literal(
                    "§a[BuildPali] §r타원체 선택: 중심 §e(" + cx + "," + cy + "," + cz
                    + ")§r 반축 §e(" + rx + "," + ry + "," + rz + ")"), false);
            }
        }
        return true;
    }

    /**
     * Records current selection to history before making changes.
     */
    private static void recordSelectionHistory(String playerId) {
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            SelectionHistoryService.recordSelection(playerId, sel.getPos1(), sel.getPos2());
            // Also record in unified history for smart undo/redo
            UnifiedHistoryService.recordSelectionChange(playerId, sel.getPos1(), sel.getPos2());
        }
    }

    // Helper: set position only if it has changed. Returns true if OK to continue, false to abort command.
    private static boolean setPosIfChanged(ServerPlayerEntity player, String playerId, boolean isPos1, BlockPos3i newPos) {
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            BlockPos3i current = isPos1 ? sel.getPos1() : sel.getPos2();
            if (current != null && current.getX() == newPos.getX() && current.getY() == newPos.getY() && current.getZ() == newPos.getZ()) {
                // No change — silently abort (no message)
                return false;
            }
        }
        return true;
    }

    private static int executeWand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        net.minecraft.item.ItemStack wand = new net.minecraft.item.ItemStack(net.minecraft.item.Items.WOODEN_AXE);
        if (player.getInventory().insertStack(wand)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.wand.added"), false);
        } else {
            boolean dropped = player.dropItem(wand, false) != null;
            player.sendMessage(dropped ?
                BuildPaliCoreFabricMod.msg("msg.wand.drop") :
                BuildPaliCoreFabricMod.msg("msg.wand.fail"), false);
        }
        return 1;
    }

    // ========== Pos1/Pos2 ==========

    private static int executePos1AtPlayer(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        // Use player's current block position for command invocation (no coordinate args)
        BlockPos pos = player.getBlockPos();
        BlockPos3i bp = new BlockPos3i(pos.getX(), pos.getY(), pos.getZ());
        if (!setPosIfChanged(player, playerId, true, bp)) return 0;
        boolean changed = BuildPaliCoreFabricMod.setPlayerPos1(playerId, bp);
        if (changed) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos1.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
             BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
         }
        return 1;
    }
    private static int executePos1WithCoords(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        int x = IntegerArgumentType.getInteger(ctx, "x");
        int y = IntegerArgumentType.getInteger(ctx, "y");
        int z = IntegerArgumentType.getInteger(ctx, "z");
        BlockPos3i bp = new BlockPos3i(x, y, z);
        if (!setPosIfChanged(player, playerId, true, bp)) return 0;
        boolean changed = BuildPaliCoreFabricMod.setPlayerPos1(playerId, bp);
        if (changed) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos1.set",
                "x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z));
             BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
         }
        return 1;
    }
    private static int executePos2AtPlayer(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        // Use player's current block position for command invocation (no coordinate args)
        BlockPos pos = player.getBlockPos();
        BlockPos3i bp = new BlockPos3i(pos.getX(), pos.getY(), pos.getZ());
        if (!setPosIfChanged(player, playerId, false, bp)) return 0;
        boolean changed2 = BuildPaliCoreFabricMod.setPlayerPos2(playerId, bp);
        if (changed2) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos2.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
             BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
         }
        return 1;
    }
    private static int executePos2WithCoords(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        int x = IntegerArgumentType.getInteger(ctx, "x");
        int y = IntegerArgumentType.getInteger(ctx, "y");
        int z = IntegerArgumentType.getInteger(ctx, "z");
        BlockPos3i bp = new BlockPos3i(x, y, z);
        if (!setPosIfChanged(player, playerId, false, bp)) return 0;
        boolean changed3 = BuildPaliCoreFabricMod.setPlayerPos2(playerId, bp);
        if (changed3) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos2.set",
                "x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z));
             BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
         }
        return 1;
    }

    // ========== HPos1/HPos2 (raytrace) ==========

    private static int executeHPos1(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        // Raytrace to find the block the player is looking at
        net.minecraft.util.hit.BlockHitResult hitResult = raytraceBlock(player, 256.0);
        if (hitResult == null || hitResult.getType() == net.minecraft.util.hit.HitResult.Type.MISS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.no.block"), false);
            return 0;
        }
        recordSelectionHistory(playerId);

        BlockPos pos = hitResult.getBlockPos();
        BlockPos3i bp = new BlockPos3i(pos.getX(), pos.getY(), pos.getZ());
        if (!setPosIfChanged(player, playerId, true, bp)) return 0;
        boolean changed4 = BuildPaliCoreFabricMod.setPlayerPos1(playerId, bp);
        if (changed4) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos1.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
             BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
         }
        return 1;
    }

    private static int executeHPos2(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        // Raytrace to find the block the player is looking at
        net.minecraft.util.hit.BlockHitResult hitResult = raytraceBlock(player, 256.0);
        if (hitResult == null || hitResult.getType() == net.minecraft.util.hit.HitResult.Type.MISS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.no.block"), false);
            return 0;
        }
        recordSelectionHistory(playerId);

        BlockPos pos = hitResult.getBlockPos();
        BlockPos3i bp = new BlockPos3i(pos.getX(), pos.getY(), pos.getZ());
        if (!setPosIfChanged(player, playerId, false, bp)) return 0;
        boolean changed5 = BuildPaliCoreFabricMod.setPlayerPos2(playerId, bp);
        if (changed5) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos2.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
             BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
         }
        return 1;
    }
    /**
     * Performs a raytrace from the player's eye position in the direction they are looking.
     * @param player The player
     * @param maxDistance Maximum distance to trace
     * @return BlockHitResult or null if no block found
     */
    private static net.minecraft.util.hit.BlockHitResult raytraceBlock(ServerPlayerEntity player, double maxDistance) {
        net.minecraft.util.math.Vec3d eyePos = player.getEyePos();
        net.minecraft.util.math.Vec3d lookVec = player.getRotationVec(1.0F);
        net.minecraft.util.math.Vec3d endPos = eyePos.add(lookVec.multiply(maxDistance));

        return player.getWorld().raycast(new net.minecraft.world.RaycastContext(
            eyePos, endPos,
            net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
            net.minecraft.world.RaycastContext.FluidHandling.NONE,
            player
        ));
    }

    // ========== Selection Info ==========

    private static int executeSelInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
            return 0;
        }
        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();
        int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
        int sizeY = Math.abs(p2.getY() - p1.getY()) + 1;
        int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;
        long blocks = (long) sizeX * sizeY * sizeZ;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.info",
            "x1", String.valueOf(p1.getX()), "y1", String.valueOf(p1.getY()), "z1", String.valueOf(p1.getZ()),
            "x2", String.valueOf(p2.getX()), "y2", String.valueOf(p2.getY()), "z2", String.valueOf(p2.getZ()),
            "sizeX", String.valueOf(sizeX), "sizeY", String.valueOf(sizeY), "sizeZ", String.valueOf(sizeZ),
            "blocks", String.valueOf(blocks)), false);
        return 1;
    }

    private static int executeSelClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.clear();
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.cleared"), false);
        return 1;
    }

    // ========== Chunk ==========

    private static int executeChunk(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        BlockPos pos = player.getBlockPos();
        // Chunk is 16x16, from y=-64 to y=319 (or world height)
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        int maxX = minX + 15;
        int maxZ = minZ + 15;
        int minY = player.getWorld().getBottomY();
        int maxY = player.getWorld().getTopY() - 1;

        BuildPaliCoreFabricMod.setPlayerPos1(playerId, new BlockPos3i(minX, minY, minZ));
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, new BlockPos3i(maxX, maxY, maxZ));

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.chunk.selected",
            "x1", String.valueOf(minX), "z1", String.valueOf(minZ),
            "x2", String.valueOf(maxX), "z2", String.valueOf(maxZ)), false);
        return 1;
    }

    /**
     * /bp sel chunk -s
     * Expands pos1/pos2 to cover all full chunks that overlap the current selection.
     * Equivalent to WorldEdit's {@code //chunk -s}.
     */
    private static int executeChunkExpand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel =
            BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r선택 영역이 필요합니다."), false);
            return 0;
        }

        recordSelectionHistory(playerId);

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        // Snap to chunk boundaries
        int chunkMinX = (min.getX() >> 4) << 4;
        int chunkMinZ = (min.getZ() >> 4) << 4;
        int chunkMaxX = ((max.getX() >> 4) << 4) + 15;
        int chunkMaxZ = ((max.getZ() >> 4) << 4) + 15;
        int minY = player.getWorld().getBottomY();
        int maxY = player.getWorld().getTopY() - 1;

        BuildPaliCoreFabricMod.setPlayerPos1(playerId,
            new BlockPos3i(chunkMinX, minY, chunkMinZ));
        BuildPaliCoreFabricMod.setPlayerPos2(playerId,
            new BlockPos3i(chunkMaxX, maxY, chunkMaxZ));

        int chunkCount =
            ((chunkMaxX - chunkMinX) / 16 + 1) *
            ((chunkMaxZ - chunkMinZ) / 16 + 1);
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r선택 영역을 §b" + chunkCount + "§r 청크로 확장 완료\n"
            + "  §7(" + chunkMinX + "," + chunkMinZ + ") ~ ("
            + chunkMaxX + "," + chunkMaxZ + ")"), false);
        return 1;
    }

    // ========== Selection Undo/Redo ==========

    private static int executeSelUndo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionHistoryService.SelectionState prevState = SelectionHistoryService.undo(playerId);
        if (prevState == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.undo.none"), false);
            return 0;
        }

        // Also undo in unified history
        UnifiedHistoryService.undo(playerId);

        // Restore selection without recording to history
        if (prevState.getPos1() != null) {
            BuildPaliCoreFabricMod.setPlayerPos1(playerId, prevState.getPos1());
        }
        if (prevState.getPos2() != null) {
            BuildPaliCoreFabricMod.setPlayerPos2(playerId, prevState.getPos2());
        }

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.undo.success"), false);
        return 1;
    }

    private static int executeSelRedo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionHistoryService.SelectionState nextState = SelectionHistoryService.redo(playerId);
        if (nextState == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.redo.none"), false);
            return 0;
        }

        // Also redo in unified history
        UnifiedHistoryService.redo(playerId);

        // Restore selection without recording to history
        if (nextState.getPos1() != null) {
            BuildPaliCoreFabricMod.setPlayerPos1(playerId, nextState.getPos1());
        }
        if (nextState.getPos2() != null) {
            BuildPaliCoreFabricMod.setPlayerPos2(playerId, nextState.getPos2());
        }

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.redo.success"), false);
        return 1;
    }

    // ========== Expand/Contract/Shift ==========

    private record SelectionContext(String playerId, SelectionService sel, ServerPlayerEntity player) {}

    private static ServerPlayerEntity requirePlayer(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(PLAYER_ONLY), false);
            return null;
        }
        return player;
    }

    private static SelectionContext requireSelection(CommandContext<ServerCommandSource> ctx, boolean recordHistory) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return null;

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
            return null;
        }
        if (recordHistory) {
            recordSelectionHistory(player.getUuidAsString());
        }
        return new SelectionContext(player.getUuidAsString(), sel, player);
    }

    private static int executeExpand(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();
        String dir = resolveDirection(direction, selection.player());

        int[] delta = getDirectionDelta(dir, amount);
        if (delta == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        // Expand: move the appropriate boundary outward
        BlockPos3i newP1 = p1;
        BlockPos3i newP2 = p2;

        if (delta[0] < 0) newP1 = new BlockPos3i(p1.getX() + delta[0], p1.getY(), p1.getZ());
        if (delta[0] > 0) newP2 = new BlockPos3i(p2.getX() + delta[0], p2.getY(), p2.getZ());
        if (delta[1] < 0) newP1 = new BlockPos3i(newP1.getX(), p1.getY() + delta[1], newP1.getZ());
        if (delta[1] > 0) newP2 = new BlockPos3i(newP2.getX(), p2.getY() + delta[1], newP2.getZ());
        if (delta[2] < 0) newP1 = new BlockPos3i(newP1.getX(), newP1.getY(), p1.getZ() + delta[2]);
        if (delta[2] > 0) newP2 = new BlockPos3i(newP2.getX(), newP2.getY(), p2.getZ() + delta[2]);

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newP1);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newP2);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.expanded",
            "amount", String.valueOf(amount), "direction", dir), false);
        return 1;
    }

    private static int executeContract(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();
        String dir = resolveDirection(direction, selection.player());

        int[] delta = getDirectionDelta(dir, amount);
        if (delta == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        // Contract: move the appropriate boundary inward (opposite of expand)
        BlockPos3i newP1 = p1;
        BlockPos3i newP2 = p2;

        if (delta[0] < 0) newP1 = new BlockPos3i(p1.getX() - delta[0], p1.getY(), p1.getZ());
        if (delta[0] > 0) newP2 = new BlockPos3i(p2.getX() - delta[0], p2.getY(), p2.getZ());
        if (delta[1] < 0) newP1 = new BlockPos3i(newP1.getX(), p1.getY() - delta[1], newP1.getZ());
        if (delta[1] > 0) newP2 = new BlockPos3i(newP2.getX(), p2.getY() - delta[1], newP2.getZ());
        if (delta[2] < 0) newP1 = new BlockPos3i(newP1.getX(), newP1.getY(), p1.getZ() - delta[2]);
        if (delta[2] > 0) newP2 = new BlockPos3i(newP2.getX(), newP2.getY(), p2.getZ() - delta[2]);

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newP1);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newP2);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.contracted",
            "amount", String.valueOf(amount), "direction", dir), false);
        return 1;
    }

    private static int executeShift(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();
        String dir = resolveDirection(direction, selection.player());

        int[] delta = getDirectionDelta(dir, amount);
        if (delta == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        // Shift: move both boundaries in the same direction
        BlockPos3i newP1 = new BlockPos3i(p1.getX() + delta[0], p1.getY() + delta[1], p1.getZ() + delta[2]);
        BlockPos3i newP2 = new BlockPos3i(p2.getX() + delta[0], p2.getY() + delta[1], p2.getZ() + delta[2]);

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newP1);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newP2);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.shifted",
            "amount", String.valueOf(amount), "direction", dir), false);
        return 1;
    }

    private static int executeInset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        // Inset: contract all directions (move both boundaries inward)
        int minX = Math.min(p1.getX(), p2.getX()) + amount;
        int minY = Math.min(p1.getY(), p2.getY()) + amount;
        int minZ = Math.min(p1.getZ(), p2.getZ()) + amount;
        int maxX = Math.max(p1.getX(), p2.getX()) - amount;
        int maxY = Math.max(p1.getY(), p2.getY()) - amount;
        int maxZ = Math.max(p1.getZ(), p2.getZ()) - amount;

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), new BlockPos3i(minX, minY, minZ));
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), new BlockPos3i(maxX, maxY, maxZ));

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.inset", "amount", String.valueOf(amount)), false);
        return 1;
    }

    private static int executeOutset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        // Outset: expand all directions (move both boundaries outward)
        int minX = Math.min(p1.getX(), p2.getX()) - amount;
        int minY = Math.min(p1.getY(), p2.getY()) - amount;
        int minZ = Math.min(p1.getZ(), p2.getZ()) - amount;
        int maxX = Math.max(p1.getX(), p2.getX()) + amount;
        int maxY = Math.max(p1.getY(), p2.getY()) + amount;
        int maxZ = Math.max(p1.getZ(), p2.getZ()) + amount;

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), new BlockPos3i(minX, minY, minZ));
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), new BlockPos3i(maxX, maxY, maxZ));

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.outset", "amount", String.valueOf(amount)), false);
        return 1;
    }

    // ========== Direction Helpers ==========

    /**
     * Resolves "me" direction to the player's facing direction.
     */
    private static String resolveDirection(String direction, ServerPlayerEntity player) {
        if (direction == null || "me".equalsIgnoreCase(direction)) {
            // Get player's facing direction
            float yaw = player.getYaw();
            // Normalize yaw to 0-360
            yaw = ((yaw % 360) + 360) % 360;

            if (yaw >= 315 || yaw < 45) return "south";
            if (yaw >= 45 && yaw < 135) return "west";
            if (yaw >= 135 && yaw < 225) return "north";
            return "east";
        }
        return direction.toLowerCase();
    }

    /**
     * Gets the delta values (x, y, z) for a direction.
     * @return int[3] with delta values, or null if invalid direction
     */
    private static int[] getDirectionDelta(String direction, int amount) {
        return switch (direction.toLowerCase()) {
            case "up", "u" -> new int[]{0, amount, 0};
            case "down", "d" -> new int[]{0, -amount, 0};
            case "north", "n" -> new int[]{0, 0, -amount};
            case "south", "s" -> new int[]{0, 0, amount};
            case "east", "e" -> new int[]{amount, 0, 0};
            case "west", "w" -> new int[]{-amount, 0, 0};
            default -> null;
        };
    }

    // ── Multi-region commands ────────────────────────────────────────────

    private static int executeStoreRegion(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "No selection! Set pos1/pos2 first."), false);
            return 0;
        }
        sel.storeRegion(name);
        int total = sel.getStoredRegions().size();
        player.sendMessage(net.minecraft.text.Text.literal("§aRegion saved as '" + name + "' (total: " + total + " stored)"), false);
        return 1;
    }

    private static int executeListRegions(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        java.util.List<SelectionService.StoredRegion> regions = sel.getStoredRegions();
        if (regions.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal("§7No stored regions. Use /bp sel store [name]."), false);
            return 1;
        }
        player.sendMessage(net.minecraft.text.Text.literal("§eStored regions (" + regions.size() + "):"), false);
        for (int i = 0; i < regions.size(); i++) {
            SelectionService.StoredRegion r = regions.get(i);
            player.sendMessage(net.minecraft.text.Text.literal(
                "§f  [" + (i+1) + "] §b" + r.name + " §7" + r.p1 + " → " + r.p2), false);
        }
        return 1;
    }

    private static int executeRemoveRegion(CommandContext<ServerCommandSource> ctx, String nameOrIndex) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        if (sel.removeRegion(nameOrIndex)) {
            player.sendMessage(net.minecraft.text.Text.literal("§aRegion '" + nameOrIndex + "' removed."), false);
        } else {
            player.sendMessage(net.minecraft.text.Text.literal("§cRegion '" + nameOrIndex + "' not found."), false);
        }
        return 1;
    }

    private static int executeClearRegions(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.clearStoredRegions();
        player.sendMessage(net.minecraft.text.Text.literal("§aAll stored regions cleared."), false);
        return 1;
    }

    private static int executeLasso3dInfo(CommandContext<ServerCommandSource> ctx) {        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int pts = sel.getLasso3dPoints().size();
        player.sendMessage(net.minecraft.text.Text.literal(
            "§e3D Lasso: " + pts + " point(s). " +
            (pts < 4 ? "Need ≥4 points. Use /bp sel lasso3d add [x y z]"
                     : "Use /bp sel lasso3d finish to activate.")), false);
        return 1;
    }

    private static int executeLasso3dAdd(CommandContext<ServerCommandSource> ctx,
                                          Integer x, Integer y, Integer z) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int px = x != null ? x : player.getBlockX();
        int py = y != null ? y : player.getBlockY();
        int pz = z != null ? z : player.getBlockZ();
        sel.addLasso3dPoint(px, py, pz);
        int pts = sel.getLasso3dPoints().size();
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a3D Lasso point " + pts + " → (" + px + "," + py + "," + pz + ")" +
            (pts >= 4 ? " §7— ready!" : "")), false);
        return 1;
    }

    private static int executeLasso3dFinish(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.hasLasso3d()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§cNeed ≥4 points for 3D lasso. Use /bp sel lasso3d add."), false);
            return 0;
        }
        int pts = sel.getLasso3dPoints().size();
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a3D Convex-Hull lasso activated! " + pts + " hull vertices. " +
            "Operations will apply inside the 3D convex hull."), false);
        return 1;
    }

    private static int executeLasso3dClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.clearLasso3d();
        player.sendMessage(net.minecraft.text.Text.literal("§a3D Lasso cleared."), false);
        return 1;
    }

    /**
     * Smart face selection: flood-fills all connected blocks of the same type
     * on the same face plane as the player's crosshair target.
     */
    private static int executeSmartFace(CommandContext<ServerCommandSource> ctx, int maxBlocks) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
        if (target == null) {
            player.sendMessage(net.minecraft.text.Text.literal("§cNo target block in range."), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        net.minecraft.util.math.BlockPos tpos = new net.minecraft.util.math.BlockPos(
                target.getX(), target.getY(), target.getZ());
        net.minecraft.block.BlockState targetState = world.getBlockState(tpos);
        if (targetState.isAir()) {
            player.sendMessage(net.minecraft.text.Text.literal("§cTarget block is air."), false);
            return 0;
        }

        // Determine face axis from view direction
        net.minecraft.util.math.Vec3d look = player.getRotationVec(1.0f);
        double ax = Math.abs(look.x), ay = Math.abs(look.y), az = Math.abs(look.z);
        int axis = (ax >= ay && ax >= az) ? 0 : (ay >= az) ? 1 : 2;

        int[][] dirs = axis == 1 ? new int[][]{{1,0,0},{-1,0,0},{0,0,1},{0,0,-1}}
                     : axis == 0 ? new int[][]{{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}}
                                 : new int[][]{{1,0,0},{-1,0,0},{0,1,0},{0,-1,0}};

        java.util.Set<net.minecraft.util.math.BlockPos> visited = new java.util.HashSet<>();
        java.util.Queue<net.minecraft.util.math.BlockPos> queue = new java.util.LinkedList<>();
        queue.add(tpos); visited.add(tpos);
        String targetId = net.minecraft.registry.Registries.BLOCK.getId(targetState.getBlock()).toString();
        int minX = tpos.getX(), minY = tpos.getY(), minZ = tpos.getZ();
        int maxX = minX, maxY = minY, maxZ = minZ;

        while (!queue.isEmpty() && visited.size() < maxBlocks) {
            net.minecraft.util.math.BlockPos cur = queue.poll();
            minX = Math.min(minX, cur.getX()); maxX = Math.max(maxX, cur.getX());
            minY = Math.min(minY, cur.getY()); maxY = Math.max(maxY, cur.getY());
            minZ = Math.min(minZ, cur.getZ()); maxZ = Math.max(maxZ, cur.getZ());
            for (int[] d : dirs) {
                net.minecraft.util.math.BlockPos next = cur.add(d[0], d[1], d[2]);
                if (visited.contains(next)) continue;
                net.minecraft.block.BlockState ns = world.getBlockState(next);
                if (!targetId.equals(
                        net.minecraft.registry.Registries.BLOCK.getId(ns.getBlock()).toString())) continue;
                visited.add(next); queue.add(next);
            }
        }

        BlockPos3i p1 = new BlockPos3i(minX, minY, minZ);
        BlockPos3i p2 = new BlockPos3i(maxX, maxY, maxZ);
        SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selSvc != null) { selSvc.setPos1(p1); selSvc.setPos2(p2); }
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);

        final int count = visited.size();
        player.sendMessage(net.minecraft.text.Text.literal(
            "§aSmart face: §b" + count + "§a connected §f" + targetId + " §ablocks → selection"), false);
        return 1;
    }

    // ── Lasso (polygon XZ) commands ──────────────────────────────────────

    private static int executeLassoInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int pts = sel.getLassoPoints().size();
        player.sendMessage(net.minecraft.text.Text.literal(
            "§eLasso: " + pts + " point(s). " +
            (pts < 3 ? "Add more with /bp sel lasso add" : "Use /bp sel lasso finish <minY> <maxY>")), false);
        return 1;
    }

    private static int executeLassoAdd(CommandContext<ServerCommandSource> ctx, Integer x, Integer z) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int px = x != null ? x : player.getBlockX();
        int pz = z != null ? z : player.getBlockZ();
        sel.addLassoPoint(px, pz);
        int pts = sel.getLassoPoints().size();
        player.sendMessage(net.minecraft.text.Text.literal(
            "§aLasso point " + pts + " added at (" + px + ", " + pz + ")" +
            (pts >= 3 ? " — ready to finish!" : "")), false);
        return 1;
    }

    private static int executeLassoFinish(CommandContext<ServerCommandSource> ctx, int minY, int maxY) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.hasLasso()) {
            player.sendMessage(net.minecraft.text.Text.literal("§cNeed at least 3 lasso points. Use /bp sel lasso add."), false);
            return 0;
        }
        sel.setLassoYRange(Math.min(minY, maxY), Math.max(minY, maxY));
        int pts = sel.getLassoPoints().size();
        player.sendMessage(net.minecraft.text.Text.literal(
            "§aLasso selection finished! " + pts + " points, Y=" + minY + "~" + maxY +
            ". Operations will apply inside the polygon."), false);
        return 1;
    }

    private static int executeLassoClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.clearLasso();
        player.sendMessage(net.minecraft.text.Text.literal("§aLasso cleared."), false);
        return 1;
    }

    // ========== Boolean Operations ==========

    /**
     * /bp sel union | intersect | subtract
     *
     * Uses the LAST stored region (from /bp sel store) as the second operand.
     * Updates pos1/pos2 to the resulting bounding box.
     */
    private static int executeSelBoolean(CommandContext<ServerCommandSource> ctx, String op) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r현재 선택 영역이 없습니다."), false);
            return 0;
        }
        if (sel.getStoredRegions().isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r저장된 영역이 없습니다. §7/bp sel store§r 로 먼저 저장하세요."), false);
            return 0;
        }

        // Current selection as a CuboidRegion
        dev.buildpali.api.region.CuboidRegion current =
            new dev.buildpali.api.region.CuboidRegion(sel.getPos1(), sel.getPos2());

        // Use the last stored region
        SelectionService.StoredRegion stored =
            sel.getStoredRegions().get(sel.getStoredRegions().size() - 1);
        dev.buildpali.api.region.CuboidRegion other =
            new dev.buildpali.api.region.CuboidRegion(stored.p1, stored.p2);

        dev.buildpali.api.region.Region result;
        String opName;
        switch (op) {
            case "union":
                result  = new CompositeRegions.UnionRegion(current, other);
                opName  = "합집합";
                break;
            case "intersect":
                result  = new CompositeRegions.IntersectionRegion(current, other);
                opName  = "교집합";
                break;
            default: // subtract
                result  = new CompositeRegions.DifferenceRegion(current, other);
                opName  = "차집합";
                break;
        }

        recordSelectionHistory(playerId);
        BlockPos3i newMin = result.getMinimumPoint();
        BlockPos3i newMax = result.getMaximumPoint();
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newMin);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newMax);

        // Optionally store as active region for contains-aware ops
        sel.setActiveRegion(result);

        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r" + opName + " 완료: §e("
            + newMin.getX() + "," + newMin.getY() + "," + newMin.getZ() + ")§r → §e("
            + newMax.getX() + "," + newMax.getY() + "," + newMax.getZ() + ")§r"), false);
        return 1;
    }

    // ========== Ellipsoid Selection ==========

    private static int executeSelEllipsoid(CommandContext<ServerCommandSource> ctx,
                                           int cx, int cy, int cz, int rx, int ry, int rz) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        BlockPos3i p1 = new BlockPos3i(cx - rx, cy - ry, cz - rz);
        BlockPos3i p2 = new BlockPos3i(cx + rx, cy + ry, cz + rz);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.setActiveRegion(new EllipsoidRegion(
                new BlockPos3i(cx, cy, cz), rx, ry, rz));
        }

        EllipsoidRegion rgn =
            new EllipsoidRegion(new BlockPos3i(cx,cy,cz), rx, ry, rz);
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r타원체 선택: 중심 §e(" + cx + "," + cy + "," + cz
            + ")§r 반축 §e(" + rx + "," + ry + "," + rz + ")§r (~§b" + rgn.getVolume() + "§r 블록)"), false);
        return 1;
    }

    // ========== Grow Selection ==========

    /**
     * /bp sel grow [amount]
     * Expands the selection outward by including all non-air blocks adjacent
     * to the current selection boundary.
     */
    private static int executeSelGrow(CommandContext<ServerCommandSource> ctx, int amount) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r선택 영역이 필요합니다."), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        int[][] faces = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        int newMinX = min.getX(), newMinY = min.getY(), newMinZ = min.getZ();
        int newMaxX = max.getX(), newMaxY = max.getY(), newMaxZ = max.getZ();

        for (int step = 0; step < amount; step++) {
            // Expand by checking boundary blocks
            for (int x = newMinX; x <= newMaxX; x++)
            for (int y = newMinY; y <= newMaxY; y++)
            for (int z = newMinZ; z <= newMaxZ; z++) {
                // Only process boundary
                if (x > newMinX && x < newMaxX && y > newMinY && y < newMaxY
                    && z > newMinZ && z < newMaxZ) continue;
                net.minecraft.util.math.BlockPos p = new net.minecraft.util.math.BlockPos(x, y, z);
                if (world.getBlockState(p).isAir()) continue;
                for (int[] d : faces) {
                    int nx = x+d[0], ny = y+d[1], nz = z+d[2];
                    net.minecraft.util.math.BlockPos np = new net.minecraft.util.math.BlockPos(nx,ny,nz);
                    if (!world.getBlockState(np).isAir()) {
                        if (nx < newMinX) newMinX = nx;
                        if (ny < newMinY) newMinY = ny;
                        if (nz < newMinZ) newMinZ = nz;
                        if (nx > newMaxX) newMaxX = nx;
                        if (ny > newMaxY) newMaxY = ny;
                        if (nz > newMaxZ) newMaxZ = nz;
                    }
                }
            }
        }

        recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, new BlockPos3i(newMinX, newMinY, newMinZ));
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, new BlockPos3i(newMaxX, newMaxY, newMaxZ));

        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r선택 영역 §e" + amount + "§r칸 확장 완료."), false);
        return 1;
    }

    // ========== Fuzzy Selection ==========

    /**
     * /bp sel fuzzy [maxBlocks]     *
     * <p>Flood-fills from the player's crosshair target block, selecting all
     * 6-connected blocks that share the same block type.  pos1/pos2 are set to
     * the axis-aligned bounding box of the selected set.</p>
     */
    private static int executeSelFuzzy(CommandContext<ServerCommandSource> ctx, int maxBlocks) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
        if (target == null) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r바라보는 블록이 없습니다."), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();

        // World accessor: absolute pos → blockId
        java.util.function.Function<BlockPos3i, String> accessor = pos -> {
            net.minecraft.util.math.BlockPos bp =
                new net.minecraft.util.math.BlockPos(pos.getX(), pos.getY(), pos.getZ());
            net.minecraft.block.BlockState state = world.getBlockState(bp);
            return net.minecraft.registry.Registries.BLOCK
                .getId(state.getBlock()).toString();
        };

        FuzzySelector.Result result =
            FuzzySelector.selectWithResult(target, accessor, maxBlocks);

        if (result.positions.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§e[BuildPali] §r선택된 블록이 없습니다."), false);
            return 0;
        }

        BlockPos3i[] bbox = FuzzySelector.boundingBox(result.positions);
        if (bbox == null) return 0;

        recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, bbox[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, bbox[1]);

        String limitMsg = result.limitHit ? " §c(한도 도달 — 일부 누락)" : "";
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §rFuzzy 선택 완료: §e" + result.targetBlockId
            + "§r §b" + result.positions.size() + "§r개 블록" + limitMsg), false);
        return 1;
    }

    // ========== Sphere Selection ==========

    /**
     * /bp sel sphere &lt;cx&gt; &lt;cy&gt; &lt;cz&gt; &lt;radius&gt;
     *
     * <p>Sets pos1 and pos2 to the axis-aligned bounding box of the sphere so that
     * all standard edit operations work correctly. The {@link SphereRegion}
     * model is also stored on the SelectionService for operations that can use it directly.</p>
     */
    private static int executeSelSphere(CommandContext<ServerCommandSource> ctx,
                                        int cx, int cy, int cz, int radius) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        // AABB of sphere: (cx±r, cy±r, cz±r)
        BlockPos3i p1 = new BlockPos3i(cx - radius, cy - radius, cz - radius);
        BlockPos3i p2 = new BlockPos3i(cx + radius, cy + radius, cz + radius);

        BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);

        // Store the sphere region for mask-aware operations
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.setActiveRegion(new SphereRegion(
                    new BlockPos3i(cx, cy, cz), radius));
        }

        long vol = Math.round((4.0 / 3.0) * Math.PI * radius * radius * radius);
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r구형 선택 완료: 중심 §e(" + cx + ", " + cy + ", " + cz + ")§r"
            + " 반지름 §e" + radius + "§r (~§b" + vol + "§r 블록)"), false);
        return 1;
    }

    // ========== Cylinder Selection ==========

    /**
     * /bp sel cyl &lt;cx&gt; &lt;cy&gt; &lt;cz&gt; &lt;radius&gt; &lt;height&gt;
     *
     * <p>Sets pos1 and pos2 to the axis-aligned bounding box of a Y-axis cylinder.
     * The {@link CylinderRegion} model is also stored on
     * the SelectionService for operations that can use it directly.</p>
     */
    private static int executeSelCylinder(CommandContext<ServerCommandSource> ctx,
                                          int cx, int cy, int cz, int radius, int height) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        // AABB of cylinder
        BlockPos3i p1 = new BlockPos3i(cx - radius, cy, cz - radius);
        BlockPos3i p2 = new BlockPos3i(cx + radius, cy + height - 1, cz + radius);

        BuildPaliCoreFabricMod.setPlayerPos1(playerId, p1);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, p2);

        // Store the cylinder region for mask-aware operations
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.setActiveRegion(new CylinderRegion(
                    new BlockPos3i(cx, cy, cz), radius, height));
        }

        long vol = Math.round(Math.PI * radius * radius * height);
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r원통 선택 완료: 중심 §e(" + cx + ", " + cy + ", " + cz + ")§r"
            + " 반지름 §e" + radius + "§r 높이 §e" + height + "§r (~§b" + vol + "§r 블록)"), false);
        return 1;
    }
}


