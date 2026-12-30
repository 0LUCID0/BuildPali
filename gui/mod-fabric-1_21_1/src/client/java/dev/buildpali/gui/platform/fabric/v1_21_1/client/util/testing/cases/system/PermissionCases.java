package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.gui.GuiManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;

import me.lucko.fabric.api.permissions.v0.PermissionCheckEvent;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.util.TriState;
import dev.buildpali.core.platform.fabric.v1_21_1.network.WandActionPayload;
import net.minecraft.server.command.ServerCommandSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;
import java.util.Locale;

/**
 * BuildPali's permission checks as a permission mod answers them (this case plays the mod, through the Fabric
 * Permissions API's check event): a node denied is denied to an operator too and its command refused; a node granted
 * passes above the operator's level; nothing set falls back to the operator level; a node renamed in permissions.csv
 * is asked by its new name. In survival mode an operator has no tool and the wooden axe is an axe, until the mod gives
 * buildpali.survival. The server's settings and its bridge are for those with buildpali.config.
 */
public final class PermissionCases {

    private PermissionCases() {}

    /** Packets sent at once to see a flood cut. */
    private static final int FLOOD = 400;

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

        CASES.add(new Case("permissions.server_settings", 407,
            () -> { },
            () -> {
                begin();
                step(2, () -> {
                    hook();
                    problems.clear();
                    seen.setLength(0);
                    ANSWERS.clear();
                    ANSWERS.put("buildpali.config", TriState.FALSE);
                    expect("denied", "buildpali.config", 4, false);
                    String was = String.join("", AliasArgCases.run("/bp system configuration landProtection"));
                    List<String> chat = AliasArgCases.run("/bp system configuration landProtection true");
                    check("refused", chat.size() == 1 && chat.get(0).contains("buildpali.config"));
                    check("unchanged", was.equals(String.join("", AliasArgCases.run("/bp system configuration landProtection"))));
                    // a player's own setting is theirs
                    check("own_setting", AliasArgCases.run("/bp system configuration fast on").stream().noneMatch(l -> l.contains("buildpali.config")));
                    sendCommands();   // a permission mod does this itself
                });
                stepUntil(3, 60, () -> !offered("system", "reload"));
                step(2, () -> {
                    check("no_reload", !offered("system", "reload"));
                    check("no_bridge", !offered("system", "bridge", "connect") && !offered("system", "bridge", "disconnect")
                        && offered("system", "bridge", "status"));
                    ANSWERS.clear();
                    expect("operator", "buildpali.config", 4, true);
                    sendCommands();
                });
                stepUntil(3, 60, () -> offered("system", "reload"));
                step(2, () -> check("reload", offered("system", "reload") && offered("system", "bridge", "connect")));
            },
            () -> { },
            MouseCases::run,
            () -> {
                ANSWERS.clear();
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains("reload=true")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));

        CASES.add(new Case("permissions.survival_tools", 406,
            () -> { },
            () -> {
                BlockPos soft = regionMin(406).add(4, 1, 4);
                begin();
                step(2, () -> {
                    hook();
                    problems.clear();
                    seen.setLength(0);
                    ANSWERS.clear();
                    BlockPos r = regionMin(406);
                    runRaw("fill " + xyz(r).replace(',', ' ') + " " + xyz(r.add(8, 0, 8)).replace(',', ' ') + " minecraft:stone");
                    runRaw("setblock " + xyz(soft).replace(',', ' ') + " minecraft:slime_block");
                    runRaw("tp @s " + (soft.getX() + 0.5) + " " + soft.getY() + " " + (soft.getZ() - 1.5) + " 0 40");
                    runRaw("item replace entity @s weapon.mainhand with minecraft:wooden_axe");
                    runCommand("selection pos1 1 70 1");
                });
                stepUntil(3, 60, () -> MC.player.getMainHandStack().isOf(Items.WOODEN_AXE)
                    && isBlock(soft, "minecraft:slime_block") && "1 70 1".equals(AliasArgCases.pos1()));
                // creative: the axe is the wand, and the block stays
                step(10, () -> HarnessPlayer.leftClickBlock(soft));
                stepUntil(3, 40, () -> at(soft).equals(AliasArgCases.pos1()));
                step(2, () -> {
                    check("creative_wand", at(soft).equals(AliasArgCases.pos1()) && isBlock(soft, "minecraft:slime_block"));
                    runCommand("selection pos1 1 70 1");
                    gameMode(GameMode.SURVIVAL);
                });
                stepUntil(3, 60, () -> ClientPermissionStore.modeLocked() && "1 70 1".equals(AliasArgCases.pos1()));
                step(2, () -> {
                    check("editor_locked", ClientPermissionStore.modeLocked() && !GuiManager.canOpenOnCurrentServer(MC));
                    expect("survival_edit", "buildpali.edit", 2, false);
                    expect("survival_custom", "buildpali.custom", 2, true);
                    for (String line : List.of("/bp edit set stone", "/bp navigate up 1", "/bp entity list")) {
                        List<String> chat = AliasArgCases.run(line);
                        check(line, chat.size() == 1 && chat.get(0).contains("buildpali.survival"));
                    }
                    check("no_completion", !offered("edit") && !offered("navigate") && offered("custom"));
                    HarnessPlayer.leftClickBlock(soft);
                });
                // survival: the axe breaks the block (slime breaks at once) and marks nothing
                stepUntil(3, 40, () -> isBlock(soft, "minecraft:air"));
                step(5, () -> {
                    check("survival_axe", isBlock(soft, "minecraft:air") && "1 70 1".equals(AliasArgCases.pos1()));
                    ANSWERS.put("buildpali.survival", TriState.TRUE);
                    expect("granted_edit", "buildpali.edit", 2, true);
                });
                stepUntil(3, 60, () -> !ClientPermissionStore.modeLocked());
                step(2, () -> {
                    check("editor_open", GuiManager.canOpenOnCurrentServer(MC));
                    check("completion", offered("edit"));
                    // a node the mod denies stays denied, whatever the mode
                    ANSWERS.put("buildpali.edit", TriState.FALSE);
                    expect("denied_edit", "buildpali.edit", 2, false);
                });
                step(2, () -> {
                    ANSWERS.clear();
                    gameMode(GameMode.CREATIVE);
                    BlockPos r = regionMin(406);
                    runRaw("fill " + xyz(r).replace(',', ' ') + " " + xyz(r.add(8, 1, 8)).replace(',', ' ') + " minecraft:air");
                    runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                });
                stepUntil(3, 60, () -> MC.player.isCreative());
                step(2, () -> expect("creative_again", "buildpali.edit", 2, true));
            },
            () -> { },
            MouseCases::run,
            () -> {
                ANSWERS.clear();
                if (!MC.player.isCreative()) gameMode(GameMode.CREATIVE);   // a step that threw must not leave the next cases in survival
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains("creative_again=")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));

        // every way in to the tools, not only /bp edit: a tool bound to an item, objects, moving about, the wand's packets
        CASES.add(new Case("permissions.every_way_in", 450,
            () -> { },
            () -> {
                begin();
                step(2, () -> {
                    hook();
                    problems.clear();
                    seen.setLength(0);
                    ANSWERS.clear();
                    runCommand("selection pos1 1 70 1");
                    runCommand("tool bind superpickaxe single");
                });
                stepUntil(3, 60, () -> "1 70 1".equals(AliasArgCases.pos1()));
                step(2, () -> {
                    for (String node : List.of("buildpali.brush", "buildpali.edit", "buildpali.selection", "buildpali.navigate")) {
                        ANSWERS.put(node, TriState.FALSE);
                    }
                    expect("denied", "buildpali.brush", 2, false);   // and forgets the answers from before
                    sendCommands();
                });
                stepUntil(3, 60, () -> !offered("edit"));
                step(2, () -> {
                    check("not_offered", !offered("tool") && !offered("object") && !offered("navigate") && !offered("system", "speed"));
                    float speed = MC.player.getAbilities().getFlySpeed();
                    double y = MC.player.getY();
                    AliasArgCases.run("/bp system speed 5");
                    AliasArgCases.run("/bp navigate up 20");
                    check("speed_kept", MC.player.getAbilities().getFlySpeed() == speed);
                    check("not_moved", Math.abs(MC.player.getY() - y) < 2);
                    BlockPos far = MC.player.getBlockPos().up(30);
                    for (String action : List.of("pos1:9,70,9", "jumpto:" + xyz(far), "thru:" + xyz(far), "compass")) {
                        ClientPlayNetworking.send(new WandActionPayload(action));
                    }
                });
                step(20, () -> {
                    check("wand_packets_refused", "1 70 1".equals(AliasArgCases.pos1()));
                    ANSWERS.clear();
                    expect("operator_again", "buildpali.brush", 2, true);
                    sendCommands();
                    // far outside the world: no corner, and the server goes on
                    ClientPlayNetworking.send(new WandActionPayload("pos1:2147483647,0,0"));
                    ClientPlayNetworking.send(new WandActionPayload("pos1:5,70,5"));
                });
                stepUntil(3, 60, () -> "5 70 5".equals(AliasArgCases.pos1()));
                step(2, () -> {
                    check("allowed_again", "5 70 5".equals(AliasArgCases.pos1()));
                    // ten times what a player's clicks can be: the flood is cut and its end is lost, not queued. Which ones get
                    // through depends on how fast the server reads them (20 more a second), so only the last one is checked
                    for (int i = 0; i < FLOOD; i++) ClientPlayNetworking.send(new WandActionPayload("pos1:" + i + ",70,7"));
                });
                step(40, () -> {
                    String[] corner = AliasArgCases.pos1().split(" ");
                    check("flood_cut", corner.length == 3 && "7".equals(corner[2]) && Integer.parseInt(corner[0]) < FLOOD - 1);
                    runCommand("tool unbind");
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                ANSWERS.clear();
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains("flood_cut=")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));
    }

    private static String at(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    private static void check(String label, boolean ok) {
        seen.append(' ').append(label).append('=').append(ok);
        if (!ok) problems.add(label);
    }

    /** Whether the commands this player was sent (what Tab offers) hold /bp and these words after it. */
    private static boolean offered(String... words) {
        CommandNode<?> node = MC.getNetworkHandler().getCommandDispatcher().getRoot().getChild("bp");
        for (String word : words) node = node == null ? null : node.getChild(word);
        return node != null;
    }

    private static void sendCommands() {
        MC.getServer().submitAndJoin(() -> {
            var players = MC.getServer().getPlayerManager();
            players.sendCommandTree(players.getPlayer(MC.player.getUuid()));
        });
    }

    private static void gameMode(GameMode mode) {
        MC.getServer().submitAndJoin(() ->
            MC.getServer().getPlayerManager().getPlayer(MC.player.getUuid()).changeGameMode(mode));
    }
}

