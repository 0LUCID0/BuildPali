package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.function.Consumer;

/**
 * The NBT editor's target as the server last sent it (core's nbt-view receiver calls {@link #set}
 * by reflection, on the client thread). The panel asks for a target and waits for the answer with
 * {@link #awaitNext} to open the editor on what the server has.
 */
public final class NbtViewStore {

    /** A target ({@code block:x,y,z} or {@code entity:<uuid>}) and its NBT as SNBT; empty when it can't be edited. */
    public record View(String target, String snbt) {}

    private static View last = new View("", "");
    private static long version = 0;
    private static Consumer<View> pending;

    private NbtViewStore() {}

    public static void set(String target, String snbt) {
        Consumer<View> once;
        View v = new View(target == null ? "" : target, snbt == null ? "" : snbt);
        synchronized (NbtViewStore.class) {
            last = v;
            version++;
            once = pending;
            pending = null;
        }
        if (once != null) once.accept(v);
    }

    /** {@code then} runs once, with the next answer. */
    public static synchronized void awaitNext(Consumer<View> then) {
        pending = then;
    }

    public static synchronized View last() {
        return last;
    }

    /** Bumps on every answer (the harness waits on it). */
    public static synchronized long version() {
        return version;
    }
}
