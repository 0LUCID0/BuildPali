package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.core.logic.permission.GroupLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.GradientToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LastToolEdit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.PermissionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * Editor harness cases: a changed tool value applied to the last edit, and when that is refused or not offered.
 */
public final class LastToolEditCases {

    private LastToolEditCases() {}

    /** Blocks of a sphere: centres within the radius and a half of the middle. */
    private static final int SPHERE_1 = 19, SPHERE_2 = 81;

    private static final List<String> problems = new ArrayList<>();
    private static final StringBuilder saw = new StringBuilder();

    private static String button() {
        return MC.currentScreen instanceof EditorUiSurface scr ? scr.controlText("tool.last_edit") : "no screen";
    }

    private static boolean on() {
        return button().startsWith("on ");
    }

    private static void check(String what, Object got, Object want) {
        saw.append(' ').append(what).append('=').append(got);
        if (!want.equals(got)) problems.add(what + " is " + got + ", not " + want);
    }

    private static int count(int region, String block) {
        BlockPos r = regionMin(region);
        return countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:" + block);
    }

    /** A real click on the button, where it is drawn. */
    private static void press() {
        step(6, () -> {
            String[] at = button().split(" ");
            if (at.length != 3) {
                problems.add("no button to press: " + button());
                return;
            }
            double s = (double) MC.getWindow().getFramebufferWidth() / imgui.ImGui.getIO().getDisplaySizeX();
            SelectionCases.moveCursor(Double.parseDouble(at[1]) * s, Double.parseDouble(at[2]) * s);
        });
        step(4, () -> MouseCases.button(0, true));
        step(4, () -> MouseCases.button(0, false));
    }

    /** Waits for {@code n} blocks of {@code block}, then a little longer for what should not follow. */
    private static void until(int region, String block, int n) {
        stepUntil(5, 120, () -> count(region, block) == n);
        step(40, () -> { });
    }

