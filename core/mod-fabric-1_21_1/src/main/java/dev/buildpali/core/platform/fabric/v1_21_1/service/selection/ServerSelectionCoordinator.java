package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.CompassService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionPackets.RegionType;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 서버 사이드 플레이어 영역 선택 조율자.
 * 플레이어별 SelectionService 관리 및 클라이언트 S2C 비주얼라이저 패킷 전송을 전담합니다.
 */
public final class ServerSelectionCoordinator {

    private static final Map<String, SelectionService> PLAYER_SELECTIONS = new ConcurrentHashMap<>();

    private ServerSelectionCoordinator() {}

    public static Map<String, SelectionService> getPlayerSelections() {
        return PLAYER_SELECTIONS;
    }

    /**
     * 특정 플레이어의 SelectionService를 조회하거나 새로 생성합니다.
     */
    public static SelectionService getPlayerSelection(String playerId) {
        return PLAYER_SELECTIONS.computeIfAbsent(playerId, k -> {
            SelectionService s = new SelectionService();
            s.addChangeListener(sel -> takeWorld(k, sel));
            // Register listener to notify visualizer-capable clients when selection changes
            s.addChangeListener(sel -> {
                try {
                    if (!sel.isComplete()) {
                        VisualizerNetworkHandler.sendSelectionShape(k, null);   // nothing selected
                        return;
                    }
                    BlockPos3i b1 = sel.getPos1();
                    BlockPos3i b2 = sel.getPos2();
                    if (b1 == null || b2 == null) return;
                    BlockPos p1 = new BlockPos(b1.getX(), b1.getY(), b1.getZ());
                    BlockPos p2 = new BlockPos(b2.getX(), b2.getY(), b2.getZ());
                    VisualizerNetworkHandler.sendSelectionToPlayer(k, p1, p2, RegionType.CUBOID);
                    VisualizerNetworkHandler.sendSelectionShape(k, sel.getActiveRegion());
                } catch (Throwable ignored) {}
            });
            return s;
        });
    }

    /** The selection is one of the dimension its player is in now. */
    private static void takeWorld(String playerId, SelectionService sel) {
        MinecraftServer server = BuildPaliCoreFabricMod.getServer();
        if (server == null) return;
        try {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(UUID.fromString(playerId));
            if (player != null) sel.setWorld(player.getServerWorld().getRegistryKey().getValue().toString());
        } catch (IllegalArgumentException notAPlayer) {
            // the selection of something else than a player keeps no dimension
        }
    }

    /**
     * 플레이어의 pos1을 설정합니다. 변경 여부를 반환하며 클라이언트에 비주얼라이저 패킷을 전송합니다.
     */
    public static boolean setPlayerPos1(String playerId, BlockPos3i pos) {
        SelectionService s = getPlayerSelection(playerId);
        if (s == null) return false;
        takeWorld(playerId, s);   // the same corner picked in another dimension changes nothing else
        BlockPos3i cur = s.getPos1();
        if (cur != null && cur.equals(pos)) return false;
        s.setPos1(pos);
        sendSelectionPacketIfReady(playerId, s);
        return true;
    }

    /**
     * 플레이어의 pos2를 설정합니다. 변경 여부를 반환하며 클라이언트에 비주얼라이저 패킷을 전송합니다.
     */
    public static boolean setPlayerPos2(String playerId, BlockPos3i pos) {
        SelectionService s = getPlayerSelection(playerId);
        if (s == null) return false;
        takeWorld(playerId, s);
        BlockPos3i cur = s.getPos2();
        if (cur != null && cur.equals(pos)) return false;
        s.setPos2(pos);
        sendSelectionPacketIfReady(playerId, s);
        return true;
    }

    /**
     * 선택 영역이 완성되었을 때 클라이언트로 선택 상자 렌더링 패킷을 전송합니다.
     */
    public static void sendSelectionPacketIfReady(String playerId, SelectionService sel) {
        try {
            if (sel == null || !sel.isComplete()) return;
            BlockPos3i p1 = sel.getPos1();
            BlockPos3i p2 = sel.getPos2();
            if (p1 == null || p2 == null) return;

            // Auto-mark player as mod user so packets are sent
            try {
                VisualizerNetworkHandler.markPlayerAsMod(UUID.fromString(playerId));
            } catch (Exception ignored) {}

            BlockPos bp1 = new BlockPos(p1.getX(), p1.getY(), p1.getZ());
            BlockPos bp2 = new BlockPos(p2.getX(), p2.getY(), p2.getZ());
            VisualizerNetworkHandler.sendSelectionToPlayer(playerId, bp1, bp2, RegionType.CUBOID);
        } catch (Exception ignored) {
            // Network may not be ready — silently skip
        }
    }

    /**
     * 플레이어의 선택 영역이 완료되어 있으면 크기 및 블록 개수 정보를 채팅으로 안내합니다.
     */
    public static void sendSelectionInfoIfComplete(ServerPlayerEntity player) {
        if (player == null) return;
        try {
            Object[] args = selectionInfoArgs(player);
            if (args == null) return;
            CompassService.flushHeld(player);   // a tool's last position, if it's still held back, first
            player.sendMessage(LocalizationService.msg("msg.sel.info", args), false);
        } catch (Throwable ignored) {}
    }

    /** msg.sel.info's arguments for the player's box, or null when it isn't complete. */
    public static Object[] selectionInfoArgs(ServerPlayerEntity player) {
        SelectionService s = getPlayerSelection(player.getUuidAsString());
        if (s == null || !s.isComplete()) return null;
        BlockPos3i p1 = s.getPos1();
        BlockPos3i p2 = s.getPos2();
        if (p1 == null || p2 == null) return null;
        int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
        int sizeY = Math.abs(p2.getY() - p1.getY()) + 1;
        int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;
        long blocks = (long) sizeX * sizeY * sizeZ;
        return new Object[]{
            "x1", String.valueOf(p1.getX()), "y1", String.valueOf(p1.getY()), "z1", String.valueOf(p1.getZ()),
            "x2", String.valueOf(p2.getX()), "y2", String.valueOf(p2.getY()), "z2", String.valueOf(p2.getZ()),
            "sizeX", String.valueOf(sizeX), "sizeY", String.valueOf(sizeY), "sizeZ", String.valueOf(sizeZ),
            "blocks", String.valueOf(blocks)};
    }
}
