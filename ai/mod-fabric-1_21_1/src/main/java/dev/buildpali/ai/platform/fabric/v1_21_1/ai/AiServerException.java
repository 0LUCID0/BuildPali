package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

/** The AI server answered with an HTTP error: its status and what it said, for the message shown to the player. */
public final class AiServerException extends RuntimeException {
    private final int status;
    private final String said;

    public AiServerException(boolean local, int status, String said) {
        super((local ? "Local LLM" : "Cloud LLM") + " HTTP " + status + ": " + said);
        this.status = status;
        this.said = said == null ? "" : said;
    }

    public int status() {
        return status;
    }

    /** The answer's body as sent, in the server's own language. */
    public String said() {
        return said;
    }
}
