package dev.buildpali.core.logic.network;

/**
 * How much one look at protected land may ask: its largest box and how often, decided here for the editor that asks and
 * the server that answers, since every cell is a question to a claim mod on the server thread.
 */
public final class ProtectionPreviewLimit {

    /** Blocks on one side of a box. */
    public static final int MAX_SIDE = 48;
    /** Looks a second, on average. */
    public static final int PER_SECOND = 4;
    /** Looks at once: packets sent evenly do not arrive evenly. */
    public static final int BURST = 2;
    /** What the editor waits between two looks. */
    public static final long INTERVAL_MS = 1000L / PER_SECOND;

    private ProtectionPreviewLimit() {}

    /** A limiter for the players of a server. */
    public static RateLimiter limiter() {
        return new RateLimiter(BURST, PER_SECOND);
    }

    /** One side as it is asked and answered: what is beyond the limit is left out, not refused. */
    public static int side(int asked) {
        return Math.max(1, Math.min(MAX_SIDE, asked));
    }
}
