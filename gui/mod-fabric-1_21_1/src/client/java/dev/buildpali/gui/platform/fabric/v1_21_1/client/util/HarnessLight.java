package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import java.util.List;
import net.minecraft.server.world.ServerWorld;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.HarnessWorld.*;

/** Editor harness helpers. Light checks: when light has settled, light fields around fills, deferred lighting. */
final class HarnessLight {

    private HarnessLight() {}

    /** light.fast_matches_vanilla: its step, and each region's light before, built and undone. */
    static int lightStep = 0, lightWait = 0, lightQuiet = 0;

    /**
     * No light work left for 10 ticks in a row. {@code hasUpdates()} alone wasn't enough: a cell checked is first a
     * task in the server light provider's own queue and only counts as an update once that task runs, and BuildPali's
     * edits hold their cells in DeferredLighting until the tick after the last write. Light read between the two
     * looked settled and wasn't (edit.section_fill's two sites then differed by a few hundred cells).
     */
    static boolean lightSettled() {
        boolean busy = onServer(sv -> {
            ServerWorld w = sv.getOverworld();
            var light = w.getChunkManager().getLightingProvider();
            if (light.hasUpdates()) return true;
            if (lightTasksQueued(light) || deferredLightCells(w) > 0) return true;
            return false;
        }, true);
        lightQuiet = busy ? 0 : lightQuiet + 1;
        return lightQuiet >= 10;
    }

    /** Light tasks the server's light provider has taken but not run yet. On the server thread. */
    static boolean lightTasksQueued(net.minecraft.world.chunk.light.LightingProvider light) {
        if (!(light instanceof net.minecraft.server.world.ServerLightingProvider)) return false;
        try {
            var f = net.minecraft.server.world.ServerLightingProvider.class.getDeclaredField("pendingTasks");
            f.setAccessible(true);
            return !((java.util.List<?>) f.get(light)).isEmpty();
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
    }

    /** Cells BuildPali's edits have left for the light engine (DeferredLighting). On the server thread. */
    static int deferredLightCells(ServerWorld w) {
        try {
            return (int) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting")
                .getMethod("pending", ServerWorld.class).invoke(null, w);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }
}
