package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.ClipboardMetadata;

/** A clipboard with the name it is saved or read under: what {@link dev.buildpali.api.clipboard.ClipboardIO} moves. */
public final class StoredClipboardData implements ClipboardData {
    private final String id;
    private final Clipboard clipboard;

    public StoredClipboardData(String id, Clipboard clipboard) {
        this.id = id;
        this.clipboard = clipboard;
    }

    @Override public String getId() { return id; }
    @Override public Clipboard getClipboard() { return clipboard; }
    @Override public ClipboardMetadata getMetadata() { return clipboard.getMetadata(); }
}
