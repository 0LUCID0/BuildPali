package dev.buildpali.core.platform.fabric.v1_21_1.io;

/**
 * A queued write (off the server thread) that waits for its chunks to load before it is placed.
 */
record ChunkWait(long[] positions, int from, int to, Runnable write) implements Runnable {
    @Override
    public void run() {
        write.run();
    }
}
