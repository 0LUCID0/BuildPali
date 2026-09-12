package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UnifiedHistoryService;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * 영역 선택(Selection) 관련 명령어 실행기.
 * 단일 책임 원칙(SRP)에 따라 기하 선택, 변형, 올가미, 영역 저장은
 * SelGeometryHandler, SelTransformHandler, SelLassoHandler, SelStorageHandler로 위임합니다.
 */
public final class SelCommandExecutor {

    private static final String PLAYER_ONLY = "error.player_only";

    private SelCommandExecutor() {}

    public static record SelectionContext(String playerId, SelectionService sel, ServerPlayerEntity player) {}

    public static ServerPlayerEntity requirePlayer(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(PLAYER_ONLY), false);
            return null;
        }
        return player;
    }

    public static SelectionContext requireSelection(CommandContext<ServerCommandSource> ctx, boolean recordHistory) {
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

    public static void recordSelectionHistory(String playerId) {
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            SelectionHistoryService.recordSelection(playerId, sel.getPos1(), sel.getPos2());
            UnifiedHistoryService.recordSelectionChange(playerId, sel.getPos1(), sel.getPos2());
        }
    }

    public static boolean setPosIfChanged(ServerPlayerEntity player, String playerId, boolean isPos1, BlockPos3i newPos) {
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            BlockPos3i current = isPos1 ? sel.getPos1() : sel.getPos2();
            if (current != null && current.getX() == newPos.getX() && current.getY() == newPos.getY() && current.getZ() == newPos.getZ()) {
                return false;
            }
        }
        return true;
    }

    // ========== Geometry & Mode Delegation ==========

    public static String getSelMode(String playerId) {
        return SelGeometryHandler.getSelMode(playerId);
    }

    public static boolean handleInteractiveClick(String playerId, BlockPos3i clickedPos, boolean isLeftClick, ServerPlayerEntity player) {
        return SelGeometryHandler.handleInteractiveClick(playerId, clickedPos, isLeftClick, player);
    }

    public static int executeSelMode(CommandContext<ServerCommandSource> ctx, String type) {
        return SelGeometryHandler.executeSelMode(ctx, type);
    }

    public static int executeSelSphere(CommandContext<ServerCommandSource> ctx, int cx, int cy, int cz, int radius) {
        return SelGeometryHandler.executeSelSphere(ctx, cx, cy, cz, radius);
    }

    public static int executeSelCylinder(CommandContext<ServerCommandSource> ctx, int cx, int cy, int cz, int radius, int height) {
        return SelGeometryHandler.executeSelCylinder(ctx, cx, cy, cz, radius, height);
    }

    public static int executeSelEllipsoid(CommandContext<ServerCommandSource> ctx, int cx, int cy, int cz, int rx, int ry, int rz) {
        return SelGeometryHandler.executeSelEllipsoid(ctx, cx, cy, cz, rx, ry, rz);
    }

    // ========== Transform & Modify Delegation ==========

    public static int executeChunk(CommandContext<ServerCommandSource> ctx) {
        return SelTransformHandler.executeChunk(ctx);
    }

    public static int executeChunkExpand(CommandContext<ServerCommandSource> ctx) {
        return SelTransformHandler.executeChunkExpand(ctx);
    }

    public static int executeExpandVert(CommandContext<ServerCommandSource> ctx) {
        return SelTransformHandler.executeExpandVert(ctx);
    }

    public static int executeExpand(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        return SelTransformHandler.executeExpand(ctx, amount, direction);
    }

    public static int executeContract(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        return SelTransformHandler.executeContract(ctx, amount, direction);
    }

    public static int executeShift(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        return SelTransformHandler.executeShift(ctx, amount, direction);
    }

    public static int executeInset(CommandContext<ServerCommandSource> ctx, int amount) {
        return SelTransformHandler.executeInset(ctx, amount);
    }

    public static int executeOutset(CommandContext<ServerCommandSource> ctx, int amount) {
        return SelTransformHandler.executeOutset(ctx, amount);
    }

    public static int executeSelGrow(CommandContext<ServerCommandSource> ctx, int amount) {
        return SelTransformHandler.executeSelGrow(ctx, amount);
    }

    public static int executeSelFuzzy(CommandContext<ServerCommandSource> ctx, int maxBlocks) {
        return SelTransformHandler.executeSelFuzzy(ctx, maxBlocks);
    }

    // ========== Lasso Delegation ==========

    public static int executeLassoInfo(CommandContext<ServerCommandSource> ctx) {
        return SelLassoHandler.executeLassoInfo(ctx);
    }

    public static int executeLassoAdd(CommandContext<ServerCommandSource> ctx, Integer x, Integer z) {
        return SelLassoHandler.executeLassoAdd(ctx, x, z);
    }

    public static int executeLassoFinish(CommandContext<ServerCommandSource> ctx, int minY, int maxY) {
        return SelLassoHandler.executeLassoFinish(ctx, minY, maxY);
    }

    public static int executeLassoClear(CommandContext<ServerCommandSource> ctx) {
        return SelLassoHandler.executeLassoClear(ctx);
    }

    public static int executeLasso3dInfo(CommandContext<ServerCommandSource> ctx) {
        return SelLassoHandler.executeLasso3dInfo(ctx);
    }

    public static int executeLasso3dAdd(CommandContext<ServerCommandSource> ctx, Integer x, Integer y, Integer z) {
        return SelLassoHandler.executeLasso3dAdd(ctx, x, y, z);
    }

    public static int executeLasso3dFinish(CommandContext<ServerCommandSource> ctx) {
        return SelLassoHandler.executeLasso3dFinish(ctx);
    }

    public static int executeLasso3dClear(CommandContext<ServerCommandSource> ctx) {
        return SelLassoHandler.executeLasso3dClear(ctx);
    }

    public static int executeSmartFace(CommandContext<ServerCommandSource> ctx, int maxBlocks) {
        return SelLassoHandler.executeSmartFace(ctx, maxBlocks);
    }

    // ========== Storage & Boolean Delegation ==========

    public static int executeStoreRegion(CommandContext<ServerCommandSource> ctx, String name) {
        return SelStorageHandler.executeStoreRegion(ctx, name);
    }

    public static int executeListRegions(CommandContext<ServerCommandSource> ctx) {
        return SelStorageHandler.executeListRegions(ctx);
    }

    public static int executeRemoveRegion(CommandContext<ServerCommandSource> ctx, String nameOrIndex) {
        return SelStorageHandler.executeRemoveRegion(ctx, nameOrIndex);
    }

    public static int executeClearRegions(CommandContext<ServerCommandSource> ctx) {
        return SelStorageHandler.executeClearRegions(ctx);
    }

    public static int executeSelBoolean(CommandContext<ServerCommandSource> ctx, String op) {
        return SelStorageHandler.executeSelBoolean(ctx, op);
    }

    // ========== Basic Pos & Wand & History Methods ==========

    public static int executeWand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        ItemStack wand = new ItemStack(Items.WOODEN_AXE);
        if (player.getInventory().insertStack(wand)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.wand.added", "item", wand.getName().getString()), false);
        } else {
            boolean dropped = player.dropItem(wand, false) != null;
            player.sendMessage(dropped ?
                BuildPaliCoreFabricMod.msg("msg.wand.drop") :
                BuildPaliCoreFabricMod.msg("msg.wand.fail"), false);
        }
        return 1;
    }

    public static int executePos1AtPlayer(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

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

    public static int executePos1WithCoords(CommandContext<ServerCommandSource> ctx) {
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

    public static int executePos2AtPlayer(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        BlockPos pos = player.getBlockPos();
        BlockPos3i bp = new BlockPos3i(pos.getX(), pos.getY(), pos.getZ());
        if (!setPosIfChanged(player, playerId, false, bp)) return 0;
        boolean changed = BuildPaliCoreFabricMod.setPlayerPos2(playerId, bp);
        if (changed) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos2.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
            BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
        }
        return 1;
    }

    public static int executePos2WithCoords(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        int x = IntegerArgumentType.getInteger(ctx, "x");
        int y = IntegerArgumentType.getInteger(ctx, "y");
        int z = IntegerArgumentType.getInteger(ctx, "z");
        BlockPos3i bp = new BlockPos3i(x, y, z);
        if (!setPosIfChanged(player, playerId, false, bp)) return 0;
        boolean changed = BuildPaliCoreFabricMod.setPlayerPos2(playerId, bp);
        if (changed) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos2.set",
                "x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z));
            BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
        }
        return 1;
    }

    public static int executeHPos1(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BlockHitResult hitResult = raytraceBlock(player, 256.0);
        if (hitResult == null || hitResult.getType() == HitResult.Type.MISS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.no.block"), false);
            return 0;
        }
        recordSelectionHistory(playerId);

        BlockPos pos = hitResult.getBlockPos();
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

    public static int executeHPos2(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BlockHitResult hitResult = raytraceBlock(player, 256.0);
        if (hitResult == null || hitResult.getType() == HitResult.Type.MISS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.no.block"), false);
            return 0;
        }
        recordSelectionHistory(playerId);

        BlockPos pos = hitResult.getBlockPos();
        BlockPos3i bp = new BlockPos3i(pos.getX(), pos.getY(), pos.getZ());
        if (!setPosIfChanged(player, playerId, false, bp)) return 0;
        boolean changed = BuildPaliCoreFabricMod.setPlayerPos2(playerId, bp);
        if (changed) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos2.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
            BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
        }
        return 1;
    }

    public static BlockHitResult raytraceBlock(ServerPlayerEntity player, double maxDistance) {
        Vec3d eyePos = player.getEyePos();
        Vec3d lookVec = player.getRotationVec(1.0F);
        Vec3d endPos = eyePos.add(lookVec.multiply(maxDistance));

        return player.getWorld().raycast(new RaycastContext(
            eyePos, endPos,
            RaycastContext.ShapeType.COLLIDER,
            RaycastContext.FluidHandling.NONE,
            player
        ));
    }

    public static int executeSelInfo(CommandContext<ServerCommandSource> ctx) {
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

    public static int executeSelClear(CommandContext<ServerCommandSource> ctx) {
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

    public static int executeSelUndo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionHistoryService.SelectionState prevState = SelectionHistoryService.undo(playerId);
        if (prevState == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.undo.none"), false);
            return 0;
        }

        UnifiedHistoryService.undo(playerId);

        if (prevState.getPos1() != null) {
            BuildPaliCoreFabricMod.setPlayerPos1(playerId, prevState.getPos1());
        }
        if (prevState.getPos2() != null) {
            BuildPaliCoreFabricMod.setPlayerPos2(playerId, prevState.getPos2());
        }

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.undo.success"), false);
        return 1;
    }

    public static int executeSelRedo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionHistoryService.SelectionState nextState = SelectionHistoryService.redo(playerId);
        if (nextState == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.redo.none"), false);
            return 0;
        }

        UnifiedHistoryService.redo(playerId);

        if (nextState.getPos1() != null) {
            BuildPaliCoreFabricMod.setPlayerPos1(playerId, nextState.getPos1());
        }
        if (nextState.getPos2() != null) {
            BuildPaliCoreFabricMod.setPlayerPos2(playerId, nextState.getPos2());
        }

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.redo.success"), false);
        return 1;
    }
}
