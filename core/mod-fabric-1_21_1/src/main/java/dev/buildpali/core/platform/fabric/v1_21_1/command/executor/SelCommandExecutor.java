package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.region.CompositeRegions;
import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.CylinderRegion;
import dev.buildpali.api.region.EllipsoidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.FuzzySelector;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionOperations;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UnifiedHistoryService;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class SelCommandExecutor {

    private static final String PLAYER_ONLY = "error.player_only";

    private static final Map<String, String> PLAYER_SEL_MODE = new ConcurrentHashMap<>();
    private static final Map<String, BlockPos3i> PENDING_CENTER = new ConcurrentHashMap<>();

    private SelCommandExecutor() {}

    public static String getSelMode(String playerId) {
        return PLAYER_SEL_MODE.getOrDefault(playerId, "cuboid");
    }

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

    public static boolean handleInteractiveClick(String playerId, BlockPos3i clickedPos, boolean isLeftClick, ServerPlayerEntity player) {
        String mode = PLAYER_SEL_MODE.getOrDefault(playerId, "cuboid");
        if ("cuboid".equals(mode)) return false;

        BlockPos3i pending = PENDING_CENTER.get(playerId);

        if (pending == null) {
            PENDING_CENTER.put(playerId, clickedPos);
            player.sendMessage(Text.literal(
                "§a[BuildPali] §r중심 §e(" + clickedPos.getX() + ","
                + clickedPos.getY() + "," + clickedPos.getZ() + ")§r 설정.\n"
                + "  §7두 번째 클릭으로 반지름/크기를 결정하세요."), false);
            return true;
        }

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
                if (selSvc != null) selSvc.setActiveRegion(new SphereRegion(pending, r));
                player.sendMessage(Text.literal(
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
                if (selSvc != null) selSvc.setActiveRegion(new CylinderRegion(new BlockPos3i(cx, baseY, cz), r, h));
                player.sendMessage(Text.literal(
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
                if (selSvc != null) selSvc.setActiveRegion(new EllipsoidRegion(pending, rx, ry, rz));
                player.sendMessage(Text.literal(
                    "§a[BuildPali] §r타원체 선택: 중심 §e(" + cx + "," + cy + "," + cz
                    + ")§r 반축 §e(" + rx + "," + ry + "," + rz + ")"), false);
            }
        }
        return true;
    }

    public static int executeSelMode(CommandContext<ServerCommandSource> ctx, String type) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        if (type == null || type.equalsIgnoreCase("off") || type.equalsIgnoreCase("cuboid")) {
            PLAYER_SEL_MODE.remove(playerId);
            PENDING_CENTER.remove(playerId);
            player.sendMessage(Text.literal(
                "§a[BuildPali] §r선택 모드: §b직육면체 (기본)§r 으로 변경."), false);
            return 1;
        }

        String normalized = type.toLowerCase();
        switch (normalized) {
            case "sphere", "cylinder", "ellipsoid" -> {
                PLAYER_SEL_MODE.put(playerId, normalized);
                PENDING_CENTER.remove(playerId);
                player.sendMessage(Text.literal(
                    "§a[BuildPali] §r선택 모드: §b" + normalized + "§r\n"
                    + "  §7첫 번째 Wand 클릭 = 중심, 두 번째 클릭 = 반지름/크기"), false);
            }
            default -> {
                player.sendMessage(Text.literal(
                    "§c[BuildPali] §r알 수 없는 모드: §e" + type
                    + "§r. 사용 가능: §7cuboid, sphere, cylinder, ellipsoid"), false);
                return 0;
            }
        }
        return 1;
    }

    public static int executeWand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        ItemStack wand = new ItemStack(Items.WOODEN_AXE);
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
        boolean changed2 = BuildPaliCoreFabricMod.setPlayerPos2(playerId, bp);
        if (changed2) {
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
        boolean changed3 = BuildPaliCoreFabricMod.setPlayerPos2(playerId, bp);
        if (changed3) {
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
        boolean changed4 = BuildPaliCoreFabricMod.setPlayerPos1(playerId, bp);
        if (changed4) {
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
        boolean changed5 = BuildPaliCoreFabricMod.setPlayerPos2(playerId, bp);
        if (changed5) {
            BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.pos2.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
            BuildPaliCoreFabricMod.sendSelectionInfoIfComplete(player);
        }
        return 1;
    }

    private static BlockHitResult raytraceBlock(ServerPlayerEntity player, double maxDistance) {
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

    public static int executeChunk(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        BlockPos pos = player.getBlockPos();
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

    public static int executeChunkExpand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(Text.literal("§c[BuildPali] §r선택 영역이 필요합니다."), false);
            return 0;
        }

        recordSelectionHistory(playerId);

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        int chunkMinX = (min.getX() >> 4) << 4;
        int chunkMinZ = (min.getZ() >> 4) << 4;
        int chunkMaxX = ((max.getX() >> 4) << 4) + 15;
        int chunkMaxZ = ((max.getZ() >> 4) << 4) + 15;
        int minY = player.getWorld().getBottomY();
        int maxY = player.getWorld().getTopY() - 1;

        BuildPaliCoreFabricMod.setPlayerPos1(playerId, new BlockPos3i(chunkMinX, minY, chunkMinZ));
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, new BlockPos3i(chunkMaxX, maxY, chunkMaxZ));

        int chunkCount = ((chunkMaxX - chunkMinX) / 16 + 1) * ((chunkMaxZ - chunkMinZ) / 16 + 1);
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r선택 영역을 §b" + chunkCount + "§r 청크로 확장 완료\n"
            + "  §7(" + chunkMinX + "," + chunkMinZ + ") ~ ("
            + chunkMaxX + "," + chunkMaxZ + ")"), false);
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

    public static int executeExpandVert(CommandContext<ServerCommandSource> ctx) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();
        ServerWorld world = selection.player().getServerWorld();

        BlockPos3i[] newBounds = SelectionOperations.expandVert(world, p1, p2);
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        selection.player().sendMessage(Text.literal(
            "§a[BuildPali] §r선택 영역 수직 확장: Y=§e" + newBounds[0].getY() + "§r ~ Y=§e" + newBounds[1].getY() + "§r"), false);
        return 1;
    }

    public static int executeExpand(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.expand(p1, p2, amount, direction, selection.player());
        if (newBounds == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.expanded",
            "amount", String.valueOf(amount), "direction", resolvedDir), false);
        return 1;
    }

    public static int executeContract(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.contract(p1, p2, amount, direction, selection.player());
        if (newBounds == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.contracted",
            "amount", String.valueOf(amount), "direction", resolvedDir), false);
        return 1;
    }

    public static int executeShift(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.shift(p1, p2, amount, direction, selection.player());
        if (newBounds == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.shifted",
            "amount", String.valueOf(amount), "direction", resolvedDir), false);
        return 1;
    }

    public static int executeInset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.inset(p1, p2, amount);

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.inset", "amount", String.valueOf(amount)), false);
        return 1;
    }

    public static int executeOutset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelectionContext selection = requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.outset(p1, p2, amount);

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.outset", "amount", String.valueOf(amount)), false);
        return 1;
    }

    public static int executeStoreRegion(CommandContext<ServerCommandSource> ctx, String name) {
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
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.region.saved",
            "name", name, "total", String.valueOf(total)), false);
        return 1;
    }

    public static int executeListRegions(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        List<SelectionService.StoredRegion> regions = sel.getStoredRegions();
        if (regions.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.region.none"), false);
            return 1;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.region.header",
            "count", String.valueOf(regions.size())), false);
        for (int i = 0; i < regions.size(); i++) {
            SelectionService.StoredRegion r = regions.get(i);
            player.sendMessage(Text.literal("§f  [" + (i+1) + "] §b" + r.name + " §7" + r.p1 + " → " + r.p2), false);
        }
        return 1;
    }

    public static int executeRemoveRegion(CommandContext<ServerCommandSource> ctx, String nameOrIndex) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        if (sel.removeRegion(nameOrIndex)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.region.removed", "name", nameOrIndex), false);
        } else {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.region.not_found", "name", nameOrIndex), false);
        }
        return 1;
    }

    public static int executeClearRegions(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.clearStoredRegions();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.region.cleared"), false);
        return 1;
    }

    public static int executeLasso3dInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int pts = sel.getLasso3dPoints().size();
        player.sendMessage(Text.literal(
            "§e3D Lasso: " + pts + " point(s). " +
            (pts < 4 ? "Need ≥4 points. Use /bp sel lasso3d add [x y z]"
                     : "Use /bp sel lasso3d finish to activate.")), false);
        return 1;
    }

    public static int executeLasso3dAdd(CommandContext<ServerCommandSource> ctx, Integer x, Integer y, Integer z) {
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
        player.sendMessage(Text.literal(
            "§a3D Lasso point " + pts + " → (" + px + "," + py + "," + pz + ")" +
            (pts >= 4 ? " §7— ready!" : "")), false);
        return 1;
    }

    public static int executeLasso3dFinish(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.hasLasso3d()) {
            player.sendMessage(Text.literal("§cNeed ≥4 points for 3D lasso. Use /bp sel lasso3d add."), false);
            return 0;
        }
        int pts = sel.getLasso3dPoints().size();
        player.sendMessage(Text.literal(
            "§a3D Convex-Hull lasso activated! " + pts + " hull vertices. " +
            "Operations will apply inside the 3D convex hull."), false);
        return 1;
    }

    public static int executeLasso3dClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.clearLasso3d();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.3d.cleared"), false);
        return 1;
    }

    public static int executeSmartFace(CommandContext<ServerCommandSource> ctx, int maxBlocks) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
        if (target == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.no_target"), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        SelectionOperations.FaceResult res = SelectionOperations.computeSmartFace(world, target, player, maxBlocks);
        if (res == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.air_target"), false);
            return 0;
        }

        SelectionService selSvc = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selSvc != null) {
            selSvc.setPos1(res.p1);
            selSvc.setPos2(res.p2);
        }
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, res.p1);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, res.p2);

        player.sendMessage(Text.literal(
            "§aSmart face: §b" + res.count + "§a connected §f" + res.targetBlockId + " §ablocks → selection"), false);
        return 1;
    }

    public static int executeLassoInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int pts = sel.getLassoPoints().size();
        player.sendMessage(Text.literal(
            "§eLasso: " + pts + " point(s). " +
            (pts < 3 ? "Add more with /bp sel lasso add" : "Use /bp sel lasso finish <minY> <maxY>")), false);
        return 1;
    }

    public static int executeLassoAdd(CommandContext<ServerCommandSource> ctx, Integer x, Integer z) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        int px = x != null ? x : player.getBlockX();
        int pz = z != null ? z : player.getBlockZ();
        sel.addLassoPoint(px, pz);
        int pts = sel.getLassoPoints().size();
        player.sendMessage(Text.literal(
            "§aLasso point " + pts + " added at (" + px + ", " + pz + ")" +
            (pts >= 3 ? " — ready to finish!" : "")), false);
        return 1;
    }

    public static int executeLassoFinish(CommandContext<ServerCommandSource> ctx, int minY, int maxY) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.hasLasso()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.need_points"), false);
            return 0;
        }
        sel.setLassoYRange(Math.min(minY, maxY), Math.max(minY, maxY));
        int pts = sel.getLassoPoints().size();
        player.sendMessage(Text.literal(
            "§aLasso selection finished! " + pts + " points, Y=" + minY + "~" + maxY +
            ". Operations will apply inside the polygon."), false);
        return 1;
    }

    public static int executeLassoClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.clearLasso();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.lasso.cleared"), false);
        return 1;
    }

    public static int executeSelBoolean(CommandContext<ServerCommandSource> ctx, String op) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(Text.literal("§c[BuildPali] §r현재 선택 영역이 없습니다."), false);
            return 0;
        }
        if (sel.getStoredRegions().isEmpty()) {
            player.sendMessage(Text.literal("§c[BuildPali] §r저장된 영역이 없습니다. §7/bp sel store§r 로 먼저 저장하세요."), false);
            return 0;
        }

        CuboidRegion current = new CuboidRegion(sel.getPos1(), sel.getPos2());
        SelectionService.StoredRegion stored = sel.getStoredRegions().get(sel.getStoredRegions().size() - 1);
        CuboidRegion other = new CuboidRegion(stored.p1, stored.p2);

        Region result;
        String opName;
        switch (op) {
            case "union":
                result = new CompositeRegions.UnionRegion(current, other);
                opName = "합집합";
                break;
            case "intersect":
                result = new CompositeRegions.IntersectionRegion(current, other);
                opName = "교집합";
                break;
            default:
                result = new CompositeRegions.DifferenceRegion(current, other);
                opName = "차집합";
                break;
        }

        recordSelectionHistory(playerId);
        BlockPos3i newMin = result.getMinimumPoint();
        BlockPos3i newMax = result.getMaximumPoint();
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newMin);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newMax);

        sel.setActiveRegion(result);

        player.sendMessage(Text.literal(
            "§a[BuildPali] §r" + opName + " 완료: §e("
            + newMin.getX() + "," + newMin.getY() + "," + newMin.getZ() + ")§r → §e("
            + newMax.getX() + "," + newMax.getY() + "," + newMax.getZ() + ")§r"), false);
        return 1;
    }

    public static int executeSelEllipsoid(CommandContext<ServerCommandSource> ctx, int cx, int cy, int cz, int rx, int ry, int rz) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        BlockPos3i[] newBounds = SelectionOperations.getEllipsoidBounds(cx, cy, cz, rx, ry, rz);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newBounds[1]);

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.setActiveRegion(new EllipsoidRegion(new BlockPos3i(cx, cy, cz), rx, ry, rz));
        }

        EllipsoidRegion rgn = new EllipsoidRegion(new BlockPos3i(cx, cy, cz), rx, ry, rz);
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r타원체 선택: 중심 §e(" + cx + "," + cy + "," + cz
            + ")§r 반축 §e(" + rx + "," + ry + "," + rz + ")§r (~§b" + rgn.getVolume() + "§r 블록)"), false);
        return 1;
    }

    public static int executeSelGrow(CommandContext<ServerCommandSource> ctx, int amount) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(Text.literal("§c[BuildPali] §r선택 영역이 필요합니다."), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        BlockPos3i[] newBounds = SelectionOperations.growSelection(world, sel.getMin(), sel.getMax(), amount);

        recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newBounds[1]);

        player.sendMessage(Text.literal("§a[BuildPali] §r선택 영역 §e" + amount + "§r칸 확장 완료."), false);
        return 1;
    }

    public static int executeSelFuzzy(CommandContext<ServerCommandSource> ctx, int maxBlocks) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
        if (target == null) {
            player.sendMessage(Text.literal("§c[BuildPali] §r바라보는 블록이 없습니다."), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();

        Function<BlockPos3i, String> accessor = pos -> {
            BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            BlockState state = world.getBlockState(bp);
            return Registries.BLOCK.getId(state.getBlock()).toString();
        };

        FuzzySelector.Result result = FuzzySelector.selectWithResult(target, accessor, maxBlocks);

        if (result.positions.isEmpty()) {
            player.sendMessage(Text.literal("§e[BuildPali] §r선택된 블록이 없습니다."), false);
            return 0;
        }

        BlockPos3i[] bbox = FuzzySelector.boundingBox(result.positions);
        if (bbox == null) return 0;

        recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, bbox[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, bbox[1]);

        String limitMsg = result.limitHit ? " §c(한도 도달 — 일부 누락)" : "";
        player.sendMessage(Text.literal(
            "§a[BuildPali] §rFuzzy 선택 완료: §e" + result.targetBlockId
            + "§r §b" + result.positions.size() + "§r개 블록" + limitMsg), false);
        return 1;
    }

    public static int executeSelSphere(CommandContext<ServerCommandSource> ctx, int cx, int cy, int cz, int radius) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        BlockPos3i[] newBounds = SelectionOperations.getSphereBounds(cx, cy, cz, radius);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newBounds[1]);

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.setActiveRegion(new SphereRegion(new BlockPos3i(cx, cy, cz), radius));
        }

        long vol = Math.round((4.0 / 3.0) * Math.PI * radius * radius * radius);
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r구형 선택 완료: 중심 §e(" + cx + ", " + cy + ", " + cz + ")§r"
            + " 반지름 §e" + radius + "§r (~§b" + vol + "§r 블록)"), false);
        return 1;
    }

    public static int executeSelCylinder(CommandContext<ServerCommandSource> ctx, int cx, int cy, int cz, int radius, int height) {
        ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        recordSelectionHistory(playerId);

        BlockPos3i[] newBounds = SelectionOperations.getCylinderBounds(cx, cy, cz, radius, height);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newBounds[1]);

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) {
            sel.setActiveRegion(new CylinderRegion(new BlockPos3i(cx, cy, cz), radius, height));
        }

        long vol = Math.round(MathHelper.PI * radius * radius * height);
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r원통 선택 완료: 중심 §e(" + cx + ", " + cy + ", " + cz + ")§r"
            + " 반지름 §e" + radius + "§r 높이 §e" + height + "§r (~§b" + vol + "§r 블록)"), false);
        return 1;
    }
}
