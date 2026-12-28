package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.server.command.ServerCommandSource;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The aliases mounted as root commands: each name tried once (each preset is listed under two owners, and was tried
 * twice), and all of them again in the dispatcher a /reload makes (one record of what was ours, shared by every
 * dispatcher, read them as there already and skipped them: after /reload no alias root was left).
 */
public final class CommandRootCases {

    private CommandRootCases() {}

    public static CommandDispatcher<ServerCommandSource> before;
    public static List<String> oursBefore = new ArrayList<>();
    public static int[] countsBefore = new int[0], countsAfter = new int[0];
    public static long t0;
    /** The alias the case adds (and deletes) so there is at least one name to mount. */
    public static final String OWN_ALIAS = "bpt_rootcheck";

    // core is not on this module's compile path: its classes by reflection
    public static Class<?> roots() throws ReflectiveOperationException {
        return Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager");
    }

    public static boolean isMountedIn(Object d, String name) {
        try {
            return (Boolean) roots().getMethod("isMountedIn", CommandDispatcher.class, String.class).invoke(null, d, name);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public static Set<String> registered() {
        try {
            return ((Map<String, ?>) roots().getMethod("getRegisteredRoots").invoke(null)).keySet();
        } catch (ReflectiveOperationException e) {
            return Set.of();
        }
    }

    public static int[] lastMount() {
        try {
            return ((int[]) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.RootAliasCommands")
                .getField("lastMount").get(null)).clone();
        } catch (ReflectiveOperationException e) {
            return new int[0];
        }
    }

    public static CommandDispatcher<ServerCommandSource> dispatcher() {
        var server = MC.getServer();
        return server == null ? null : server.getCommandManager().getDispatcher();
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("commands.alias_roots_once_and_after_reload", 244,
            () -> { },
            () -> {
                begin();
                // an alias of the case's own: a fresh run directory (CI) has none, and with no names the case
                // measured nothing ("0 alias roots ours"); a first /reload mounts it the way a loaded world does
                step(2, () -> {
                    AliasArgCases.run("/bp custom alias delete " + OWN_ALIAS);
                    AliasArgCases.run("/bp custom alias add " + OWN_ALIAS + " 'bp edit set $b' b=pattern");
                    before = dispatcher();
                    var server = MC.getServer();
                    server.execute(() -> server.reloadResources(server.getDataPackManager().getEnabledIds()));
                    t0 = System.currentTimeMillis();
                });
                stepUntil(2, 100_000, () -> dispatcher() != before || System.currentTimeMillis() - t0 > 30_000);
                step(2, () -> {
                    before = dispatcher();
                    countsBefore = lastMount();
                    oursBefore.clear();
                    for (String name : registered())
                        if (isMountedIn(before, name)) oursBefore.add(name);
                    var server = MC.getServer();
                    server.execute(() -> server.reloadResources(server.getDataPackManager().getEnabledIds()));
                    t0 = System.currentTimeMillis();
                });
                // the reload done: a new dispatcher, mounted
                stepUntil(2, 100_000, () -> dispatcher() != before || System.currentTimeMillis() - t0 > 30_000);
                step(10, () -> countsAfter = lastMount());
            },
            () -> { },
            MouseCases::run,
            () -> {
                var after = dispatcher();
                List<String> missing = new ArrayList<>();
                for (String name : oursBefore) {
                    if (after == null || after.getRoot().getChild(name) == null || !isMountedIn(after, name))
                        missing.add(name);
                }
                // counts: distinct names, mounted, taken, reserved, earlier roots again
                boolean onceEach = countsBefore.length == 5 && countsBefore[1] + countsBefore[2] + countsBefore[3] == countsBefore[0];
                boolean onceEachAfter = countsAfter.length == 5 && countsAfter[1] + countsAfter[2] + countsAfter[3] == countsAfter[0];
                boolean same = countsAfter.length == 5 && countsBefore.length == 5 && countsAfter[1] == countsBefore[1];
                boolean ok = after != before && !oursBefore.isEmpty() && missing.isEmpty() && onceEach && onceEachAfter && same;
                AliasArgCases.run("/bp custom alias delete " + OWN_ALIAS);   // read above; now gone again
                return (ok ? "PASS " : "FAIL ") + String.format(Locale.ROOT,
                    "%d alias roots ours before /reload, %d missing after %s; mount counts (names, mounted, taken, reserved, again) before %s after %s; new dispatcher %s",
                    oursBefore.size(), missing.size(), missing.size() > 8 ? missing.subList(0, 8) + "..." : missing,
                    Arrays.toString(countsBefore), Arrays.toString(countsAfter), after != before);
            }, 0));
    }
}

