package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Per-player AI chat history kept by the AI runtime, with optional images, so follow-up requests carry earlier turns. */
public final class AiSession {
    private final List<AiSessionMessage> history = new ArrayList<>();
    private volatile String pendingNote;

    public void addUserMessage(String content) {
        addUserMessage(content, null);
    }

    public void addUserMessage(String content, String base64Image) {
        String note = pendingNote;
        pendingNote = null;
        String text = note == null ? content : note + "\n\n" + content;
        history.add(new AiSessionMessage("user", text, base64Image));
    }

    /**
     * Keeps a note (the results of the commands the model last emitted) to put in front of the next user message, so
     * the model sees what failed without breaking the user/assistant turn order.
     */
    public void noteForNextTurn(String note) {
        pendingNote = note == null || note.isBlank() ? null : note;
    }

    /** @return the note waiting for the next user message, or null. */
    public String pendingNote() {
        return pendingNote;
    }

    public void addAssistantMessage(String content) {
        history.add(new AiSessionMessage("assistant", content));
    }

    public List<AiSessionMessage> snapshot() {
        return Collections.unmodifiableList(new ArrayList<>(history));
    }

    public void clear() {
        history.clear();
        pendingNote = null;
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