    /** A gold sphere of radius 2 by one click of the shape tool. */
    private static void sphere(int region) {
        EditorState st = EditorState.get();
        begin();
        step(1, () -> {
            problems.clear();
            saw.setLength(0);
        });
        runCommand("selection clear");
        CurrentMaterial.set("gold_block");
        st.shapePreviewRadius = 2;
        st.activateShapeTool("sphere", CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
        step(20, () -> { });
        step(10, MouseCases::aimAtViewport);
        click(tool(), floorTop(region, 6, 6));
        until(region, "gold_block", SPHERE_2);
        step(1, () -> check("first", count(region, "gold_block"), SPHERE_2));
    }

    /** How many edits of this player can be undone. */
    private static int steps() {
        return CommandServices.getHistoryService().undoList(MC.player.getUuidAsString(), 1000).size();
    }

    /** The sphere run again as {@code actions}, which change nothing: it stays, as the one step it was, and the player is told. */
    private static void nothing(String what, int[] steps, Runnable actions) {
        step(1, () -> {
            MC.inGameHud.setOverlayMessage(net.minecraft.text.Text.empty(), false);
            GuiEditorPackets.toolEditAgain(LastToolEdit.number(), actions);
        });
        String told = net.minecraft.text.Text.translatable("msg.again.nothing").getString();
        stepUntil(5, 120, () -> ToolSweepCases.chatTail().contains(told));
        step(20, () -> { });
        step(1, () -> {
            check(what, count(461, "gold_block"), SPHERE_2);
            check(what + "_steps", steps() - steps[0], 0);
            check(what + "_told", ToolSweepCases.chatTail().contains(told), true);
        });
    }

    private static String verdict() {
        EditorState.get().deactivateActiveTool();
        String steps = MouseCases.seen.toString();
        if (steps.contains("threw")) problems.add("a step threw:" + steps);
        if (!saw.toString().contains("end=")) problems.add("the checks did not all run");
        return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + saw;
    }

    /** A sphere made smaller, then of another block, by the button; one undo takes it all back. */
    private static void twice(int region) {
        EditorState st = EditorState.get();
        sphere(region);
        step(1, () -> {
            check("unchanged_on", on(), false);
            check("shown", button().startsWith("off "), true);
            st.shapePreviewRadius = 1;
        });
        stepUntil(5, 60, LastToolEditCases::on);
        press();
        until(region, "gold_block", SPHERE_1);
        step(1, () -> {
            check("smaller", count(region, "gold_block"), SPHERE_1);
            check("applied_on", on(), false);
            st.shapePreviewMaterial = "diamond_block";   // and a second time, on what the first made
        });
        stepUntil(5, 60, LastToolEditCases::on);
        press();
        until(region, "diamond_block", SPHERE_1);
        step(1, () -> {
            check("other_block", count(region, "diamond_block") + "+" + count(region, "gold_block"), SPHERE_1 + "+0");
            runCommand("history undo block");
        });
        until(region, "diamond_block", 0);
        step(1, () -> {
            check("one_undo", count(region, "gold_block") + "+" + count(region, "diamond_block") + "+" + count(region, "stone"), "0+0+" + REGION * REGION);
            st.shapePreviewRadius = 2;
        });
        step(60, () -> { });
        step(1, () -> {
            check("undone_on", on(), false);
            check("end", "yes", "yes");
        });
    }

    private static Map<String, GroupLimits.Entry> limitsBefore = Map.of();

    public static void add(List<Case> CASES) {
        CASES.add(new Case("tools.last_edit", 456, () -> scene(456, STAND), () -> twice(456),
            () -> { }, MouseCases::run, LastToolEditCases::verdict, 0));

        // the same for a player whose group may have one edit at a time: no part of it counts as a second one
        CASES.add(new Case("tools.last_edit_one_at_a_time", 463, () -> scene(463, STAND), () -> {
            PermissionCases.hook();
            PermissionCases.ANSWERS.put("buildpali.limits.harness_one", TriState.TRUE);
            limitsBefore = BuildPaliCoreFabricMod.getConfig().getGroupLimits();
            BuildPaliCoreFabricMod.getConfig().setGroupLimits(Map.of("harness_one",
                new GroupLimits.Entry(null, null, null, null, null, null, null, 1)));
            PermissionCases.allowed("buildpali.limits.harness_one", 4);   // forgets the cached answers
            twice(463);
            step(1, () -> {
                int[] max = {0};
                MC.getServer().submitAndJoin(() -> max[0] = EditLimits.of(
                    MC.getServer().getPlayerManager().getPlayer(MC.player.getUuid())).maxJobs());
                check("most_at_once", max[0], 1);
                check("told_of_the_limit", ToolSweepCases.chatTail().contains("maxJobs"), false);
            });
        }, () -> { }, MouseCases::run, () -> {
            BuildPaliCoreFabricMod.getConfig().setGroupLimits(limitsBefore);
            PermissionCases.ANSWERS.clear();
            PermissionCases.allowed("buildpali.limits.harness_one", 4);
            return verdict();
        }, 0));

        // refused before anything is undone, refused after it, and asked for while it is no longer the last
        CASES.add(new Case("tools.last_edit_refused", 457, () -> scene(457, STAND), () -> {
            EditorState st = EditorState.get();
            sphere(457);
            step(1, () -> st.shapePreviewMaterial = "no_such_block_here");
            stepUntil(5, 60, LastToolEditCases::on);
            press();
            step(80, () -> { });
            step(1, () -> {
                check("bad_pattern", count(457, "gold_block"), SPHERE_2);
                st.shapePreviewMaterial = "gold_block";
                GuiEditorPackets.applyShape("sphere", "gold_block", 1, 1, floorBlock(457, 6, 6).up(40));
            });
            step(60, () -> { });
            step(1, () -> {
                st.shapePreviewRadius = 1;
            });
            step(60, () -> { });
            step(1, () -> {
                check("after_another_on", on(), false);
                check("after_another", count(457, "gold_block"), SPHERE_2);
                runCommand("history undo block");
            });
            step(60, () -> { });
            stepUntil(5, 60, LastToolEditCases::on);
            step(1, () -> {
                check("back_on", on(), true);
            });
            // straight to the server: a command it only refuses once the sphere is undone
            step(1, () -> GuiEditorPackets.toolEditAgain(LastToolEdit.number(),
                () -> GuiEditorPackets.bpCommand("edit set no_such_block_here")));
            step(120, () -> { });
            step(1, () -> {
                check("refused_after_undo", count(457, "gold_block"), SPHERE_2);
                runCommand("history undo block");
            });
            until(457, "gold_block", 0);
            step(1, () -> {
                check("still_one_undo", count(457, "gold_block") + "+" + count(457, "stone"), "0+" + REGION * REGION);
                check("end", "yes", "yes");
            });
        }, () -> { }, MouseCases::run, LastToolEditCases::verdict, 0));

        // values that change nothing: a mask that matches nothing, and the blocks that are there already, few and many
        CASES.add(new Case("tools.last_edit_nothing", 461, () -> scene(461, STAND), () -> {
            BlockPos at = floorBlock(461, 6, 6);
            int[] steps = {0};
            begin();
            // no stroke: a stroke is run again where it went, so these could not choose a place of their own
            step(1, () -> {
                problems.clear();
                saw.setLength(0);
                EditorState.get().activateShapeTool("sphere", "gold_block", 2, 1);
                LastToolEdit.run(() -> GuiEditorPackets.applyShape("sphere", "gold_block", 2, 1, at.up()));
            });
            until(461, "gold_block", SPHERE_2);
            step(1, () -> {
                check("first", count(461, "gold_block"), SPHERE_2);
                steps[0] = steps();
            });
            nothing("mask", steps, () -> {
                GuiEditorPackets.configureBrush("sphere", "diamond_block", 2, 1, "bedrock");
                GuiEditorPackets.applyBrush(at, "bedrock");
            });
            nothing("few_the_same", steps, () -> GuiEditorPackets.applyShape("sphere", "air", 2, 1, at.up(20)));
            String around = xyz(at.add(-3, 17, -3)).replace(',', ' ') + " " + xyz(at.add(3, 23, 3)).replace(',', ' ');
            step(20, () -> runRaw("fill " + around + " oak_stairs"));
            nothing("stairs_the_same", steps, () -> GuiEditorPackets.applyShape("sphere", "oak_stairs", 1, 1, at.up(20)));
            step(20, () -> runRaw("fill " + around + " air"));
            nothing("many_the_same", steps, () -> GuiEditorPackets.applyShape("sphere", "air", 24, 1, at.up(35)));
            step(1, () -> runCommand("history undo block"));
            until(461, "gold_block", 0);
            step(1, () -> {
                check("undone", count(461, "gold_block") + "+" + count(461, "stone"), "0+" + REGION * REGION);
                runCommand("history redo block");   // finds the sphere, not a run that changed nothing
            });
            until(461, "gold_block", SPHERE_2);
            step(1, () -> {
                check("redone", count(461, "gold_block"), SPHERE_2);
                runCommand("history undo block");
            });
            until(461, "gold_block", 0);
            step(1, () -> check("end", "yes", "yes"));
        }, () -> { }, MouseCases::run, LastToolEditCases::verdict, 0));

        // made on the selection of then, while another is selected now
        CASES.add(new Case("tools.last_edit_selection", 458, () -> scene(458, STAND), () -> {
            EditorState st = EditorState.get();
            BlockPos r = regionMin(458), a = r.add(0, 4, 0), b = r.add(7, 4, 3), c = r.add(0, 7, 0), d = r.add(7, 7, 3);
            begin();
            step(20, () -> {
                problems.clear();
                saw.setLength(0);
                runCommand("selection pos1 " + xyz(a).replace(',', ' '));
                runCommand("selection pos2 " + xyz(b).replace(',', ' '));
                st.activeTool = "gradient";
                st.gradientStops = new ArrayList<>(List.of("gold_block", "diamond_block"));
                st.gradientFill = true;
            });
            step(1, () -> GradientToolLogic.apply(st, a, b));
            stepUntil(5, 120, () -> count(458, "gold_block") + count(458, "diamond_block") == 32);
            step(40, () -> {
                check("first", count(458, "gold_block") + count(458, "diamond_block"), 32);
                runCommand("selection pos1 " + xyz(c).replace(',', ' '));
                runCommand("selection pos2 " + xyz(d).replace(',', ' '));
                st.gradientStops = new ArrayList<>(List.of("emerald_block", "iron_block"));
            });
            stepUntil(5, 60, LastToolEditCases::on);
            press();
            stepUntil(5, 120, () -> count(458, "emerald_block") + count(458, "iron_block") == 32);
            step(40, () -> { });
            step(1, () -> {
                BlockPos[] first = {a, b}, second = {c, d};
                check("there", countIn(first, "minecraft:emerald_block") + countIn(first, "minecraft:iron_block"), 32);
                check("not_here", countIn(second, "minecraft:air"), 32);
                check("selected", box(458), "0,7,0..7,7,3");
                runCommand("history undo block");
            });
            stepUntil(5, 120, () -> countIn(new BlockPos[]{a, b}, "minecraft:air") == 32);
            step(20, () -> {
                check("one_undo", countIn(new BlockPos[]{a, b}, "minecraft:air"), 32);
                st.gradientStops = new ArrayList<>();
                check("end", "yes", "yes");
            });
        }, () -> { }, MouseCases::run, LastToolEditCases::verdict, 0));

        CASES.add(new Case("tools.last_edit_dimension", 459, () -> scene(459, STAND), () -> {
            EditorState st = EditorState.get();
            BlockPos r = regionMin(459);
            sphere(459);
            step(5, () -> runRaw("execute in minecraft:the_nether run tp @s " + r.getX() + " 120 " + r.getZ()));
            stepUntil(5, 400, () -> MC.world != null && MC.world.getRegistryKey() == World.NETHER);
            step(20, () -> {
                MC.setScreen(new BuildPaliEditorScreen());   // changing dimension closed it
                st.activateShapeTool("sphere", "gold_block", 1, 1);
            });
            step(60, () -> { });
            step(1, () -> {
                check("nether_on", on(), false);
                GuiEditorPackets.toolEditAgain(LastToolEdit.number(), () -> GuiEditorPackets.applyShape("sphere", "gold_block", 1, 1, r.add(6, 4, 6)));
            });
            step(80, () -> { });
            step(5, () -> {
                check("kept", count(459, "gold_block"), SPHERE_2);
                runRaw("execute in minecraft:overworld run tp @s " + r.getX() + " " + (r.getY() + 20) + " " + r.getZ());
            });
            stepUntil(5, 400, () -> MC.world != null && MC.world.getRegistryKey() == World.OVERWORLD);
            step(20, () -> MC.setScreen(new BuildPaliEditorScreen()));
            stepUntil(5, 100, LastToolEditCases::on);
            step(1, () -> check("back_on", on(), true));
            press();
            until(459, "gold_block", SPHERE_1);
            step(1, () -> {
                check("back", count(459, "gold_block"), SPHERE_1);
                check("end", "yes", "yes");
            });
        }, () -> { }, MouseCases::run, LastToolEditCases::verdict, 0));

        // asked for while the edit is still being made: it waits for it
        CASES.add(new Case("tools.last_edit_running", 460, () -> scene(460, STAND), () -> {
            BlockPos at = regionMin(460).add(6, 30, 6);
            begin();
            step(1, () -> {
                problems.clear();
                saw.setLength(0);
                EditorState.get().activateShapeTool("sphere", "gold_block", 24, 1);
                LastToolEdit.run(() -> GuiEditorPackets.applyShape("sphere", "gold_block", 24, 1, at));
                GuiEditorPackets.toolEditAgain(LastToolEdit.number(), () -> GuiEditorPackets.applyShape("sphere", "diamond_block", 2, 1, at));
            });
            BlockPos[] around = {at.add(-24, -24, -24), at.add(24, 24, 24)};
            stepUntil(5, 200, () -> countIn(around, "minecraft:diamond_block") == SPHERE_2);
            step(20, () -> {
                check("small", countIn(around, "minecraft:diamond_block"), SPHERE_2);
                check("big_gone", countIn(around, "minecraft:gold_block"), 0);
                runCommand("history undo block");
            });
            stepUntil(5, 200, () -> countIn(around, "minecraft:diamond_block") == 0);
            step(20, () -> {
                check("one_undo", countIn(around, "minecraft:diamond_block") + "+" + countIn(around, "minecraft:gold_block"), "0+0");
                check("end", "yes", "yes");
            });
        }, () -> { }, MouseCases::run, LastToolEditCases::verdict, 0));

        // both are sent as commands with the tool's options
        CASES.add(new Case("tools.last_edit_path_slope", 463, () -> scene(463, STAND), () -> {
            EditorState st = EditorState.get();
            begin();
            step(1, () -> {
                problems.clear();
                saw.setLength(0);
                runCommand("selection clear");
                CurrentMaterial.set("gold_block");
                st.pathFlat = st.pathGround = true;
                st.pathSmooth = false;
                st.pathWidth = st.pathEndWidth = 1;
                st.slopeWidth = 1;
                st.slopeMaterial = true;
                st.slopeSmooth = false;
            });
            step(25, ToolSweepCases::openToolDock);
            step(10, MouseCases::aimAtViewport);
            for (String tool : new String[] {"path", "slope"}) {
                ToolSweepCases.pickTool("quick.tool." + tool);
                click(tool(), floorTop(463, 2, 6));
                click(tool(), floorTop(463, 9, 6));
                if ("path".equals(tool)) ToolSweepCases.clickButtonText("gui.panel.path.build");
                until(463, "gold_block", 8);
                step(1, () -> {
                    check(tool + "_narrow", count(463, "gold_block"), 8);
                    st.pathWidth = st.pathEndWidth = 3;
                    st.slopeWidth = "slope".equals(tool) ? 3 : 1;
                });
                stepUntil(5, 60, LastToolEditCases::on);
                press();
                until(463, "gold_block", 24);
                step(1, () -> {
                    check(tool + "_wide", count(463, "gold_block"), 24);
                    runCommand("history undo block");
                });
                until(463, "gold_block", 0);
                step(1, () -> check(tool + "_one_undo", count(463, "gold_block") + "+" + count(463, "stone"), "0+" + REGION * REGION));
            }
            step(1, () -> {
                st.pathFlat = st.slopeMaterial = false;
                CurrentMaterial.set("stone");
                check("end", "yes", "yes");
            });
        }, () -> { }, MouseCases::run, LastToolEditCases::verdict, 0));
    }

}
