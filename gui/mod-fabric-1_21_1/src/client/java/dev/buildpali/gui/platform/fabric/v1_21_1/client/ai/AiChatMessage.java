package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * 🤖 AI 코파일럿 대화 메시지 모델 (AiChatMessage)
 */
public class AiChatMessage {

    public enum Role {
        USER,
        ASSISTANT,
        SYSTEM
    }

    public final Role role;
    public final String content;
    public final String timestamp;
    public final String styleTag;

    public AiChatMessage(Role role, String content, String styleTag) {
        this.role = role;
        this.content = content;
        this.styleTag = styleTag;
        this.timestamp = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    public static AiChatMessage user(String text, String styleTag) {
        return new AiChatMessage(Role.USER, text, styleTag);
    }

    public static AiChatMessage assistant(String text) {
        return new AiChatMessage(Role.ASSISTANT, text, null);
    }

    public static AiChatMessage system(String text) {
        return new AiChatMessage(Role.SYSTEM, text, null);
    }
}
