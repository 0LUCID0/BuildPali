package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.UtilCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessCommandAudit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.BrushPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ScreenLasso;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GradientGhost;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.SelectionPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.TextToolPanelView;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Component;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

/**
 * Every tool in the tools row, picked and used with the mouse alone (cursor moves and button presses through Minecraft's
 * own handler), each checked for what it should do - not only that something happened:
 * <ul>
 *   <li>picking: every button turns its tool on, a second press turns it off;</li>
 *   <li>brushes: two regions with the same terrain; one painted with a real click, the other by applying the same brush
 *       (same settings) at the same cell. The changed cells and what they became must match exactly. The brushes that
 *       draw at random are checked for their kind instead (only inside the radius, only adding / removing / recolouring).
 *       A brush that changes nothing fails: two empty results are not a match;</li>
 *   <li>the other tools: their own result (a line on exactly the cells between its ends, a magic selection of exactly
 *       the connected blocks, a lasso's inside and outside...), or a twin region where it can be applied the same way.</li>
 * </ul>
 */
public final class ToolSweepCases {

    private ToolSweepCases() {}

    public static Map<String, String> gradientGhost = new TreeMap<>();
    public static int gradientSphereCells = -1;
    public static int gradientGhostDrawn = -1;
    public static int gradientRings = -1;
    public static double gradientRingRadius = -1;

    /** The regions: the mouse's and its twin (brushes), then the other tools' pair. */
    public static final int A = 232, B = 233, C = 234, D = 235;
    /** Every brush paints with this radius. */
    public static final int RADIUS = 3;

    // ── the mouse on the GUI ──

    /** The cursor at a point of the GUI (in GUI units), by a real cursor event. */
    public static void cursorAtGui(double gx, double gy) {
        double s = (double) MC.getWindow().getWidth() / MC.getWindow().getScaledWidth();
        SelectionCases.moveCursor(gx * s, gy * s);
    }

    /** A left click on the component with {@code id}, wherever it is when the step runs. */
    public static String pendingClickId;

    public static void clickId(String id) {
        step(2, () -> {
            var c = findById(Component.class, id);
            pendingClickId = null;
            if (c == null) {
                String dock = UiCases.leftDockText();
                seen.append(" no ").append(id).append(" [tool ").append(EditorState.get().activeTool)
                    .append(" dock '").append(dock, 0, Math.min(160, dock.length())).append("']");
                return;
            }
            pendingClickId = id;
            UtilCases.scrollPointIntoView(c, new int[]{0, c.height() / 2});
            lastButtonY = Integer.MIN_VALUE;
        });
        stepUntil(3, 60, () -> {
            if (pendingClickId == null) return true;
            var c = findById(Component.class, pendingClickId);
            if (c == null) return true;
            int y = c.y();
            boolean still = y == lastButtonY;
            lastButtonY = y;
            return still;
        });
        step(3, () -> {
            if (pendingClickId == null) return;
            var c = findById(Component.class, pendingClickId);
            if (c != null) cursorAtGui(c.x() + c.width() / 2.0, c.y() + c.height() / 2.0);
        });
        step(2, () -> button(0, true));
        step(4, () -> button(0, false));
    }

    /** Shows the left quick-tool dock on EDIT_CORE when a narrow window or earlier case hid it. */
    public static void openToolDock() {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return;
        var side = scr.getActivitySidebarManager();
        if (side != null && side.isLeftDockCollapsed()) {
            side.ensureLeftDockVisible();
            scr.updateBodyLayoutWidths();
            scr.rebuildAllDockTabs();
        }
        if (scr.getActiveLeftPanelType() == null
                && scr.getLeftToolMenu() == BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE
                && side != null
                && !side.isLeftDockCollapsed()) {
            return;
        }
        scr.activateLeftPanel(null);
        scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
    }

