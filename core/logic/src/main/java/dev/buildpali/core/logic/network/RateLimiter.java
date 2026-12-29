package dev.buildpali.core.logic.network;

import java.util.HashMap;
import java.util.Map;

/**
 * How many requests a sender may make: a burst at once, then so many a second. Requests over it are refused, so a client
 * sending hundreds a second costs the server no more than one that doesn't.
 */
public final class RateLimiter {

    private static final class Bucket {
        double left;
        long at;
    }

    private final int burst;
    private final double perSecond;
    private final Map<Object, Bucket> buckets = new HashMap<Object, Bucket>();

    public RateLimiter(int burst, double perSecond) {
        if (burst < 1 || !(perSecond > 0)) throw new IllegalArgumentException("a limit needs a burst and a rate");
        this.burst = burst;
        this.perSecond = perSecond;
    }

    /**
     * @param cost how much of the burst this request takes (a heavy one more than 1); one above the burst takes all of it
     * @param nowMs a clock that never goes back, in milliseconds
     * @return whether the request may go on
     */
    public synchronized boolean take(Object sender, int cost, long nowMs) {
        Bucket b = buckets.get(sender);
        if (b == null) {
            b = new Bucket();
            b.left = burst;
            b.at = nowMs;
            buckets.put(sender, b);
        }
        b.left = Math.min(burst, b.left + Math.max(0, nowMs - b.at) * perSecond / 1000.0);
        b.at = nowMs;
        int need = Math.min(burst, Math.max(1, cost));
        if (b.left < need) return false;
        b.left -= need;
        return true;
    }

    /** Forgets a sender who left. */
    public synchronized void forget(Object sender) {
        buckets.remove(sender);
    }
}
