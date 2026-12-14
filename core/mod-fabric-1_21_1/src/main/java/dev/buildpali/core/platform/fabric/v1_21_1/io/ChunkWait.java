package dev.buildpali.core.platform.fabric.v1_21_1.io;

import java.util.function.BooleanSupplier;

/**
 * A queued write (off the server thread) that waits for its chunks to load before it is placed.
 */
record ChunkWait(BooleanSupplier ready, Runnable write) implements Runnable {
    @Override
    public void run() {
        write.run();
    }
}