    /** A left click on the button whose text is {@code key}'s translation (an options button: "Finish", "Build"). */
    public static void clickButtonText(String key) {
        step(2, () -> {
            String want = Text.translatable(key).getString();
            ButtonComponent found = null;
            int matches = 0;
            if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                for (var c : UiCases.descendants(scr.getLeftDockContainer())) {
                    // the first: a later section can have a button of the same name (the path's surface "Build")
                    if (c instanceof ButtonComponent b
                            && (b.getMessage().getString().equals(want)
                                || tooltipTextOf((Component) (Object) b).contains(want))) {
                        if (found == null) found = b;
                        matches++;
                    }
                }
            }
            if (matches > 1) seen.append(" ").append(matches).append("x ").append(want);
            textButton = null;
            if (found == null) {
                seen.append(" no button ").append(want);
                return;
            }
            textButton = (Component) found;
            UtilCases.scrollPointIntoView(textButton, new int[]{0, textButton.height() / 2});
            lastButtonY = Integer.MIN_VALUE;
        });
        // the dock slides there: until the button holds still
        stepUntil(3, 60, () -> {
            if (textButton == null) return true;
            int y = textButton.y();
            boolean still = y == lastButtonY;
            lastButtonY = y;
            return still;
        });
        // where it is once the dock has scrolled and laid out again (aimed in the same frame, the cursor went to where it was)
        step(3, () -> {
            var c = textButton;
            if (c == null) return;
            cursorAtGui(c.x() + c.width() / 2.0, c.y() + c.height() / 2.0);
            clickedAt = c.x() + "," + c.y() + " " + c.width() + "x" + c.height();
        });
        step(2, () -> button(0, true));
        step(4, () -> button(0, false));
    }

    /** Resolves which primary 4x4 grid button owns {@code toolId}. */
    private static String primaryButtonFor(String toolId) {
        if (LeftToolGlobalActionsView.toolIds().contains(toolId)) return toolId;
        if (toolId.startsWith("quick.shape.")) return "quick.tool.shape";
        if (toolId.startsWith("quick.brush.")) {
            String type = toolId.substring("quick.brush.".length());
            return "sweep".equals(type) ? "quick.tool.line" : "quick.brush." + LeftToolGlobalActionsView.brushFamily(type);
        }
        return switch (toolId) {
            case "quick.tool.box", "quick.tool.magic", "quick.tool.free", "quick.tool.lasso", "quick.tool.ruler" -> "quick.tool.select";
            case "quick.tool.gradient", "quick.tool.catenary", "quick.tool.path" -> "quick.tool.line";
            case "quick.tool.clent" -> "quick.tool.biome";
            default -> toolId;
        };
    }

    /** Resolves the option sub-mode button id when {@code toolId} is a sub-mode under one of the 16 primary tiles. */
    private static String subModeButtonFor(String toolId) {
        if (LeftToolGlobalActionsView.toolIds().contains(toolId)) {
            return switch (toolId) {
                case "quick.tool.line" -> "panel.line.mode.line";
                case "quick.tool.biome" -> "panel.world.mode.biome";
                default -> null;
            };
        }
        if (toolId.startsWith("quick.shape.")) return "panel.shape.type." + toolId.substring("quick.shape.".length());
        return switch (toolId) {
            case "quick.tool.box" -> "panel.sel.mode.box";
            case "quick.tool.magic" -> "panel.sel.mode.magic";
            case "quick.tool.free" -> "panel.sel.mode.free";
            case "quick.tool.lasso" -> "panel.sel.mode.lasso";
            case "quick.tool.ruler" -> "panel.sel.mode.ruler";
            case "quick.tool.gradient" -> "panel.line.mode.gradient";
            case "quick.tool.catenary" -> "panel.line.mode.catenary";
            case "quick.tool.clent" -> "panel.world.mode.clent";
            case "quick.brush.sweep" -> "panel.line.mode.sweep";
            case "quick.tool.path" -> "panel.line.mode.path";
            default -> null;
        };
    }

    /** Picks a primary tool from the 4x4 grid (and selects its sub-mode or brush in options/picker when needed). */
    public static void pickTool(String toolId) {
        String primaryId = primaryButtonFor(toolId);
        String subId = subModeButtonFor(toolId);
        boolean isBrushVariant = toolId.startsWith("quick.brush.") && !"quick.brush.sweep".equals(toolId);
        String brushType = isBrushVariant ? toolId.substring("quick.brush.".length()) : null;

        step(1, () -> {
            openToolDock();
            lineChat = "";
            lastButtonY = Integer.MIN_VALUE;
            stillLooks = 0;
        });
        stepUntil(3, 60, () -> {
            var b = findById(Component.class, primaryId);
            if (b == null) return false;
            int at = b.x() * 10000 + b.y();
            stillLooks = at == lastButtonY ? stillLooks + 1 : 0;
            lastButtonY = at;
            return stillLooks >= 4;
        });
        step(1, () -> {
            if (!LeftToolGlobalActionsView.isOn(primaryId)) {
                var c = findById(Component.class, primaryId);
                if (c != null) cursorAtGui(c.x() + c.width() / 2.0, c.y() + c.height() / 2.0);
            }
        });
        step(2, () -> { if (!LeftToolGlobalActionsView.isOn(primaryId)) button(0, true); });
        step(4, () -> button(0, false));
        stepUntil(3, 15, () -> LeftToolGlobalActionsView.isOn(primaryId));

        if (subId != null) {
            stepUntil(2, 15, () -> findById(Component.class, subId) != null);
            clickId(subId);
        } else if (isBrushVariant) {
            String presetId = "panel.brush.preset." + brushType;
            step(2, () -> {
                if (!brushType.equals(EditorState.get().brushType)) {
                    var preset = findById(Component.class, presetId);
                    if (preset instanceof ButtonComponent b) {
                        b.onPress();
                    } else {
                        var open = findById(Component.class, "brush.picker_open");
                        if (open instanceof ButtonComponent ob) ob.onPress();
                        else BrushPanelView.pickBrush(brushType, null);
                    }
                }
            });
            step(4, () -> {
                if (!brushType.equals(EditorState.get().brushType)) {
                    if (findById(Component.class, "picker.search") instanceof TextBoxComponent box) {
                        box.setText(brushType);
                    }
                }
            });
            step(4, () -> {
                if (!brushType.equals(EditorState.get().brushType)) {
                    var cell = findById(Component.class, "picker." + brushType);
                    if (cell != null) cell.onMouseDown(5, 5, 0);
                }
            });
            step(2, () -> {
                if (!brushType.equals(EditorState.get().brushType)) {
                    BrushPanelView.pickBrush(brushType, null);
                }
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    for (int i = 0; i < 4 && scr.getModalCoordinator().closeTransientModals(); i++) { }
                }
            });
        }
        // the feature and structure brushes are armed from the sculpt tile's picker but light their own tiles
        String ownerId = switch (toolId) {
            case "quick.brush.feature" -> "quick.tool.feature";
            case "quick.brush.structure" -> "quick.tool.structure";
            default -> primaryId;
        };
        step(2, () -> {
            if (!LeftToolGlobalActionsView.isOn(ownerId)) {
                seen.append(" ").append(toolId).append(" not on").append(SelectionCases.gateDiag())
                    .append(String.format(Locale.ROOT, " (screen %s, button %s)",
                        MC.currentScreen == null ? "none" : MC.currentScreen.getClass().getSimpleName(),
                        findById(Component.class, primaryId) == null ? "gone" : "there"))
                    .append(rowDiag(primaryId));
            }
        });
    }

    /** A click with the real mouse on the top of block {@code rel} of region {@code idx}. */
    public static void clickTop(int idx, int x, int y, int z) {
        BlockPos r = regionMin(idx);
        Vec3d at = new Vec3d(r.getX() + x + 0.5, r.getY() + y + 0.98, r.getZ() + z + 0.5);
        step(1, () -> {
            // a point off the viewport lands on a dock: said, so a failure names it
            if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return;
            double[] g = SelectionCases.onScreen(at.subtract(MC.gameRenderer.getCamera().getPos()));
            var vb = scr.getViewportBounds();
            if (!(g[0] >= vb.x && g[0] < vb.x + vb.width && g[1] >= vb.y && g[1] < vb.y + vb.height))
                seen.append(String.format(Locale.ROOT, " off(%d,%d,%d@%.0f,%.0f in %d,%d %dx%d)", x, y, z, g[0], g[1],
                    vb.x, vb.y, vb.width, vb.height));
        });
        click(0, at);
    }

    // ── the regions' blocks ──

    /** Region {@code idx}'s cells (relative "x,y,z") and their states, as the client sees them. */
    public static Map<String, String> snap(int idx) {
        Map<String, String> m = new TreeMap<>();
        BlockPos r = regionMin(idx);
        for (int x = 0; x < REGION; x++) for (int y = 0; y <= 10; y++) for (int z = 0; z < REGION; z++) {
            BlockState s = MC.world.getBlockState(r.add(x, y, z));
            m.put(x + "," + y + "," + z, BlockArgumentParser.stringifyBlockState(s).replace("minecraft:", ""));
        }
        return m;
    }

    /** The cells that changed from {@code before} to {@code after}: "x,y,z" -> "was>now". */
    public static Map<String, String> diff(Map<String, String> before, Map<String, String> after) {
        Map<String, String> d = new TreeMap<>();
        for (var e : after.entrySet()) {
            String was = before.get(e.getKey());
            if (!e.getValue().equals(was)) d.put(e.getKey(), was + ">" + e.getValue());
        }
        return d;
    }

    /** What differs between two diffs, the first few, for a failure line. */
    public static String mismatch(Map<String, String> a, Map<String, String> b) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        Set<String> keys = new TreeSet<>(a.keySet());
        keys.addAll(b.keySet());
        for (String k : keys) {
            if (Objects.equals(a.get(k), b.get(k))) continue;
            if (n++ < 12) sb.append(" [").append(k).append(" mouse ").append(a.get(k)).append(" / applied ").append(b.get(k)).append("]");
        }
        return n == 0 ? "" : n + " cells differ:" + sb;
    }

    public static int[] xyz(String key) {
        String[] p = key.split(",");
        return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])};
    }

    public static boolean isAir(String state) {
        return state == null || state.equals("air") || state.equals("cave_air") || state.equals("void_air");
    }

    /** Every changed cell within {@code reach} blocks of (cx, cy, cz). */
    public static boolean within(Map<String, String> d, int cx, int cy, int cz, double reach) {
        for (String k : d.keySet()) {
            int[] p = xyz(k);
            double dist = Math.sqrt(Math.pow(p[0] - cx, 2) + Math.pow(p[1] - cy, 2) + Math.pow(p[2] - cz, 2));
            if (dist > reach) return false;
        }
        return true;
    }

    public static Map<String, String> lastSnap;

    public static long settleStart, stableSince, waitUntil;

    /** The last chat lines and the action bar's message (what the server said back), for a failure line. */
    public static String chatTail() {
        StringBuilder sb = new StringBuilder(" chat[");
        try {
            var f = ChatHud.class.getDeclaredField("messages");
            f.setAccessible(true);
            List<?> lines = (List<?>) f.get(MC.inGameHud.getChatHud());
            for (int i = Math.min(3, lines.size()) - 1; i >= 0; i--)
                sb.append(((ChatHudLine) lines.get(i)).content().getString()).append(" | ");
            var o = InGameHud.class.getDeclaredField("overlayMessage");
            o.setAccessible(true);
            Object t = o.get(MC.inGameHud);
            if (t != null) sb.append("bar: ").append(((Text) t).getString());
        } catch (ReflectiveOperationException | RuntimeException e) {
            sb.append(e);
        }
        return sb.append("] toast[").append(EditorState.get().toastMessage).append("]").toString();
    }

    /** {@code ms} by the clock (a server reply, a selection coming back): frames go by at different rates. */
    public static void waitMs(long ms) {
        step(1, () -> waitUntil = System.currentTimeMillis() + ms);
        stepUntil(2, 100000, () -> System.currentTimeMillis() >= waitUntil);
    }

    /**
     * Waits until region {@code idx} has changed from {@code before} and then stays as it is for a second, at most 20 s.
     * By the clock, not frames: at a high frame rate a count of frames was two seconds, short of a structure's job, and
     * "the same for three looks" caught a job half done.
     */
    public static void waitSettled(int idx, Supplier<Map<String, String>> before) {
        step(1, () -> {
            lastSnap = null;
            settleStart = System.currentTimeMillis();
            stableSince = settleStart;
        });
        stepUntil(4, 100000, () -> {
            long t = System.currentTimeMillis();
            Map<String, String> now = snap(idx);
            boolean changed = before.get() == null || !now.equals(before.get());
            if (!now.equals(lastSnap)) stableSince = t;
            lastSnap = now;
            return (changed && t - stableSince >= 1000) || t - settleStart > 20000;
        });
    }

    // ── terrain ──

    /** A region set to {@code block} from (x0,y0,z0) to (x1,y1,z1), one edit. */
    public static void set(int idx, int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        BlockPos r = regionMin(idx);
        GuiEditorPackets.selectPos(1, r.add(x0, y0, z0));
        GuiEditorPackets.selectPos(2, r.add(x1, y1, z1));
        GuiEditorPackets.op("set", block);
    }

    /**
     * The brushes' terrain: the region cleared, a stone floor at y 1, a mound on it (3x3 at y 2 and its top at y 3,
     * the middle 5..7), two holes in the floor beside it (x 4 and 8 at z 6). Returns the edits it made (for the undo).
     * {@code extra}: "gravity" a gold block floating over the mound's top, "mixed" the floor's east half dirt.
     */
    public static int terrain(int idx, String extra) {
        set(idx, 0, 0, 0, REGION - 1, 10, REGION - 1, "air");
        set(idx, 0, 1, 0, REGION - 1, 1, REGION - 1, "stone");
        if ("flat".equals(extra)) return 2;
        set(idx, 5, 2, 5, 7, 2, 7, "stone");
        set(idx, 6, 3, 6, 6, 3, 6, "stone");
        set(idx, 4, 1, 6, 4, 1, 6, "air");
        set(idx, 8, 1, 6, 8, 1, 6, "air");
        int n = 6;
        if ("gravity".equals(extra)) {
            set(idx, 6, 6, 6, 6, 6, 6, "gold_block");
            n++;
        }
        if ("crack".equals(extra)) {   // a solid layer under the floor: its two holes are enclosed gaps (weld fills them)
            set(idx, 0, 0, 0, REGION - 1, 0, REGION - 1, "stone");
            n++;
        }
        if ("mixed".equals(extra)) {
            set(idx, 6, 1, 0, REGION - 1, 1, REGION - 1, "dirt");
            set(idx, 6, 2, 5, 7, 2, 7, "dirt");
            n += 2;
        }
        return n;
    }

    /**
     * Above the region's near edge, looking down at its middle: the whole 12x12 region fits the viewport between the
     * docks (from the mouse cases' lower, side-on stand its far corners ran off it onto the docks).
     */
    public static final Vec3d SWEEP_STAND = new Vec3d(0, 16, -8);

    /** The view on the region from above, no tool, nothing left over. */
    public static void stage(int idx) {
        if (EditorCameraManager.isActive())
            EditorCameraManager.disable(MC, true);
        EditorState st = EditorState.get();
        st.deactivateActiveTool();
        st.builderTool = "";
        st.clearClipboard();
        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
            for (int i = 0; i < 8 && scr.getModalCoordinator().closeTransientModals(); i++) { }
        }
        // Clear any leftover blocks in the camera-to-region sightline above y=10 (e.g. from prior aborted runs).
        BlockPos rMin = regionMin(idx);
        HarnessCommandAudit.clearBox(rMin.add(-2, 11, -6), rMin.add(REGION + 1, 24, REGION + 1));
        Vec3d c = center(idx), eye = c.add(SWEEP_STAND);
        BlockPos stand = BlockPos.ofFloored(eye.x, eye.y - 1.62, eye.z);
        double ex = stand.getX() + 0.5, ey = stand.getY() + 1.62, ez = stand.getZ() + 0.5;
        double dx = c.x - ex, dy = c.y - ey, dz = c.z - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        HarnessPlayer.teleportLooking(stand, yaw, pitch);
        MC.player.setYaw(yaw);
        MC.player.setPitch(pitch);
    }

    // ── the cases ──

    public static Map<String, String> beforeA, beforeB, afterA, afterB;
    public static String lineChat = "", clickedAt = "", cutId, cutId2;
    public static boolean boxHeld;
    public static int lassoFirst;

    /**
     * The lasso's loop dragged with the mouse through the floor tops of region C at {@code xz} (cell coordinates,
     * fractions allowed), in many small steps, back to the start, then let go.
     */
    public static void loop(double[][] xz) {
        List<Vec3d> path = new ArrayList<>();
        BlockPos r = regionMin(C);
        for (int i = 0; i <= xz.length; i++) {
            double[] a = xz[i % xz.length], b = xz[(i + 1) % xz.length];
            if (i == xz.length) break;
            for (int k = 0; k < 6; k++) {
                double t = k / 6.0;
                path.add(new Vec3d(r.getX() + a[0] + (b[0] - a[0]) * t, r.getY() + 1.98, r.getZ() + a[1] + (b[1] - a[1]) * t));
            }
        }
        path.add(path.get(0));
        step(3, () -> cursorAt(path.get(0)));
        step(2, () -> button(0, true));
        for (int i = 1; i < path.size(); i++) {
            final Vec3d p = path.get(i);
            step(1, () -> cursorAt(p));
        }
        step(1, () -> {
            var pv = ScreenLasso.preview();
            seen.append(" loop ").append(ScreenLasso.points().size())
                .append(" tool ").append(EditorState.get().activeTool).append(" preview ").append(pv == null ? 0 : pv.size());
        });
        step(2, () -> button(0, false));
        step(2, () -> seen.append(" -> ").append(EditorState.get().toastMessage));
    }
    public static int groupTry;
    public static Component textButton;
    public static int lastButtonY, stillLooks;

    public static String rowDiag(String id) {
        var c = findById(Component.class, id);
        if (c == null || c.parent() == null || c.parent().parent() == null) return " no row";
        var row = c.parent().parent();
        var g = findById(Component.class, "quick.tool.select");
        return " [btn " + c.x() + "," + c.y() + " " + c.width() + " row " + row.x() + "," + row.y() + " " + row.width() + "x" + row.height()
            + " child " + c.parent().x() + " group " + (g == null ? "none" : g.x() + "," + g.y())
            + " mouse " + String.format(Locale.ROOT, "%.0f,%.0f", MC.mouse.getX() * MC.getWindow().getScaledWidth() / MC.getWindow().getWidth(),
                MC.mouse.getY() * MC.getWindow().getScaledHeight() / MC.getWindow().getHeight()) + "]";
    }
    public static final Map<String, String> notes = new TreeMap<>();

    /** The brushes drawn at random: checked for their kind, not cell by cell. */
    public static final Set<String> RANDOM_BRUSHES = Set.of("blend", "erosion", "shatter", "splatter", "heightmap", "noise");

    public static void add(List<Case> CASES) {
        // picking: every primary tool in the 4x4 grid turns on when pressed and off when pressed again
        {
            List<String> ids = new ArrayList<>(LeftToolGlobalActionsView.toolIds());
            CASES.add(new Case("row.pick.primary", C,
                () -> stage(C),
                () -> {
                    begin();
                    step(20, ToolSweepCases::openToolDock);
                    for (String id : ids) {
                        pickTool(id);
                        clickId(id);   // pressed again: off
                        step(3, () -> {
                            if (LeftToolGlobalActionsView.isOn(id)) seen.append(" ").append(id).append(" still on");
                        });
                    }
                    step(2, () -> EditorState.get().deactivateActiveTool());
                },
                () -> { },
                MouseCases::run,
                () -> {
                    String s = seen.toString();
                    boolean ok = !s.contains(" not on") && !s.contains(" still on") && !s.contains(" no ");
                    return (ok ? "PASS each of the " + ids.size() + " tools went on from its button and off again: " + ids
                        : "FAIL" + s);
                }, 0));
        }

        // brushes: the mouse's stroke matches the brush applied at the same cell, in a twin region
        List<String> sweepBrushes = new ArrayList<>(BrushPanelView.INTERACTIVE_BRUSHES);
        sweepBrushes.removeAll(Set.of("catenary", "surfacespline", "sweep", "sphere", "cyl"));
        Collections.sort(sweepBrushes);
        for (String type : sweepBrushes) {
            String id = "quick.brush." + type;
            String extra = switch (type) {
                case "gravity" -> "gravity";
                case "blend" -> "mixed";
                case "weld" -> "crack";
                default -> "";
            };
            int[] target = "gravity".equals(type) ? new int[]{6, 6, 6} : new int[]{6, 3, 6};
            int edits = 2 * (6 + ("gravity".equals(extra) ? 1 : 0) + ("mixed".equals(extra) ? 2 : 0) + ("crack".equals(extra) ? 1 : 0)) + 2;
            CASES.add(new Case("row.brush." + type, A,
                () -> {
                    terrain(A, extra);
                    terrain(B, extra);
                    stage(A);
                    EditorState st = EditorState.get();
                    CurrentMaterial.set("gold_block");
                    st.brushRadius = RADIUS;
                    st.brushAmount = switch (type) {
                        case "scatter", "splatter" -> 100;
                        case "raise", "lower", "flatten", "fill" -> 2;
                        case "shatter" -> 8;   // eight pieces: cracks through the mound every time (two could miss its blocks)
                        case "noise" -> 3;   // bumps up to 3: a 3-radius patch moves somewhere, all within reach
                        default -> 2;
                    };
                    st.brushMask = "";
                    st.roughenAdd = false;
                    st.roughenRatio = 100;
                    st.fluidKind = "water";
                    if ("heightmap".equals(type)) {
                        HarnessFiles.writeGradientPng();
                        st.heightmapImage = "bp_test_grad";
                        st.heightmapMode = "raise";
                    }
                    if ("image".equals(type)) {
                        HarnessFiles.writeColourPng();
                        st.heightmapImage = "bp_test_colour";
                    }
                },
                () -> {
                    begin();
                    step(25, ToolSweepCases::openToolDock);
                    step(10, () -> aimAtViewport());
                    step(2, () -> {
                        beforeA = snap(A);
                        beforeB = snap(B);
                    });
                    pickTool(id);
                    clickTop(A, target[0], target[1], target[2]);
                    waitSettled(A, () -> beforeA);
                    step(2, () -> {
                        EditorState st = EditorState.get();
                        // the same brush, same settings, applied at the same cell of the twin
                        GuiEditorPackets.configureBrush(type, BrushPanelView.brushBlockSpec(st), Math.max(1, st.brushRadius),
                            Math.max(1, st.brushAmount), st.brushMask == null ? "" : st.brushMask);
                        BlockPos at = regionMin(B).add(target[0], target[1] + ("draw".equals(type) ? 1 : 0), target[2]);
                        GuiEditorPackets.applyBrush(at, st.brushMask == null ? "" : st.brushMask);
                    });
                    waitSettled(B, () -> beforeB);
                    step(2, () -> {
                        afterA = snap(A);
                        afterB = snap(B);
                        EditorState.get().deactivateActiveTool();
                    });
                },
                () -> { },
                MouseCases::run,
                () -> brushVerdict(type, target),
                edits));
        }

        addSelectionCases(CASES);
        addOtherCases(CASES);
    }

    /** Both diffs in full, to a file in the run dir, for a twin that came out different. */
    public static void dumpDiffs(String name, Map<String, String> mouse, Map<String, String> applied) {
        try {
            StringBuilder sb = new StringBuilder("mouse " + mouse.size() + "\n");
            mouse.forEach((k, v) -> sb.append(k).append(' ').append(v).append('\n'));
            sb.append("applied ").append(applied.size()).append('\n');
            applied.forEach((k, v) -> sb.append(k).append(' ').append(v).append('\n'));
            Files.writeString(MC.runDirectory.toPath().resolve("sweep-diff-" + name + ".txt"), sb.toString());
        } catch (IOException ignored) { }
    }

    public static List<String> groups() {
        List<String> out = new ArrayList<>();
        for (String id : LeftToolGlobalActionsView.toolIds()) {
            String g = LeftToolGlobalActionsView.groupOf(id);
            if (!out.contains(g)) out.add(g);
        }
        return out;
    }

    public static String brushVerdict(String type, int[] t) {
        if (afterA == null || afterB == null) return "FAIL the stroke never ran:" + seen;
        Map<String, String> dA = diff(beforeA, afterA), dB = diff(beforeB, afterB);
        String picked = seen.toString().contains(" not on") || seen.toString().contains(" no ") ? " (pick: " + seen + ")" : "";
        if (dA.isEmpty()) return "FAIL the mouse's stroke changed nothing (applied: " + dB.size() + " cells)" + seen;
        double reach = RADIUS + 1.5;
        if ("fluid".equals(type)) {
            // the sources the brush placed; the water flowing from them is the game's, at its own pace in each region
            dA = sourcesOnly(dA);
            dB = sourcesOnly(dB);
        }
        if (!RANDOM_BRUSHES.contains(type)) {
            String mm = mismatch(dA, dB);
            return (mm.isEmpty() ? "PASS the mouse's stroke at the mound's top changed the same " + dA.size()
                + " cells to the same blocks as the brush applied there (" + sample(dA) + ")"
                : "FAIL mouse " + dA.size() + " cells, applied " + dB.size() + ": " + mm) + picked;
        }
        // drawn at random: where it may change, and what kind of change
        boolean inside = within(dA, t[0], t[1], t[2], reach);
        boolean kind = true;
        for (String v : dA.values()) {
            String[] ab = v.split(">", 2);
            boolean was = !isAir(ab[0]), now = !isAir(ab[1]);
            switch (type) {
                case "blend" -> kind &= was && now;                       // recolours only
                case "erosion" -> kind &= !(!was && now) || ab[1].contains("water") || ab[1].contains("sand") || ab[1].contains("gravel");
                case "splatter" -> kind &= ab[1].startsWith("gold_block");
                case "noise" -> kind &= was != now;                       // raises or lowers columns, never recolours
                default -> { }
            }
        }
        boolean twinToo = !dB.isEmpty() && within(dB, t[0], t[1], t[2], reach);
        return (inside && kind && twinToo ? "PASS (random) " + dA.size() + " cells, all within " + reach + " of the click and of the right kind; the applied twin "
            + dB.size() + " likewise (" + sample(dA) + ")" : "FAIL inside " + inside + " kind " + kind + " twin " + twinToo + " " + sample(dA)) + picked;
    }

    /** The cells less flowing fluid (a level other than 0). */
    public static Map<String, String> sourcesOnly(Map<String, String> d) {
        Map<String, String> out = new TreeMap<>();
        d.forEach((k, v) -> {
            String now = v.substring(v.indexOf('>') + 1);
            // a source the cold froze is still the brush's source
            if (now.equals("ice")) v = v.substring(0, v.indexOf('>') + 1) + "water[level=0]";
            if (!now.contains("level=") || now.contains("level=0]") || now.equals("ice")) out.put(k, v);
        });
        return out;
    }

    public static String sample(Map<String, String> d) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (var e : d.entrySet()) {
            if (n++ >= 3) break;
            sb.append(n > 1 ? "; " : "").append(e.getKey()).append(' ').append(e.getValue());
        }
        return sb.toString();
    }

    // ── selecting ──

    public static String selSeen = "";

    public static void addSelectionCases(List<Case> CASES) {
        // box: pressed at (2,2), dragged to (7,5): the box runs exactly from one to the other
        CASES.add(new Case("row.select.box", C,
            () -> { terrain(C, "flat"); stage(C); },
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                pickTool("quick.tool.box");
                // held: the options' size line follows the box being dragged (it showed the size from when the tool
                // was picked)
                step(3, () -> cursorAt(floorTop(C, 2, 2)));
                step(2, () -> button(0, true));
                for (int i = 1; i <= 4; i++) {
                    final double t = i / 4.0;
                    step(2, () -> cursorAt(floorTop(C, 2, 2).add(floorTop(C, 4, 6).subtract(floorTop(C, 2, 2)).multiply(t))));
                }
                step(6, () -> {
                    String wantSize = SelectionPanelView.sizeText(EditorState.get());
                    String dockTxt = UiCases.leftDockText();
                    boolean dockHas = dockTxt.contains(wantSize);
                    boolean zOk = EditorState.get().selectionPos2 != null && EditorState.get().selectionPos2.getZ() - regionMin(C).getZ() == 6;
                    boolean ok = dockHas && zOk;
                    seen.append(" held ").append(ok);
                    if (!ok) {
                        seen.append(" [dockHas=").append(dockHas).append(" want='").append(wantSize)
                            .append("' zOk=").append(zOk).append(" dock='").append(dockTxt).append("']");
                    }
                });
                step(4, () -> button(0, false));
                drag(0, floorTop(C, 2, 2), floorTop(C, 7, 9), 4);
                step(4, () -> { });
                // let go, the cursor moved on: no second box following it
                step(3, () -> cursorAt(floorTop(C, 10, 4)));
                step(3, () -> boxHeld = EditorState.get().boxDragging);
            },
            () -> { }, MouseCases::run,
            () -> {
                String b = box(C);
                String activeAtEnd = EditorState.get().activeTool;
                EditorState.get().deactivateActiveTool();
                boolean live = seen.toString().contains(" held true");
                return ("2,1,2..7,1,9".equals(b) && !boxHeld && live ? "PASS the box ran from the press (2,2) to the release (7,9) on the floor; let go, no box followed the cursor; while held the size line showed the box being dragged"
                    : "FAIL box " + b + " still following " + boxHeld + " size line live " + live + " active=" + activeAtEnd + seen);
            }, 2));

        // the dock: all 16 tools stay visible in the pinned 4x4 grid with sub-modes in options and zero horizontal clipping
        CASES.add(new Case("row.ui.group_shows_cut_button_dead", C,
            () -> stage(C),
            () -> {
                begin();
                step(25, ToolSweepCases::openToolDock);
                clickId("quick.tool.shape");
                step(6, () -> {
                    seen.append(" pressed shape torusOption ").append(findById(Component.class, "panel.shape.type.torus") != null);
                });
                clickId("quick.tool.select");
                step(6, () -> {
                    seen.append(" then select boxOption ").append(findById(Component.class, "panel.sel.mode.box") != null)
                        .append(" gridVisible ").append(UiCases.inToolRow("quick.tool.select"));
                    int horzClip = 0;
                    for (String id : LeftToolGlobalActionsView.toolIds()) {
                        var c = findById(Component.class, id);
                        if (c == null) { horzClip++; continue; }
                        ScrollContainer<?> sc = null;
                        for (var p = c.parent(); p != null; p = p.parent()) {
                            if (p instanceof ScrollContainer<?> s) { sc = s; break; }
                        }
                        if (sc != null && (c.x() < sc.x() || c.x() + c.width() > sc.x() + sc.width())) {
                            horzClip++;
                        }
                    }
                    seen.append(" horzClip ").append(horzClip);
                });
            },
            () -> { }, MouseCases::run,
            () -> {
                String s = seen.toString();
                boolean groups = s.contains(" pressed shape torusOption true") && s.contains(" then select boxOption true gridVisible true");
                boolean noCut = s.contains(" horzClip 0");
                EditorState.get().deactivateActiveTool();
                return (groups && noCut ? "PASS the 4x4 grid and option sub-mode switchers laid out cleanly with zero horizontal clipping"
                    : "FAIL groups " + groups + " noCut " + noCut + s);
            }, 0));

        // magic: three connected gold blocks and one apart; a click on one selects exactly the three
        CASES.add(new Case("row.select.magic", C,
            () -> {
                terrain(C, "flat");
                set(C, 2, 1, 2, 3, 1, 2, "gold_block");
                set(C, 3, 1, 3, 3, 1, 3, "gold_block");
                set(C, 9, 1, 9, 9, 1, 9, "gold_block");
                stage(C);
            },
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                pickTool("quick.tool.magic");
                clickTop(C, 2, 1, 2);
                step(20, () -> { });
            },
            () -> { }, MouseCases::run,
            () -> {
                BlockPos r = regionMin(C);
                String activeAtEnd = EditorState.get().activeTool;
                boolean three = SelectionShapeStore.size() == 3 && SelectionShapeStore.contains(r.add(2, 1, 2))
                    && SelectionShapeStore.contains(r.add(3, 1, 2)) && SelectionShapeStore.contains(r.add(3, 1, 3));
                boolean apart = !SelectionShapeStore.contains(r.add(9, 1, 9));
                EditorState.get().deactivateActiveTool();
                return (three && apart ? "PASS the click on a gold block selected exactly its 3 connected gold blocks, not the one apart"
                    : "FAIL size " + SelectionShapeStore.size() + " three " + three + " apart " + apart + " active=" + activeAtEnd + seen);
            }, 5));

        // paint select: a stroke along z 6 from x 3 to x 9 selects the cells it passed over, not a far corner
        CASES.add(new Case("row.select.paint", C,
            () -> { terrain(C, "flat"); stage(C); EditorState.get().freehandRadius = 1; },
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                pickTool("quick.tool.free");
                drag(0, floorTop(C, 2, 9), floorTop(C, 9, 9), 8);
                waitMs(1500);
            },
            () -> { }, MouseCases::run,
            () -> {
                BlockPos r = regionMin(C);
                int on = 0;
                for (int x = 2; x <= 9; x++) if (SelectionShapeStore.contains(r.add(x, 1, 9))) on++;
                boolean far = !SelectionShapeStore.contains(r.add(0, 1, 0)) && !SelectionShapeStore.contains(r.add(11, 1, 2));
                EditorState.get().deactivateActiveTool();
                EditorState.get().freehandRadius = 3;
                return (on == 8 && far ? "PASS the stroke selected all 8 floor cells it passed over and no far corner"
                    : "FAIL on the stroke " + on + "/8, far corners clear " + far + " (size " + SelectionShapeStore.size() + ")" + seen);
            }, 2));

        // lasso: a loop dragged round the floor cells (2..9, 6..10) selects the floor seen inside it - not the stone
        // hidden under the floor at (5,0,8), not the floor outside the loop; a second, smaller loop round (5..6, 8)
        // with the tool on "subtract" takes those cells out again, the rest staying
        CASES.add(new Case("row.select.lasso", C,
            () -> {
                terrain(C, "flat");
                set(C, 5, 0, 8, 5, 0, 8, "stone");
                stage(C);
                EditorState.get().selToolMode = "new";
            },
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                pickTool("quick.tool.lasso");
                loop(new double[][]{{1.6, 5.6}, {9.4, 5.6}, {9.4, 10.4}, {1.6, 10.4}});
                waitMs(2500);
                step(1, () -> {
                    BlockPos r = regionMin(C);
                    lassoFirst = SelectionShapeStore.size();
                    boolean inner = true;
                    for (int x = 3; x <= 8; x++) for (int z = 7; z <= 9; z++) inner &= SelectionShapeStore.contains(r.add(x, 1, z));
                    seen.append(" first ").append(lassoFirst).append(" inner ").append(inner)
                        .append(" hidden ").append(SelectionShapeStore.contains(r.add(5, 0, 8)))
                        .append(" outside ").append(SelectionShapeStore.contains(r.add(5, 1, 3)) || SelectionShapeStore.contains(r.add(11, 1, 8)));
                    EditorState.get().selToolMode = "sub";
                });
                loop(new double[][]{{4.7, 7.7}, {6.3, 7.7}, {6.3, 8.3}, {4.7, 8.3}});
                waitMs(2500);
                step(1, () -> EditorState.get().selToolMode = "new");
            },
            () -> { }, MouseCases::run,
            () -> {
                BlockPos r = regionMin(C);
                String s = seen.toString();
                boolean first = s.contains(" inner true hidden false outside false");
                boolean taken = !SelectionShapeStore.contains(r.add(5, 1, 8)) && !SelectionShapeStore.contains(r.add(6, 1, 8));
                boolean kept = SelectionShapeStore.contains(r.add(3, 1, 8)) && SelectionShapeStore.contains(r.add(8, 1, 9));
                EditorState.get().deactivateActiveTool();
                return (first && taken && kept ? "PASS the loop selected the " + lassoFirst + " floor cells seen inside it, not the stone under the floor or the floor outside; the subtract loop took (5,8) and (6,8) out, the rest kept"
                    : "FAIL first " + first + " taken out " + taken + " rest kept " + kept + s);
            }, 3));

        // magic's options: floating over the floor, gold (2,3,2)(3,3,2), dirt (3,3,3) against it, gold (4,4,4) touching
        // the dirt only at a corner. A click on (2,3,2): same block, faces - the 2 gold; any block - and the dirt, 3;
        // faces and edges - and the corner gold, 4
        CASES.add(new Case("row.select.magic_options", C,
            () -> {
                terrain(C, "flat");
                set(C, 2, 3, 2, 3, 3, 2, "gold_block");
                set(C, 3, 3, 3, 3, 3, 3, "dirt");
                set(C, 4, 4, 4, 4, 4, 4, "gold_block");
                stage(C);
                EditorState st = EditorState.get();
                st.magicAnyBlock = false;
                st.magicEdges = false;
                st.selToolMode = "new";
            },
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                pickTool("quick.tool.magic");
                clickTop(C, 2, 3, 2);
                waitMs(1500);
                step(1, () -> {
                    seen.append(" same ").append(SelectionShapeStore.size());
                    EditorState.get().magicAnyBlock = true;
                });
                clickTop(C, 2, 3, 2);
                waitMs(1500);
                step(1, () -> {
                    seen.append(" any ").append(SelectionShapeStore.size());
                    EditorState.get().magicEdges = true;
                });
                clickTop(C, 2, 3, 2);
                waitMs(1500);
                step(1, () -> {
                    seen.append(" edges ").append(SelectionShapeStore.size());
                    EditorState st = EditorState.get();
                    st.magicAnyBlock = false;
                    st.magicEdges = false;
                });
            },
            () -> { }, MouseCases::run,
            () -> {
                String s = seen.toString();
                EditorState.get().deactivateActiveTool();
                return (s.contains(" same 2 any 3 edges 4") ? "PASS same block, faces: the 2 gold; any block: and the dirt (3); faces and edges: and the corner gold (4)"
                    : "FAIL" + s);
            }, 4));

        // the lasso's overlaps: one stroke round (1.6..9.4, 5.6..10.4) and on round (4.8..7.2, 7.8..9.2) - the middle
        // gone round twice is out, the ring round it once is in (even-odd); while drawing, the selection to come shows
        CASES.add(new Case("row.select.lasso_twice_round", C,
            () -> {
                terrain(C, "flat");
                stage(C);
                EditorState.get().selToolMode = "new";
            },
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                pickTool("quick.tool.lasso");
                // (the inner round wholly over the tops of (5,8) and (6,8): a block is in if any of it seen is)
                loop(new double[][]{{1.6, 5.6}, {9.4, 5.6}, {9.4, 10.4}, {1.6, 10.4}, {1.6, 5.6},
                    {4.8, 7.8}, {7.2, 7.8}, {7.2, 9.2}, {4.8, 9.2}, {4.8, 7.8}});
                waitMs(2500);
            },
            () -> { }, MouseCases::run,
            () -> {
                BlockPos r = regionMin(C);
                String s = seen.toString();
                boolean middleOut = !SelectionShapeStore.contains(r.add(5, 1, 8)) && !SelectionShapeStore.contains(r.add(6, 1, 8));
                boolean ringIn = SelectionShapeStore.contains(r.add(3, 1, 8)) && SelectionShapeStore.contains(r.add(8, 1, 7))
                    && SelectionShapeStore.contains(r.add(5, 1, 10));
                boolean previewed = s.contains(" preview ") && !s.contains(" preview 0");
                EditorState.get().deactivateActiveTool();
                return (middleOut && ringIn && previewed ? "PASS the middle the stroke went round twice is out, the ring round it once in; the selection showed while drawing"
                    : "FAIL middle out " + middleOut + " ring in " + ringIn + " previewed " + previewed + s);
            }, 2));

        // ruler: from (2,9) to (9,9): its ends are the blocks clicked, 7 apart
        CASES.add(new Case("row.select.ruler", C,
            () -> { terrain(C, "flat"); stage(C); },
            () -> {
                begin();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                pickTool("quick.tool.ruler");
                clickTop(C, 2, 1, 9);
                step(3, () -> cursorAt(floorTop(C, 6, 9)));
                step(6, () -> seen.append(" live ").append(UiCases.leftDockText().contains("dx 4")));
                clickTop(C, 9, 1, 9);
                step(4, () -> { });
            },
            () -> { }, MouseCases::run,
            () -> {
                EditorState st = EditorState.get();
                BlockPos r = regionMin(C);
                boolean ends = r.add(2, 1, 9).equals(st.rulerA) && r.add(9, 1, 9).equals(st.rulerB);
                String readout = st.rulerReadout();
                st.deactivateActiveTool();
                boolean live = seen.toString().contains(" live true");
                return (ends && live && readout.contains("7.0") ? "PASS the options read the length to the cursor (dx 4) after the first click; the ends are the two blocks clicked; it reads " + readout
                    : "FAIL ends " + ends + " (" + st.rulerA + " " + st.rulerB + ") readout " + readout + seen);
            }, 2));
    }

    // ── lines, shapes, placing, the world ──

    public static void addOtherCases(List<Case> CASES) {
        // line: from (2,9) to (9,9) in gold: exactly those 8 floor cells turn gold, nothing else
        CASES.add(new Case("row.line", C,
            () -> { terrain(C, "flat"); stage(C); EditorState.get().linePattern = "gold_block"; },
            () -> {
                begin();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                step(2, () -> beforeA = snap(C));
                pickTool("quick.tool.line");
                clickTop(C, 2, 1, 9);
                step(1, () -> seen.append(" start ").append(EditorState.get().lineStart == null ? "null"
                    : EditorState.get().lineStart.subtract(regionMin(C)).toShortString()));
                clickTop(C, 9, 1, 9);
                waitSettled(C, () -> beforeA);
                step(1, () -> {
                    afterA = snap(C);
                    lineChat = chatTail();
                });
            },
            () -> { }, MouseCases::run,
            () -> {
                EditorState.get().linePattern = "stone";
                EditorState.get().deactivateActiveTool();
                Map<String, String> d = diff(beforeA, afterA);
                boolean exact = d.size() == 8;
                for (int x = 2; x <= 9; x++) exact &= "stone>gold_block".equals(d.get(x + ",1,9"));
                return (exact ? "PASS the line turned exactly the 8 floor cells from (2,9) to (9,9) gold" : "FAIL " + d.size() + " changed: " + sample(d) + seen + lineChat);
            }, 3));

        // (the gradient ghost's cells, as the diff writes them, and the sphere-cut ghost's size)
        // the gradient tool: a row of the floor selected, two clicks at its ends, and the row painted in three bands
        // (t = (x - 2) / 7: gold to 0.33, iron to 0.67, diamond after); nothing outside the selection changes
        CASES.add(new Case("row.gradient", C,
            () -> {
                terrain(C, "flat");
                stage(C);
                EditorState.get().gradientStops = new ArrayList<>(List.of("gold_block", "iron_block", "diamond_block"));
                EditorState.get().gradientSphere = false;
                EditorState.get().gradientCurve = 0;
                EditorState.get().gradientCut = false;
                EditorState.get().gradientDither = false;
                EditorState.get().gradientFill = false;
            },
            () -> {
                begin();
                step(25, ToolSweepCases::openToolDock);
                step(2, () -> FormatCases.selBox(regionMin(C).add(2, 1, 9), regionMin(C).add(9, 1, 9)));
                step(10, () -> aimAtViewport());
                step(2, () -> beforeA = snap(C));
                pickTool("quick.tool.gradient");
                clickTop(C, 2, 1, 9);
                step(1, () -> seen.append(" start ").append(EditorState.get().gradientA == null ? "null"
                    : EditorState.get().gradientA.subtract(regionMin(C)).toShortString()));
                // the ghost for the end the next click picks, and a sphere cut at 3 out (only 2..5 painted)
                step(1, () -> {
                    EditorState st = EditorState.get();
                    BlockPos min = regionMin(C).add(2, 1, 9), max = regionMin(C).add(9, 1, 9), end = regionMin(C).add(9, 1, 9);
                    gradientGhost = new TreeMap<>();
                    var cells = GradientGhost.cells(st, st.gradientA, end,
                        st.gradientStops, MC.world, min, max);
                    if (cells != null) {
                        for (var e : cells.entrySet()) {
                            BlockPos rel = e.getKey().add(min).subtract(regionMin(C));
                            gradientGhost.put(rel.getX() + "," + rel.getY() + "," + rel.getZ(),
                                "stone>" + Registries.BLOCK.getId(e.getValue().getBlock()).getPath());
                        }
                    }
                    st.gradientSphere = true;
                    st.gradientCut = true;
                    var sphere = GradientGhost.cells(st, st.gradientA,
                        regionMin(C).add(5, 1, 9), st.gradientStops, MC.world, min, max);
                    gradientSphereCells = sphere == null ? -1 : sphere.size();
                    st.gradientSphere = false;
                    st.gradientCut = false;
                });
                // the cursor on the end, the ghost drawn there, a picture of it, then the click
                step(3, () -> cursorAt(new Vec3d(regionMin(C).getX() + 9.5, regionMin(C).getY() + 1.98, regionMin(C).getZ() + 9.5)));
                step(8, () -> { });
                step(1, () -> {
                    gradientGhostDrawn = GradientGhost.drawnCells();
                    HarnessUi.screenshot("editor-test-gradient-ghost.png");
                });
                // the same end as a sphere: rings of radius 7 round the start (3 great circles + 2 band edges)
                step(1, () -> EditorState.get().gradientSphere = true);
                step(8, () -> { });
                step(1, () -> {
                    gradientRings = GradientGhost.rings();
                    gradientRingRadius = GradientGhost.ringRadius();
                    HarnessUi.screenshot("editor-test-gradient-sphere.png");
                    EditorState.get().gradientSphere = false;
                });
                step(8, () -> { });
                clickTop(C, 9, 1, 9);
                waitSettled(C, () -> beforeA);
                step(1, () -> {
                    afterA = snap(C);
                    lineChat = chatTail();
                });
            },
            () -> { }, MouseCases::run,
            () -> {
                EditorState.get().gradientStops = null;
                EditorState.get().deactivateActiveTool();
                Map<String, String> d = diff(beforeA, afterA);
                String[] want = {"gold_block", "gold_block", "gold_block", "iron_block", "iron_block", "diamond_block", "diamond_block", "diamond_block"};
                boolean exact = d.size() == 8;
                for (int x = 2; x <= 9; x++) exact &= ("stone>" + want[x - 2]).equals(d.get(x + ",1,9"));
                boolean ghostMatches = new TreeMap<>(d).equals(gradientGhost);
                boolean sphereCut = gradientSphereCells == 4 && gradientGhostDrawn == 8
                    && gradientRings == 5 && Math.abs(gradientRingRadius - 7) < 1e-6;
                return (exact && ghostMatches && sphereCut
                    ? "PASS the gradient painted the 8 selected floor cells gold, gold, gold, iron, iron, diamond, diamond, diamond;"
                        + " the ghost showed exactly those (drawn on screen with the cursor on the end: 8 cells); a sphere cut 3 out shows 4 cells;"
                        + " as a sphere the end draws 3 rings of radius 7 round the start and 2 band edges"
                    : "FAIL " + d.size() + " changed: " + sample(d) + "; ghost " + (ghostMatches ? "matched" : gradientGhost)
                        + "; sphere cut cells " + gradientSphereCells + ", ghost drawn on screen with " + gradientGhostDrawn
                        + ", sphere rings " + gradientRings + " of radius " + gradientRingRadius + seen + lineChat);
            }, 3));

        // the twin-checked tools: catenary, path, the shapes, text
        twin(CASES, "row.catenary", "quick.tool.catenary",
            () -> {
                for (int idx : new int[]{C, D}) {
                    set(idx, 2, 2, 9, 2, 5, 9, "stone");
                    set(idx, 9, 2, 9, 9, 5, 9, "stone");
                }
            }, 2,
            () -> {
                clickTop(C, 2, 5, 9);
                clickTop(C, 9, 5, 9);
            },
            () -> {
                EditorState st = EditorState.get();
                String pat = st.catenaryPattern == null || st.catenaryPattern.isBlank() ? "chain" : st.catenaryPattern.trim();
                GuiEditorPackets.configureBrush("catenary", pat, st.catenaryThickness, (int) Math.round(st.catenarySlack * 100), "");
                GuiEditorPackets.applyBrush(regionMin(D).add(2, 5, 9), "");
                // the other end a moment later, as a second click comes (the server takes one apply per moment)
                CompletableFuture.delayedExecutor(400, TimeUnit.MILLISECONDS)
                    .execute(() -> MC.execute(() -> GuiEditorPackets.applyBrush(regionMin(D).add(9, 5, 9), "")));
            }, 1);

        twin(CASES, "row.path", "quick.tool.path", () -> { }, 0,
            () -> {
                clickTop(C, 2, 1, 3);
                clickTop(C, 6, 1, 9);
                clickTop(C, 10, 1, 3);
                step(3, () -> seen.append(" points ").append(EditorState.get().pathPoints.size()));
                clickButtonText("gui.panel.path.build");
            },
            () -> {
                EditorState st = EditorState.get();
                BlockPos d = regionMin(D);
                String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
                GuiEditorPackets.path(List.of(d.add(2, 2, 3), d.add(6, 2, 9), d.add(10, 2, 3)), material, st.pathThickness, st.pathTension);
            }, 1);

        for (String shape : new String[]{"sphere", "dome", "cylinder", "cone", "pyramid", "ellipsoid", "torus", "cuboid", "circle"}) {
            twin(CASES, "row.shape." + shape, "quick.shape." + shape, () -> {
                    EditorState st = EditorState.get();
                    st.shapePreviewMaterial = "gold_block";
                    st.shapePreviewRadius = 2;
                    st.shapePreviewType = shape;
                }, 0,
                () -> clickTop(C, 6, 1, 9),
                () -> {
                    EditorState st = EditorState.get();
                    GuiEditorPackets.applyShape(st.shapePreviewType, st.shapePreviewMaterial, st.shapePreviewRadius,
                        (int) Math.round(st.shapePreviewHeight), regionMin(D).add(6, 2, 9));
                }, 1);
        }

        twin(CASES, "row.text", "quick.tool.text", () -> {
                EditorState st = EditorState.get();
                st.textToolText = "BP";
                st.shapePreviewMaterial = "gold_block";
            }, 0,
            () -> clickTop(C, 2, 1, 9),
            () -> TextToolPanelView.place(regionMin(D).add(2, 1, 9)), 1);

        // feature: the default feature on the floor: its trunk stands on the clicked block, all of it above the floor
        single(CASES, "row.feature", "quick.tool.feature", () -> { }, () -> clickTop(C, 6, 1, 6), d -> {
            boolean trunk = d.getOrDefault("6,2,6", "").endsWith("_log") || d.getOrDefault("6,2,6", "").contains("log[");
            // above the floor, but for the floor layer turned to ground (a tree makes dirt of what is under its trunk,
            // some of a disc round it): nothing under the floor, nothing else in it
            boolean above = true, leaves = false;
            StringBuilder below = new StringBuilder();
            for (var e : d.entrySet()) {
                int y = xyz(e.getKey())[1];
                String now = e.getValue().substring(e.getValue().indexOf('>') + 1);
                boolean ground = now.matches("(dirt|coarse_dirt|rooted_dirt|podzol|grass_block|moss_block|mycelium)(\\[.*)?");
                if (y < 1 || (y == 1 && !ground)) {
                    above = false;
                    below.append(' ').append(e.getKey()).append(' ').append(e.getValue());
                }
                if (e.getValue().contains("leaves")) leaves = true;
            }
            return trunk && above && leaves ? "PASS a tree stands on the clicked block: its trunk at (6,2,6), leaves above, nothing under the floor, the floor only turned to ground (" + d.size() + " blocks)"
                : "FAIL trunk " + trunk + " above " + above + " leaves " + leaves + " below:" + below + " " + sample(d);
        }, 1);

        // structure: the default structure placed on the clicked block: blocks above the floor, none below it
        // (the default, an igloo, sometimes has a basement: it goes under the floor, the igloo stands on it). Its snow
        // floor is set into the clicked floor layer (y 1) - or on it (y 2), where the ground it was generated on had a
        // snow layer, which the igloo fits to - its dome over it no higher than its own height (5), round the click
        single(CASES, "row.structure", "quick.tool.structure", () -> { }, () -> clickTop(C, 6, 1, 6), d -> {
            int[] layer = new int[12];
            int far = 0;
            for (var e : d.entrySet()) {
                int[] p = xyz(e.getKey());
                if (p[1] >= 0 && p[1] < 12) layer[p[1]]++;
                if (Math.abs(p[0] - 6) > 5 || Math.abs(p[2] - 6) > 5) far++;
            }
            int floorY = layer[1] >= 30 ? 1 : layer[2] >= 30 ? 2 : -1;
            int dome = 0, tooHigh = 0;
            for (int y = floorY + 1; floorY > 0 && y < 12; y++) {
                if (y <= floorY + 4) dome += layer[y];
                else tooHigh += layer[y];
            }
            return floorY > 0 && dome > 20 && tooHigh == 0 && far == 0
                ? "PASS the igloo stands at the click: " + layer[floorY] + " floor blocks " + (floorY == 1 ? "set into" : "on")
                    + " the clicked layer, " + dome + " of its dome over them, none higher than its height, none off its footprint ("
                    + d.size() + " in the region)"
                : "FAIL floor y1 " + layer[1] + " y2 " + layer[2] + " dome " + dome + " too high " + tooHigh + " far " + far + " " + sample(d);
        }, 2);

        // nature spray (terrain: sand): only near the click, the ground turned sand
        single(CASES, "row.clent", "quick.tool.clent", () -> {
                EditorState st = EditorState.get();
                st.clentMode = "terrain";
                st.clentGround = "sand";
                st.clentRadius = 3;
            }, () -> clickTop(C, 6, 1, 9), d -> {
            boolean sand = d.values().stream().anyMatch(v -> v.endsWith(">sand"));
            boolean near = within(d, 6, 1, 9, 3 + 1.5);
            return sand && near ? "PASS the spray turned ground to sand only within its radius of the click (" + d.size() + " cells)"
                : "FAIL sand " + sand + " near " + near + " " + sample(d);
        }, 1);

        // biome: desert painted at the click; the biome there is desert afterwards
        CASES.add(new Case("row.biome", C,
            () -> {
                terrain(C, "flat");
                stage(C);
                EditorState.get().biomeToolId = "minecraft:desert";
            },
            () -> {
                begin();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                pickTool("quick.tool.biome");
                clickTop(C, 6, 1, 9);
                step(40, () -> { });
            },
            () -> { }, MouseCases::run,
            () -> {
                var biome = MC.world.getBiome(regionMin(C).add(6, 2, 9)).getKey().map(k -> k.getValue().toString()).orElse("?");
                EditorState.get().deactivateActiveTool();
                EditorState.get().biomeToolId = "minecraft:plains";
                return ("minecraft:desert".equals(biome) ? "PASS the biome at the clicked block is desert" : "FAIL the biome there is " + biome + seen);
            }, 3));
    }

    /**
     * A tool checked against its twin: {@code extraPrep} runs on both regions (its edit count {@code extraEdits} per
     * region), the mouse uses the tool on C, {@code applied} does the same on D; the changed cells must match and not
     * be empty.
     */
    public static void twin(List<Case> CASES, String name, String toolId, Runnable extraPrep, int extraEdits,
                     Runnable mouse, Runnable applied, int toolEdits) {
        CASES.add(new Case(name, C,
            () -> {
                terrain(C, "flat");
                terrain(D, "flat");
                extraPrep.run();
                stage(C);
            },
            () -> {
                begin();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                step(2, () -> {
                    beforeA = snap(C);
                    beforeB = snap(D);
                });
                pickTool(toolId);
                mouse.run();
                waitSettled(C, () -> beforeA);
                step(1, () -> lineChat = chatTail());
                step(2, applied);
                waitSettled(D, () -> beforeB);
                step(2, () -> {
                    afterA = snap(C);
                    afterB = snap(D);
                    EditorState.get().deactivateActiveTool();
                });
            },
            () -> { }, MouseCases::run,
            () -> {
                if (afterA == null) return "FAIL never ran" + seen;
                Map<String, String> dA = diff(beforeA, afterA), dB = diff(beforeB, afterB);
                if (dA.isEmpty()) return "FAIL the mouse changed nothing (applied " + dB.size() + ")" + seen + lineChat;
                String mm = mismatch(dA, dB);
                if (!mm.isEmpty()) dumpDiffs(name, dA, dB);
                return (mm.isEmpty() ? "PASS the mouse made the same " + dA.size() + " cells as the tool applied at the same place (" + sample(dA) + ")"
                    : "FAIL " + mm) + (seen.length() > 0 ? " |" + seen : "");
            }, 4 + 2 * extraEdits + 2 * toolEdits));
    }

    /** A tool checked for its own result in region C ({@code check} gets the changed cells). */
    public static void single(List<Case> CASES, String name, String toolId, Runnable extraPrep, Runnable mouse,
                       Function<Map<String, String>, String> check, int toolEdits) {
        CASES.add(new Case(name, C,
            () -> {
                terrain(C, "flat");
                extraPrep.run();
                stage(C);
            },
            () -> {
                begin();
                step(25, ToolSweepCases::openToolDock);
                step(10, () -> aimAtViewport());
                step(2, () -> beforeA = snap(C));
                pickTool(toolId);
                mouse.run();
                waitSettled(C, () -> beforeA);
                step(2, () -> {
                    afterA = snap(C);
                    lineChat = chatTail();
                    EditorState.get().deactivateActiveTool();
                });
            },
            () -> { }, MouseCases::run,
            () -> {
                if (afterA == null) return "FAIL never ran" + seen;
                Map<String, String> d = diff(beforeA, afterA);
                if (d.isEmpty()) return "FAIL the mouse changed nothing" + seen + lineChat + " region " + regionMin(C).toShortString();
                return check.apply(d) + (seen.length() > 0 ? " |" + seen : "");
            }, 2 + toolEdits));
    }
}

