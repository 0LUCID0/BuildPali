package dev.buildpali.core.platform.fabric.v1_21_1;

import dev.buildpali.core.platform.fabric.v1_21_1.service.EditorBrushActionDispatcher;
import dev.buildpali.core.platform.fabric.v1_21_1.network.*;
import dev.buildpali.core.platform.fabric.v1_21_1.service.*;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.ServerSculptHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import org.slf4j.Logger;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.platform.fabric.v1_21_1.network.BlockColorsPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectArchiveService;

/**
 * Handles C2S and S2C networking packet registration for BuildPali Core.
 */
final class BuildPaliNetworking {

    private BuildPaliNetworking() {}

    static void register(Logger logger) {
        try {
            // Visualizer Handshake: Configuration & Play Phase
            try {
                PayloadTypeRegistry.configurationC2S().register(
                    VisualizerHandshakePayload.ID,
                    VisualizerHandshakePayload.CODEC
                );
                ServerConfigurationNetworking.registerGlobalReceiver(
                    VisualizerHandshakePayload.ID,
                    (payload, context) -> logger.debug("Visualizer configuration handshake received (v{}, ts={}, flags={})",
                        payload.version(), payload.timestamp(), payload.flags())
                );
            } catch (Throwable t) {
                logger.warn("Failed to register configuration phase handshake", t);
            }

            PayloadTypeRegistry.playC2S().register(
                VisualizerHandshakePayload.ID,
                VisualizerHandshakePayload.CODEC
            );
            ServerPlayNetworking.registerGlobalReceiver(
                VisualizerHandshakePayload.ID,
                (payload, context) -> {
                    var player = context.player();
                    if (player == null) return;
                    var srv = player.getServer();
                    if (srv == null) return;
                    srv.execute(() -> {
                        try {
                            VisualizerNetworkHandler.markPlayerAsMod(player.getUuid());
                            dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionSyncService.sendTo(player, true);
                            logger.debug("Visualizer handshake from {} (v{}, ts={}, flags={})",
                                player.getName().getString(), payload.version(), payload.timestamp(), payload.flags());
                        } catch (Exception e) {
                            logger.warn("Error handling visualizer handshake", e);
                        }
                    });
                }
            );

            // S2C Payloads
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.GHOST_ID, SelectionCustomPayloads.GHOST_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SELECTION_ID, SelectionCustomPayloads.SELECTION_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.VERIFY_ID, SelectionCustomPayloads.VERIFY_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SCHEM_LIST_ID, SelectionCustomPayloads.SCHEM_LIST_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.ALIAS_LIST_ID, SelectionCustomPayloads.ALIAS_LIST_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.MACRO_LIST_ID, SelectionCustomPayloads.MACRO_LIST_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.MACRO_STEPS_ID, SelectionCustomPayloads.MACRO_STEPS_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.HISTORY_LIST_ID, SelectionCustomPayloads.HISTORY_LIST_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.WORLD_RULES_ID, SelectionCustomPayloads.WORLD_RULES_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.REGISTRY_IDS_ID, SelectionCustomPayloads.REGISTRY_IDS_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.PERMISSIONS_SUMMARY_ID, SelectionCustomPayloads.PERMISSIONS_SUMMARY_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.PROTECTION_PREVIEW_ID, SelectionCustomPayloads.PROTECTION_PREVIEW_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.JOBS_ID, SelectionCustomPayloads.JOBS_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.CLIP_HISTORY_ID, SelectionCustomPayloads.CLIP_HISTORY_CODEC);
            PayloadTypeRegistry.playS2C().register(NbtViewPayload.ID, NbtViewPayload.CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SCHEM_THUMB_ID, SelectionCustomPayloads.SCHEM_THUMB_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SELECTION_SHAPE_ID, SelectionCustomPayloads.SELECTION_SHAPE_CODEC);
            PayloadTypeRegistry.playS2C().register(ObjectThumbRequestPayload.ID, ObjectThumbRequestPayload.CODEC);
            PayloadTypeRegistry.playS2C().register(AiChatEventPayload.ID, AiChatEventPayload.CODEC);

            // C2S Sculpt Action -> ServerSculptHandler 위임
            PayloadTypeRegistry.playC2S().register(SculptActionPayload.ID, SculptActionPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(SculptActionPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null) return;
                var server = player.getServer();
                if (server == null) return;
                server.execute(() -> ServerSculptHandler.handleSculptAction(player, payload));
            });

