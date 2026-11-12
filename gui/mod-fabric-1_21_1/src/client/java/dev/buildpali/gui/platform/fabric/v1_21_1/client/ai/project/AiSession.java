package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiChatMessage;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * 개별 AI 대화 스레드/세션 (AiSession).
 */
public class AiSession {

    private String id;
    private String title;
    private long createdAt;
    private long updatedAt;
    private final List<AiChatMessage> messages = new ArrayList<>();
    private String lastGeneratedContext = null;

    public AiSession() {
        this.id = UUID.randomUUID().toString();
        this.title = Text.translatable("gui.ai.session.default_title").getString();
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = this.createdAt;
        initWelcomeMessage();
    }

    public AiSession(String id, String title) {
        this.id = id != null ? id : UUID.randomUUID().toString();
        this.title = title != null && !title.isBlank() ? title : Text.translatable("gui.ai.session.default_title").getString();
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = this.createdAt;
        initWelcomeMessage();
    }

    public void initWelcomeMessage() {
        messages.clear();
        messages.add(AiChatMessage.system(Text.translatable("gui.panel.ai.welcome").getString()));
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) {
        this.title = title != null && !title.isBlank() ? title : "Thread";
        this.updatedAt = System.currentTimeMillis();
    }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public synchronized List<AiChatMessage> getMessages() {
        return Collections.unmodifiableList(new ArrayList<>(messages));
    }

    public synchronized void setMessages(List<AiChatMessage> newMessages) {
        messages.clear();
        if (newMessages != null) {
            messages.addAll(newMessages);
        }
        this.updatedAt = System.currentTimeMillis();
    }

    public synchronized void addMessage(AiChatMessage msg) {
        if (msg != null) {
            messages.add(msg);
            this.updatedAt = System.currentTimeMillis();
        }
    }

    public synchronized void setMessage(int index, AiChatMessage msg) {
        if (index >= 0 && index < messages.size() && msg != null) {
            messages.set(index, msg);
            this.updatedAt = System.currentTimeMillis();
        }
    }

    public synchronized int getMessageCount() {
        return messages.size();
    }

    public synchronized void clearMessages() {
        messages.clear();
        lastGeneratedContext = null;
        messages.add(AiChatMessage.system(Text.translatable("gui.panel.ai.cleared").getString()));
        this.updatedAt = System.currentTimeMillis();
    }

    public String getLastGeneratedContext() { return lastGeneratedContext; }
    public void setLastGeneratedContext(String context) { this.lastGeneratedContext = context; }
}
