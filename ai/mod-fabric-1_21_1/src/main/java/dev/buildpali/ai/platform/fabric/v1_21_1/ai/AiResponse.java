package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.util.List;

public final class AiResponse {
    private final String rawMessage;
    private final List<String> commands;

    public AiResponse(String rawMessage, List<String> commands) {
        this.rawMessage = rawMessage;
        this.commands = commands;
    }

    public String rawMessage() {
        return rawMessage;
    }

    public List<String> commands() {
        return commands;
    }
}
