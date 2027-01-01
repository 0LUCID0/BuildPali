package dev.buildpali.gui.common.ai;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * AI 코파일럿 대화 메시지 모델 (AiChatMessage)
 * 역할(User, Assistant, System), 텍스트 내용, 명령어 코드블록(Commands), 진행/오류/승인 상태를 포함합니다.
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
    public final long createdAtMs;
    public final String styleTag;
    public final List<String> commands;
    public final boolean isThinking;
    public final String jobId;

    // Structured turn state fields (optional for backwards-compatible GSON deserialization)
    public final String turnId;
    public final String statusText;
    public final int progressCurrent;
    public final int progressTotal;
    public final boolean isError;
    public final boolean pendingApproval;

    public AiChatMessage(Role role, String content, String styleTag, List<String> commands, boolean isThinking, String jobId) {
        this(role, content, styleTag, commands, isThinking, jobId, null, null, null, 0, 0, false, false);
    }

    public AiChatMessage(Role role,
                         String content,
                         String styleTag,
                         List<String> commands,
                         boolean isThinking,
                         String jobId,
                         String timestamp,
                         String turnId,
                         String statusText,
                         int progressCurrent,
                         int progressTotal,
                         boolean isError,
                         boolean pendingApproval) {
        this.role = role;
        this.content = content;
        this.styleTag = styleTag;
        this.commands = commands != null ? Collections.unmodifiableList(new ArrayList<>(commands)) : Collections.emptyList();
        this.isThinking = isThinking;
        this.jobId = jobId != null ? jobId : ("job_" + System.currentTimeMillis() + "_" + Math.abs((content != null ? content : "").hashCode() % 10000));
        this.timestamp = (timestamp != null && !timestamp.isBlank())
                ? timestamp
                : LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        this.createdAtMs = System.currentTimeMillis();
        this.turnId = turnId;
        this.statusText = statusText;
        this.progressCurrent = Math.max(0, progressCurrent);
        this.progressTotal = Math.max(0, progressTotal);
        this.isError = isError;
        this.pendingApproval = pendingApproval;
    }

    public AiChatMessage(Role role, String content, String styleTag, List<String> commands, boolean isThinking) {
        this(role, content, styleTag, commands, isThinking, null);
    }

    public AiChatMessage(Role role, String content, String styleTag) {
        this(role, content, styleTag, Collections.emptyList(), false);
    }

    public static AiChatMessage user(String text) {
        return new AiChatMessage(Role.USER, text, null, Collections.emptyList(), false);
    }

    public static AiChatMessage user(String text, String styleTag) {
        return new AiChatMessage(Role.USER, text, styleTag, Collections.emptyList(), false);
    }

    public static AiChatMessage assistant(String text) {
        return new AiChatMessage(Role.ASSISTANT, text, null, Collections.emptyList(), false);
    }

    public static AiChatMessage assistant(String text, List<String> commands) {
        return new AiChatMessage(Role.ASSISTANT, text, null, commands, false);
    }

    public static AiChatMessage thinking(String text) {
        return new AiChatMessage(Role.ASSISTANT, text, null, Collections.emptyList(), true);
    }

    public static AiChatMessage thinking(String text, String turnId) {
        return new AiChatMessage(Role.ASSISTANT, text, null, Collections.emptyList(), true,
                null, null, turnId, null, 0, 0, false, false);
    }

    public static AiChatMessage assistantTurn(String turnId,
                                              String content,
                                              String styleTag,
                                              List<String> commands,
                                              boolean isThinking,
                                              String jobId,
                                              String timestamp,
                                              String statusText,
                                              int progressCurrent,
                                              int progressTotal,
                                              boolean isError,
                                              boolean pendingApproval) {
        return new AiChatMessage(Role.ASSISTANT, content, styleTag, commands, isThinking, jobId,
                timestamp, turnId, statusText, progressCurrent, progressTotal, isError, pendingApproval);
    }

    public static AiChatMessage system(String text) {
        return new AiChatMessage(Role.SYSTEM, text, null, Collections.emptyList(), false);
    }

    public boolean hasCommands() {
        return commands != null && !commands.isEmpty();
    }

    public boolean hasStatus() {
        return statusText != null && !statusText.isBlank();
    }

    public boolean hasProgress() {
        return progressTotal > 0;
    }

    public boolean isCompletedProgress() {
        return progressTotal > 0 && progressCurrent >= progressTotal && !isThinking && !pendingApproval && !isError;
    }

    public String resolvedTurnKey() {
        if (turnId != null && !turnId.isBlank()) {
            return turnId;
        }
        if (jobId != null && !jobId.isBlank()) {
            return jobId;
        }
        return timestamp != null ? timestamp : "";
    }
}
