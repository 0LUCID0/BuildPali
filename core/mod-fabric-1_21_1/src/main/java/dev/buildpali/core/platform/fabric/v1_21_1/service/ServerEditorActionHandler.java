package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.network.ProtectionPreviewLimit;
import dev.buildpali.core.logic.network.RateLimiter;
import dev.buildpali.core.logic.command.EditorOpLine;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.LastToolEdit;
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
    private static final RateLimiter PROTECTION_LOOKS = ProtectionPreviewLimit.limiter();
    /** The editor asks once as a drag begins: nobody begins four a second for long. */
    private static final RateLimiter DRAG_LOOKS = new RateLimiter(2, 4);

    private ServerEditorActionHandler() {}

    /** Forgets how many looks at protected land and dragged selections a player who left has taken. */
    public static void forgetPlayer(java.util.UUID id) {
        if (id == null) return;
        PROTECTION_LOOKS.forget(id);
        DRAG_LOOKS.forget(id);
    }

    /** How much of the sender's packet limit {@code p} takes: what reads many blocks or files at once takes more. */
    public static int cost(EditorActionPayload p) {
        String action = p.action() == null ? "" : p.action();
        return switch (p.tool() == null ? "" : p.tool()) {
            case "schem" -> 20;
            case "builder", "protection" -> 5;
            case "registry" -> p.block() != null && p.block().startsWith("structure_size:") ? 20 : 2;
            case "op" -> switch (action) {
                case "magic_select" -> 40;
                case "lasso", "sel_filter", "palette_count", "entity_count" -> 10;
                case "bp_command" -> 2;
                default -> 1;
            };
            default -> 1;
        };
    }

    /** Whether {@code p} can be done as far as its own words tell: a brush that cannot be made, a pattern that is none. */
    public static boolean canDo(ServerPlayerEntity player, EditorActionPayload p) {
        return !("brush".equals(p.tool()) || "shape".equals(p.tool())) || EditorBrushActionDispatcher.canDo(player, p);
    }

    public static void handle(ServerPlayerEntity player, EditorActionPayload p) {
        if (player == null || p == null) return;
        try {
            boolean skipArgSub = "world".equals(p.tool()) || "camera".equals(p.tool()) || "registry".equals(p.tool())
                || "protection".equals(p.tool()) || "schem".equals(p.tool()) || "builder".equals(p.tool())
                || "entity".equals(p.tool())
                || ("op".equals(p.tool()) && ("entity_pose".equals(p.action()) || "display_adv".equals(p.action())
                    || "display_spawn".equals(p.action()) || "display_edit".equals(p.action())));
            if (!skipArgSub) {
                String blk = p.block();
                String msk = p.mask();
                if ((blk != null && blk.indexOf('$') >= 0) || (msk != null && msk.indexOf('$') >= 0)) {
                    var args = dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService.getInstance();
                    String pid = player.getUuidAsString();
                    String resolvedBlk = (blk != null && blk.indexOf('$') >= 0) ? args.resolveArgs(pid, blk) : blk;
                    String resolvedMsk = (msk != null && msk.indexOf('$') >= 0) ? args.resolveArgs(pid, msk) : msk;
                    p = new EditorActionPayload(p.tool(), p.action(), p.brushType(),
                        resolvedBlk, p.radius(), p.amount(), p.center(), resolvedMsk);
                }
            }
            // the lists are read-only, and the permission summary among them says why the rest is locked
            if (!"registry".equals(p.tool()) && !PermissionService.modeAllowsTools(player)) return;
            if (LastToolEdit.TOOL.equals(p.tool())) {
                LastToolEdit.handle(player, p);
                return;
            }
            if (LastToolEdit.keeps(player, p)) return;
            if ("protection".equals(p.tool()) && "query".equals(p.action())) {
                if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.edit", 2)
                        && !PermissionService.hasPermission(player.getCommandSource(), "buildpali.selection", 2)) {
                    return;
                }
                // no answer: the editor says the selection is not checked, and asks again
                if (!PROTECTION_LOOKS.take(player.getUuid(), 1, System.nanoTime() / 1_000_000L)) return;
                String raw = p.block() == null ? "" : p.block().trim();
                String[] parts = raw.split(",");
                int sx = 1, sy = 1, sz = 1;
                if (parts.length == 3) {
                    try {
                        sx = ProtectionPreviewLimit.side(Integer.parseInt(parts[0].trim()));
                        sy = ProtectionPreviewLimit.side(Integer.parseInt(parts[1].trim()));
                        sz = ProtectionPreviewLimit.side(Integer.parseInt(parts[2].trim()));
                    } catch (NumberFormatException ignored) {
                        return;
                    }
                }
                BlockPos origin = p.center() != null ? p.center() : BlockPos.ORIGIN;
                byte[] bits = dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService
                    .sampleBlockedBitset(player.getServerWorld(), player, origin, sx, sy, sz);
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                    new SelectionCustomPayloads.ProtectionPreviewPayload(origin, sx, sy, sz, bits));
                return;
            }
            if ("op".equals(p.tool())) {
                EditorOpActionDispatcher.handleOp(player, p);
                return;
            }
            if ("builder".equals(p.tool()) && "snapshot".equals(p.action())) {
                // no answer: the editor drags the selection's box without its blocks
                if (!DRAG_LOOKS.take(player.getUuid(), 1, System.nanoTime() / 1_000_000L)) return;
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
                if ("permissions".equals(kind)) {
                    dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionSyncService.sendTo(player, true);
                    return;
                }
                if ("limits".equals(kind)) {
                    // the editor's sliders and Ctrl+wheel stop where this server does (EditLimits)
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads.RegistryIdsPayload(kind, EditLimits.lines(player)));
                    return;
                }
                if (LastToolEdit.ANSWER.equals(kind)) {
                    LastToolEdit.answer(player);
                    return;
                }
                if ("global_mask".equals(kind)) {
                    // the mask builder opens on the mask in force, whoever set it: the builder, a command or a macro
                    var sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
                    String mask = sel == null ? null : sel.getGlobalMaskExpression();
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads.RegistryIdsPayload(kind, mask == null || mask.isBlank() ? List.of() : List.of(mask)));
                    return;
                }
                if (kind.startsWith("structure_size:")) {
                    if (!PermissionService.mayUse(player, "buildpali.generate")) return;   // it lays the structure out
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
                if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.schematic", 2)) return;
                EditorOpActionDispatcher.handleSchem(player, p.action(), p);
                return;
            }
            if ("biome".equals(p.tool()) || "tree".equals(p.tool())) {
                if (EditorBrushActionDispatcher.throttled(player)) return;
                String blk = p.block() == null ? "" : p.block().trim();
                if (blk.isEmpty()) return;
                BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
                BlockPos3i at = BlockPos3i.of(c.getX(), c.getY(), c.getZ());
                String cmd = "tree".equals(p.tool()) ? EditorOpLine.tree(blk, at)
                    : EditorOpLine.biome(blk, Math.min(p.radius(), EditLimits.of(player).maxBiomeRadius()), at);   // the server's biome limit (config)
                var srv = player.getServer();
                if (srv != null) srv.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp " + cmd);
                return;
            }

            if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.brush", 2)) return;
            EditorBrushActionDispatcher.handleBrush(player, p);
        } catch (InputException refused) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", refused));
        } catch (Exception e) {
            LOGGER.error("editor action failed", e);
        }
    }

}
