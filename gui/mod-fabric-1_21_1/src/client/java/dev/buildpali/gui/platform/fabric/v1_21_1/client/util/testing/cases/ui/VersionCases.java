package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.core.platform.fabric.v1_21_1.network.VersionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.WireFormat;
import dev.buildpali.gui.GuiManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerVersionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import net.minecraft.client.gui.screen.ConfirmScreen;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.screenshot;

/**
 * Editor harness cases: the server's version reaches the client, a server that speaks another format locks only the
 * editor, and the label for a version worth getting shows, opens and is skipped.
 */
public final class VersionCases {

    private VersionCases() {}

    private static final List<String> problems = new ArrayList<>();
    private static final StringBuilder seen = new StringBuilder();
    private static ServerVersionStore.Server joined;

    private static void check(String label, boolean ok) {
        seen.append(' ').append(label).append('=').append(ok);
        if (!ok) problems.add(label);
    }

    private static boolean shows(String control) {
        return MC.currentScreen instanceof BuildPaliEditorScreen screen && screen.isControlVisible(control);
    }

    public static void add(List<Case> cases) {
        cases.add(new Case("ui.version_differs", 454,
            () -> { },
            () -> {
                MouseCases.begin();
                MouseCases.step(2, () -> {
                    problems.clear();
                    seen.setLength(0);
                    EditorState.get().skippedVersion = "";
                    joined = ServerVersionStore.get();
                    check("told_on_joining", joined != null && joined.wire() == WireFormat.NUMBER
                        && joined.mod().equals(VersionPayload.installed()));
                    check("same_version_no_label", !shows("header.new_version"));
                    ServerVersionStore.set(WireFormat.NUMBER + 1, "9.9.9");
                    check("locked", !GuiManager.canOpenOnCurrentServer(MC) && MC.currentScreen instanceof ConfirmScreen);
                });
                MouseCases.step(6, () -> {
                    screenshot("editor-test-version-differs.png");
                    String said = MC.currentScreen == null ? "" : MC.currentScreen.getNarratedTitle().getString();
                    check("names_both", said.contains("9.9.9") && said.contains(VersionPayload.installed()));
                    // the same format, another version: the editor opens, and the label offers the server's version
                    ServerVersionStore.set(WireFormat.NUMBER, "9.9.8");
                    check("opens", GuiManager.canOpenOnCurrentServer(MC));
                    MC.setScreen(new BuildPaliEditorScreen());
                });
                MouseCases.stepUntil(4, 60, () -> shows("header.new_version"));
                MouseCases.step(8, () -> {
                    check("label", shows("header.new_version"));
                    screenshot("editor-test-version-label.png");
                    // it stands left of the five icons at the bar's right end
                    double scale = MC.getWindow().getWidth() / (double) imgui.ImGui.getIO().getDisplaySizeX();
                    SelectionCases.moveCursor((imgui.ImGui.getIO().getDisplaySizeX() - 121f) * scale, 12 * scale);
                });
                MouseCases.step(3, () -> MouseCases.button(0, true));
                MouseCases.step(3, () -> MouseCases.button(0, false));
                MouseCases.step(6, () -> {
                    check("popup", shows("header.new_version.page"));
                    screenshot("editor-test-version-popup.png");
                    EditorState.get().skippedVersion = "9.9.8";
                });
                MouseCases.step(4, () -> check("skipped", !shows("header.new_version")));
                MouseCases.step(2, VersionCases::restore);
            },
            () -> { },
            MouseCases::run,
            () -> {
                restore();
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains("skipped=")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));
    }

    private static void restore() {
        EditorState.get().skippedVersion = "";
        if (joined != null) ServerVersionStore.set(joined.wire(), joined.mod());
    }
}
