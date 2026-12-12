package dev.buildpali.core.platform.fabric.v1_21_1.config;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.logic.edit.operation.EditTickBudget;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks that every server-side reader of the edit tick budget starts from the one default and bounds in EditTickBudget.
 */
class EditTickBudgetConsumersTest {

    @Test
    void configDefaultIsTheSingleDefault() {
        assertEquals(EditTickBudget.DEFAULT_MS, new BuildPaliConfig().getTickTimeBudgetMs());
    }

    @Test
    void missingConfigFallsBackToTheSingleDefault() {
        assertEquals(EditTickBudget.DEFAULT_MS, BuildPaliConfig.tickTimeBudgetMs(null));
        assertEquals(EditTickBudget.DEFAULT_MS, BuildPaliConfig.tickTimeBudgetMs(() -> null));
    }

    @Test
    void configuredValueIsRead() {
        BuildPaliConfig cfg = new BuildPaliConfig();
        cfg.setTickTimeBudgetMs(12);
        assertEquals(12, BuildPaliConfig.tickTimeBudgetMs(() -> cfg));
    }

    @Test
    void queueStartsAtTheSingleDefault() {
        BatchQueueImpl queue = new BatchQueueImpl(stub(Scheduler.class), stub(WorldAccess.class));
        assertEquals(EditTickBudget.DEFAULT_MS, queue.getMsBudgetPerTick());
        queue.setMsBudgetPerTick(7);
        // The command path always sets the queue's budget: the loaded config's, else the default (never left as is).
        assertEquals(BuildPaliConfig.tickTimeBudgetMs(CommandServices.getConfigSupplier()),
                ShapeCommandExecutor.withTickBudget(queue).getMsBudgetPerTick());
    }

    @Test
    void setterClampsToTheSingleBounds() {
        BuildPaliConfig cfg = new BuildPaliConfig();
        cfg.setTickTimeBudgetMs(1);
        assertEquals(EditTickBudget.MIN_MS, cfg.getTickTimeBudgetMs());
        cfg.setTickTimeBudgetMs(1000);
        assertEquals(EditTickBudget.MAX_MS, cfg.getTickTimeBudgetMs());
    }

    private static <T> T stub(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (p, m, a) -> {
            Class<?> r = m.getReturnType();
            if (r == boolean.class) return false;
            if (r.isPrimitive() && r != void.class) return r == long.class ? 0L : r == double.class ? 0.0 : r == float.class ? 0f : 0;
            return null;
        }));
    }
}
