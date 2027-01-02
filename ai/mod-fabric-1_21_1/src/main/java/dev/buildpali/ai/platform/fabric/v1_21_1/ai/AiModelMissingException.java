package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.util.List;

/** No model is chosen and none can be taken for the player: says whether it was the local server and what it has. */
public final class AiModelMissingException extends RuntimeException {
    private final boolean local;
    private final List<String> installed;

    public AiModelMissingException(boolean local, List<String> installed) {
        super("No " + (local ? "local" : "cloud") + " AI model is chosen; installed: " + installed);
        this.local = local;
        this.installed = List.copyOf(installed);
    }

    public boolean local() {
        return local;
    }

    public List<String> installed() {
        return installed;
    }
}
