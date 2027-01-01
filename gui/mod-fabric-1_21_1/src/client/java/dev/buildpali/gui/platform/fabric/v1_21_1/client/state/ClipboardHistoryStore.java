package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.integration.GuiEditorPackets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The clipboards the server keeps for this player: their own last ones and those other players sent. Each says when it
 * came, how big it is and whether it is the clipboard now; choosing one is a command, so paste and preview are the server's.
 */
public final class ClipboardHistoryStore {

    /**
     * One of the server's clipboards. {@code slot} is what {@code history clipboard use} takes for an own one, and
     * {@code clipboard received} for one from {@code sender} (empty: an own one).
     */
    public record ClipboardEntry(int slot, String formattedTime, int width, int height, int depth,
                                 int blockCount, boolean current, String sender) {

        /** Makes this the clipboard; its preview follows when the server answers. */
        public void use() {
            GuiEditorPackets.bpCommand(sender.isEmpty() ? "history clipboard use " + slot : "clipboard received " + slot);
        }
    }

    private static List<ClipboardEntry> entries = Collections.emptyList();
    private static List<ClipboardEntry> received = Collections.emptyList();
    private static long version = 0;

    private ClipboardHistoryStore() {}

    /**
     * Rows "HH:mm:ss\twidth\theight\tdepth\tblocks": the own ones oldest first, {@code fromOthers} newest first with
     * "\tsender" added. The cursors say which row is the clipboard now (-1: none).
     */
    public static synchronized void set(List<String> rows, int cursor, List<String> fromOthers, int receivedCursor) {
        List<ClipboardEntry> own = read(rows, cursor, 0);
        Collections.reverse(own);   // newest first, as the list shows them
        entries = Collections.unmodifiableList(own);
        received = Collections.unmodifiableList(read(fromOthers, receivedCursor, 1));
        version++;
    }

    private static List<ClipboardEntry> read(List<String> rows, int cursor, int firstSlot) {
        List<ClipboardEntry> out = new ArrayList<>();
        if (rows != null) {
            for (int i = 0; i < rows.size(); i++) {
                String[] f = rows.get(i) == null ? new String[0] : rows.get(i).split("\t", -1);
                if (f.length < 5 + firstSlot) continue;
                try {
                    out.add(new ClipboardEntry(i + firstSlot, f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        Integer.parseInt(f[3]), Integer.parseInt(f[4]), i == cursor, f.length > 5 ? f[5] : ""));
                } catch (NumberFormatException ignored) {
                    // a row this client can't read is left out
                }
            }
        }
        return out;
    }

    /** What other players sent, newest first. */
    public static synchronized List<ClipboardEntry> getReceived() {
        return received;
    }

    /** The own ones, newest first. */
    public static synchronized List<ClipboardEntry> getEntries() {
        return entries;
    }

    /** Bumps on every answer. */
    public static synchronized long version() {
        return version;
    }

    /** Asks the server for its list (answered after the player's queued edits). */
    public static void request() {
        GuiEditorPackets.clipHistoryList();
    }
}
