package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.core.logic.clipboard.EntityFilter;
import java.util.function.Supplier;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.io.BlueprintThumbnail;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Handles schematic actions from the editor GUI (list, load, save, delete).
 */
final class EditorSchemActionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-actions");

    private EditorSchemActionHandler() {}

    /** After the player's edits issued before it: a save right after an edit keeps what the edit wrote. */
    static void handleSchem(ServerPlayerEntity player, String action, EditorActionPayload p) {
        var mgr = SchematicManagerState.getSchematicManager();
        if (mgr == null) return;
        Supplier<Clipboard> selected = "save_selection".equals(action)
            ? ClipboardEngine.selectionReader(player, EntityFilter.parse(p.mask())) : null;
        ClipboardEngine.inTurn(player, () -> {
            handleNow(player, action, p, mgr, selected);
            return 1;
        });
    }

    private static void handleNow(ServerPlayerEntity player, String action, EditorActionPayload p,
                                  SchematicManagerState.SchematicManagerAdapter mgr, Supplier<Clipboard> selected) {

        switch (action) {
            case "list" -> {
                List<String> entries = new ArrayList<>();
                try {
                    for (var info : mgr.list()) {
                        if (info == null || info.getName() == null) continue;
                        entries.add(info.getName() + " " + (info.getFormattedSize() == null ? "" : info.getFormattedSize()));
                    }
                } catch (Exception e) {
                    LOGGER.warn("schematic list failed", e);
                }
                try {
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads.SchemListPayload(entries));
                } catch (Exception e) {
                    LOGGER.warn("schematic list send failed", e);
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
                    boolean previewComplete = clipboard.getBlockCount() <= ShapeBiomeGhostHelper.MAX_GHOST_BLOCKS;
                    int thumbSize = previewComplete ? 64 : SelectionCustomPayloads.MAX_THUMB_SIZE;
                    int[] pixels = previewComplete
                        ? BlueprintThumbnail.render(clipboard, thumbSize)
                        : BlueprintThumbnail.renderEnhanced(clipboard, thumbSize, player.getUuidAsString());
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads.SchemThumbPayload(name, thumbSize, pixels, previewComplete));
                } catch (Exception e) {
                    LOGGER.warn("schematic load failed: " + name, e);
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
                    LOGGER.warn("schematic save failed: " + name, e);
                }
            }
            case "save_selection" -> {
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                var captured = selected == null ? null : selected.get();
                if (captured == null || captured.getBlockCount() == 0) return;
                try {
                    mgr.save(captured, name);
                } catch (Exception e) {
                    LOGGER.warn("schematic save failed: " + name, e);
                }
            }
            case "delete" -> {
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                try {
                    mgr.delete(name);
                } catch (Exception e) {
                    LOGGER.warn("schematic delete failed: " + name, e);
                }
            }
            default -> { /* ignore */ }
        }
    }
}
