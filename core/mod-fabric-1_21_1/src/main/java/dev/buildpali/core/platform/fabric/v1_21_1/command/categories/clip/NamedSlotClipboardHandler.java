package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Handles named clipboard save, load, list, and delete commands.
 */
public final class NamedSlotClipboardHandler {
    private NamedSlotClipboardHandler() {}

    public static CompletableFuture<Suggestions> suggestSlotNames(
            CommandContext<ServerCommandSource> ctx,
            SuggestionsBuilder builder) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) {
            ClipboardManager cm = BuildPaliCoreFabricMod.getClipboardManager();
            if (cm != null) {
                for (String name : cm.listNamedClipboards(player.getUuidAsString())) {
                    builder.suggest(name);
                }
            }
        }
        return builder.buildFuture();
    }

    /**
     * /bp clip save <name>  — copies the active clipboard into a named slot.
     */
    public static int executeSaveSlot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm = BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.internal"), false);
            return 0;
        }
        if (cm.isEmpty(player.getUuidAsString())) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.clipboard_empty"), false);
            return 0;
        }
        int count = cm.saveNamedClipboard(player.getUuidAsString(), name);
        if (count < 0) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.clipboard_empty"), false);
            return 0;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.slot.saved", "name", name, "count", count), false);
        return 1;
    }

    /**
     * /bp clip load <name>  — loads a named slot into the active clipboard.
     */
    public static int executeLoadSlot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm = BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.internal"), false);
            return 0;
        }
        int count = cm.loadNamedClipboard(player.getUuidAsString(), name);
        if (count < 0) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.slot.not_found", "name", name), false);
            return 0;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.slot.loaded", "name", name, "count", count), false);
        return 1;
    }

    /**
     * /bp clip slots  — lists all named slots for the player.
     */
    public static int executeListSlots(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm = BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.internal"), false);
            return 0;
        }
        List<String> slots = cm.listNamedClipboards(player.getUuidAsString());
        if (slots.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.slot.empty"), false);
            return 1;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.slot.list_header", "count", slots.size()), false);
        for (String slot : slots) {
            int size = cm.getNamedClipboardSize(player.getUuidAsString(), slot);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.slot.list_entry", "slot", slot, "size", size), false);
        }
        return 1;
    }

    /**
     * /bp clip delete <name>  — removes a named slot.
     */
    public static int executeDeleteSlot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm = BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.internal"), false);
            return 0;
        }
        boolean removed = cm.deleteNamedClipboard(player.getUuidAsString(), name);
        if (!removed) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.slot.not_found_short", "name", name), false);
            return 0;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.slot.deleted", "name", name), false);
        return 1;
    }
}