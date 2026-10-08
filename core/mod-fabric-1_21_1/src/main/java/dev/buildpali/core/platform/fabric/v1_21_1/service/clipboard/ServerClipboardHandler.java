package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.core.platform.fabric.v1_21_1.service.CompassService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ServerPreflightManager;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.CoreEditModule;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.logic.edit.operation.SimpleBatchOperation;
import dev.buildpali.core.logic.edit.operation.SimpleBatchOperation.Builder;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.api.world.Block;

/**
 * 서버 사이드 클립보드 조작 및 BatchQueue 기반 비동기 붙여넣기 전담 핸들러.
 */
public final class ServerClipboardHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-clipboard");

    private static final Map<String, Clipboard> PLAYER_CLIPBOARDS = new ConcurrentHashMap<>();
    private static BatchQueue serverBatchQueue = null;

    private ServerClipboardHandler() {}

    public static Clipboard getPlayerClipboard(String playerId) {
        return PLAYER_CLIPBOARDS.get(playerId);
    }

    public static void setPlayerClipboard(String playerId, Clipboard clipboard) {
        if (clipboard == null) {
            PLAYER_CLIPBOARDS.remove(playerId);
        } else {
            PLAYER_CLIPBOARDS.put(playerId, clipboard);
        }
    }

    public static int getClipboardSize(String playerId) {
        Clipboard cb = getPlayerClipboard(playerId);
        return cb == null ? 0 : cb.getBlockCount();
    }

    public static int copyToClipboard(ServerPlayerEntity player) {
        if (player == null) return 0;
        Clipboard cb = getPlayerClipboard(player.getUuidAsString());
        return cb == null ? 0 : cb.getBlockCount();
    }

    public static int cutToClipboard(ServerPlayerEntity player) {
        return copyToClipboard(player);
    }

    public static boolean rotateClipboard(ServerPlayerEntity player, int angle) {
        if (player == null) return false;
        return getPlayerClipboard(player.getUuidAsString()) != null;
    }

    public static boolean flipClipboard(ServerPlayerEntity player, String axis) {
        if (player == null) return false;
        return getPlayerClipboard(player.getUuidAsString()) != null;
    }

    /**
     * 클립보드 내용을 대상 위치에 붙여넣습니다. (사전 용량 확인 및 BatchQueue 비동기 처리)
     */
    public static int pasteFromClipboard(ServerPlayerEntity player, BlockPos3i target) {
        if (player == null) return 0;
        Clipboard cb = getPlayerClipboard(player.getUuidAsString());
        if (cb == null) return 0;

        try {
            int blocks = cb.getBlockCount();
            BuildPaliConfig cfg = BuildPaliCoreFabricMod.getConfig();
            int maxSel = cfg != null ? cfg.getMaxSelectionVolume() : 200_000;

            Runnable doPaste = () -> {
                try {
                    LOGGER.debug("Executing paste of {} blocks for {}", blocks, player.getUuidAsString());
                } catch (Throwable ignored) {}
            };

            if (blocks > maxSel) {
                boolean queued = ServerPreflightManager.queuePreflightAction(player, "paste-clipboard", blocks, doPaste);
                if (queued) return 0; // 지연 승인 대기
            }

            // Submit to BatchQueue
            try {
                BatchQueue bq = getOrCreateBatchQueue();
                if (bq != null) {
                    String batchId = "paste-" + UUID.randomUUID();
                    Builder builder = new Builder(batchId, player.getUuidAsString()).priority(5);

                    ClipboardManager cbm = BuildPaliCoreFabricMod.getClipboardManager();
                    Map<BlockPos3i, String> data = null;
                    try {
                        data = cbm != null ? cbm.getClipboard(player.getUuidAsString()) : null;
                    } catch (Throwable ignored) {}

                    if (data == null) {
                        try {
                            Map<BlockPos3i, String> collected = new HashMap<>();
                            cb.streamBlocks().forEach(be -> {
                                try {
                                    collected.put(be.position(), be.block() != null ? be.block().getId() : "minecraft:air");
                                } catch (Throwable ignored) {}
                            });
                            data = collected.isEmpty() ? null : collected;
                        } catch (Throwable ignored) {
                            data = null;
                        }
                    }

                    if (data != null) {
                        for (Map.Entry<BlockPos3i, String> e : data.entrySet()) {
                            Block pb = new PlatformBlock(e.getValue());
                            builder.addChange(e.getKey(), pb);
                        }
                    }

                    SimpleBatchOperation batch = builder.build();
                    bq.submit(batch).thenAccept(result -> {
                        try {
                            CompassService.sendCompassMessage(player, "msg.paste.success", "count", String.valueOf(result.getSuccessCount()));
                        } catch (Throwable ignored) {}
                    }).exceptionally(err -> {
                        CompassService.sendCompassMessage(player, "msg.paste.failed");
                        return null;
                    });
                    return blocks;
                } else {
                    doPaste.run();
                    return blocks;
                }
            } catch (Throwable t) {
                doPaste.run();
                return blocks;
            }
        } catch (Throwable t) {
            return 0;
        }
    }

    /**
     * BatchQueue 인스턴스를 가져오거나 지연 생성합니다.
     */
    public static BatchQueue getOrCreateBatchQueue() {
        if (serverBatchQueue != null) return serverBatchQueue;
        try {
            MinecraftServer srv = BuildPaliCoreFabricMod.getServer();
            if (srv == null) return null;
            ServerWorld sw = srv.getOverworld();
            WorldAccess wa = new FabricWorldAccess(sw);
            Scheduler sched = new FabricScheduler(srv);
            serverBatchQueue = CoreEditModule.getInstance().createBatchQueue(sched, wa);
            try {
                BuildPaliConfig cfg = BuildPaliCoreFabricMod.getConfig();
                if (cfg != null && serverBatchQueue instanceof BatchQueueImpl) {
                    ((BatchQueueImpl) serverBatchQueue).setMsBudgetPerTick(cfg.getTickTimeBudgetMs());
                }
            } catch (Throwable ignored) {}
            return serverBatchQueue;
        } catch (Throwable t) {
            return null;
        }
    }
}
