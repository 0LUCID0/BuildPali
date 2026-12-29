package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.core.logic.command.macro.MacroStep;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.MacroWindow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.MacroListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.screenshot;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/** Editor harness cases: a macro keeps what is typed, plays it in order as one edit, and its steps change places by command and by dragging. */
public final class MacroCases {

    private MacroCases() {}

    private static final int WORLD = 411;
    private static final int WINDOW = 412;
    private static final List<String> problems = new ArrayList<>();

    public static void add(List<Case> cases) {
        cases.add(new Case("commands.macro_order", WORLD, () -> { }, () -> {
            begin();
            BlockPos r = regionMin(WORLD), a = r.add(1, 1, 1), b = r.add(2, 1, 1), c = r.add(5, 1, 5), copy = r.add(8, 1, 8);
            String clear = "/fill " + at(a) + " " + at(r.add(9, 3, 9)) + " air";
            MouseCases.step(4, () -> {
                run("/bp custom macro delete bpt_order");
                run("/bp custom macro delete bpt_copy");
                run("/bp custom macro record bpt_order");
                run("/bp selection pos1 " + at(a));
                run("/bp selection pos2 " + at(b));
                run("/bp edit set stone");
                run("/bp selection info");   // looks only: not a step
                run("/bp edit replace stone gold_block");
                run("/setblock " + at(c) + " dirt");
                run("/bp custom macro stop");
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(b, "minecraft:gold_block") && MacroListStore.steps("bpt_order").size() == 5);
            MouseCases.step(2, () -> {
                check("recorded " + steps("bpt_order"), steps("bpt_order").equals(List.of("selection pos1 " + at(a), "selection pos2 " + at(b),
                    "edit set stone", "edit replace stone gold_block", "run setblock " + at(c) + " dirt")));
                run(clear);
                run("/bp custom macro play bpt_order");
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(c, "minecraft:dirt"));
            MouseCases.step(2, () -> {
                check("played in order", serverHas(a, "minecraft:gold_block") && serverHas(b, "minecraft:gold_block") && serverHas(c, "minecraft:dirt"));
                run("/bp history undo");
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(c, "minecraft:air") && serverHas(a, "minecraft:air"));
            MouseCases.step(2, () -> {
                check("one undo took all back", serverHas(a, "minecraft:air") && serverHas(b, "minecraft:air") && serverHas(c, "minecraft:air"));
                run("/bp custom macro step move bpt_order 4 3");
                run("/bp custom macro step off bpt_order 5");
                run("/bp custom macro play bpt_order");
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(b, "minecraft:stone"));
            MouseCases.step(10, () -> {
                check("the other order", serverHas(a, "minecraft:stone") && serverHas(b, "minecraft:stone"));
                check("a step that is off ran", serverHas(c, "minecraft:air"));
                check("shown " + steps("bpt_order"), steps("bpt_order").get(4).startsWith("#run "));
                check("no step 9", !run("/bp custom macro step move bpt_order 9 1").isEmpty() && steps("bpt_order").size() == 5);
                // copying and pasting wait for each other
                run("/bp custom macro step add bpt_copy clipboard copy");
                run("/bp custom macro step add bpt_copy clipboard paste at=" + at(copy).replace(' ', ','));
                run("/bp custom macro step add bpt_copy custom macro play bpt_copy");
                run("/bp custom macro play bpt_copy");
            });
            MouseCases.stepUntil(2, 60, () -> onServer(sv -> !near(sv.getOverworld(), copy).isEmpty(), false));
            MouseCases.step(2, () -> {
                check("the paste had no copy", onServer(sv -> !near(sv.getOverworld(), copy).isEmpty(), false));
                run("/bp custom macro delete bpt_order");
                run("/bp custom macro delete bpt_copy");
                run(clear);
            });
        }, () -> { }, MouseCases::run, () -> result("a macro keeps every typed command, plays them in order as one undo, and its steps move and turn off"), 0));

        cases.add(new Case("ui.macro_window", WINDOW, () -> { }, () -> {
            begin();
            MouseCases.step(6, () -> {
                run("/bp custom macro delete bpt_window");
                for (String line : new String[]{"edit set stone", "edit walls dirt", "edit smooth 2"}) run("/bp custom macro step add bpt_window " + line);
                scr().closeOverlay(null);
                MacroWindow.open("bpt_window");
                scr().openScreen(EditorScreenId.ACTION_STUDIO.id);
            });
            MouseCases.stepUntil(4, 40, () -> MacroWindow.stepAt(2) != null);
            MouseCases.step(4, () -> screenshot("editor-test-macro.png"));
            for (int i = 0; i <= 4; i++) {
                float part = i / 4f;
                MouseCases.step(3, () -> cursor(MacroWindow.stepAt(2), MacroWindow.stepAt(0), part));
                if (i == 0) MouseCases.step(3, () -> MouseCases.button(0, true));
            }
            MouseCases.step(3, () -> screenshot("editor-test-macro-drag.png"));
            MouseCases.step(3, () -> MouseCases.button(0, false));
            MouseCases.stepUntil(2, 40, () -> steps("bpt_window").get(0).equals("edit smooth 2"));
            MouseCases.step(4, () -> {
                check("dragged to the top " + steps("bpt_window"),
                    steps("bpt_window").equals(List.of("edit smooth 2", "edit set stone", "edit walls dirt")));
                scr().closeOverlay(null);
                run("/bp custom macro delete bpt_window");
            });
        }, () -> { }, MouseCases::run, () -> result("the macro window shows the server's steps and dragging one moves it there"), 0));
    }

    private static List<BlockPos> near(net.minecraft.server.world.ServerWorld world, BlockPos at) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : BlockPos.iterate(at.add(-1, 0, -1), at.add(1, 1, 1))) {
            if (!world.getBlockState(p).isAir()) found.add(p.toImmutable());
        }
        return found;
    }

    private static List<String> steps(String macro) {
        return MacroStep.written(MacroListStore.steps(macro));
    }

    private static void cursor(float[] from, float[] to, float part) {
        if (from == null || to == null) {
            problems.add("no step to drag");
            return;
        }
        double scale = MC.getWindow().getWidth() / (double) imgui.ImGui.getIO().getDisplaySizeX();
        SelectionCases.moveCursor((from[0] + (to[0] - from[0]) * part) * scale, (from[1] + (to[1] - from[1]) * part) * scale);
    }

    private static EditorUiSurface scr() {
        return (EditorUiSurface) MC.currentScreen;
    }

    private static void begin() {
        MouseCases.begin();
        problems.clear();
    }

    private static List<String> run(String command) {
        return AliasArgCases.run(command);
    }

    private static void check(String what, boolean right) {
        if (!right) problems.add(what);
    }

    private static String result(String passed) {
        return problems.isEmpty() ? "PASS " + passed : "FAIL " + problems;
    }

    private static String at(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }
}
