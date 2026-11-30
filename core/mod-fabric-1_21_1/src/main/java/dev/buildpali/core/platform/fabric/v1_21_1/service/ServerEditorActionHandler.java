package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ChunkPos;

/**
 * Server-side handler for {@link EditorActionPayload} — the editor GUI's
 * interactive tools (AXIOM-style). Nothing here goes through the {@code /bp}
 * command parser; edits run against the engine directly and are recorded to
 * history (non-destructive).
 */
public final class ServerEditorActionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-actions");

    private ServerEditorActionHandler() {}

    public static void handle(ServerPlayerEntity player, EditorActionPayload p) {
        if (player == null || p == null) return;
        try {
            if ("op".equals(p.tool())) {
                EditorOpActionDispatcher.handleOp(player, p);
                return;
            }
            if ("builder".equals(p.tool()) && "snapshot".equals(p.action())) {
                if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.edit", 2)) return;
                try {
                    var sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
                    if (sel != null && sel.isComplete()) {
                        ShapeBiomeGhostHelper.sendSelectionGhostMap(player, (ServerWorld) player.getWorld(), sel, false);
                    }
                } catch (Exception ignored) { }
                return;
            }
            if ("world".equals(p.tool())) {
                EditorOpActionDispatcher.handleWorld(player, p.action(), p.block());
                return;
            }
            if ("camera".equals(p.tool())) {
                // the editor camera: the chunks this player is sent follow it while it is away from them
                if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.edit", 2)) return;
                BlockPos at = p.center() != null ? p.center() : BlockPos.ORIGIN;
                EditorCameraChunks.set(player, "pos".equals(p.action()) ? new ChunkPos(at) : null);
                return;
            }
            if ("registry".equals(p.tool()) && "list".equals(p.action())) {
                // the ids a picker lists: read-only, so no permission beyond being in the editor
                String kind = p.block() == null ? "" : p.block().trim();
                if ("limits".equals(kind)) {
                    // the editor's sliders and Ctrl+wheel stop where this server does (EditLimits)
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads.RegistryIdsPayload(kind, EditLimits.lines()));
                    return;
                }
                if (kind.startsWith("structure_size:")) {
                    // the structure tool's preview box: the size its pieces take, laid out (not placed) at the player
                    String size = VanillaGeneration.structureSize(player.getServerWorld(),
                        Identifier.tryParse(kind.substring("structure_size:".length())), player.getBlockPos());
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads.RegistryIdsPayload(kind, size == null ? List.of() : List.of(size)));
                    return;
                }
                var reg = switch (kind) {
                    case "feature" -> player.getServerWorld().getRegistryManager().get(RegistryKeys.CONFIGURED_FEATURE).getIds();
                    case "structure" -> player.getServerWorld().getRegistryManager().get(RegistryKeys.STRUCTURE).getIds();
                    default -> Set.<Identifier>of();
                };
                List<String> ids = new ArrayList<>();
                for (var id : reg) ids.add(id.toString());
                Collections.sort(ids);
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                    new SelectionCustomPayloads.RegistryIdsPayload(kind, ids));
                return;
            }
            if ("schem".equals(p.tool())) {
                if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.schem", 2)) return;
                EditorOpActionDispatcher.handleSchem(player, p.action(), p);
                return;
            }
            if ("biome".equals(p.tool()) || "tree".equals(p.tool())) {
                if (EditorBrushActionDispatcher.throttled(player)) return;
                String blk = p.block() == null ? "" : p.block().trim();
                if (blk.isEmpty()) return;
                BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
                String cmd;
                if ("tree".equals(p.tool())) {
                    cmd = "gen tree " + blk + " " + c.getX() + " " + c.getY() + " " + c.getZ();
                } else {
                    String biome = blk.startsWith("minecraft:") ? blk.substring("minecraft:".length()) : blk;
                    int rad = Math.clamp(p.radius(), 0, EditLimits.biomeRadius());   // the server's biome limit (config)
                    cmd = "gen generatebiome " + biome + " " + c.getX() + " " + c.getY() + " " + c.getZ() + " " + rad;
                }
                var srv = player.getServer();
                if (srv != null) srv.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp " + cmd);
                return;
            }

            if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.brush", 2)) return;
            EditorBrushActionDispatcher.handleBrush(player, p);
        } catch (Exception e) {
            LOGGER.error("editor action failed", e);
        }
    }

    public static String opCommand(String op, String blockArg, String dirArg, String maskArg, int amount) {
        return EditorOpActionDispatcher.opCommand(op, blockArg, dirArg, maskArg, amount);
    }
}