            // C2S Editor Action (GUI interactive brush/shape/stroke) -> ServerEditorActionHandler 위임
            PayloadTypeRegistry.playC2S().register(
                EditorActionPayload.ID,
                EditorActionPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(
                EditorActionPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null) return;
                var server = player.getServer();
                if (server == null) return;
                server.execute(() ->
                    ServerEditorActionHandler.handle(player, payload));
            });

            // C2S NBT editor: read or merge a block entity's / entity's NBT; answered with nbt_view
            PayloadTypeRegistry.playC2S().register(
                NbtEditPayload.ID,
                NbtEditPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(
                NbtEditPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null || player.getServer() == null) return;
                player.getServer().execute(() ->
                    NbtEdit.handle(player, payload.target(), payload.snbt()));
            });

            // C2S Blueprint install (Axiom's Clipboard Installation): a share code from the OS clipboard
            PayloadTypeRegistry.playC2S().register(
                BlueprintInstallPayload.ID,
                BlueprintInstallPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(
                BlueprintInstallPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null || player.getServer() == null) return;
                player.getServer().execute(() ->
                    BlueprintInstall.install(player, payload.code()));
            });

            // C2S block colours of the player's pack: their colour patterns and pictures pick from them
            PayloadTypeRegistry.playC2S().register(
                BlockColorsPayload.ID,
                BlockColorsPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(
                BlockColorsPayload.ID, (payload, context) -> {
                    var player = context.player();
                    if (player == null || player.getServer() == null) return;
                    String id = player.getUuidAsString();
                    player.getServer().execute(() -> {
                        BlockColorTable.receive(id, payload.first(), payload.last(), payload.chunk());
                        if (payload.last()) EditorBrushActionDispatcher.refreshImagePreview(player);
                    });
                });
            net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
                String playerUuid = handler.getPlayer().getUuidAsString();
                BlockColorTable.forget(playerUuid);
                VoxelObjectArchiveService.getInstance()
                    .forgetPendingRequests(playerUuid);
                dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionSyncService
                    .forget(handler.getPlayer().getUuid());
            });

            // C2S textured BPT1 thumbnail upload for freshly saved .bpobj object archives
            PayloadTypeRegistry.playC2S().register(ObjectThumbUploadPayload.ID, ObjectThumbUploadPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(ObjectThumbUploadPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null || player.getServer() == null) return;
                String playerUuid = player.getUuidAsString();
                player.getServer().execute(() -> {
                    try {
                        VoxelObjectArchiveService.getInstance()
                            .acceptClientThumbnail(playerUuid, payload.archiveName(), payload.bpt1Bytes());
                    } catch (Exception e) {
                        logger.debug("Ignored invalid object archive thumbnail upload for {}", payload.archiveName(), e);
                    }
                });
            });

            // C2S Wand Action -> ServerWandActionHandler 위임
            PayloadTypeRegistry.playC2S().register(WandActionPayload.ID, WandActionPayload.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(WandActionPayload.ID, (payload, context) -> {
                var player = context.player();
                if (player == null) return;
                var srv = player.getServer();
                if (srv == null) return;
                String action = payload.action();
                srv.execute(() -> ServerWandActionHandler.handleWandAction(player, action));
            });
        } catch (Throwable t) {
            logger.warn("Visualizer networking registration failed", t);
        }
    }
}
