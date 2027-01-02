package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EntityHistory;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoPreview;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.GizmoLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.SliderRest;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoMath;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.EditorKeyActions;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.AliasArgCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.PermissionCases;
import net.fabricmc.fabric.api.util.TriState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.BlockAttachedEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtDouble;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness cases: entities copied, turned, pasted, removed and undone along with the blocks.
 *
 * <p>Parts:
 * <ul>
 *   <li>entities that follow copy, paste, removal and undo</li>
 *   <li>the entity workspace, its options and the gizmo, one entity and several, by real clicks and drags</li>
 *   <li>the inspector that follows the pick</li>
 *   <li>helpers that read the server's entities and the screen's pixels</li>
 * </ul>
 */
public final class EntityCases {

    private EntityCases() {}

    private static final List<String> problems = new ArrayList<>();
    private static final List<UUID> ids = new ArrayList<>();
    private static UUID display;
    private static Set<BlockPos> clicked = Set.of();
    private static Difficulty difficultyWas;

    private static EditorUiSurface screen() { return (EditorUiSurface) MC.currentScreen; }

    public static void add(List<Case> cases) {
        // An armor stand, a block display, an item frame and a two-wide painting copied with the wall behind them.
        // Expected places are worked out by hand from the box (4 wide, 3 long): a quarter turn takes (x, z) to
        // (3 - z, x), a flip across x takes x to 4 - x.
        cases.add(new Case("entities.clipboard_follows_blocks", 393,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(393);
                clearEntities(393);
                MouseCases.step(2, () -> {
                    block(r.add(1, 1, 1), "gold_block");
                    block(r.add(3, 1, 1), "stone");
                    block(r.add(3, 2, 1), "stone");
                    block(r.add(4, 2, 1), "stone");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    spawn("armor_stand", r, 2.5, 1, 3.5, "{NoGravity:1b,ShowArms:1b,Rotation:[30f,0f],Pose:{Head:[-30f,0f,0f]},CustomName:'\"copied\"'}");
                    spawn("block_display", r, 1.5, 2, 2.5, "{block_state:{Name:\"minecraft:diamond_block\"}}");
                    spawn("item_frame", r, 3.5, 1.5, 2.03125, "{Facing:3b,Item:{id:\"minecraft:apple\",count:1}," + tile(r.add(3, 1, 2)) + "}");
                    spawn("painting", r, 4, 2.5, 2.03125, "{facing:0b,variant:\"minecraft:pool\"," + tile(r.add(3, 2, 2)) + "}");
                    select(r.add(1, 1, 1), r.add(4, 3, 3));
                    if (near(r, 0, 5).size() != 4) problems.add("setup: " + near(r, 0, 5));
                    AliasArgCases.run("/bp clipboard copy entities=true");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    AliasArgCases.run("/bp clipboard rotate 90");
                    AliasArgCases.run("/bp clipboard paste at=" + at(r.add(6, 1, 1)));
                });
                MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    expect("turned", r, "armor_stand", 6.5, 1, 2.5, "Rotation", "[120.0f,0.0f]");
                    expect("turned", r, "armor_stand", 6.5, 1, 2.5, "Pose", "{Head:[-30.0f,0.0f,0.0f]}");
                    expect("turned", r, "block_display", 7.5, 2, 1.5, "block_state", "{Name:\"minecraft:diamond_block\"}");
                    expect("turned", r, "block_display", 7.5, 2, 1.5, "Rotation", "[90.0f,0.0f]");
                    expect("turned", r, "item_frame", 7.96875, 1.5, 3.5, "Facing", "4b");
                    expect("turned", r, "painting", 7.96875, 2.5, 4, "facing", "1b");
                    if (!serverHas(r.add(8, 1, 1), "minecraft:gold_block")) problems.add("turned: no gold");
                    AliasArgCases.run("/bp history undo");
                });
                // the first undo loads its code: not a job yet when the job count is read
                MouseCases.stepUntil(4, 60, () -> bpJobs() == 0 && near(r, 6, 12).isEmpty());
                MouseCases.step(2, () -> {
                    if (!near(r, 6, 12).isEmpty()) problems.add("one undo left " + near(r, 6, 12));
                    if (serverHas(r.add(8, 1, 1), "minecraft:gold_block")) problems.add("one undo left the gold");
                    AliasArgCases.run("/bp history redo");
                });
                MouseCases.stepUntil(4, 60, () -> bpJobs() == 0 && near(r, 6, 12).size() == 4);
                MouseCases.step(2, () -> {
                    if (near(r, 6, 12).size() != 4) problems.add("redo gave " + near(r, 6, 12));
                    AliasArgCases.run("/bp history undo");
                });
                MouseCases.stepUntil(4, 60, () -> bpJobs() == 0 && near(r, 6, 12).isEmpty());
                MouseCases.step(2, () -> {
                    // "decor": the four decorations go along, a cart stays out
                    spawn("minecart", r, 2.5, 3, 1.5, "{NoGravity:1b}");
                    EditorState.get().setEntityMode("decor");
                    EditorKeyActions.run("copy");
                    EditorState.get().setEntityMode("off");
                });
                MouseCases.stepUntil(6, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    int kept = onServer(server -> ClipboardEngine.entitiesOf(BuildPaliCoreFabricMod.getPlayerClipboard(MC.player.getUuidAsString())).size(), -1);
                    if (kept != 4) problems.add("a decor copy holds " + kept + " entities, not the 4 decorations");
                    onServer(server -> {
                        entities(server, 393).stream().filter(e -> name(e).contains("minecart")).forEach(Entity::discard);
                        return true;
                    }, false);
                    // the copy key follows the left dock's choice
                    EditorState.get().setEntityMode("all");
                    EditorKeyActions.run("copy");
                    EditorState.get().setEntityMode("off");
                    if (!"/bp clipboard copy entities=all".equals(GuiEditorPackets.lastExecutedCommand())) {
                        problems.add("the copy key shows " + GuiEditorPackets.lastExecutedCommand());
                    }
                });
                MouseCases.stepUntil(6, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    AliasArgCases.run("/bp clipboard flip x");
                    AliasArgCases.run("/bp clipboard paste at=" + at(r.add(6, 1, 1)));
                });
                MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    expect("flipped", r, "armor_stand", 8.5, 1, 3.5, "Rotation", "[-30.0f,0.0f]");
                    expect("flipped", r, "block_display", 9.5, 2, 2.5, "Rotation", "[0.0f,0.0f]");
                    expect("flipped", r, "item_frame", 7.5, 1.5, 2.03125, "Facing", "3b");
                    expect("flipped", r, "painting", 7, 2.5, 2.03125, "facing", "0b");
                    AliasArgCases.run("/bp history undo");
                });
                MouseCases.stepUntil(4, 60, () -> bpJobs() == 0 && near(r, 6, 12).isEmpty());
                // a copy without entities must not bring back the ones an earlier copy took
                MouseCases.step(2, () -> AliasArgCases.run("/bp clipboard copy"));
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> AliasArgCases.run("/bp clipboard paste at=" + at(r.add(6, 1, 1))));
                MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    List<String> left = regionList(393);
                    if (left.size() != 4) problems.add("a plain copy pasted entities: " + left);
                    clearEntities(393);
                    AliasArgCases.run("/fill " + at(r.add(1, 1, 1)).replace(',', ' ') + " " + at(r.add(11, 4, 4)).replace(',', ' ') + " air");
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("a copy with entities keeps their data, turns and flips with the blocks, lands at at=, and one undo"
                + " takes it all back; a plain copy brings no old entities"), 0));

        // The gizmo's ring and face plates on a block display: the turn and size are kept, and the model stays centred.
        cases.add(new Case("entities.display_gizmo_transform", 394,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(394);
                clearEntities(394);
                GuiEditorPackets.displaySpawn(r.add(5, 2, 5), "block", "gold_block", 1.0f, 0);
                MouseCases.stepUntil(2, 60, () -> !regionList(394).isEmpty());
                MouseCases.step(4, () -> {
                    display = onServer(sv -> entities(sv, 394).get(0).getUuid(), null);
                    GuiEditorPackets.entityTransform(display, EntityGizmoMath.formatRotateDeltaSpec(1, 45));
                });
                MouseCases.step(4, () -> GuiEditorPackets.entityTransform(display, EntityGizmoMath.formatUniformScaleSpec(2)));
                MouseCases.step(4, () -> {
                    expectModel("turned 45 and doubled", 45, 2);
                    GuiEditorPackets.displayEdit(display, "diamond_block", 2.0f, 0);
                });
                MouseCases.step(4, () -> {
                    expectModel("after new content at the same size", 45, 2);
                    // the window's boxes: whole values, the same as the gizmo left
                    GuiEditorPackets.entityTransform(display, EntityGizmoMath.formatTurnSpec(new float[]{0, 45, 0})
                        + ";" + EntityGizmoMath.formatSizeSpec(new float[]{2, 2, 2}));
                });
                MouseCases.step(4, () -> {
                    expectModel("the same turn and size typed", 45, 2);
                    GuiEditorPackets.op("undo");
                });
                MouseCases.step(4, () -> GuiEditorPackets.op("undo"));
                MouseCases.step(4, () -> GuiEditorPackets.op("undo"));
                MouseCases.step(4, () -> {
                    expectModel("one undo of the size", 45, 1);
                    GuiEditorPackets.op("undo");
                });
                MouseCases.step(4, () -> {
                    expectModel("one undo of the turn", 0, 1);
                    clearEntities(394);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("a display keeps the gizmo's turn and size about its centre, a content change keeps them, and each"
                + " step undoes"), 0));

        // The left dock's entity workspace by real clicks: the block tool goes down, a click places the chosen kind and
        // the right dock shows it; Escape stops placing, then lets go, then returns to the block tools.
        cases.add(new Case("entities.workspace_places_and_picks", 398,
            () -> MouseCases.scene(398, MouseCases.STAND),
            () -> {
                begin();
                BlockPos r = regionMin(398);
                EditorState st = EditorState.get();
                MouseCases.step(20, () -> {
                    clearEntities(398);
                    SelectionCommandHelper.sendClearSelectionCommand();
                    st.activeTool = "shape";
                    screen().openScreen("workspace.entities");
                    st.displayKind = "text";
                    st.displayContent = "gold_block";
                    st.displayScaleTenths = 10;
                    screen().invokeAction("entity.kind.block");
                });
                MouseCases.step(10, MouseCases::aimAtViewport);
                MouseCases.step(4, () -> {
                    if (!st.activeTool.isBlank()) problems.add("still holding " + st.activeTool);
                    if (!screen().isControlVisible("workspace.entities")) problems.add("the left dock shows no entities");
                });
                MouseCases.click(0, MouseCases.floorTop(398, 4, 5));
                MouseCases.stepUntil(4, 60, () -> !screen().controlText("entity.selected").isEmpty());
                MouseCases.step(4, () -> {
                    List<String> there = regionList(398);
                    if (there.size() != 1) problems.add("one click placed " + there);
                    String id = onServer(sv -> {
                        List<Entity> all = entities(sv, 398);
                        return all.isEmpty() ? "" : all.get(0).getUuidAsString() + " " + all.get(0).getBlockPos().toShortString();
                    }, "");
                    String want = screen().controlText("entity.selected") + " " + r.add(4, 2, 5).toShortString();
                    if (!id.equals(want)) problems.add("placed " + id + ", the right dock has " + want);
                    if (!"gold_block".equals(screen().controlText("entity.content"))) problems.add("content " + screen().controlText("entity.content"));
                    screen().dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0);
                });
                MouseCases.step(4, () -> {
                    if (st.entityPlacing || !st.entityWorkspace || !EntityGizmoController.hasSelection()) problems.add("the first Escape");
                    screen().dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0);
                });
                MouseCases.click(0, MouseCases.floorTop(398, 9, 9));
                MouseCases.step(10, () -> {
                    if (EntityGizmoController.hasSelection()) problems.add("the second Escape left it picked");
                    if (regionList(398).size() != 1) problems.add("a click after placing ended placed one");
                });
                MouseCases.step(4, () -> MouseCases.cursorAt(MouseCases.floorTop(398, 4, 5).add(0, 0.5, 0)));
                MouseCases.step(4, () -> {
                    if (EntityGizmoController.getHoveredEntity() == null) problems.add("nothing marked under the cursor");
                });
                MouseCases.click(0, MouseCases.floorTop(398, 4, 5).add(0, 0.5, 0));
                MouseCases.step(6, () -> {
                    if (!EntityGizmoController.hasSelection()) problems.add("a click on it did not pick it");
                    st.activeTool = "shape";
                });
                MouseCases.step(6, () -> {
                    if (st.entityWorkspace) problems.add("a block tool left the entity workspace open");
                    st.deactivateActiveTool();
                    EntityGizmoController.clear();
                    screen().openScreen("workspace.entities");
                });
                MouseCases.step(4, () -> screen().dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0));
                MouseCases.step(4, () -> {
                    if (st.entityWorkspace) problems.add("the last Escape stayed in the entity workspace");
                    clearEntities(398);
                });
            },
            () -> EditorState.get().setEntityWorkspace(false),
            MouseCases::run,
            () -> result("a click in the entity workspace places the chosen kind and picks it, clicks pick, Escape goes back a step"
                + " at a time, and a block tool leaves it"), 1));

        // A text display's look: placed with its alignment, changed from the panel's options, read back and undone.
        cases.add(new Case("entities.text_display_look", 399,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(399);
                clearEntities(399);
                GuiEditorPackets.displaySpawn(r.add(5, 2, 5), "text", "first line\nsecond", 1.0f, 0, "align=left");
                MouseCases.stepUntil(2, 60, () -> !regionList(399).isEmpty());
                MouseCases.step(6, () -> {
                    display = onServer(sv -> entities(sv, 399).get(0).getUuid(), null);
                    expectLook("placed", "left", "text", "\\n");
                    EntityGizmoController.pick(display, false);
                    screen().openScreen("ENTITY_MANAGER");
                });
                MouseCases.stepUntil(4, 30, () -> "left".equals(screen().controlText("entity.align")));
                MouseCases.step(2, () -> {
                    if (!"left".equals(screen().controlText("entity.align"))) problems.add("the panel shows " + screen().controlText("entity.align"));
                    if (!"first line\nsecond".equals(screen().controlText("entity.content"))) problems.add("content " + screen().controlText("entity.content"));
                    GuiEditorPackets.displayEditAdvanced(display, "text", "align=right;background=80ff0000;bright_b=15;bright_s=15");
                });
                MouseCases.step(6, () -> {
                    expectLook("changed", "right", "background", "-2130771968");
                    expectLook("changed", "right", "brightness", "15");
                    if (!"right".equals(screen().controlText("entity.align"))) problems.add("after the change the panel shows " + screen().controlText("entity.align"));
                    GuiEditorPackets.displayEditAdvanced(display, "text", "background=standard");
                });
                MouseCases.step(6, () -> {
                    expectLook("back to the game's background", "right", "default_background", "1b");
                    GuiEditorPackets.op("undo");
                });
                MouseCases.step(6, () -> GuiEditorPackets.op("undo"));
                MouseCases.stepUntil(2, 60, () -> dataWith(399, "alignment:\"left\"") == 1);   // the first undo of a session is slow
                MouseCases.step(2, () -> {
                    expectLook("undone", "left", "default_background", "0b");
                    EntityGizmoController.clear();
                    clearEntities(399);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("a text display takes several lines, alignment, background and brightness, the panel shows them, and undo"
                + " puts them back"), 0));

        // The same edits typed: places worked out by hand from the commands, one undo each.
        cases.add(new Case("entities.commands", 405,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(405);
                clearEntities(405);
                String near = "@e[x=" + (r.getX() + 6) + ",y=" + (r.getY() + 2) + ",z=" + (r.getZ() + 5) + ",distance=..8";
                String blocks = near + ",type=block_display]", stand = near + ",type=armor_stand]";
                AliasArgCases.run("/bp entity place block oak_stairs[facing=east] scale=0.5 at=" + at(r.add(4, 2, 5)));
                AliasArgCases.run("/bp entity place block stone at=" + at(r.add(8, 2, 5)));
                MouseCases.stepUntil(2, 60, () -> places(405).size() == 2);
                MouseCases.step(4, () -> {
                    before = places(405);
                    if (before.size() != 2) problems.add("placed " + before);
                    if (dataWith(405, "facing:\"east\"") != 1) problems.add("the block's state is not in the display");
                    AliasArgCases.run("/bp entity rotate " + blocks + " 90");
                });
                MouseCases.step(8, () -> {
                    List<Vec3d> now = places(405);
                    if (now.size() != 2 || Math.abs(now.get(0).x - now.get(1).x) > 0.01 || Math.abs(Math.abs(now.get(0).z - now.get(1).z) - 4) > 0.01
                        || middle(now).distanceTo(middle(before)) > 0.01) problems.add("rotated " + before + " to " + now);
                    AliasArgCases.run("/bp history undo");
                    // typed while the undo may still wait: it must move what the undo leaves, and must not be what is undone
                    AliasArgCases.run("/bp entity move " + blocks + " 0 0.25 0");
                });
                MouseCases.stepUntil(2, 60, () -> places(405).equals(raised(before)));
                MouseCases.step(2, () -> {
                    if (!places(405).equals(raised(before))) problems.add("undoing the rotation, then moving up gave " + places(405));
                    AliasArgCases.run("/bp entity clone " + blocks + " 0 2 0");
                });
                MouseCases.step(8, () -> {
                    if (places(405).size() != 4) problems.add("cloned to " + places(405).size());
                    AliasArgCases.run("/bp entity set block " + blocks + " gold_block");
                });
                MouseCases.step(8, () -> {
                    if (dataWith(405, "minecraft:gold_block") != 4) problems.add("gold in " + dataWith(405, "minecraft:gold_block"));
                    if (dataWith(405, "scale:[0.5f,0.5f,0.5f]") != 2) problems.add("the new block changed the size");
                    AliasArgCases.run("/bp entity delete " + blocks);
                });
                MouseCases.step(8, () -> {
                    if (!places(405).isEmpty()) problems.add("deleting left " + places(405).size());
                    // the same seed at the same place draws the same size, so both have one of the four
                    for (int i = 0; i < 2; i++) {
                        AliasArgCases.run("/bp entity place block stone scale=pick(0.5,0.75,1.5,2) seed=7 at=" + at(r.add(6, 2, 5)));
                    }
                });
                MouseCases.step(8, () -> {
                    int same = 0;
                    for (String size : List.of("0.5f", "0.75f", "1.5f", "2.0f")) {
                        if (dataWith(405, "scale:[" + size + "," + size + "," + size + "]") == 2) same++;
                    }
                    if (same != 1) problems.add("one seed gave two sizes for scale=pick(...)");
                    clearEntities(405);
                    AliasArgCases.run("/bp entity place armorstand arms=true gravity=false head=0,30,0 at=" + at(r.add(6, 2, 5)));
                });
                MouseCases.step(8, () -> AliasArgCases.run("/bp entity edit " + stand + " left_arm=10,0,0 brightness=99"));
                MouseCases.step(8, () -> {
                    if (dataWith(405, "LeftArm:[10.0f") != 0) problems.add("an edit with a wrong value was made");
                    AliasArgCases.run("/bp entity edit " + stand + " left_arm=10,0,0");
                });
                MouseCases.step(8, () -> {
                    for (String part : List.of("ShowArms:1b", "Head:[0.0f,30.0f,0.0f]", "LeftArm:[10.0f,0.0f,0.0f]")) {
                        if (dataWith(405, part) != 1) problems.add("the stand lacks " + part);
                    }
                    AliasArgCases.run("/bp entity place text \"first line\" \"second\" alignment=left at=" + at(r.add(3, 2, 5)));
                });
                MouseCases.step(8, () -> {
                    if (dataWith(405, "first line\\\\nsecond") != 1) problems.add("the text's two lines are not there");
                    clearEntities(405);
                    GuiEditorPackets.entitySummon("minecraft:armor_stand", r.add(6, 2, 5), "{NoGravity:1b}");
                });
                MouseCases.step(8, () -> {
                    if (places(405).size() != 1) problems.add("the editor's stand: " + places(405));
                    GuiEditorPackets.op("undo");
                });
                MouseCases.step(8, () -> {
                    if (!places(405).isEmpty()) problems.add("undo left the editor's stand");
                    clearEntities(405);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("typed entity commands place, rotate, move, clone, set, edit and delete, one undo each"), 0));

        // Several entities picked: they turn about their middle, move, double and go together, one undo each.
        cases.add(new Case("entities.several_together", 401,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(401);
                clearEntities(401);
                GuiEditorPackets.displaySpawn(r.add(4, 2, 5), "block", "gold_block", 1.0f, 0);
                GuiEditorPackets.displaySpawn(r.add(8, 2, 5), "block", "stone", 1.0f, 0);
                MouseCases.stepUntil(2, 60, () -> onServer(sv -> entities(sv, 401).size(), 0) == 2);
                MouseCases.step(8, () -> {
                    before = places(401);
                    for (UUID id : onServer(sv -> entities(sv, 401).stream().map(Entity::getUuid).toList(), List.<UUID>of())) {
                        EntityGizmoController.pick(id, true);
                    }
                    if (EntityGizmoController.getSelected().size() != 2) problems.add("picked " + EntityGizmoController.getSelected().size());
                    EntityGizmoController.rotateSelected(90);
                    shownAt = EntityGizmoController.getSelected().stream().map(e -> EntityGizmoPreview.target(e.getUuid())).toList();
                });
                MouseCases.step(8, () -> {
                    List<Vec3d> now = places(401);
                    // 4 apart along x before, along z after, about the same middle
                    if (now.size() != 2 || Math.abs(now.get(0).x - now.get(1).x) > 0.01 || Math.abs(Math.abs(now.get(0).z - now.get(1).z) - 4) > 0.01
                        || middle(now).distanceTo(middle(before)) > 0.01) problems.add("turned " + before + " to " + now);
                    for (Vec3d at : shownAt) {
                        if (now.stream().noneMatch(p -> p.distanceTo(at) < 0.01)) problems.add("shown at " + at + ", the server put them at " + now);
                    }
                    if (EntityGizmoController.getSelected().stream().anyMatch(e -> EntityGizmoPreview.target(e.getUuid()) != null)) problems.add("the preview stayed");
                    GuiEditorPackets.op("undo");
                });
                MouseCases.step(8, () -> {
                    if (!places(401).equals(before)) problems.add("one undo left " + places(401));
                    EntityGizmoController.duplicateSelected();
                });
                MouseCases.step(8, () -> {
                    if (places(401).size() != 4) problems.add("doubled to " + places(401).size());
                    GuiEditorPackets.op("undo");
                });
                MouseCases.step(8, () -> {
                    if (places(401).size() != 2) problems.add("undoing the copies left " + places(401).size());
                    EntityGizmoController.deleteSelected();
                });
                MouseCases.step(8, () -> {
                    if (!places(401).isEmpty()) problems.add("deleting left " + places(401).size());
                    GuiEditorPackets.op("undo");
                });
                MouseCases.step(8, () -> {
                    if (!places(401).equals(before)) problems.add("undoing the delete gave " + places(401));
                    EntityGizmoController.clear();
                    clearEntities(401);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("two picked displays turn about their middle as shown beforehand, are doubled and deleted together, and one undo takes each back"), 0));

        // The gizmo's arrow dragged by the mouse: the block is drawn on its way before the button is let go, and the
        // server puts it where it was shown.
        cases.add(new Case("entities.drag_shows_the_way", 402,
            () -> MouseCases.scene(402, MouseCases.STAND),
            () -> {
                begin();
                BlockPos r = regionMin(402);
                MouseCases.step(20, () -> {
                    clearEntities(402);
                    SelectionCommandHelper.sendClearSelectionCommand();
                    GuiEditorPackets.displaySpawn(r.add(8, 2, 5), "block", "gold_block", 1.0f, 0);
                });
                MouseCases.stepUntil(2, 60, () -> !regionList(402).isEmpty());
                MouseCases.step(10, MouseCases::aimAtViewport);
                MouseCases.step(6, () -> {
                    display = onServer(sv -> entities(sv, 402).get(0).getUuid(), null);
                    before = places(402);
                    EntityGizmoController.pick(display, false);
                });
                MouseCases.step(2, () -> {
                    if (!golden(before.get(0))) problems.add("the block is not seen where it stands: " + goldSeen);
                    if (golden(before.get(0).add(-3, 0, 0))) problems.add("gold where it is to go");
                    Vec3d cam = MC.gameRenderer.getCamera().getPos();
                    GizmoLayout l = EntityGizmoController.currentLayout(EntityGizmoController.getSelected(), cam);
                    grip = MouseCases.v(l.arrowPoint(0, l.arrowSide(0, cam), (l.arrowStart() + l.arrowShaftEnd()) / 2));
                    MouseCases.cursorAt(grip);
                });
                MouseCases.step(4, () -> MouseCases.button(0, true));
                for (int i = 1; i <= 6; i++) {
                    double way = -3 * i / 6.0;
                    MouseCases.step(3, () -> MouseCases.cursorAt(grip.add(way, 0, 0)));
                }
                MouseCases.step(4, () -> {
                    UiCases.grabPixels("editor-test-entity-drag.png");
                    Vec3d to = EntityGizmoPreview.target(display);
                    shownAt = to == null ? List.of() : List.of(to);
                    if (to == null || Math.abs(to.x - before.get(0).x + 3) > 0.1) problems.add("shown on the way to " + to);
                    if (!golden(before.get(0).add(-3, 0, 0))) problems.add("not drawn on its way: " + goldSeen);
                    if (golden(before.get(0))) problems.add("still drawn where it was");
                    if (!places(402).equals(before)) problems.add("moved before the button was let go");
                    MouseCases.button(0, false);
                });
                MouseCases.step(20, () -> {
                    List<Vec3d> now = places(402);
                    if (now.size() != 1 || shownAt.isEmpty() || now.get(0).distanceTo(shownAt.get(0)) > 0.001) problems.add("shown at " + shownAt + ", put at " + now);
                    if (EntityGizmoPreview.target(display) != null) problems.add("the preview stayed");
                    if (!golden(before.get(0).add(-3, 0, 0))) problems.add("not drawn where it was put");
                    EntityGizmoController.clear();
                    clearEntities(402);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("a dragged display is drawn on its way and lands where it was shown"), 2));

        cases.add(new Case("entities.own_axes", 474,
            () -> MouseCases.scene(474, MouseCases.STAND),
            () -> {
                begin();
                MouseCases.step(20, () -> {
                    SelectionCommandHelper.sendClearSelectionCommand();
                    EditorState.get().gizmoWorldSpace = false;
                });
                for (boolean world : new boolean[]{false, true}) {
                    // the tilted item comes last: its size is changed below
                    for (int i : new int[]{0, 2, 3, 1}) dragAlongX(TURNED[i][0], TURNED[i][1], world);
                }
                // the axes chosen for the arrows change nothing about a size: it grows along the item's own x
                MouseCases.step(6, () -> {
                    before = places(474);
                    Vec3d cam = MC.gameRenderer.getCamera().getPos();
                    Vec3d x = ownX(true), mid = before.get(0);
                    way = x.multiply(cam.subtract(mid).dotProduct(x) > 0 ? 1 : -1);
                    // off the arrow, which starts at the middle of the plate
                    grip = mid.add(way.multiply(0.5)).add(new Vec3d(0, 0, 0.12).rotateY((float) Math.toRadians(-22.5)));
                    MouseCases.cursorAt(grip);
                });
                MouseCases.step(4, () -> MouseCases.button(0, true));
                for (int i = 1; i <= 4; i++) {
                    double part = i / 4.0;
                    MouseCases.step(3, () -> MouseCases.cursorAt(grip.add(way.multiply(part))));
                }
                MouseCases.step(4, () -> MouseCases.button(0, false));
                MouseCases.step(14, () -> {
                    NbtCompound t = onServer(sv -> {
                        List<Entity> all = entities(sv, 474);
                        return all.isEmpty() ? new NbtCompound() : all.get(0).writeNbt(new NbtCompound()).getCompound("transformation");
                    }, new NbtCompound());
                    NbtList size = t.getList("scale", NbtElement.FLOAT_TYPE), shift = t.getList("translation", NbtElement.FLOAT_TYPE);
                    double grown = size.getFloat(0) - 1;
                    if (Math.abs(grown - 1) > 0.15 || Math.abs(size.getFloat(1) - 1) > 1e-3 || Math.abs(size.getFloat(2) - 1) > 1e-3) problems.add("sized to " + size);
                    // an item is drawn about its point: the far side stays when that moves by half of what it grew
                    double moved = Math.hypot(shift.getFloat(0), Math.hypot(shift.getFloat(1), shift.getFloat(2)));
                    if (Math.abs(moved - grown / 2) > 1e-3) problems.add("grown by " + grown + ", shifted by " + shift);
                    EditorState.get().gizmoWorldSpace = false;
                    EntityGizmoController.clear();
                    clearEntities(474);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("a tilted block, item and text and a turned armor stand move and turn along their own axes, along the"
                + " world's when chosen so, as shown and undone; an item grows along its own x with its far side staying"), 0));

        // A slider dragged by the mouse holds its value a few pixels past a mark and follows the mouse away from it.
        cases.add(new Case("ui.slider_rests_on_marks", 403,
            () -> { },
            () -> {
                begin();
                EditorState st = EditorState.get();
                MouseCases.step(4, () -> {
                    st.displayKind = "block";
                    st.displayYaw = 0;
                    screen().openScreen("workspace.entities");
                });
                MouseCases.step(6, () -> sliderCursor(0));
                MouseCases.step(3, () -> MouseCases.button(0, true));
                MouseCases.step(3, () -> sliderCursor(0.12));
                MouseCases.step(3, () -> sliderCursor(0.27));
                MouseCases.step(3, () -> {
                    if (st.displayYaw != 90) problems.add("just past 90 it is " + st.displayYaw);
                    sliderCursor(0.375);
                });
                MouseCases.step(3, () -> {
                    if (Math.abs(st.displayYaw - 135) > 8) problems.add("halfway to 180 it is " + st.displayYaw);
                    sliderCursor(0.02);
                });
                MouseCases.step(3, () -> {
                    if (st.displayYaw != 0) problems.add("back near its start it is " + st.displayYaw);
                    MouseCases.button(0, false);
                });
                MouseCases.step(2, () -> st.setEntityWorkspace(false));
            },
            () -> EditorState.get().setEntityWorkspace(false),
            MouseCases::run,
            () -> result("a dragged slider rests on 90 degrees and on the value it started from, and follows the mouse between"), 0));

        // The inspector turns to what is picked, waits while another activity is open, and stays put while pinned.
        // under 640 wide there are no side icon bars, and the same rules hold
        cases.add(new Case("ui.narrow_window_follows_too", 415,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(415);
                EditorState st = EditorState.get();
                double scaleWas = st.editorGuiScale;
                st.inspectorPinned = false;
                MouseCases.step(6, () -> {
                    st.editorGuiScale = 2;
                    MC.onResolutionChanged();
                    st.deactivateActiveTool();
                    screen().openScreen("TARGET");
                });
                MouseCases.step(4, () -> {
                    int width = ((BuildPaliEditorScreen) screen()).width;
                    if (width >= 640) problems.add("the window is " + width + " wide");
                    st.setEntityWorkspace(true);
                });
                MouseCases.step(4, () -> {
                    if (!st.entityWorkspace) problems.add("the entity workspace closed without a tool");
                    st.activateBrushPaintTool("sphere", "stone", 2);
                });
                MouseCases.step(4, () -> {
                    if (st.entityWorkspace) problems.add("a block tool left the entity workspace open");
                    st.deactivateActiveTool();
                    st.setEntityWorkspace(false);
                    select(r.add(1, 1, 1), r.add(3, 3, 3));
                });
                MouseCases.step(10, () -> expectPanel("a selection", "REGION_INFO"));
                MouseCases.step(6, () -> {
                    st.editorGuiScale = scaleWas;
                    MC.onResolutionChanged();
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("in a window without side icon bars a block tool closes the entity workspace and the inspector turns to a new selection"), 0));

        cases.add(new Case("ui.inspector_follows_pick", 400,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(400);
                clearEntities(400);
                EditorState st = EditorState.get();
                st.inspectorPinned = false;
                screen().openScreen("TARGET");
                MouseCases.step(4, () -> select(r.add(1, 1, 1), r.add(3, 3, 3)));
                MouseCases.step(10, () -> {
                    expectPanel("a selection", "REGION_INFO");
                    ((BuildPaliEditorScreen) screen()).pickBlock(r);
                });
                MouseCases.step(4, () -> {
                    expectPanel("a clicked block", "TARGET");
                    screen().invokeAction("inspector.pin");
                    select(r.add(1, 1, 1), r.add(4, 4, 4));
                });
                MouseCases.step(10, () -> {
                    expectPanel("pinned", "TARGET");
                    if (!r.equals(st.inspectorBlock)) problems.add("pinned on " + st.inspectorBlock);
                    screen().invokeAction("inspector.pin");
                    screen().openScreen("HISTORY");
                    select(r.add(1, 1, 1), r.add(5, 5, 5));
                });
                MouseCases.step(10, () -> expectPanel("another activity open", "HISTORY"));
            },
            () -> { },
            MouseCases::run,
            () -> result("the inspector turns to the picked selection or block, not while pinned and not over another activity"), 0));

        // The line the status bar shows, typed in chat, builds the same blocks as the click it is shown for.
        cases.add(new Case("tool.shape_shows_the_command_it_is", 397,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(397);
                for (String type : List.of("sphere", "hsphere", "cylinder", "hcylinder", "cone", "pyramid", "dome", "torus",
                    "hcuboid", "ellipsoid", "circle")) {
                    MouseCases.step(6, () -> GuiEditorPackets.applyShape(type, "stone", 3, 4, r.add(6, 5, 6)));
                    MouseCases.stepUntil(6, 60, () -> bpJobs() == 0);
                    MouseCases.step(2, () -> {
                        clicked = stones(r);
                        fillAir(r);
                    });
                    MouseCases.step(2, () -> AliasArgCases.run(GuiEditorPackets.lastExecutedCommand()));
                    MouseCases.stepUntil(6, 60, () -> bpJobs() == 0);
                    MouseCases.step(2, () -> {
                        Set<BlockPos> typed = stones(r);
                        if (clicked.isEmpty() || !typed.equals(clicked)) {
                            problems.add(GuiEditorPackets.lastExecutedCommand() + ": " + typed.size() + " blocks, clicked " + clicked.size());
                        }
                        fillAir(r);
                    });
                }
            },
            () -> { },
            MouseCases::run,
            () -> result("eleven shapes: the command shown after a click builds the same blocks when typed"), 0));

        // Move, stack, clone and cut with -e take the selection's entities with its blocks, one undo each.
        cases.add(new Case("entities.go_with_edits", 408,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(408);
                clearEntities(408);
                Runnable idle = () -> MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
                String[] id = {""};
                MouseCases.step(2, () -> {
                    block(r.add(1, 1, 1), "gold_block");
                    block(r.add(2, 1, 1), "stone");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    spawn("armor_stand", r, 1.5, 2, 2.5, "{NoGravity:1b}");
                    spawn("item_frame", r, 2.5, 1.5, 2.03125, "{Facing:3b,Item:{id:\"minecraft:apple\",count:1}," + tile(r.add(2, 1, 2)) + "}");
                    id[0] = uuids(408);
                    select(r.add(1, 1, 1), r.add(2, 3, 2));
                    AliasArgCases.run("/bp edit move 5 east");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    if (near(r, 0, 4).size() != 2) problems.add("a plain move took entities: " + near(r, 0, 4));
                    AliasArgCases.run("/bp history undo");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    clearItems(408);   // the frame's wall was away for a while
                    if (near(r, 0, 4).size() == 1) {
                        spawn("item_frame", r, 2.5, 1.5, 2.03125, "{Facing:3b,Item:{id:\"minecraft:apple\",count:1}," + tile(r.add(2, 1, 2)) + "}");
                        id[0] = uuids(408);
                    }
                    AliasArgCases.run("/bp edit move 5 east -e");
                });
                idle.run();
                MouseCases.step(4, () -> {
                    if (!near(r, 0, 4).isEmpty() || near(r, 6, 8).size() != 2) problems.add("move -e: left " + near(r, 0, 4) + ", there " + near(r, 6, 8));
                    expect("moved", r, "item_frame", 7.5, 1.5, 2.03125, "Facing", "3b");
                    if (!id[0].equals(uuids(408))) problems.add("move -e made new entities");
                    if (!serverHas(r.add(6, 1, 1), "minecraft:gold_block")) problems.add("move -e: no gold");
                    AliasArgCases.run("/bp history undo");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    if (near(r, 0, 4).size() != 2 || !near(r, 5, 12).isEmpty()) problems.add("undo of move -e: " + near(r, 0, 4) + near(r, 5, 12));
                    if (!serverHas(r.add(1, 1, 1), "minecraft:gold_block")) problems.add("undo of move -e: no gold");
                    AliasArgCases.run("/bp edit stack 3 east -e");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    for (int i = 0; i < 4; i++) {
                        int from = 1 + 2 * i;
                        if (near(r, from, from + 1.9).size() != 2) problems.add("stack -e copy " + i + ": " + near(r, from, from + 1.9));
                    }
                    AliasArgCases.run("/bp history undo");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    if (regionList(408).size() != 2) problems.add("undo of stack -e: " + regionList(408));
                    AliasArgCases.run("/bp edit clone 6 east -e");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    if (near(r, 0, 4).size() != 2 || near(r, 7, 9).size() != 2) problems.add("clone -e: " + near(r, 0, 4) + near(r, 7, 9));
                    AliasArgCases.run("/bp history undo");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    // the cut key follows the left dock's choice, as the copy key does
                    EditorState.get().setEntityMode("all");
                    EditorKeyActions.run("cut");
                    EditorState.get().setEntityMode("off");
                    if (!"/bp clipboard cut entities=all".equals(GuiEditorPackets.lastExecutedCommand())) {
                        problems.add("the cut key shows " + GuiEditorPackets.lastExecutedCommand());
                    }
                });
                idle.run();
                MouseCases.step(4, () -> {
                    if (!regionList(408).isEmpty()) problems.add("cut -e left " + regionList(408));
                    AliasArgCases.run("/bp clipboard paste at=" + at(r.add(6, 1, 1)));
                });
                idle.run();
                MouseCases.step(2, () -> {
                    if (near(r, 6, 8).size() != 2) problems.add("paste after cut -e: " + near(r, 6, 8));
                    AliasArgCases.run("/bp history undo");
                });
                idle.run();
                MouseCases.step(2, () -> AliasArgCases.run("/bp history undo"));
                idle.run();
                MouseCases.step(2, () -> {
                    if (near(r, 0, 4).size() != 2 || !near(r, 5, 12).isEmpty()) problems.add("undo of cut -e: " + near(r, 0, 4) + near(r, 5, 12));
                    if (!serverHas(r.add(1, 1, 1), "minecraft:gold_block")) problems.add("undo of cut -e: no gold");
                    clearEntities(408);
                    AliasArgCases.run("/fill " + at(r.add(1, 1, 1)).replace(',', ' ') + " " + at(r.add(11, 4, 4)).replace(',', ' ') + " air");
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("move, stack, clone and cut take the selection's entities along with -e and leave them without it;"
                + " a moved entity stays the same one, and one undo puts blocks and entities back"), 0));

        // What the player may not place is not picked up either: moved or cut, it would be gone.
        cases.add(new Case("entities.refused_ones_stay", 435,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(435);
                clearEntities(435);
                Runnable idle = () -> MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
                MouseCases.step(4, () -> {
                    PermissionCases.hook();
                    spawn("command_block_minecart", r, 1.5, 1, 1.5, "{NoGravity:1b}");
                    spawn("armor_stand", r, 2.5, 1, 1.5, "{NoGravity:1b}");
                });
                MouseCases.stepUntil(4, 100, () -> near(r, 0, 4).size() == 2);   // its chunk can come in after them
                MouseCases.step(4, () -> {
                    select(r.add(1, 1, 1), r.add(2, 3, 2));
                    PermissionCases.ANSWERS.put("buildpali.blockentity.privileged", TriState.FALSE);
                    if (PermissionCases.allowed("buildpali.blockentity.privileged", 2)) problems.add("the node was not refused");
                    AliasArgCases.run("/bp edit move 5 east -e");
                });
                idle.run();
                MouseCases.step(4, () -> {
                    if (near(r, 1, 1.9).size() != 1 || near(r, 7, 7.9).size() != 1) {
                        problems.add("move -e: left " + near(r, 0, 4) + ", there " + near(r, 5, 12));
                    }
                    AliasArgCases.run("/bp history undo");
                });
                idle.run();
                MouseCases.step(4, () -> {
                    if (near(r, 0, 4).size() != 2) problems.add("undo of move -e: " + near(r, 0, 4) + near(r, 5, 12));
                    AliasArgCases.run("/bp clipboard cut -e");
                });
                idle.run();
                MouseCases.step(4, () -> {
                    if (regionList(435).size() != 1 || near(r, 1, 1.9).size() != 1) problems.add("cut -e left " + regionList(435));
                    AliasArgCases.run("/bp history undo");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    PermissionCases.ANSWERS.clear();
                    PermissionCases.allowed("buildpali.blockentity.privileged", 2);   // forgets the refusal
                    clearEntities(435);
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                PermissionCases.ANSWERS.clear();
                return result("without the privileged node a move or a cut leaves the command block minecart where it is and takes the armor stand");
            }, 0));

        // Saved as .nbt and as .schem and loaded again, the entities stand where they stood in the build.
        cases.add(new Case("entities.files_keep_entities", 409,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(409);
                Runnable idle = () -> MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
                buildWithEntities(409, idle);
                MouseCases.step(4, () -> AliasArgCases.run("/bp clipboard copy -e"));
                idle.run();
                MouseCases.step(4, () -> {
                    AliasArgCases.run("/bp schematic save harness_entities");
                    EditorState.get().setEntityMode("all");
                    GuiEditorPackets.schemSaveSelection("harness_picked");
                    EditorState.get().setEntityMode("off");
                });
                MouseCases.step(4, () -> AliasArgCases.run("/bp schematic export harness_entities overwrite=true"));
                for (String file : new String[]{"harness_entities.nbt", "harness_picked.nbt", "harness_entities.schem"}) {
                    MouseCases.step(4, () -> {
                        AliasArgCases.run("/bp clipboard clear");
                        AliasArgCases.run("/bp schematic load " + file);
                    });
                    MouseCases.step(4, () -> AliasArgCases.run("/bp clipboard paste at=" + at(r.add(6, 1, 1))));
                    idle.run();
                    MouseCases.step(4, () -> {
                        expect(file, r, "armor_stand", 6.5, 2, 2.5, "CustomName", "'\"kept\"'");
                        expect(file, r, "item_frame", 7.5, 1.5, 2.03125, "Facing", "3b");
                        if (near(r, 5, 12).size() != 2) problems.add(file + " pasted " + near(r, 5, 12));
                        AliasArgCases.run("/bp history undo");
                    });
                    idle.run();
                    MouseCases.step(2, () -> {
                        if (!near(r, 5, 12).isEmpty()) problems.add("undo of " + file + " left " + near(r, 5, 12));
                    });
                }
                MouseCases.step(6, () -> teleportLooking(r.add(6, 1, 1), 0f, 0f));
                MouseCases.step(4, () -> AliasArgCases.run("/bp schematic paste harness_entities.nbt corner=true"));
                idle.run();
                MouseCases.step(4, () -> {
                    if (near(r, 5, 12).size() != 2) problems.add("schematic paste brought " + near(r, 5, 12));
                    AliasArgCases.run("/bp history undo");
                });
                idle.run();
                MouseCases.step(2, () -> {
                    if (!near(r, 5, 12).isEmpty()) problems.add("undo of schematic paste left " + near(r, 5, 12));
                    AliasArgCases.run("/bp schematic delete harness_entities.nbt");
                    AliasArgCases.run("/bp schematic delete harness_picked.nbt");
                    clearEntities(409);
                    clearBlocks(409);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("entities saved with a build stand in their places after loading the .nbt, the browser's own save and the .schem, by load and paste"
                + " and by schematic paste, one undo each"), 0));

        // The brushes that paste and the gizmo's own drag bring entities by the same rule as the commands.
        cases.add(new Case("entities.brush_and_gizmo", 410,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(410);
                Runnable idle = () -> MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
                buildWithEntities(410, idle);
                MouseCases.step(4, () -> AliasArgCases.run("/bp clipboard copy -e"));
                idle.run();
                for (String brush : new String[]{"clipboard", "scatterclipboard 1 1 0"}) {
                    MouseCases.step(4, () -> {
                        AliasArgCases.run("/fill " + at(r.add(6, 1, 6)).replace(',', ' ') + " " + at(r.add(10, 1, 10)).replace(',', ' ') + " stone");
                        runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                        AliasArgCases.run("/bp tool brush " + brush);
                        teleportLooking(r.add(8, 5, 8), 0f, 90f);
                    });
                    MouseCases.stepUntil(4, 60, () -> playerNear(r.add(8, 5, 8), 1.5));
                    MouseCases.step(6, () -> rightClickBlock(r.add(8, 1, 8)));
                    idle.run();
                    MouseCases.step(4, () -> {
                        if (near(r, 5, 12).size() != 2) problems.add(brush + " brought " + near(r, 5, 12));
                        AliasArgCases.run("/bp history undo");
                    });
                    idle.run();
                    MouseCases.step(4, () -> {
                        if (!near(r, 5, 12).isEmpty()) problems.add("undo of " + brush + " left " + near(r, 5, 12));
                        AliasArgCases.run("/bp tool unbind");
                    });
                }
                MouseCases.step(4, () -> {
                    runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                    AliasArgCases.run("/fill " + at(r.add(6, 1, 6)).replace(',', ' ') + " " + at(r.add(10, 4, 10)).replace(',', ' ') + " air");
                    clearItems(410);
                    select(r.add(1, 1, 1), r.add(2, 3, 2));
                });
                for (boolean along : new boolean[]{true, false}) {
                    MouseCases.step(6, () -> dragEast(5, along));
                    idle.run();
                    MouseCases.step(6, () -> {
                        if (!serverHas(r.add(6, 1, 1), "minecraft:gold_block")) problems.add("the gizmo moved no block, entities " + along);
                        int came = (int) near(r, 5, 12).stream().filter(n -> !n.equals("item")).count();
                        if (came != (along ? 2 : 0)) problems.add("the gizmo, entities " + along + ": " + near(r, 5, 12));
                        AliasArgCases.run("/bp history undo");
                    });
                    idle.run();
                    MouseCases.step(4, () -> {
                        if (!near(r, 5, 12).isEmpty()) problems.add("undo of the gizmo left " + near(r, 5, 12));
                        select(r.add(1, 1, 1), r.add(2, 3, 2));
                    });
                }
                MouseCases.step(2, () -> {
                    clearEntities(410);
                    clearBlocks(410);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("the clipboard and scatterclipboard brushes paste the copied entities, and the gizmo's arrow takes them along"
                + " only with 'include entities' on, one undo each"), 0));

        cases.add(new Case("entities.unloaded_history", 433,
            () -> { },
            () -> {
                begin();
                BlockPos home = regionMin(433);
                BlockPos far = home.add(2048, 4, 0);
                ChunkPos chunk = new ChunkPos(far);
                UUID[] placed = new UUID[1];
                Set<UUID> existing = new HashSet<>();
                MouseCases.step(2, () -> teleportLooking(far.add(0, 2, 0), 0f, 0f));
                MouseCases.stepUntil(3, 300, () -> entityDataLoaded(chunk));
                MouseCases.step(2, () -> {
                    existing.addAll(onServer(sv -> sv.getOverworld().getEntitiesByClass(DisplayEntity.BlockDisplayEntity.class,
                        new Box(far).expand(1), display -> true).stream().map(Entity::getUuid).toList(), List.<UUID>of()));
                    AliasArgCases.run("/bp entity place block gold_block at=" + at(far));
                });
                MouseCases.stepUntil(3, 100, () -> {
                    placed[0] = onServer(sv -> sv.getOverworld().getEntitiesByClass(DisplayEntity.BlockDisplayEntity.class,
                        new Box(far).expand(1), display -> !existing.contains(display.getUuid()))
                        .stream().map(Entity::getUuid).findFirst().orElse(null), null);
                    return placed[0] != null;
                });
                MouseCases.step(2, () -> {
                    if (placed[0] == null) problems.add("no gold block display before undo");
                    teleportLooking(home, 0f, 0f);
                });
                MouseCases.stepUntil(4, 450, () -> !entityDataLoaded(chunk));
                MouseCases.step(2, () -> {
                    if (entityDataLoaded(chunk)) problems.add("entity chunk stayed loaded before undo");
                    if (placed[0] != null) AliasArgCases.run("/bp history undo");
                });
                // the restore holds the chunk for a tick only, so what it left is read by going there
                MouseCases.stepUntil(20, 700, EntityCases::entitiesSettled);
                MouseCases.step(2, () -> teleportLooking(far.add(0, 2, 0), 0f, 0f));
                MouseCases.stepUntil(20, 300, () -> entityDataLoaded(chunk));
                MouseCases.step(2, () -> {
                    if (!entityDataLoaded(chunk) || entityPresent(placed[0])) problems.add("remote undo did not remove the display");
                    teleportLooking(home, 0f, 0f);
                });
                MouseCases.stepUntil(4, 450, () -> !entityDataLoaded(chunk));
                MouseCases.step(2, () -> {
                    if (entityDataLoaded(chunk)) problems.add("undo kept its chunk ticket");
                    if (placed[0] != null) AliasArgCases.run("/bp history redo");
                });
                MouseCases.stepUntil(20, 700, EntityCases::entitiesSettled);
                MouseCases.step(2, () -> teleportLooking(far.add(0, 2, 0), 0f, 0f));
                MouseCases.stepUntil(20, 300, () -> entityDataLoaded(chunk));
                MouseCases.step(2, () -> {
                    if (!entityPresent(placed[0])) problems.add("remote redo did not restore the same UUID");
                    onServer(sv -> {
                        Entity display = placed[0] == null ? null : sv.getOverworld().getEntity(placed[0]);
                        if (display != null) display.discard();
                        return true;
                    }, false);
                    teleportLooking(home, 0f, 0f);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("undo and redo load the distant entity chunk and preserve the display UUID"), 0));

        // Every way of clearing entities comes back with one undo, riders on their mounts.
        cases.add(new Case("entities.remove_undo", 395,
            () -> { },
            () -> {
                begin();
                BlockPos r = regionMin(395);
                clearEntities(395);
                String here = " 5 at=" + at(r.add(5, 1, 5));
                difficultyWas = onServer(sv -> sv.getSaveProperties().getDifficulty(), Difficulty.PEACEFUL);
                onServer(sv -> { sv.setDifficulty(Difficulty.EASY, true); return true; }, false);
                MouseCases.step(4, () -> {
                    spawn("minecart", r, 5.5, 1, 5.5, "{NoGravity:1b,Passengers:[{id:\"minecraft:pig\",NoAI:1b}]}");
                    spawn("armor_stand", r, 7.5, 1, 5.5, "{NoGravity:1b,CustomName:'\"kept\"'}");
                    remember(395, 3);
                    AliasArgCases.run("/bp near remove entity all" + here);
                });
                undoBrings("near remove entity all", 395, true);
                MouseCases.step(4, () -> {
                    remember(395, 3);
                    GuiEditorPackets.entityRemove("all", 5, r.add(5, 1, 5), false);
                });
                undoBrings("the panel's remove", 395, true);
                MouseCases.step(4, () -> {
                    clearEntities(395);
                    spawn("husk", r, 5.5, 1, 5.5, "{NoAI:1b,NoGravity:1b,PersistenceRequired:1b}");
                    remember(395, 1);
                    AliasArgCases.run("/bp near remove mobs" + here);
                });
                undoBrings("near remove mobs", 395, false);
                MouseCases.step(2, () -> {
                    clearEntities(395);
                    onServer(sv -> { sv.setDifficulty(difficultyWas, true); return true; }, false);
                });
            },
            () -> { },
            MouseCases::run,
            () -> result("entities cleared by either command or the panel come back with one undo, the pig in its cart"), 0));
    }

    private static boolean entityDataLoaded(ChunkPos chunk) {
        return onServer(sv -> sv.getOverworld().isChunkLoaded(chunk.toLong()), false);
    }

    /** Whether the player's undone and redone entity steps are all carried out. */
    private static boolean entitiesSettled() {
        String me = MinecraftClient.getInstance().player.getUuidAsString();
        return bpJobs() == 0 && onServer(sv -> EntityHistory.whenSettled(me).isDone(), false);
    }

    private static boolean entityPresent(UUID id) {
        return id != null && onServer(sv -> sv.getOverworld().getEntity(id) != null, false);
    }

    /** Gold and stone at 1..2, a named armor stand on the gold and an item frame on the stone's face; selected. */
    private static void buildWithEntities(int region, Runnable idle) {
        BlockPos r = regionMin(region);
        clearEntities(region);
        MouseCases.step(2, () -> {
            block(r.add(1, 1, 1), "gold_block");
            block(r.add(2, 1, 1), "stone");
        });
        idle.run();
        MouseCases.step(2, () -> {
            spawn("armor_stand", r, 1.5, 2, 2.5, "{NoGravity:1b,CustomName:'\"kept\"'}");
            spawn("item_frame", r, 2.5, 1.5, 2.03125, "{Facing:3b,Item:{id:\"minecraft:apple\",count:1}," + tile(r.add(2, 1, 2)) + "}");
            select(r.add(1, 1, 1), r.add(2, 3, 2));
        });
        MouseCases.step(4, () -> {
            if (regionList(region).size() != 2) problems.add("setup: " + regionList(region));
        });
    }

    /** Drags the selection's east arrow {@code blocks} blocks, with "include entities" as {@code along}. */
    private static void dragEast(int blocks, boolean along) {
        double[] b = SelectionCases.selBounds();
        if (b == null) {
            problems.add("no selection to drag");
            return;
        }
        double cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
        EditorState st = EditorState.get();
        st.deactivateActiveTool();
        st.builderTool = "";
        st.setEntityMode(along ? "all" : "off");
        try {
            SelectionCases.simulateHandleDrag(false, new Vec3d(cx + Math.max(1.2, (b[3] - b[0]) / 2 + 0.8), cy, cz), new Vec3d(1, 0, 0),
                blocks, new Vec3d(cx, cy, cz - 12));
        } finally {
            st.setEntityMode("off");
        }
    }

    private static void begin() {
        MouseCases.begin();
        problems.clear();
        ids.clear();
    }

    /** How many of the region's entities have {@code part} in their data as the game writes it. */
    private static int dataWith(int region, String part) {
        return onServer(sv -> (int) entities(sv, region).stream().filter(e -> e.writeNbt(new NbtCompound()).toString().contains(part)).count(), -1);
    }

    private static String result(String passed) {
        return problems.isEmpty() ? "PASS " + passed : "FAIL " + problems;
    }

    private static String at(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    private static String tile(BlockPos p) {
        return "TileX:" + p.getX() + ",TileY:" + p.getY() + ",TileZ:" + p.getZ();
    }

    private static void select(BlockPos a, BlockPos b) {
        AliasArgCases.run("/bp selection pos1 " + a.getX() + " " + a.getY() + " " + a.getZ());
        AliasArgCases.run("/bp selection pos2 " + b.getX() + " " + b.getY() + " " + b.getZ());
    }

    private static Set<BlockPos> stones(BlockPos r) {
        return onServer(sv -> {
            Set<BlockPos> out = new HashSet<>();
            for (BlockPos p : BlockPos.iterate(r.add(-3, 0, -3), r.add(15, 14, 15))) {
                if (!sv.getOverworld().getBlockState(p).isAir()) out.add(p.toImmutable());
            }
            return out;
        }, Set.<BlockPos>of());
    }

    /** The display's alignment, and that {@code key} of its data holds {@code part}. */
    private static void expectLook(String when, String align, String key, String part) {
        NbtCompound nbt = onServer(sv -> sv.getOverworld().getEntity(display).writeNbt(new NbtCompound()), new NbtCompound());
        if (!align.equals(nbt.getString("alignment"))) problems.add(when + ": aligned " + nbt.getString("alignment"));
        if (!String.valueOf(nbt.get(key)).contains(part)) problems.add(when + ": " + key + " is " + nbt.get(key));
    }

    private static List<Vec3d> before = List.of(), shownAt = List.of();
    private static Vec3d way = Vec3d.ZERO;

    private static final String TILTED = "left_rotation:[0f,0f,0.258819f,0.965926f],right_rotation:[0f,0f,0f,1f]", PLAIN = ",translation:[0f,0f,0f],scale:[1f,1f,1f]}}";

    /** One of each kind the gizmo takes, its body turned by a yaw of 30 and the displays' models tilted by 30 more. */
    private static final String[][] TURNED = {
        {"block_display", "{Rotation:[22.5f,0f],block_state:{Name:\"minecraft:gold_block\"},transformation:{"
            + TILTED + ",translation:[-0.5f,-0.5f,-0.5f],scale:[1f,1f,1f]}}"},
        {"item_display", "{Rotation:[22.5f,0f],item:{id:\"minecraft:gold_block\",count:1},transformation:{" + TILTED + PLAIN},
        {"text_display", "{Rotation:[22.5f,0f],billboard:\"fixed\",text:'\"own axes\"',transformation:{" + TILTED + PLAIN},
        {"armor_stand", "{Rotation:[22.5f,0f],NoGravity:1b}"}};

    /** The x axis of one of {@link #TURNED}: the game's turn by a yaw of 22.5 (a client knows yaws in 256 steps, this is one), and the tilt of a display's model inside it. */
    private static Vec3d ownX(boolean tilted) {
        double up = Math.toRadians(tilted ? 30 : 0);
        return new Vec3d(Math.cos(up), Math.sin(up), 0).rotateY((float) Math.toRadians(-22.5));
    }

    private static Quaternionf turnBefore;

    /** How the only entity stands on the server: the turn of a display's model, of any other its yaw. */
    private static Quaternionf turnOnServer() {
        return onServer(sv -> {
            Entity e = entities(sv, 474).get(0);
            Quaternionf q = new Quaternionf().rotationYXZ((float) Math.toRadians(-e.getYaw()), (float) Math.toRadians(e.getPitch()), 0f);
            NbtList left = e.writeNbt(new NbtCompound()).getCompound("transformation").getList("left_rotation", NbtElement.FLOAT_TYPE);
            return left.isEmpty() ? q : q.mul(new Quaternionf(left.getFloat(0), left.getFloat(1), left.getFloat(2), left.getFloat(3)));
        }, new Quaternionf());
    }

    private static void expectTurn(String when, Quaternionf want) {
        Quaternionf now = turnOnServer();
        if (Math.abs(now.dot(want)) < 0.99999f) problems.add(when + ": turned to " + now + ", not " + want);
    }

    /** Places one of {@code type}, drags its x arrow two blocks with the mouse and checks which way it went. */
    private static void dragAlongX(String type, String snbt, boolean world) {
        String by = type + (world ? " by the world's axes" : "");
        MouseCases.step(4, () -> {
            EntityGizmoController.clear();
            clearEntities(474);
            EditorState.get().gizmoWorldSpace = world;
            spawn(type, regionMin(474), 8.5, 4, 5.5, snbt);
        });
        MouseCases.step(8, MouseCases::aimAtViewport);
        MouseCases.step(6, () -> {
            display = onServer(sv -> entities(sv, 474).get(0).getUuid(), null);
            before = places(474);
            EntityGizmoController.pick(display, false);
        });
        MouseCases.step(3, () -> {
            if (!EntityGizmoController.hasSelection()) problems.add(type + " was not picked");
            else {
                Vec3d cam = MC.gameRenderer.getCamera().getPos();
                GizmoLayout l = EntityGizmoController.currentLayout(EntityGizmoController.getSelected(), cam);
                Vec3d mid = new Vec3d(l.center[0], l.center[1], l.center[2]);
                way = world ? new Vec3d(1, 0, 0) : ownX(snbt.contains(TILTED));
                int side = cam.subtract(mid).dotProduct(way) >= 0 ? 1 : -1;
                double out = l.half[0] + (l.arrowStart() + l.arrowShaftEnd()) / 2;
                grip = mid.add(way.multiply(side * out));
                MouseCases.cursorAt(grip);
            }
        });
        MouseCases.step(4, () -> MouseCases.button(0, true));
        for (int i = 1; i <= 4; i++) {
            double part = -2 * i / 4.0;
            MouseCases.step(3, () -> MouseCases.cursorAt(grip.add(way.multiply(part))));
        }
        MouseCases.step(4, () -> {
            Vec3d to = EntityGizmoPreview.target(display);
            shownAt = to == null ? List.of() : List.of(to);
            MouseCases.button(0, false);
        });
        MouseCases.step(14, () -> {
            List<Vec3d> now = places(474);
            if (now.size() != 1 || shownAt.isEmpty() || now.get(0).distanceTo(shownAt.get(0)) > 0.001) problems.add(by + ": shown at " + shownAt + ", put at " + now);
            Vec3d gone = now.size() == 1 && before.size() == 1 ? now.get(0).subtract(before.get(0)) : Vec3d.ZERO;
            double along = gone.dotProduct(way);
            if (Math.abs(along + 2) > 0.15 || gone.subtract(way.multiply(along)).length() > 0.01) {
                problems.add(by + " went " + gone + ", not along " + way);
            }
            GuiEditorPackets.op("undo");
        });
        MouseCases.step(10, () -> {
            if (!places(474).equals(before)) problems.add(by + ": one undo of the move left " + places(474));
            turnBefore = turnOnServer();
            EntityGizmoController.rotateSelected(40);
        });
        MouseCases.step(14, () -> {
            Quaternionf y = EntityGizmoMath.worldTurn(1, 40), was = new Quaternionf(turnBefore);
            expectTurn(by, world ? y.mul(was) : was.mul(y));
            GuiEditorPackets.op("undo");
        });
        MouseCases.step(10, () -> expectTurn(by + ", one undo of the turn", turnBefore));
    }

    /** Where the region's entities are, in a fixed order. */
    private static List<Vec3d> places(int region) {
        return onServer(sv -> entities(sv, region).stream().map(Entity::getPos)
            .sorted(java.util.Comparator.comparingDouble((Vec3d p) -> p.x).thenComparingDouble(p -> p.z)).toList(), List.<Vec3d>of());
    }

    private static List<Vec3d> raised(List<Vec3d> all) {
        return all.stream().map(p -> p.add(0, 0.25, 0)).toList();
    }

    private static Vec3d middle(List<Vec3d> two) {
        return two.get(0).add(two.get(1)).multiply(0.5);
    }

    private static Vec3d grip;

    /** The cursor over the turn slider of new displays, {@code part} of the way along it. */
    private static void sliderCursor(double part) {
        float[] at = SliderRest.drawnAt("disp_yaw");
        if (at == null) {
            problems.add("no slider");
            return;
        }
        double scale = MC.getWindow().getWidth() / (double) imgui.ImGui.getIO().getDisplaySizeX(), end = 2 + imgui.ImGui.getStyle().getGrabMinSize() / 2;
        SelectionCases.moveCursor((at[0] + end + part * (at[2] - at[0] - 2 * end)) * scale, (at[1] + at[3]) / 2 * scale);
    }

    /** How many golden pixels {@link #golden} counted last. */
    private static int goldSeen;

    /** Whether the picture shows gold about the middle of a block standing at {@code at}; the gizmo's lines cover some of it. */
    private static boolean golden(Vec3d at) {
        double[] gui = SelectionCases.onScreen(at.add(0, 0.3, 0).subtract(MC.gameRenderer.getCamera().getPos()));
        double s = (double) MC.getWindow().getWidth() / MC.getWindow().getScaledWidth();
        int cx = (int) (gui[0] * s), cy = (int) (gui[1] * s);
        goldSeen = 0;
        try (NativeImage img = ScreenshotRecorder.takeScreenshot(MC.getFramebuffer())) {
            for (int x = Math.max(0, cx - 12); x <= Math.min(img.getWidth() - 1, cx + 12); x++) {
                for (int y = Math.max(0, cy - 12); y <= Math.min(img.getHeight() - 1, cy + 12); y++) {
                    int c = img.getColor(x, y), red = c & 255, green = c >> 8 & 255, blue = c >> 16 & 255;
                    if (red > 150 && Math.min(red, green) > blue + 50) goldSeen++;
                }
            }
        }
        return goldSeen >= 60;
    }

    private static void expectPanel(String when, String panel) {
        String now = ((BuildPaliEditorScreen) screen()).activeRightPanelId();
        if (!panel.equals(now)) problems.add(when + ": the panel is " + now);
    }

    private static void fillAir(BlockPos r) {
        AliasArgCases.run(("/fill " + at(r.add(-3, 0, -3)) + " " + at(r.add(15, 14, 15)) + " air").replace(',', ' '));
    }

    private static void block(BlockPos p, String id) {
        AliasArgCases.run("/setblock " + p.getX() + " " + p.getY() + " " + p.getZ() + " " + id);
    }

    private static List<Entity> entities(MinecraftServer sv, int region) {
        return sv.getOverworld().getOtherEntities(null, new Box(regionMin(region)).expand(14), e -> !e.isPlayer());
    }

    private static void clearEntities(int region) {
        onServer(sv -> { entities(sv, region).forEach(Entity::discard); return true; }, false);
    }

    /** Takes away the build a case put up itself; {@link HarnessWorld} regions are air. */
    static void clearBlocks(int region) {
        BlockPos r = regionMin(region);
        onServer(sv -> {
            for (BlockPos p : BlockPos.iterate(r, r.add(15, 6, 15))) {
                if (!sv.getOverworld().isAir(p)) sv.getOverworld().setBlockState(p.toImmutable(), Blocks.AIR.getDefaultState(), 2);
            }
            return true;
        }, false);
    }

    /** Which entities a region holds, by identity. */
    private static String uuids(int region) {
        return onServer(sv -> entities(sv, region).stream().map(Entity::getUuidAsString).sorted().toList().toString(), "");
    }

    private static void clearItems(int region) {
        onServer(sv -> { entities(sv, region).stream().filter(e -> name(e).equals("item")).forEach(Entity::discard); return true; }, false);
    }

    private static List<String> regionList(int region) {
        return onServer(sv -> entities(sv, region).stream().map(EntityCases::name).toList(), List.<String>of());
    }

    /** The entities of a region whose x lies from {@code from} to {@code to} blocks into it. */
    private static List<String> near(BlockPos r, double from, double to) {
        return onServer(sv -> sv.getOverworld().getOtherEntities(null, new Box(r).expand(14), e -> !e.isPlayer()
            && e.getX() >= r.getX() + from && e.getX() <= r.getX() + to).stream().map(EntityCases::name).toList(), List.<String>of());
    }

    private static String name(Entity e) {
        return Registries.ENTITY_TYPE.getId(e.getType()).getPath();
    }

    private static void spawn(String type, BlockPos r, double x, double y, double z, String snbt) {
        String error = onServer(sv -> {
            try {
                NbtCompound nbt = StringNbtReader.parse(snbt);
                nbt.putString("id", "minecraft:" + type);
                // in the data, not moved there after: moving a painting picks another block to hang on
                NbtList pos = new NbtList();
                for (double v : new double[]{r.getX() + x, r.getY() + y, r.getZ() + z}) pos.add(NbtDouble.of(v));
                nbt.put("Pos", pos);
                Entity e = EntityType.loadEntityWithPassengers(nbt, sv.getOverworld(), ent -> {
                    if (!(ent instanceof BlockAttachedEntity)) {   // riders have no place of their own in the data
                        ent.refreshPositionAndAngles(r.getX() + x, r.getY() + y, r.getZ() + z, ent.getYaw(), ent.getPitch());
                    }
                    return ent;
                });
                return e != null && sv.getOverworld().spawnNewEntityAndPassengers(e) ? "" : "not spawned";
            } catch (Exception e) {
                return e.toString();
            }
        }, "no answer");
        if (!error.isEmpty()) problems.add("setup " + type + ": " + error);
    }

    /** One entity of {@code type} stands at that place of the region, and its data has {@code key} as {@code want}. */
    private static void expect(String when, BlockPos r, String type, double x, double y, double z, String key, String want) {
        Vec3d at = new Vec3d(r.getX() + x, r.getY() + y, r.getZ() + z);
        String got = onServer(sv -> {
            StringBuilder others = new StringBuilder();
            for (Entity e : sv.getOverworld().getOtherEntities(null, new Box(r).expand(14), e -> name(e).equals(type)
                    && e.getX() >= r.getX() + 6)) {
                if (e.getPos().distanceTo(at) < 0.02) return String.valueOf(e.writeNbt(new NbtCompound()).get(key));
                others.append(String.format(Locale.ROOT, " (%.2f %.2f %.2f)", e.getX() - r.getX(), e.getY() - r.getY(), e.getZ() - r.getZ()));
            }
            return "not there, found" + others;
        }, "?");
        if (!want.equals(got)) problems.add(when + " " + type + " " + key + ": " + got + ", want " + want);
    }

    /** The display's model turned {@code degrees} (east to south) at {@code scale}, its middle still at the entity. */
    private static void expectModel(String when, double degrees, double scale) {
        String wrong = onServer(sv -> {
            if (!(sv.getOverworld().getEntity(display) instanceof DisplayEntity d)) return "gone";
            NbtCompound t = d.writeNbt(new NbtCompound()).getCompound("transformation");
            NbtList l = t.getList("left_rotation", NbtElement.FLOAT_TYPE), s = t.getList("scale", NbtElement.FLOAT_TYPE),
                o = t.getList("translation", NbtElement.FLOAT_TYPE);
            Quaternionf q = new Quaternionf(l.getFloat(0), l.getFloat(1), l.getFloat(2), l.getFloat(3));
            Vector3f east = q.transform(new Vector3f(1, 0, 0));
            Vector3f middle = q.transform(new Vector3f(s.getFloat(0) / 2, s.getFloat(1) / 2, s.getFloat(2) / 2))
                .add(o.getFloat(0), o.getFloat(1), o.getFloat(2));
            double a = Math.toRadians(degrees);
            boolean ok = Math.abs(east.x - Math.cos(a)) < 0.01 && Math.abs(east.z - Math.sin(a)) < 0.01
                && Math.abs(s.getFloat(0) - scale) < 0.01 && middle.length() < 0.01;
            return ok ? "" : "east " + east + " scale " + s + " middle " + middle;
        }, "?");
        if (!wrong.isEmpty()) problems.add(when + ": " + wrong);
    }

    private static void remember(int region, int count) {
        ids.clear();
        ids.addAll(onServer(sv -> entities(sv, region).stream().map(Entity::getUuid).toList(), List.<UUID>of()));
        if (ids.size() != count) problems.add("setup: " + ids.size() + " entities, want " + count);
    }

    /** Steps: nothing is left, one undo, and the same entities are back. */
    private static void undoBrings(String what, int region, boolean riding) {
        MouseCases.step(4, () -> {
            int left = regionList(region).size();
            if (left != 0) problems.add(what + " left " + left);
            AliasArgCases.run("/bp history undo");
        });
        MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
        MouseCases.step(1, () -> checkBack(what, region, riding));
    }

    private static void checkBack(String what, int region, boolean riding) {
        String wrong = onServer(sv -> {
            List<Entity> back = entities(sv, region);
            long same = back.stream().filter(e -> ids.contains(e.getUuid())).count();
            boolean rides = back.stream().anyMatch(Entity::hasVehicle);
            return same == ids.size() && back.size() == ids.size() && rides == riding ? ""
                : back.size() + " back, " + same + " the same, riding " + rides;
        }, "?");
        if (!wrong.isEmpty()) problems.add(what + ", undone: " + wrong);
    }
}
