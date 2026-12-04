package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Per-player AI chat history kept by the AI runtime, with optional images, so follow-up requests carry earlier turns. */
public final class AiSession {
    private final List<AiSessionMessage> history = new ArrayList<>();

    public void addUserMessage(String content) {
        addUserMessage(content, null);
    }

    public void addUserMessage(String content, String base64Image) {
        history.add(new AiSessionMessage("user", content, base64Image));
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

    public int size() {
        return history.size();
    }

    public void trim(int keepLast) {
        if (keepLast <= 0) {
            history.clear();
            return;
        }
        while (history.size() > keepLast) {
            history.remove(0);
        }
    }
}
