package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AiSession {
    private final List<AiSessionMessage> history = new ArrayList<>();

    public void addUserMessage(String content) {
        history.add(new AiSessionMessage("user", content));
    }

    public void addAssistantMessage(String content) {
        history.add(new AiSessionMessage("assistant", content));
    }

    public List<AiSessionMessage> snapshot() {
        return Collections.unmodifiableList(new ArrayList<>(history));
    }

    public void clear() {
        history.clear();
    }
}
