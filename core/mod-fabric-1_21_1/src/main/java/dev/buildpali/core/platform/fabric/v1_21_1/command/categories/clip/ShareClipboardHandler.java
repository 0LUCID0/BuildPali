package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.logic.clipboard.ReceivedClipboards;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;

/**
 * Handles sharing the active clipboard between players.
 */
public final class ShareClipboardHandler {
    private static final ReceivedClipboards INBOX = new ReceivedClipboards();

    private ShareClipboardHandler() {}

    /** Lists clipboards shared with {@code playerId}, newest first. */
    public static List<ReceivedClipboards.Entry> received(String playerId) {
        return INBOX.list(playerId);
    }

    /** Takes the shared clipboard at {@code index} (0 = newest) into {@code player}'s active clipboard. */
    public static boolean takeReceived(ServerPlayerEntity player, int index) {
        if (player == null) return false;
        ReceivedClipboards.Entry entry = INBOX.take(player.getUuidAsString(), index);
        if (entry == null) return false;
        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), entry.clipboard());
        BasicClipboardActionHandler.syncGhost(player);
        return true;
    }

    /** {@code /bp clipboard received}: lists shared clipboards in the receiver's inbox. */
    public static int executeListReceived(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        List<ReceivedClipboards.Entry> list = INBOX.list(player.getUuidAsString());
        if (list.isEmpty()) {
            source.sendFeedback(() -> net.minecraft.text.Text.literal("No received clipboards."), false);
            return 1;
        }
        StringBuilder sb = new StringBuilder("Received clipboards:");
        for (int i = 0; i < list.size(); i++) {
            ReceivedClipboards.Entry e = list.get(i);
            sb.append("\n ").append(i + 1).append(". from ").append(e.senderName())
                .append(" (").append(e.blockCount()).append(" blocks)");
        }
        String msg = sb.toString();
        source.sendFeedback(() -> net.minecraft.text.Text.literal(msg), false);
        return 1;
    }

    /** {@code /bp clipboard received <index>}: takes the 1-based entry into the player's active clipboard. */
    public static int executeTakeReceived(CommandContext<ServerCommandSource> ctx, int oneBasedIndex) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        if (!takeReceived(player, oneBasedIndex - 1)) {
            source.sendError(net.minecraft.text.Text.literal("No received clipboard at index " + oneBasedIndex + "."));
            return 0;
        }
        source.sendFeedback(() -> net.minecraft.text.Text.literal("Loaded received clipboard #" + oneBasedIndex + "."), false);
        return 1;
    }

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
        final String senderName = sender.getName().getString();
        // Decision 18: never overwrite the receiver's active clipboard or push into their own history.
        INBOX.add(targetUuid, senderName, copy);
        final int count = copy.getBlockCount();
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