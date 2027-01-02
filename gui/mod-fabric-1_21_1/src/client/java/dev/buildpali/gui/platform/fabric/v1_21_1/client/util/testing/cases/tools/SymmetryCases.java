package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.util.math.Direction;
import net.minecraft.block.Block;
import net.minecraft.block.StairsBlock;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.FlipAxis;
import dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer;
import dev.buildpali.core.platform.fabric.v1_21_1.world.SliceTurn;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SymmetryState;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiInputBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.LayoutAudit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness cases: blocks with a direction in the slices of the symmetry, its ghost against what is placed, and its number in the panel.
 */
public final class SymmetryCases {

    /**
     * Name, slices, brush or shape, distance from the middle, block, and what the named property is in the slices: the first
     * east of the middle, the next ones clockwise.
     */
    private static final Object[][] TURNS = {
        {"stairs4", 4, false, 4, "oak_stairs[facing=east,half=top]", "facing", "east south west north"},
        {"stairs8", 8, true, 4, "oak_stairs[facing=east]", "facing", "east east south south west west north north"},
        {"corner8", 8, true, 4, "oak_stairs[facing=east]", "shape", "straight outer_right straight outer_right straight outer_right straight outer_right"},
        {"corner_back8", 8, true, 4, "oak_stairs[facing=east,shape=outer_right]", "facing", "east south south west west north north east"},
        {"stairs5", 5, true, 4, "oak_stairs[facing=east]", "facing", "east east east east east"},
        {"ring_out_brush", 8, true, 1, "oak_stairs[facing=east]", "shape", "straight inner_right straight inner_right straight inner_right straight inner_right"},
        {"ring_in_brush", 8, true, 1, "oak_stairs[facing=west]", "shape", "straight outer_right straight outer_right straight outer_right straight outer_right"},
        {"sign8", 8, true, 4, "oak_sign[rotation=3]", "rotation", "3 5 7 9 11 13 15 1"},
        {"sign5", 5, true, 4, "oak_sign[rotation=0]", "rotation", "0 3 6 10 13"},
        {"log8", 8, false, 4, "oak_log[axis=x]", "axis", "x x z z x x z z"},
        {"door8", 8, true, 4, "oak_door[half=upper,facing=north]", "facing", "north north east east south south west west"},
    };

    private static final Map<BlockPos, BlockState> shown = new HashMap<>();
    private static final List<String> problems = new ArrayList<>();
    private static BlockPos wasPos1, wasPos2;

    private SymmetryCases() {}

    public static void add(List<Case> cases) {
        for (Object[] one : TURNS) {
            cases.add(new Case("tool.symmetry_turns_" + one[0], 476, () -> { }, () -> place(one), () -> compare(one), 1));
        }
        cases.add(new Case("tool.symmetry_mirror_states", 476, () -> { }, SymmetryCases::placeMirrors, SymmetryCases::compareMirrors, 1));
        cases.add(panel());
        cases.add(rings());
    }

    private static BlockPos middle() {
        return regionMin(476).add(6, 3, 6);
    }

    /** Puts the editor's symmetry on with its middle at {@code o}, as the panel does for a selection of that one block. */
    private static void symmetry(int slices, BlockPos o) {
        EditorState st = EditorState.get();
        wasPos1 = st.selectionPos1;
        wasPos2 = st.selectionPos2;
        st.selectionPos1 = st.selectionPos2 = o;
        st.symmetryRotation = slices;
        MirrorModeManager.sync();
    }

    private static void symmetryOff() {
        EditorState st = EditorState.get();
        st.symmetryRotation = 1;
        MirrorModeManager.sync();
        st.selectionPos1 = wasPos1;
        st.selectionPos2 = wasPos2;
    }

    private static void place(Object[] one) {
        shown.clear();
        place((boolean) one[2], (String) one[4], middle().add((int) one[3], 0, 0), (int) one[1], false);
    }

