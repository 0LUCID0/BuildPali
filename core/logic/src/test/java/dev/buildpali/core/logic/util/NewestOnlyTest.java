package dev.buildpali.core.logic.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A player who asks ten times a second gets the last answer, and the server one piece of work at a time. */
class NewestOnlyTest {

    private final Queue<Runnable> waiting = new ArrayDeque<>();
    private final List<Throwable> errors = new ArrayList<>();
    private final NewestOnly<String> work = new NewestOnly<>(waiting::add, errors::add);
    private final List<String> done = new ArrayList<>();

    @Test
    void theOnesBetweenAreNeverBegun() {
        work.ask("ann", outdated -> {
            work.ask("ann", o -> done.add("second"));
            work.ask("ann", o -> done.add("third"));
            done.add(outdated.getAsBoolean() ? "first stopped" : "first went on");
        });
        assertEquals(1, waiting.size());
        waiting.poll().run();
        assertEquals(Arrays.asList("first stopped", "third"), done);
        assertTrue(waiting.isEmpty(), "a second one was started beside the first");
    }

    @Test
    void anotherPlayersWorkIsLeftAlone() {
        work.ask("ann", outdated -> {
            work.ask("bea", o -> done.add("bea"));
            assertFalse(outdated.getAsBoolean());
            done.add("ann");
        });
        while (!waiting.isEmpty()) waiting.poll().run();
        assertEquals(Arrays.asList("ann", "bea"), done);
    }

    @Test
    void whatFailedDoesNotHoldTheNext() {
        work.ask("ann", outdated -> {
            throw new IllegalStateException("broken");
        });
        waiting.poll().run();
        work.ask("ann", outdated -> done.add("after"));
        waiting.poll().run();
        assertEquals(1, errors.size());
        assertEquals(Collections.singletonList("after"), done);
    }

    @Test
    void aPlayerWhoLeftIsToldNothing() {
        work.ask("ann", outdated -> {
            work.ask("ann", o -> done.add("second"));
            work.forget("ann");
            assertTrue(outdated.getAsBoolean());
        });
        waiting.poll().run();
        assertEquals(Collections.emptyList(), done);
    }

    @Test
    void neverTwoAtOnceAndTheLastIsAlwaysDone() throws Exception {
        ExecutorService threads = Executors.newFixedThreadPool(4);
        NewestOnly<String> busy = new NewestOnly<>(threads, errors::add);
        AtomicInteger atOnce = new AtomicInteger(), most = new AtomicInteger();
        CountDownLatch last = new CountDownLatch(1);
        for (int i = 0; i < 20_000; i++) {
            boolean isLast = i == 19_999;
            busy.ask("ann", outdated -> {
                most.accumulateAndGet(atOnce.incrementAndGet(), Math::max);
                atOnce.decrementAndGet();
                if (isLast) last.countDown();
            });
        }
        assertTrue(last.await(20, TimeUnit.SECONDS), "the newest was lost");
        threads.shutdown();
        assertEquals(1, most.get());
        assertEquals(Collections.emptyList(), errors);
    }
}
