package dev.buildpali.core.platform.fabric.v1_21_1;

import net.fabricmc.fabric.api.event.Event;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.LastToolEdit;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditorBrushActionDispatcher;
import dev.buildpali.core.platform.fabric.v1_21_1.network.*;
import dev.buildpali.core.platform.fabric.v1_21_1.service.*;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.ServerSculptHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionFilter;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionSyncService;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.platform.fabric.v1_21_1.network.BlockColorsPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectArchiveService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;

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
            PayloadTypeRegistry.playS2C().register(OpenEditorPayload.ID, OpenEditorPayload.CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SCHEM_THUMB_ID, SelectionCustomPayloads.SCHEM_THUMB_CODEC);
            PayloadTypeRegistry.playS2C().register(SelectionCustomPayloads.SELECTION_SHAPE_ID, SelectionCustomPayloads.SELECTION_SHAPE_CODEC);
            PayloadTypeRegistry.playS2C().register(ObjectThumbRequestPayload.ID, ObjectThumbRequestPayload.CODEC);
            PayloadTypeRegistry.playS2C().register(AiChatEventPayload.ID, AiChatEventPayload.CODEC);

            registerFromClients(logger);
        } catch (Throwable t) {
            logger.warn("Visualizer networking registration failed", t);
        }
    }

    /**
     * What clients send, with who may send it and how much (ClientPackets). The bursts hold what the editor sends at once
     * (a large lasso is over a hundred packets) and the rates its fastest drags.
     */
    private static void registerFromClients(Logger logger) {
        ClientPackets.register(VisualizerHandshakePayload.ID, VisualizerHandshakePayload.CODEC,
            ClientPackets.Access.own("ask for what the player may do"), 4, 0.5, (player, payload) -> {
                PermissionSyncService.sendTo(player, true);
                logger.debug("Visualizer handshake from {} (v{}, ts={}, flags={})",
                    player.getName().getString(), payload.version(), payload.timestamp(), payload.flags());
            });
        ClientPackets.register(SculptActionPayload.ID, SculptActionPayload.CODEC,
            ClientPackets.Access.needs("buildpali.sculpt"), 10, 10, ServerSculptHandler::handleSculptAction);
        // GUI interactive brush, shape, stroke and operations
        ClientPackets.register(EditorActionPayload.ID, EditorActionPayload.CODEC,
            ClientPackets.Access.perAction("ServerEditorActionHandler"), 400, 100,
            ServerEditorActionHandler::cost, ServerEditorActionHandler::handle);
        // read or merge a block entity's / entity's NBT; answered with nbt_view
        ClientPackets.register(NbtEditPayload.ID, NbtEditPayload.CODEC,
            ClientPackets.Access.perAction("NbtEdit"), 20, 5,   // it tells the player why, and answers the waiting window
            (player, payload) -> NbtEdit.handle(player, payload.target(), payload.snbt()));
        // Axiom's Clipboard Installation: a share code from the OS clipboard
        ClientPackets.register(BlueprintInstallPayload.ID, BlueprintInstallPayload.CODEC,
            ClientPackets.Access.perAction("BlueprintInstall"), 4, 0.5,
            (player, payload) -> BlueprintInstall.install(player, payload.code()));
        // block colours of the player's pack: their colour patterns and pictures pick from them
        ClientPackets.register(BlockColorsPayload.ID, BlockColorsPayload.CODEC,
            ClientPackets.Access.own("block colours"), 80, 4,
            (player, payload) -> {
                BlockColorTable.receive(player.getUuidAsString(), payload.first(), payload.last(), payload.chunk());
                if (payload.last()) EditorBrushActionDispatcher.refreshImagePreview(player);
            });
        // textured BPT1 thumbnail for a freshly saved .bpobj object archive: only one the server asked this player for
        ClientPackets.register(ObjectThumbUploadPayload.ID, ObjectThumbUploadPayload.CODEC,
            ClientPackets.Access.own("thumbnail the server asked for"), 8, 1, (player, payload) -> {
                try {
                    VoxelObjectArchiveService.getInstance()
                        .acceptClientThumbnail(player.getUuidAsString(), payload.archiveName(), payload.bpt1Bytes());
                } catch (Exception e) {
                    logger.debug("Ignored invalid object archive thumbnail upload for {}", payload.archiveName(), e);
                }
            });
        ClientPackets.register(WandActionPayload.ID, WandActionPayload.CODEC,
            ClientPackets.Access.perAction("ServerWandActionHandler"), 40, 20,
            (player, payload) -> ServerWandActionHandler.handleWandAction(player, payload.action()));

        ClientPackets.registerForgetting();
        // first of all: once they have gone, a permission mod no longer knows what they may do
        Identifier leaving = Identifier.of("buildpali-core", "leaving");
        ServerPlayConnectionEvents.DISCONNECT.addPhaseOrdering(leaving, Event.DEFAULT_PHASE);
        ServerPlayConnectionEvents.DISCONNECT.register(leaving, (handler, server) -> PermissionSyncService.leaving(handler.getPlayer()));
        ServerPlayConnectionEvents.INIT.register((handler, server) -> PermissionService.back(handler.getPlayer().getUuid()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            String playerUuid = handler.getPlayer().getUuidAsString();
            BlockColorTable.forget(playerUuid);
            VoxelObjectArchiveService.getInstance().forgetPendingRequests(playerUuid);
            PermissionSyncService.forget(handler.getPlayer().getUuid());
            CompassService.forget(handler.getPlayer().getUuid());
            EditorBrushActionDispatcher.forget(handler.getPlayer().getUuid());
            LastToolEdit.forget(handler.getPlayer().getUuid());
            SelectionFilter.forget(handler.getPlayer().getUuid());
            ServerSculptHandler.flushPlayerStroke(handler.getPlayer().getUuid());   // to undo when they are back
        });
    }
}
