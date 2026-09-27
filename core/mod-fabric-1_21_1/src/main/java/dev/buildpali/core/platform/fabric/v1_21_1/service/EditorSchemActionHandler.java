package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.io.BlueprintThumbnail;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Handles schematic actions from the editor GUI (list, load, save, delete).
 */
final class EditorSchemActionHandler {
    private static final Logger LOGGER = Logger.getLogger(EditorSchemActionHandler.class.getName());

    private EditorSchemActionHandler() {}

    static void handleSchem(ServerPlayerEntity player, String action, EditorActionPayload p) {
        var mgr = SchematicManagerState.getSchematicManager();
        if (mgr == null) return;

        switch (action) {
            case "list" -> {
                List<String> entries = new ArrayList<>();
                try {
                    for (var info : mgr.list()) {
                        if (info == null || info.getName() == null) continue;
                        entries.add(info.getName() + " " + (info.getFormattedSize() == null ? "" : info.getFormattedSize()));
                    }
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem list failed", e);
                }
                try {
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads.SchemListPayload(entries));
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem list send failed", e);
                }
            }
            case "load" -> {
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                name = name.replaceFirst("\\s+(\\d+(\\.\\d+)?(B|KB|MB)|\\?)$", "");
                try {
                    var clipboard = mgr.load(name);
                    if (clipboard == null) return;
                    BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), clipboard);
                    ShapeBiomeGhostHelper.sendClipboardGhostMapFromClipboard(player, clipboard);
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads.SchemThumbPayload(
                            name, 64, BlueprintThumbnail.render(clipboard, 64),
                            clipboard.getBlockCount() <= ShapeBiomeGhostHelper.MAX_GHOST_BLOCKS));
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem load failed: " + name, e);
                }
            }
            case "save" -> {
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                try {
                    var clipboard = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
                    if (clipboard == null) return;
                    mgr.save(clipboard, name);
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem save failed: " + name, e);
                }
            }
            case "save_selection" -> {
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                var captured = ClipboardEngine.captureSelection(player);
                if (captured == null || captured.getBlockCount() == 0) return;
                try {
                    mgr.save(captured, name);
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem save failed: " + name, e);
                }
            }
            case "delete" -> {
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                try {
                    mgr.delete(name);
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem delete failed: " + name, e);
                }
            }
            default -> { /* ignore */ }
        }
    }
}