    private static final String BRUSH_STAIRS = "oak_stairs[facing=east,half=top]";
    private static final String SHAPE_STAIRS = "oak_stairs[facing=north,half=bottom]";

    private static void placeMirrors() {
        shown.clear();
        place(true, BRUSH_STAIRS, middle().add(1, 1, 1), 1, true);
        place(false, SHAPE_STAIRS, middle().add(3, 2, 3), 1, true);
    }

    private static String compareMirrors() {
        return onServer(sv -> {
            BlockPos r = regionMin(476);
            for (BlockPos p : BlockPos.iterate(r, r.add(REGION - 1, REGION - 1, REGION - 1))) {
                BlockState actual = sv.getOverworld().getBlockState(p);
                if (!actual.equals(shown.getOrDefault(p, Blocks.AIR.getDefaultState()))) {
                    return "FAIL ghost at " + p + " showed " + shown.get(p) + " but placed " + actual;
                }
            }
            for (int x : new int[]{1, -1}) for (int y : new int[]{1, -1}) for (int z : new int[]{1, -1}) {
                for (boolean brush : new boolean[]{true, false}) {
                    BlockPos center = middle().add(brush ? x : 3 * x, brush ? y : 2 * y, brush ? z : 3 * z);
                    String material = brush ? BRUSH_STAIRS : SHAPE_STAIRS;
                    MinecraftStateTransformer clipboard = MinecraftStateTransformer.INSTANCE;
                    if (x < 0) material = clipboard.flip(material, FlipAxis.X);
                    if (y < 0) material = clipboard.flip(material, FlipAxis.Y);
                    if (z < 0) material = clipboard.flip(material, FlipAxis.Z);
                    BlockState actual = sv.getOverworld().getBlockState(center);
                    if (!actual.equals(MinecraftStateTransformer.parse(material))) {
                        return "FAIL at " + center + " expected " + material + " but placed " + actual;
                    }
                }
            }
            return "PASS all eight brush and shape images match clipboard flips and the ghost";
        }, "FAIL no server");
    }

    private static void place(boolean brush, String block, BlockPos at, int slices, boolean mirrors) {
        EditorState st = EditorState.get();
        String toolWas = st.activeTool, typeWas = st.shapePreviewType, materialWas = st.shapePreviewMaterial;
        String brushTypeWas = st.brushType, brushBlockWas = st.brushBlock;
        int radiusWas = st.shapePreviewRadius, brushRadiusWas = st.brushRadius;
        boolean shapeWas = st.shapePreviewActive;
        st.mirrorX = st.mirrorY = st.mirrorZ = mirrors;
        symmetry(slices, middle());
        st.activeTool = brush ? "left_brush" : "shape";
        st.shapePreviewActive = !brush;
        st.brushType = st.shapePreviewType = "sphere";
        st.brushBlock = st.shapePreviewMaterial = block;
        st.brushRadius = 0;
        st.shapePreviewRadius = 1;
        GhostPreviewRenderer.invalidateCache();
        shown.putAll(GhostBlockRenderer.shown(st, GhostPreviewRenderer.copies(at)));   // what the ghost draws
        if (brush) {
            GuiEditorPackets.configureBrush("sphere", block, 0, 1, "");
            GuiEditorPackets.strokeBegin();
            GuiEditorPackets.applyBrush(at, "");
            GuiEditorPackets.strokeEnd();
        } else {
            GuiEditorPackets.applyShape("sphere", block, 1, 1, at);
        }
        st.mirrorX = st.mirrorY = st.mirrorZ = false;
        symmetryOff();
        st.activeTool = toolWas;
        st.shapePreviewActive = shapeWas;
        st.shapePreviewType = typeWas;
        st.shapePreviewMaterial = materialWas;
        st.brushType = brushTypeWas;
        st.brushBlock = brushBlockWas;
        st.brushRadius = brushRadiusWas;
        st.shapePreviewRadius = radiusWas;
        GhostPreviewRenderer.invalidateCache();
    }

