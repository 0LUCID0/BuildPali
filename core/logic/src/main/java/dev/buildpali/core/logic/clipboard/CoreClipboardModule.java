package dev.buildpali.core.logic.clipboard;
import dev.buildpali.api.clipboard.ClipboardMetadata;


/**
 * Main facade for the clipboard system in core:logic.
 * Provides unified access to clipboard, storage, and I/O operations.
 */
public final class CoreClipboardModule {

    private static final CoreClipboardModule INSTANCE = new CoreClipboardModule();

    private CoreClipboardModule() {
        // private constructor for singleton
    }

    public static CoreClipboardModule getInstance() {
        return INSTANCE;
    }

    /**
     * Creates a new Clipboard with given metadata.
     */
    public ClipboardImpl createClipboard(ClipboardMetadata metadata) {
        return new ClipboardImpl(metadata);
    }

    /**
     * Creates a new Clipboard with empty metadata.
     */
    public ClipboardImpl createClipboard() {
        return new ClipboardImpl(new ClipboardMetadataImpl());
    }

    /**
     * Creates a new ClipboardStore (in-memory).
     */
    public ClipboardStoreImpl createClipboardStore() {
        return new ClipboardStoreImpl();
    }
}

