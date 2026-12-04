package dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * In-editor interactive tutorial state machine with guided parts, region callouts, per-part completion
 * tracking, and multiplayer ghost-only vs in-world apply gating (GUI_SCREEN_SPEC §9.6).
 */
public final class EditorTutorialManager {

    public enum Mode { INACTIVE, PART_LIST, ACTIVE_STEP }

    public record Step(
        String titleKey,
        String bodyKey,
        String highlightRegionId,
        String actionId,
        boolean worldEditStep
    ) {}

    public record Part(
        String id,
        String titleKey,
        String descKey,
        boolean editsWorld,
        List<Step> steps
    ) {}

    private static final List<Part> PARTS = List.of(
        new Part(
            "select",
            "gui.tutorial.part.select.title",
            "gui.tutorial.part.select.desc",
            true,
            List.of(
                new Step("gui.tutorial.part.select.s1.title", "gui.tutorial.part.select.s1.body",
                    "leftDock", "quick.tool.select", false),
                new Step("gui.tutorial.part.select.s2.title", "gui.tutorial.part.select.s2.body",
                    "viewport", null, true)
            )
        ),
        new Part(
            "shape",
            "gui.tutorial.part.shape.title",
            "gui.tutorial.part.shape.desc",
            true,
            List.of(
                new Step("gui.tutorial.part.shape.s1.title", "gui.tutorial.part.shape.s1.body",
                    "leftDock", "quick.tool.shape", false),
                new Step("gui.tutorial.part.shape.s2.title", "gui.tutorial.part.shape.s2.body",
                    "viewport", null, true)
            )
        ),
        new Part(
            "brush",
            "gui.tutorial.part.brush.title",
            "gui.tutorial.part.brush.desc",
            true,
            List.of(
                new Step("gui.tutorial.part.brush.s1.title", "gui.tutorial.part.brush.s1.body",
                    "leftDock", "quick.brush.sculpt", false),
                new Step("gui.tutorial.part.brush.s2.title", "gui.tutorial.part.brush.s2.body",
                    "viewport", null, true)
            )
        ),
        new Part(
            "material",
            "gui.tutorial.part.material.title",
            "gui.tutorial.part.material.desc",
            false,
            List.of(
                new Step("gui.tutorial.part.material.s1.title", "gui.tutorial.part.material.s1.body",
                    "leftDock", "pattern", false),
                new Step("gui.tutorial.part.material.s2.title", "gui.tutorial.part.material.s2.body",
                    "window.pattern", null, false)
            )
        ),
        new Part(
            "clipboard",
            "gui.tutorial.part.clipboard.title",
            "gui.tutorial.part.clipboard.desc",
            true,
            List.of(
                new Step("gui.tutorial.part.clipboard.s1.title", "gui.tutorial.part.clipboard.s1.body",
                    "rightDock", "CLIPBOARD", false),
                new Step("gui.tutorial.part.clipboard.s2.title", "gui.tutorial.part.clipboard.s2.body",
                    "viewport", null, true)
            )
        ),
        new Part(
            "commands",
            "gui.tutorial.part.commands.title",
            "gui.tutorial.part.commands.desc",
            false,
            List.of(
                new Step("gui.tutorial.part.commands.s1.title", "gui.tutorial.part.commands.s1.body",
                    "topBar", "command_palette", false),
                new Step("gui.tutorial.part.commands.s2.title", "gui.tutorial.part.commands.s2.body",
                    "popup.command_palette", null, false)
            )
        ),
        new Part("axiom", "gui.setup.axiom_tour", "gui.setup.tour_desc", true, List.of(
            new Step("gui.setup.camera", "gui.setup.tour_camera", "viewport", null, false),
            new Step("gui.setup.select", "gui.tutorial.part.select.s2.body", "leftDock", "quick.tool.select", false),
            new Step("gui.tutorial.part.material.s1.title", "gui.setup.tour_material", "leftDock", "pattern", false),
            new Step("gui.setup.try_edit", "gui.setup.tour_edit", "viewport", "quick.tool.shape", true),
            new Step("gui.setup.history", "gui.setup.tour_history", "rightDock", "history", false)
        ))
    );

    private static Mode mode = Mode.INACTIVE;
    private static Part activePart = null;
    private static int stepIndex = 0;

    private EditorTutorialManager() {}

    public static List<Part> parts() {
        return PARTS;
    }

    public static Part findPart(String id) {
        if (id == null || id.isBlank()) return null;
        String norm = id.trim().toLowerCase(Locale.ROOT);
        for (Part p : PARTS) {
            if (p.id().equals(norm)) return p;
        }
        return null;
    }

    public static Mode mode() {
        return mode;
    }

    public static boolean isOpen() {
        return mode != Mode.INACTIVE;
    }

    public static Part activePart() {
        return activePart;
    }

    public static int stepIndex() {
        return stepIndex;
    }

    public static Step currentStep() {
        if (mode != Mode.ACTIVE_STEP || activePart == null) return null;
        if (stepIndex < 0 || stepIndex >= activePart.steps().size()) return null;
        return activePart.steps().get(stepIndex);
    }

    public static boolean isLastStep() {
        return mode == Mode.ACTIVE_STEP && activePart != null && stepIndex >= activePart.steps().size() - 1;
    }

    public static void openPartList() {
        mode = Mode.PART_LIST;
    }

    public static void startPart(String partId) {
        Part found = findPart(partId);
        activePart = found != null ? found : PARTS.get(0);
        stepIndex = 0;
        mode = Mode.ACTIVE_STEP;
    }

    public static void nextStep(EditorSettingsState st) {
        if (mode != Mode.ACTIVE_STEP || activePart == null) return;
        if (stepIndex + 1 < activePart.steps().size()) {
            stepIndex++;
        } else {
            markCompleted(st, activePart.id());
            activePart = null;
            stepIndex = 0;
            mode = Mode.PART_LIST;
        }
    }

    public static void prevStep() {
        if (mode == Mode.ACTIVE_STEP && stepIndex > 0) {
            stepIndex--;
        }
    }

    public static void close() {
        mode = Mode.INACTIVE;
        activePart = null;
        stepIndex = 0;
    }

    public static boolean canApplyInWorld() {
        return ClientPermissionStore.canApplyTutorialInWorld();
    }

    private static Set<String> parseCompleted(EditorSettingsState st) {
        Set<String> out = new LinkedHashSet<>();
        if (st == null || st.completedTutorialParts == null || st.completedTutorialParts.isBlank()) return out;
        for (String token : st.completedTutorialParts.split(",")) {
            String t = token.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty() && findPart(t) != null) {
                out.add(t);
            }
        }
        return out;
    }

    public static boolean isPartCompleted(EditorSettingsState st, String partId) {
        if (partId == null || partId.isBlank()) return false;
        return parseCompleted(st).contains(partId.trim().toLowerCase(Locale.ROOT));
    }

    public static int completedCount(EditorSettingsState st) {
        return parseCompleted(st).size();
    }

    public static void markCompleted(EditorSettingsState st, String partId) {
        if (st == null || findPart(partId) == null) return;
        Set<String> done = parseCompleted(st);
        done.add(partId.trim().toLowerCase(Locale.ROOT));
        st.completedTutorialParts = String.join(",", done);
    }

    public static void resetProgress(EditorSettingsState st) {
        if (st != null) {
            st.completedTutorialParts = "";
        }
    }

    public static void resetForTest() {
        close();
    }
}
