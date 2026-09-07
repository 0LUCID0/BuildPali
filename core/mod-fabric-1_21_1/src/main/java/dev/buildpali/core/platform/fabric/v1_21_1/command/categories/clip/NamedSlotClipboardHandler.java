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
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r클립보드 슬롯 §e'" + name + "'§r에 §b" + count + "§r개 블록 저장 완료."), false);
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
            player.sendMessage(Text.literal(
                "§c[BuildPali] §r슬롯 §e'" + name + "'§r이 존재하지 않습니다. §7/bp clip slots§r 으로 목록을 확인하세요."), false);
            return 0;
        }
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r슬롯 §e'" + name + "'§r에서 §b" + count + "§r개 블록 로드 완료."), false);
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
            player.sendMessage(Text.literal(
                "§e[BuildPali] §r저장된 클립보드 슬롯이 없습니다. §7/bp clip save <이름>§r 으로 저장하세요."), false);
            return 1;
        }
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r클립보드 슬롯 목록 (" + slots.size() + "개):"), false);
        for (String slot : slots) {
            int size = cm.getNamedClipboardSize(player.getUuidAsString(), slot);
            player.sendMessage(Text.literal(
                "  §e" + slot + " §7— §b" + size + "§7 블록"), false);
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
            player.sendMessage(Text.literal(
                "§c[BuildPali] §r슬롯 §e'" + name + "'§r이 존재하지 않습니다."), false);
            return 0;
        }
        player.sendMessage(Text.literal(
            "§a[BuildPali] §r슬롯 §e'" + name + "'§r 삭제 완료."), false);
        return 1;
    }
}