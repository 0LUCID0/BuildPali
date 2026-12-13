package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.integration.GuiEditorPackets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The clipboard history as the server keeps it (core's clipboard-history receiver calls
 * {@link #set} by reflection): its last clipboards, which of them is the clipboard now, when each
 * was taken and how big. Choosing one is the server's {@code /bp clipboard history slot}, so the paste
 * and its preview are always what the server has; this client used to keep its own list of
 * previews, and "use as clipboard" only changed the preview.
 */
public final class ClipboardHistoryStore {

    /** One of the server's clipboards: {@code slot} is what {@code clip history slot} takes. */
    public record ClipboardEntry(int slot, String formattedTime, int width, int height, int depth,
                                 int blockCount, boolean current) {}

    private static List<ClipboardEntry> entries = Collections.emptyList();
    private static long version = 0;

    private ClipboardHistoryStore() {}

    /** Rows "HH:mm:ss\twidth\theight\tdepth\tblocks", oldest first; {@code cursor} the current slot. */
    public static synchronized void set(List<String> rows, int cursor) {
        List<ClipboardEntry> out = new ArrayList<>();
        if (rows != null) {
            for (int i = 0; i < rows.size(); i++) {
                String[] f = rows.get(i) == null ? new String[0] : rows.get(i).split("\t", -1);
                if (f.length < 5) continue;
                try {
                    out.add(new ClipboardEntry(i, f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        Integer.parseInt(f[3]), Integer.parseInt(f[4]), i == cursor));
                } catch (NumberFormatException ignored) {
                    // a row this client can't read is left out
                }
            }
        }
        Collections.reverse(out);   // newest first, as the list shows them
        entries = Collections.unmodifiableList(out);
        version++;
    }

    /** Newest first. */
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
