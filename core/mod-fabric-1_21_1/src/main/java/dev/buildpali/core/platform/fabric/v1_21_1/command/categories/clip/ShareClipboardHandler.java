package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Map;

/**
 * Handles sharing clipboard content between players.
 */
public final class ShareClipboardHandler {
    private ShareClipboardHandler() {}

    /**
     * /bp clip share <target>
     * Copies the sender's active clipboard into the target player's clipboard.
     */
    public static int executeShare(CommandContext<ServerCommandSource> ctx, String targetName) {
        ServerPlayerEntity sender = ctx.getSource().getPlayer();
        if (sender == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm = BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null || cm.isEmpty(sender.getUuidAsString())) {
            sender.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.share.empty"), false);
            return 0;
        }
        MinecraftServer server = ctx.getSource().getServer();
        if (server == null) return 0;
        ServerPlayerEntity target = server.getPlayerManager().getPlayer(targetName);
        if (target == null) {
            sender.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.share.not_found", "target", targetName), false);
            return 0;
        }
        if (target.getUuidAsString().equals(sender.getUuidAsString())) {
            sender.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.share.self"), false);
            return 0;
        }
        Map<BlockPos3i, String> data = cm.getClipboard(sender.getUuidAsString());
        BlockPos3i origin = cm.getOrigin(sender.getUuidAsString());
        if (data == null || origin == null) {
            sender.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.share.failed"), false);
            return 0;
        }
        int count = cm.setClipboard(target.getUuidAsString(), data, origin);
        if (count < 0) {
            sender.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.share.limit"), false);
            return 0;
        }
        String senderName = sender.getName().getString();
        sender.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.share.sent", "target", targetName, "count", count), false);
        target.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.share.received", "sender", senderName, "count", count), false);
        return 1;
    }
}