package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardHistory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Handles sharing the active clipboard between players.
 */
public final class ShareClipboardHandler {
    private ShareClipboardHandler() {}

    /**
     * /bp clipboard share <target>
     * Copies an isolated snapshot of the sender's active clipboard into the target player's clipboard.
     */
    public static int executeShare(CommandContext<ServerCommandSource> ctx, String targetName) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity sender = source.getPlayer();
        if (sender == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        Clipboard active = BuildPaliCoreFabricMod.getPlayerClipboard(sender.getUuidAsString());
        if (active == null || active.getBlockCount() == 0) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.share.empty"));
            return 0;
        }
        MinecraftServer server = source.getServer();
        if (server == null) return 0;
        ServerPlayerEntity target = server.getPlayerManager().getPlayer(targetName);
        if (target == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.share.not_found", "target", targetName));
            return 0;
        }
        if (target.getUuidAsString().equals(sender.getUuidAsString())) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.share.self"));
            return 0;
        }
        Clipboard copy = snapshot(active);
        if (copy == null || copy.getBlockCount() == 0) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.share.failed"));
            return 0;
        }
        String targetUuid = target.getUuidAsString();
        BuildPaliCoreFabricMod.setPlayerClipboard(targetUuid, copy);
        ClipboardHistory.push(targetUuid, copy);
        BasicClipboardActionHandler.syncGhost(target);
        final int count = copy.getBlockCount();
        final String senderName = sender.getName().getString();
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.share.sent", "target", targetName, "count", count), false);
        target.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.share.received", "sender", senderName, "count", count), false);
        return 1;
    }

    /** Materializes {@code source} (including lazy clipboards) into an isolated snapshot preserving origin. */
    private static Clipboard snapshot(Clipboard source) {
        if (source == null) return null;
        ClipboardMetadata meta = source.getMetadata() != null ? source.getMetadata() : new ClipboardMetadataImpl();
        ClipboardImpl copy = new ClipboardImpl(meta);
        source.streamBlocks().forEach(entry -> {
            if (entry.position() != null && entry.block() != null) {
                copy.set(entry.position(), entry.block(), entry.entityData());
            }
        });
        return source.getOrigin() != null ? copy.withOrigin(source.getOrigin()) : copy;
    }
}