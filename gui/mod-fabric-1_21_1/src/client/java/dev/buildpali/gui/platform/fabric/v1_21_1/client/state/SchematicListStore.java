package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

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
    private static final java.util.concurrent.atomic.AtomicBoolean RECEIVED =
        new java.util.concurrent.atomic.AtomicBoolean(false);

    private SchematicListStore() {}

    /** Called from the network receiver thread with raw "name size" strings. */
    public static void setEntries(List<String> raw) {
        RECEIVED.set(true);
        if (raw == null) {
            ENTRIES.set(Collections.emptyList());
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

    /** Top-down picture of a blueprint (ABGR, size*size), from the server's schem_thumb payload. */
    public record Thumbnail(String name, int size, int[] pixels) {}

    private static final AtomicReference<Thumbnail> THUMBNAIL = new AtomicReference<>(null);

    /** Called from the network receiver; the texture is replaced on the render thread. */
    public static void setThumbnail(String name, int size, int[] pixels) {
        THUMBNAIL.set(new Thumbnail(name, size, pixels));
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc != null) {
            mc.execute(() -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture
                .upload(size, pixels));
        }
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
}
