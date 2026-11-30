package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.region.CompositeRegions;
import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;

/**
 * 선택 영역 저장/조회/삭제 및 불리언(합집합, 교집합, 차집합) 연산 전담 핸들러.
 */
public final class SelStorageHandler {

    private SelStorageHandler() {}

    public static int executeStoreRegion(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.no_selection")), false);
            return 0;
        }
        sel.storeRegion(name);
        int total = sel.getStoredRegions().size();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.region.saved",
            "name", name, "total", String.valueOf(total)), false);
        return 1;
    }

    public static int executeListRegions(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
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
            player.sendMessage(Text.literal("§f  [" + (i + 1) + "] §b" + r.name + " §7" + r.p1 + " → " + r.p2), false);
        }
        return 1;
    }

    public static int executeRemoveRegion(CommandContext<ServerCommandSource> ctx, String nameOrIndex) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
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
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel != null) sel.clearStoredRegions();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.region.cleared"), false);
        return 1;
    }

    public static int executeSelBoolean(CommandContext<ServerCommandSource> ctx, String op) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
            return 0;
        }
        if (sel.getStoredRegions().isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.region.none"), false);
            return 0;
        }

        // the selection with its shape (a sphere stays a sphere), as every other combine takes it
        Region current = dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionCombine.current(sel);
        SelectionService.StoredRegion stored = sel.getStoredRegions().get(sel.getStoredRegions().size() - 1);
        CuboidRegion other = new CuboidRegion(stored.p1, stored.p2);

        Region result;
        String opKey;
        switch (op) {
            case "union":
                result = new CompositeRegions.UnionRegion(current, other);
                opKey = "msg.sel.boolean.union";
                break;
            case "intersect":
                result = new CompositeRegions.IntersectionRegion(current, other);
                opKey = "msg.sel.boolean.intersect";
                break;
            default:
                result = new CompositeRegions.DifferenceRegion(current, other);
                opKey = "msg.sel.boolean.subtract";
                break;
        }

        SelCommandExecutor.recordSelectionHistory(playerId);
        BlockPos3i newMin = result.getMinimumPoint();
        BlockPos3i newMax = result.getMaximumPoint();
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newMin);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newMax);

        sel.setActiveRegion(result);

        String opName = LocalizationService.getLocalizedString(opKey);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.boolean.done",
            "op", opName,
            "x1", String.valueOf(newMin.getX()),
            "y1", String.valueOf(newMin.getY()),
            "z1", String.valueOf(newMin.getZ()),
            "x2", String.valueOf(newMax.getX()),
            "y2", String.valueOf(newMax.getY()),
            "z2", String.valueOf(newMax.getZ())), false);
        return 1;
    }
}
