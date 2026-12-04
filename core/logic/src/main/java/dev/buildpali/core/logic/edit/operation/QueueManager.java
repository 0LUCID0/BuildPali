package dev.buildpali.core.logic.edit.operation;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Thread-safe first-in first-out queue whose take blocks until an item is available.
 */
public class QueueManager<T> {

    private final BlockingQueue<T> queue = new LinkedBlockingQueue<>();

    public void enqueue(T item) {
        queue.offer(item);
    }

    public T dequeue() throws InterruptedException {
        return queue.take();
    }

    public int getQueueSize() {
        return queue.size();
    }
}