    private static String compare(Object[] one) {
        return onServer(sv -> {
            BlockPos r = regionMin(476), o = middle();
            StringBuilder wrong = new StringBuilder();
            int placed = 0;
            for (BlockPos p : BlockPos.iterate(r, r.add(REGION - 1, REGION - 1, REGION - 1))) {
                BlockState is = sv.getOverworld().getBlockState(p), ghost = shown.getOrDefault(p, Blocks.AIR.getDefaultState());
                if (!is.isAir()) placed++;
                if (!is.equals(ghost) && wrong.length() < 400) wrong.append(" shown ").append(ghost).append(" but is ").append(is).append(';');
            }
            String[] want = ((String) one[6]).split(" ");
            for (int i = 0; i < want.length; i++) {
                double angle = 2 * Math.PI * i / want.length;
                int r1 = (int) one[3];
                BlockState is = sv.getOverworld().getBlockState(o.add((int) Math.round(r1 * Math.cos(angle)), 0, (int) Math.round(r1 * Math.sin(angle))));
                value(is, (String) one[5], want[i], wrong);
            }
            return wrong.isEmpty() && placed == shown.size() ? "PASS " + placed + " blocks of " + one[4] + " in " + one[1] + " slices, as the ghost showed them"
                : "FAIL " + placed + " blocks, " + shown.size() + " shown:" + wrong;
        }, "FAIL no server");
    }

    private static void value(BlockState is, String name, String want, StringBuilder wrong) {
        Property<?> property = is.getBlock().getStateManager().getProperty(name);
        String value = property == null ? "none" : is.get(property).toString();
        if (!value.equals(want)) wrong.append(' ').append(name).append(" is ").append(value).append(", not ").append(want).append(';');
    }

    private static String slices() {
        return MC.currentScreen instanceof EditorUiSurface scr ? scr.controlText("tool.slices") : "";
    }

    /** The number of slices by real clicks on its +: what the server gets, where the middle is, and pictures for a person. */
    private static Case panel() {
        return new Case("tool.symmetry_panel", 476,
            () -> { },
            () -> {
                MouseCases.begin();
                problems.clear();
                EditorState st = EditorState.get();
                BlockPos o = middle();
                int widthWas = ((EditorUiSurface) MC.currentScreen).leftDockWidth();
                MouseCases.step(4, () -> {
                    wasPos1 = st.selectionPos1;
                    wasPos2 = st.selectionPos2;
                    st.selectionPos1 = o.add(-2, 0, -2);
                    st.selectionPos2 = o.add(2, 0, 2);
                    st.activateShapeTool("sphere", "oak_stairs", 1, 1);
                    st.alwaysShowAllOptions = true;
                });
                scrolledToSlices();
                for (int press = 0; press < 5; press++) {
                    MouseCases.step(3, () -> {
                        String[] at = slices().split(" ");
                        if (at.length != 3) {
                            problems.add("no number of slices to press: " + slices());
                            return;
                        }
                        double s = (double) MC.getWindow().getFramebufferWidth() / imgui.ImGui.getIO().getDisplaySizeX();
                        SelectionCases.moveCursor(Double.parseDouble(at[1]) * s, Double.parseDouble(at[2]) * s);
                    });
                    MouseCases.step(3, () -> MouseCases.button(0, true));
                    MouseCases.step(3, () -> MouseCases.button(0, false));
                }
                MouseCases.step(10, () -> {
                    SymmetryState.Mirror on = onServer(sv -> SymmetryState.get(MC.player.getUuid()), null);
                    if (on == null || on.rot() != 6 || on.origin().getX() != o.getX() || on.origin().getZ() != o.getZ()) {
                        problems.add("the server has " + on + ", not six slices about " + o);
                    }
                });
                String languageWas = MC.getLanguageManager().getLanguage();
                for (String language : new String[]{"en_us", "ko_kr"}) {
                    for (int width : new int[]{130, widthWas}) {
                        MouseCases.step(4, () -> {
                            LayoutAudit.setLanguage(MC, language);
                            ((EditorUiSurface) MC.currentScreen).setLeftDockWidth(width);
                        });
                        scrolledToSlices();
                        MouseCases.step(20, () -> screenshot("editor-test-slices-" + language + "-" + width + ".png"));
                    }
                }
                MouseCases.step(4, () -> {
                    LayoutAudit.setLanguage(MC, languageWas);
                    st.alwaysShowAllOptions = false;
                    st.deactivateActiveTool();
                    symmetryOff();
                });
                MouseCases.step(10, () -> {
                    if (onServer(sv -> SymmetryState.get(MC.player.getUuid()) != null, true)) problems.add("one slice did not turn it off");
                });
            },
            () -> { },
            MouseCases::run,
            () -> problems.isEmpty() ? "PASS five clicks on + gave the server six slices about the middle of the selection, one slice turned it off"
                : "FAIL " + problems, 0);
    }

