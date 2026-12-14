package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import java.util.List;
import net.minecraft.server.world.ServerWorld;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import java.util.Arrays;
import net.minecraft.server.world.ServerLightingProvider;
import net.minecraft.world.chunk.light.LightingProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Editor harness helpers. Light checks: when light has settled, light fields around fills, deferred lighting. */
public final class HarnessLight {

    private HarnessLight() {}

    /** light.fast_matches_vanilla: its step, and each region's light before, built and undone. */
    public static int lightStep = 0, lightWait = 0, lightQuiet = 0;

    /**
     * No light work left for 10 ticks in a row. {@code hasUpdates()} alone wasn't enough: a cell checked is first a
     * task in the server light provider's own queue and only counts as an update once that task runs, and BuildPali's
     * edits hold their cells in DeferredLighting until the tick after the last write. Light read between the two
     * looked settled and wasn't (edit.section_fill's two sites then differed by a few hundred cells).
     */
    public static boolean lightSettled() {
        String why = onServer(sv -> {
            ServerWorld w = sv.getOverworld();
            var light = w.getChunkManager().getLightingProvider();
            String b = "";
            if (light.hasUpdates()) b += " hasUpdates";
            if (lightTasksQueued(light)) b += " tasksQueued";
            int d = deferredLightCells(w);
            if (d > 0) b += " deferred=" + d;
            if (starlightRelightPending(w)) b += " starlightRelight";
            if (vanillaRelightPending(w)) b += " vanillaRelight";
            return b;
        }, " server?");
        boolean busy = !why.isEmpty();
        lightQuiet = busy ? 0 : lightQuiet + 1;
        // a wait that does not end: say what keeps it busy (a light engine of another mod may count work differently)
        lightBusyCalls = busy ? lightBusyCalls + 1 : 0;
        if (lightBusyCalls > 0 && lightBusyCalls % 400 == 0) LIGHT_LOG.info("[EditorTest] light still busy after {} checks:{}", lightBusyCalls, why);
        return lightQuiet >= 10;
    }

    public static int lightBusyCalls;

    private static int[] lastReading;
    private static long lastReadingTick = -1;

    /**
     * {@code reading} the same as the one taken at least 10 ticks before: the light there has stopped changing. A light
     * engine that takes its work out of its queue before doing it (Moonrise) looks idle while the work runs, and a
     * region read then was half lit (edit.section_fill's vanilla site read the sky above its new roof).
     */
    public static boolean lightStable(int[] reading) {
        long tick = onServer(sv -> (long) sv.getTicks(), -1L);
        if (lastReading != null && Arrays.equals(lastReading, reading)) {
            if (tick - lastReadingTick >= 10) {
                lastReading = null;
                return true;
            }
            return false;
        }
        lastReading = reading;
        lastReadingTick = tick;
        return false;
    }
    public static final Logger LIGHT_LOG = LoggerFactory.getLogger("buildpali-editor-test");

    /** Light tasks the server's light provider has taken but not run yet. On the server thread. */
    public static boolean lightTasksQueued(LightingProvider light) {
        if (!(light instanceof ServerLightingProvider)) return false;
        try {
            var f = ServerLightingProvider.class.getDeclaredField("pendingTasks");
            f.setAccessible(true);
            return !((List<?>) f.get(light)).isEmpty();
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
    }

    /** Cells BuildPali's edits have left for the light engine (DeferredLighting). On the server thread. */
    public static int deferredLightCells(ServerWorld w) {
        try {
            return (int) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting")
                .getMethod("pending", ServerWorld.class).invoke(null, w);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** Whether Starlight bulk relight chunks are queued or running. On the server thread. */
    public static boolean starlightRelightPending(ServerWorld w) {
        try {
            return (boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.StarlightChunkRelighter")
                .getMethod("hasPending", ServerWorld.class).invoke(null, w);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** Whether Vanilla bulk sky relighting has queued or in-flight work. On the server thread. */
    public static boolean vanillaRelightPending(ServerWorld w) {
        try {
            return (boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.VanillaBulkRelighter")
                .getMethod("hasPending", ServerWorld.class).invoke(null, w);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}

