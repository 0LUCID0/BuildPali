package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

/** One turn in an AI session: its role, its text, and an optional base64 image for vision models. */
final class AiSessionMessage {
    private final String role;
    private final String content;
    private final String base64Image;

    AiSessionMessage(String role, String content) {
        this(role, content, null);
    }

    AiSessionMessage(String role, String content, String base64Image) {
        this.role = role;
        this.content = content;
        this.base64Image = base64Image;
    }

    public String role() {
        return role;
    }

    public String content() {
        return content;
    }

    public String base64Image() {
        return base64Image;
    }

    public boolean hasImage() {
        return base64Image != null && !base64Image.isEmpty();
    }
}
