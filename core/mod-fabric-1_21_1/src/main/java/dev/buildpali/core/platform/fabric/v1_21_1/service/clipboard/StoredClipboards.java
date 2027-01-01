package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.core.logic.clipboard.ClipboardHistory;
import dev.buildpali.core.logic.clipboard.ReceivedClipboards;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.ShareClipboardHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads.ClipHistoryPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Tells a player's editor which clipboards are kept for them: their own last ones and those others sent. */
public final class StoredClipboards {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private StoredClipboards() {}

    /** Sends both lists and which entry is the clipboard now; nothing to a client without the editor. */
    public static void send(ServerPlayerEntity player) {
        if (player == null || !ServerPlayNetworking.canSend(player, SelectionCustomPayloads.CLIP_HISTORY_ID)) return;
        String id = player.getUuidAsString();
        Clipboard now = BuildPaliCoreFabricMod.getPlayerClipboard(id);
        List<Clipboard> own = ClipboardHistory.list(id);
        List<Long> times = ClipboardHistory.times(id);
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < own.size(); i++) rows.add(row(i < times.size() ? times.get(i) : null, own.get(i)));
        int cursor = ClipboardHistory.cursor(id);
        boolean ownIsNow = cursor >= 0 && cursor < own.size() && own.get(cursor) == now;

        List<String> received = new ArrayList<>();
        int receivedNow = -1;
        for (ReceivedClipboards.Entry e : ShareClipboardHandler.received(id)) {
            if (e.clipboard() == now) receivedNow = received.size();
            received.add(row(e.receivedAtMs(), e.clipboard()) + "\t" + e.senderName());
        }
        ServerPlayNetworking.send(player, new ClipHistoryPayload(rows, ownIsNow ? cursor : -1, received, receivedNow));
    }

    private static String row(Long at, Clipboard clipboard) {
        ClipboardBounds b = clipboard.getBounds();
        int w = b == null ? 0 : b.getMax().getX() - b.getMin().getX() + 1;
        int h = b == null ? 0 : b.getMax().getY() - b.getMin().getY() + 1;
        int d = b == null ? 0 : b.getMax().getZ() - b.getMin().getZ() + 1;
        String when = at == null ? "" : LocalTime.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault()).format(TIME);
        return when + "\t" + w + "\t" + h + "\t" + d + "\t" + clipboard.getBlockCount();
    }
}
