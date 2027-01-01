package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.client.MinecraftClient;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The ids of registries the client doesn't get by itself - configured features, structures - as the server has them
 * (vanilla's and every mod's). Asked for with {@link #request}; the core client hands the reply to {@link #set}, and
 * whoever listens (an open picker) hears the kind that arrived, on the client thread.
 */
public final class RegistryIdStore {

    /** Whether the last edit of a tool can be changed: its number and how often it was, or nothing. */
    public static final String LAST_EDIT = "last_edit";

    private static final Map<String, List<String>> IDS = new ConcurrentHashMap<>();
    private static final List<Consumer<String>> LISTENERS = new CopyOnWriteArrayList<>();

    private RegistryIdStore() {}

    /** Asks the server for {@code kind}'s ids ("feature", "structure"). */
    public static void request(String kind) {
        GuiEditorPackets.registryList(kind);
    }

    /** The ids of {@code kind} the server sent, or an empty list before it answered. */
    public static List<String> get(String kind) {
        return IDS.getOrDefault(kind, List.of());
    }

    public static boolean has(String kind) {
        return IDS.containsKey(kind);
    }

    /** From the network receiver. */
    public static void set(String kind, List<String> ids) {
        if (kind == null || kind.isEmpty()) return;
        IDS.put(kind, ids == null ? List.of() : List.copyOf(ids));
        MinecraftClient.getInstance().execute(() -> {
            for (Consumer<String> l : LISTENERS) l.accept(kind);
        });
    }

    public static void listen(Consumer<String> listener) {
        LISTENERS.add(listener);
    }
}