    /** Turns the wheel over the tool options until the number of slices is well inside the window, which may be low. */
    private static void scrolledToSlices() {
        for (int turn = 0; turn < 12; turn++) {
            MouseCases.step(2, () -> {
                String[] at = slices().split(" ");
                if (at.length != 3) return;   // not drawn yet
                float x = Float.parseFloat(at[1]), y = Float.parseFloat(at[2]), high = imgui.ImGui.getIO().getDisplaySizeY();
                double s = (double) MC.getWindow().getFramebufferWidth() / imgui.ImGui.getIO().getDisplaySizeX();
                SelectionCases.moveCursor((x - 40) * s, high * 0.75 * s);
                if (y > high * 0.85) ImGuiInputBridge.onMouseScroll(0, -1);
            });
        }
    }

    /** Stairs of one ring as the brush leaves them, then after the game's update of every block beside them. */
    private static String updated(int radius, int arc, String facing) {
        return onServer(sv -> {
            var world = sv.getOverworld();
            BlockPos o = middle();
            Map<BlockPos, BlockState> ring = new HashMap<>();
            Set<BlockPos> made = new HashSet<>();
            BlockState stairs = Blocks.OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,
                Direction.byName(facing));
            for (int i = -arc; i <= arc; i++) {   // the line of stairs a person draws in the slice to the east
                for (SymmetryState.Center c : SymmetryState.centers(new SymmetryState.Mirror(false, false, false, 8, BlockPos3i.of(0, 0, 0)),
                    BlockPos3i.of(radius, 0, i))) {
                    BlockPos p = o.add(c.pos().getX(), 0, c.pos().getZ());
                    BlockState s = c.turn().turn(stairs);
                    ring.put(p, s);
                    if (c.turn().diagonal()) made.add(p);
                    else made.remove(p);
                }
            }
            BlockState air = Blocks.AIR.getDefaultState();
            Map<BlockPos, BlockState> placed = new HashMap<>(ring);
            for (BlockPos p : made) placed.put(p, SliceTurn.beside(ring.get(p), p, q -> ring.getOrDefault(q, air)));
            placed.forEach((p, s) -> world.setBlockState(p, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
            int changed = 0, straightened = 0;
            for (BlockPos p : placed.keySet()) {
                BlockState now = world.getBlockState(p);
                for (var side : Direction.values()) {
                    now = now.getStateForNeighborUpdate(side, world.getBlockState(p.offset(side)), world, p, p.offset(side));
                }
                if (now.equals(placed.get(p))) continue;
                changed++;
                if (made.contains(p) && now.get(StairsBlock.SHAPE).asString().equals("straight")) straightened++;
            }
            placed.keySet().forEach(p -> world.setBlockState(p, air, Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
            return " r" + radius + (arc > 0 ? " line of " + (2 * arc + 1) : "") + " " + (facing.equals("east") ? "out" : "in") + ": "
                + placed.size() + " stairs, " + made.size() + " corners, " + straightened + " go straight, " + (changed - straightened) + " others change;";
        }, " no server;");
    }

    /**
     * Rings of eight stairs for a person to look at, high side out in one picture and in in the other: on green as the slices
     * make them, on white with the corners left straight. And how many corners the game takes back at a neighbour's update.
     */
    private static Case rings() {
        return new Case("tool.symmetry_rings", 476,
            () -> { },
            () -> {
                MouseCases.begin();
                problems.clear();
                StringBuilder counts = new StringBuilder();
                for (String facing : new String[]{"east", "west"}) {
                    for (int[] ra : new int[][]{{1, 0}, {2, 0}, {3, 0}, {4, 0}, {2, 1}, {3, 1}, {4, 1}, {4, 2}, {5, 2}}) counts.append(updated(ra[0], ra[1], facing));
                }
                ringCounts = counts.toString();
                for (int side = 0; side < 2; side++) {
                    String high = side == 0 ? "out" : "in";
                    Direction facing = side == 0 ? Direction.EAST : Direction.WEST;
                    MouseCases.step(4, () -> onServer(sv -> {
                        layRing(sv.getOverworld(), middle().add(-2, 0, 0), facing, true);
                        layRing(sv.getOverworld(), middle().add(2, 0, 0), facing, false);
                        BlockPos o = middle();
                        sv.getPlayerManager().getPlayer(MC.player.getUuid()).networkHandler.requestTeleport(o.getX() + 0.5, o.getY() + 2.6, o.getZ() + 4.2, 180f, 48f);
                        return null;
                    }, null));
                    MouseCases.step(30, () -> screenshot("editor-test-slices-ring-" + high + ".png"));
                }
                MouseCases.step(10, () -> onServer(sv -> {
                    for (BlockPos p : BlockPos.iterate(middle().add(-4, -1, -2), middle().add(4, 0, 2))) sv.getOverworld().setBlockState(p, Blocks.AIR.getDefaultState(), QUIET);
                    return null;
                }, null));
            },
            () -> { },
            MouseCases::run,
            () -> ringCounts.contains("r1 out: 8 stairs, 4 corners, 0 go straight, 0 others change;")
                && ringCounts.contains("r1 in: 8 stairs, 4 corners, 0 go straight, 0 others change;") ? "PASS" + ringCounts : "FAIL" + ringCounts, 0);
    }

    private static final int QUIET = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    /** Eight stairs about {@code o}: as the slices make them (on green), or with those between the quarter turns left straight (on white). */
    private static void layRing(net.minecraft.server.world.ServerWorld world, BlockPos o, Direction facing, boolean turned) {
        BlockState stairs = Blocks.OAK_STAIRS.getDefaultState().with(StairsBlock.FACING, facing), air = Blocks.AIR.getDefaultState();
        Map<BlockPos, BlockState> ring = new HashMap<>();
        for (int i = 0; i < 8; i++) {
            SliceTurn turn = SliceTurn.of(i, 8);
            BlockPos p = o.add((int) Math.round(Math.cos(i * Math.PI / 4)), 0, (int) Math.round(Math.sin(i * Math.PI / 4)));
            ring.put(p, turned || !turn.diagonal() ? turn.turn(stairs) : stairs);
        }
        Map<BlockPos, BlockState> before = new HashMap<>(ring);
        if (turned) ring.replaceAll((p, s) -> SliceTurn.isCorner(s) ? SliceTurn.beside(s, p, q -> before.getOrDefault(q, air)) : s);
        for (BlockPos p : BlockPos.iterate(o.add(-2, -1, -2), o.add(2, -1, 2))) world.setBlockState(p, (turned ? Blocks.LIME_CONCRETE : Blocks.WHITE_CONCRETE).getDefaultState(), QUIET);
        ring.forEach((p, s) -> world.setBlockState(p, s, QUIET));
    }

    private static String ringCounts = "";
}
