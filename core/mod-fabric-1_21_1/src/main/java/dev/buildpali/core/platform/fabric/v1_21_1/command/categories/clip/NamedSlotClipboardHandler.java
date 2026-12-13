package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardHistory;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.NamedClipboardStore;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Handles named clipboard save, load, list, and delete commands against the active clipboard store.
 */
public final class NamedSlotClipboardHandler {
    private NamedSlotClipboardHandler() {}

    public static CompletableFuture<Suggestions> suggestSlotNames(
            CommandContext<ServerCommandSource> ctx,
            SuggestionsBuilder builder) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) {
            for (String name : NamedClipboardStore.list(player.getUuidAsString())) {
                builder.suggest(name);
            }
        }
        return builder.buildFuture();
    }

    /**
     * /bp clipboard save <name> — copies the active clipboard into a named slot.
     */
    public static int executeSaveSlot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        String uuid = player.getUuidAsString();
        Clipboard active = BuildPaliCoreFabricMod.getPlayerClipboard(uuid);
        if (active == null || active.getBlockCount() == 0) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.clipboard_empty"));
            return 0;
        }
        int count = NamedClipboardStore.save(uuid, name, active);
        if (count == -2) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.slot.full",
                "max", String.valueOf(NamedClipboardStore.MAX_SLOTS_PER_PLAYER)));
            return 0;
        }
        if (count < 0) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.clipboard_empty"));
            return 0;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.slot.saved", "name", name, "count", count), false);
        return 1;
    }

    /**
     * /bp clipboard load <name> — loads a named slot into the active clipboard and updates preview/history.
     */
    public static int executeLoadSlot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        String uuid = player.getUuidAsString();
        Clipboard loaded = NamedClipboardStore.load(uuid, name);
        if (loaded == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.slot.not_found", "name", name));
            return 0;
        }
        BuildPaliCoreFabricMod.setPlayerClipboard(uuid, loaded);
        ClipboardHistory.push(uuid, loaded);
        BasicClipboardActionHandler.syncGhost(player);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.slot.loaded", "name", name, "count", loaded.getBlockCount()), false);
        return 1;
    }

    /**
     * /bp clipboard list — lists all named slots for the player.
     */
    public static int executeListSlots(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        String uuid = player.getUuidAsString();
        List<String> slots = NamedClipboardStore.list(uuid);
        if (slots.isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.slot.empty"), false);
            return 1;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.slot.list_header", "count", slots.size()), false);
        for (final String slot : slots) {
            final int size = NamedClipboardStore.size(uuid, slot);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.slot.list_entry", "slot", slot, "size", size), false);
        }
        return 1;
    }

    /**
     * /bp clipboard delete <name> — removes a named slot.
     */
    public static int executeDeleteSlot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        boolean removed = NamedClipboardStore.delete(player.getUuidAsString(), name);
        if (!removed) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.slot.not_found_short", "name", name));
            return 0;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.slot.deleted", "name", name), false);
        return 1;
    }
}