package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;

import me.lucko.fabric.api.permissions.v0.PermissionCheckEvent;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.server.command.ServerCommandSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;
import java.util.Locale;

/**
 * BuildPali's permission checks as a permission mod answers them (this case plays the mod, through the Fabric
 * Permissions API's check event): a node denied is denied to an operator too and its command refused; a node granted
 * passes above the operator's level; nothing set falls back to the operator level; a node renamed in permissions.csv
 * is asked by its new name.
 */
public final class PermissionCases {

    private PermissionCases() {}

    /** What the stand-in permission mod answers, by node (absent: no value). */
    public static final Map<String, TriState> ANSWERS = new ConcurrentHashMap<>();
    public static boolean hooked;
    public static final List<String> problems = new ArrayList<>();
    public static final StringBuilder seen = new StringBuilder();

    public static void hook() {
        if (hooked) return;
        hooked = true;
        PermissionCheckEvent.EVENT.register((source, permission) -> ANSWERS.getOrDefault(permission, TriState.DEFAULT));
    }

    public static Class<?> service() throws ReflectiveOperationException {
        return Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService");
    }

    /** BuildPaliCoreFabricMod.hasPermission for the player (core by reflection: not on this module's compile path). */
    public static boolean allowed(String node, int level) {
        boolean[] out = {false};
        MC.getServer().submitAndJoin(() -> {
            try {
                service().getMethod("clearCache").invoke(null);
                ServerCommandSource src = MC.getServer().getPlayerManager().getPlayer(MC.player.getUuid()).getCommandSource();
                out[0] = (Boolean) service().getMethod("hasPermission", ServerCommandSource.class, String.class, int.class)
                    .invoke(null, src, node, level);
            } catch (ReflectiveOperationException e) {
                problems.add("! " + e);
            }
        });
        return out[0];
    }

    public static void expect(String label, String node, int level, boolean want) {
        boolean got = allowed(node, level);
        seen.append(' ').append(label).append('=').append(got);
        if (got != want) problems.add(label + ": " + node + " at level " + level + " gave " + got + ", not " + want);
    }

    public static void mapper(Map<String, String> renames) {
        MC.getServer().submitAndJoin(() -> {
            try {
                Object m = Class.forName("dev.buildpali.core.logic.permission.PermissionMapper").getConstructor(Map.class).newInstance(renames);
                service().getMethod("setMapper", m.getClass()).invoke(null, m);
            } catch (ReflectiveOperationException e) {
                problems.add("! " + e);
            }
        });
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("permissions.mod_answers_decide", 247,
            () -> { },
            () -> {
                begin();
                step(2, () -> {
                    hook();
                    problems.clear();
                    seen.setLength(0);
                    ANSWERS.clear();
                    // nothing set: the operator level (the harness player is an operator; level 5 is above any)
                    expect("default_op", "buildpali.edit", 2, true);
                    expect("default_above", "buildpali.edit", 5, false);
                    // the mod denies: denied to an operator too, and the command refused
                    ANSWERS.put("buildpali.edit", TriState.FALSE);
                    expect("denied_op", "buildpali.edit", 2, false);
                    List<String> chat = AliasArgCases.run("/bp edit set stone");
                    seen.append(" denied_cmd=").append(chat);
                    if (chat.stream().noneMatch(l -> l.contains("bp edit") || l.toLowerCase(Locale.ROOT).contains("unknown")
                            || l.contains("알 수 없"))) {
                        problems.add("denied_cmd: /bp edit set ran or said nothing of it: " + chat);
                    }
                    // the mod grants: passes above the operator's level
                    ANSWERS.put("buildpali.edit", TriState.TRUE);
                    expect("granted_above", "buildpali.edit", 5, true);
                    ANSWERS.clear();
                    // a node renamed in permissions.csv is asked by its new name
                    mapper(Map.of("buildpali.edit", "server.region.edit"));
                    ANSWERS.put("server.region.edit", TriState.FALSE);
                    expect("renamed_denied", "buildpali.edit", 2, false);
                    ANSWERS.put("server.region.edit", TriState.TRUE);
                    expect("renamed_granted", "buildpali.edit", 5, true);
                    mapper(Map.of());
                    ANSWERS.clear();
                    expect("restored", "buildpali.edit", 2, true);
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                // a step that threw is in the harness's own record; one that never got to its end checked nothing
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains("restored=")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));
    }
}

