package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

final class AiSessionMessage {
    private final String role;
    private final String content;

    AiSessionMessage(String role, String content) {
        this.role = role;
        this.content = content;
    }

    public String role() {
        return role;
    }

    public String content() {
        return content;
    }
}
