package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.logic.clipboard.ReceivedClipboards;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.StoredClipboards;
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

    /**
     * Puts {@code clipboard} from {@code sender} into {@code target}'s inbox and tells them. Decision 18: it never
     * overwrites the clipboard they have or goes into their own history.
     */
    public static void deliver(ServerPlayerEntity target, String sender, Clipboard clipboard) {
        INBOX.add(target.getUuidAsString(), sender, clipboard);
        StoredClipboards.send(target);
        target.sendMessage(BuildPaliCoreFabricMod.msg("msg.clip.share.received", "sender", sender,
            "count", clipboard.getBlockCount()), false);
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
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.received.empty"), false);
            return 1;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.received.header"), false);
        for (int i = 0; i < list.size(); i++) {
            ReceivedClipboards.Entry e = list.get(i);
            int index = i + 1;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.received.entry",
                "index", index, "sender", e.senderName(), "count", e.blockCount()), false);
        }
        return 1;
    }

    /** {@code /bp clipboard received <index>}: makes the 1-based entry the player's clipboard; the list keeps it. */
    public static int executeTakeReceived(CommandContext<ServerCommandSource> ctx, int oneBasedIndex) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        ReceivedClipboards.Entry entry = INBOX.get(player.getUuidAsString(), oneBasedIndex - 1);
        if (entry == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.received.no_index", "index", oneBasedIndex));
            return 0;
        }
        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), entry.clipboard());
        BasicClipboardActionHandler.syncGhost(player);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.received.loaded",
            "sender", entry.senderName(), "count", entry.blockCount()), false);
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
        deliver(target, sender.getName().getString(), copy);
        final int count = copy.getBlockCount();
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.share.sent", "target", targetName, "count", count), false);
        return 1;
    }

    /** Materializes {@code source} (including lazy clipboards) into an isolated snapshot, entities, origin and copy point included. */
    private static Clipboard snapshot(Clipboard source) {
        if (source == null) return null;
        ClipboardMetadata meta = source.getMetadata() != null ? source.getMetadata() : new ClipboardMetadataImpl();
        ClipboardImpl copy = new ClipboardImpl(meta);
        source.streamBlocks().forEach(entry -> {
            if (entry.position() != null && entry.block() != null) {
                copy.set(entry.position(), entry.block(), entry.entityData());
            }
        });
        copy.carryOver(source);
        return copy;
    }
}