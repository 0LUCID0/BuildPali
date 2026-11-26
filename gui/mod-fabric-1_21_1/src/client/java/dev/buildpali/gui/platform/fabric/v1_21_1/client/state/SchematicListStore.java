package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintTextureRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import net.minecraft.client.MinecraftClient;
import java.util.Comparator;
import java.util.Locale;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe store for the schematic (blueprint) list the server pushes.
 *
 * <p>The server sends a {@code SchemListPayload} of {@code "name size"} strings
 * in response to the editor's {@code schem/list} action; the network receiver
 * in the core client initialiser calls {@link #setEntries(List)}. The blueprint
 * browser panel reads {@link #getEntries()} when it rebuilds.</p>
 */
public final class SchematicListStore {

    /** One row of the browser: the schematic name and its formatted size. */
    public record Entry(String name, String size) {}

    private static final AtomicReference<List<Entry>> ENTRIES =
        new AtomicReference<>(Collections.emptyList());
    /** Which row the user picked, so the panel can highlight it. */
    private static final AtomicReference<String> SELECTED = new AtomicReference<>("");
    /** True once any list reply has arrived, so an empty list can be told from no reply. */
    private static final AtomicBoolean RECEIVED =
        new AtomicBoolean(false);
    private static final AtomicLong VERSION = new AtomicLong(0);

    private SchematicListStore() {}

    /** Called from the network receiver thread with raw "name size" strings. */
    public static void setEntries(List<String> raw) {
        RECEIVED.set(true);
        if (raw == null) {
            ENTRIES.set(Collections.emptyList());
            VERSION.incrementAndGet();
            return;
        }
        List<Entry> parsed = new ArrayList<>(raw.size());
        for (String s : raw) {
            if (s == null || s.isEmpty()) continue;
            int sp = s.lastIndexOf(' ');
            if (sp > 0) parsed.add(new Entry(s.substring(0, sp), s.substring(sp + 1)));
            else parsed.add(new Entry(s, ""));
        }
        ENTRIES.set(Collections.unmodifiableList(parsed));
        VERSION.incrementAndGet();
    }

    public static long version() {
        return VERSION.get();
    }

    /** Current list (never null; may be empty). */
    public static List<Entry> getEntries() {
        return ENTRIES.get();
    }

    /** Whether the server has ever answered a list request. */
    public static boolean hasReceived() {
        return RECEIVED.get();
    }

    public static boolean isEmpty() {
        return ENTRIES.get().isEmpty();
    }

    /** The server's map-colour picture of a blueprint (ABGR, size*size), from its schem_thumb payload. */
    public record Thumbnail(String name, int size, int[] pixels) {}

    private static final AtomicReference<Thumbnail> THUMBNAIL = new AtomicReference<>(null);
    /** Whether the picture on the texture now was drawn here with block textures. */
    private static final AtomicBoolean TEXTURED =
        new AtomicBoolean(false);
    /** Whether ClipboardGhostStore holds every block of the selected schematic (not truncated at cap). */
    private static final AtomicBoolean PREVIEW_COMPLETE =
        new AtomicBoolean(false);
    /** Size of the textured picture (sharper 256px bitmap downsampled smoothly in UI panels). */
    private static final int TEXTURED_SIZE = 256;

    public static void setThumbnail(String name, int size, int[] pixels) {
        setThumbnail(name, size, pixels, false);
    }

    /**
     * Called from the network receiver; the texture is replaced on the render thread. When the
     * paste preview that came with the load holds the whole blueprint, the picture is drawn
     * here with the blocks' textures; otherwise the server's map-colour picture is shown.
     */
    public static void setThumbnail(String name, int size, int[] pixels, boolean previewComplete) {
        THUMBNAIL.set(new Thumbnail(name, size, pixels));
        PREVIEW_COMPLETE.set(previewComplete);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        mc.execute(() -> {
            int[] textured = previewComplete
                ? BlueprintTextureRenderer
                    .render(ClipboardGhostStore.getBlocks(), TEXTURED_SIZE)
                : null;
            TEXTURED.set(textured != null);
            if (textured != null) {
                BlueprintThumbnailTexture.upload(TEXTURED_SIZE, textured);
            } else {
                BlueprintThumbnailTexture.upload(size, pixels);
            }
        });
    }

    public static boolean isTextured() {
        return TEXTURED.get();
    }

    public static boolean isPreviewComplete() {
        return PREVIEW_COMPLETE.get();
    }

    public static Thumbnail getThumbnail() {
        return THUMBNAIL.get();
    }

    public static void setSelected(String name) {
        SELECTED.set(name == null ? "" : name);
    }

    public static String getSelected() {
        return SELECTED.get();
    }

    public static void clear() {
        ENTRIES.set(Collections.emptyList());
        SELECTED.set("");
        RECEIVED.set(false);
    }

    // ── folders and search ─────────────────────────────────────────────────
    // Names are paths inside the library ("castles/tower.nbt"); folders exist while
    // they hold a blueprint (saving into "castles/..." creates one).

    /** One row of the browser: a subfolder of the open folder, or a blueprint. */
    public record Row(String path, String label, String size, boolean folder) {}

    /** The open folder: "" for the top, else ending in '/' ("castles/"). */
    private static final AtomicReference<String> FOLDER = new AtomicReference<>("");
    /** The search box's text; while set, the list searches every folder. */
    private static final AtomicReference<String> QUERY = new AtomicReference<>("");

    public static String getFolder() {
        return FOLDER.get();
    }

    public static void setFolder(String folder) {
        String f = folder == null ? "" : folder.trim();
        FOLDER.set(f.isEmpty() || f.endsWith("/") ? f : f + "/");
    }

    /** The folder above {@code folder} ("a/b/" → "a/", "a/" → ""). */
    public static String parentOf(String folder) {
        if (folder == null || folder.isEmpty()) return "";
        int slash = folder.lastIndexOf('/', folder.length() - 2);
        return slash < 0 ? "" : folder.substring(0, slash + 1);
    }

    public static String getQuery() {
        return QUERY.get();
    }

    public static void setQuery(String query) {
        QUERY.set(query == null ? "" : query);
    }

    /**
     * What the browser lists. With a query: every blueprint in any folder whose path
     * contains it (ignoring case), labelled by its path. Without: the subfolders of
     * {@code folder}, then the blueprints directly in it, labelled by file name.
     */
    public static List<Row> rows(List<Entry> entries, String folder, String query) {
        String f = folder == null ? "" : folder;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Row> out = new ArrayList<>();
        if (!q.isEmpty()) {
            for (Entry e : entries) {
                if (e.name().toLowerCase(Locale.ROOT).contains(q)) {
                    out.add(new Row(e.name(), e.name(), e.size(), false));
                }
            }
            out.sort(Comparator.comparing(Row::label, String.CASE_INSENSITIVE_ORDER));
            return out;
        }
        TreeSet<String> folders = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        List<Row> files = new ArrayList<>();
        for (Entry e : entries) {
            String n = e.name();
            if (!n.startsWith(f)) continue;
            String rest = n.substring(f.length());
            int slash = rest.indexOf('/');
            if (slash > 0) folders.add(rest.substring(0, slash + 1));
            else if (slash < 0) files.add(new Row(n, rest, e.size(), false));
        }
        for (String sub : folders) out.add(new Row(f + sub, sub, "", true));
        files.sort(Comparator.comparing(Row::label, String.CASE_INSENSITIVE_ORDER));
        out.addAll(files);
        return out;
    }
}
