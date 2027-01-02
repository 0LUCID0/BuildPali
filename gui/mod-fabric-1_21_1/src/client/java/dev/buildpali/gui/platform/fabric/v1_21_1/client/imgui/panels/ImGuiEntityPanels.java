package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoMath;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityValues;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import imgui.ImGui;
import imgui.flag.ImGuiColorEditFlags;
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.EulerAngle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.*;

/**
 * The editor's entity screens: making and finding entities in the left dock, the picked one's values in the right.
 *
 * <p>What the next one will be (the left dock, {@code EditorState}) and what the picked one is (the right panel, read
 * from the world again whenever it changes) are kept apart: picking one does not change what is placed next.</p>
 *
 * <p>Parts:</p>
 * <ul>
 *   <li>left dock: the kind, content or saved pose of the next one, and the entities nearby</li>
 *   <li>right panel: the picked one's place, turn, size, content, display options or pose</li>
 *   <li>reading the picked one again when the gizmo, an undo or another player changed it</li>
 * </ul>
 */
public final class ImGuiEntityPanels {

    /** The kinds the left dock makes: three displays and the armor stand. */
    public static final List<String> KINDS = List.of("block", "item", "text", "armor_stand");

    private static final String[] JOINTS = {"head", "body", "left_arm", "right_arm", "left_leg", "right_leg"};
    private static final List<String> BILLBOARDS = List.of("fixed", "vertical", "horizontal", "center");
    private static final List<String> ALIGNMENTS = List.of("left", "center", "right");
    private static final List<String> GIZMO_SPACES = List.of("local", "world");
    private static final int CONTENT_MAX = 256;
    private static final double NEAR = 48;
    private static final int MOST_ROWS = 40;

    private record Near(UUID id, String label, String away) {}

    private List<Near> near = List.of();
    private long nearAt = -1;

    // the next one
    private final ImString newContent = new ImString("stone", CONTENT_MAX);
    private String newPose = "";

    // the picked one
    private UUID shownId;
    private EntityValues shown;
    private float[] pos = new float[3];
    private float[] turn = new float[3];
    private float[] size = {1f, 1f, 1f};
    private final ImString content = new ImString("", CONTENT_MAX);
    private boolean advancedOpen;
    private int billboard = 3;
    private float viewRange = 1f;
    private int interpolation;
    private int lineWidth = 200;
    private boolean textShadow;
    private boolean seeThrough;
    /** A text display's backdrop: 0 the game's, 1 none, 2 {@link #backdropColor}. */
    private int backdrop;
    private int backdropColor = 0xFF1E1E1E;
    private boolean fullBright;
    private boolean stepsOpen;
    private boolean relativeOpen;
    private int workspaceTab = 0; // 0 = edit/place, 1 = nearby list
    private UUID lastAutoFocusedId;
    private boolean flagsOpen;
    private boolean allJointsOpen;
    private boolean posesOpen;
    private final float[] relPos = new float[3];
    private final float[] relRot = new float[3];
    private final float[] relScale = {1f, 1f, 1f};
    private boolean arms = true;
    private boolean noPlate;
    private boolean small;
    private boolean invisible;
    private boolean noGravity = true;
    private float[] pose = new float[18];
    private final ImString poseName = new ImString("", 48);

    // ── left dock ──

    public void drawWorkspace(EditorState st) {
        drawWorkspace(st, id -> {});
    }

    public void drawWorkspace(EditorState st, Consumer<String> openScreen) {
        readNear();
        Entity sel = EntityGizmoController.getSelectedEntity();
        UUID selId = sel != null ? sel.getUuid() : null;
        if (selId != null && !selId.equals(lastAutoFocusedId)) {
            lastAutoFocusedId = selId;
            workspaceTab = 0;
        } else if (selId == null) {
            lastAutoFocusedId = null;
        }

        // 1. Compact single-row 4-icon spawn strip (matches Tools Workspace visual rhythm)
        drawMakeStrip(st);

        // 2. Clean 2-tab switcher: [Edit | Nearby (N)]
        if (textTab(tr("gui.entity.workspace.tab_edit") + "##ew_tab_edit", workspaceTab == 0, false, null)) {
            workspaceTab = 0;
        }
        ImGui.sameLine(0, 10f);
        if (textTab(tr("gui.entity.workspace.tab_nearby", near.size()) + "##ew_tab_near", workspaceTab == 1, false, null)) {
            workspaceTab = 1;
        }
        ImGui.separator();

        if (workspaceTab == 1) {
            drawNearbyTab();
            return;
        }

        if (st.entityPlacing) {
            paragraph(tr("gui.entity.workspace.place_hint"));
            if ("armor_stand".equals(st.displayKind)) drawNewStand(st);
            else drawNewDisplay(st);
            return;
        }

        if (sel != null) {
            drawSelectedEditor(sel, st);
        } else {
            paragraph(tr("gui.entity.workspace.pick_hint"));
            if ("armor_stand".equals(st.displayKind)) drawNewStand(st);
            else drawNewDisplay(st);
        }
    }

    private void drawMakeStrip(EditorState st) {
        float availW = Math.max(100f, ImGui.getContentRegionAvail().x);
        float gap = 4f;
        float tileW = Math.min(46f, Math.max(24f, (availW - gap * (KINDS.size() - 1)) / KINDS.size()));
        float tileH = 26f;
        for (int i = 0; i < KINDS.size(); i++) {
            String kind = KINDS.get(i);
            if (i > 0) ImGui.sameLine(0, gap);
            boolean active = placing(st, kind);
            if (iconCardButton("##ew_" + kind, GuiIconResources.icon16(icon(kind)), "", tileW, tileH, active)) {
                toggleKind(st, kind);
                workspaceTab = 0;
            }
            if (ImGui.isItemHovered()) {
                tooltip(tr("gui.entity.workspace.create") + ": " + kindName(kind),
                    tr(active ? "gui.entity.workspace.place_hint" : "gui.entity.workspace.pick_hint"));
            }
        }
    }

    private void drawNearbyTab() {
        Set<UUID> picked = new HashSet<>();
        for (Entity e : EntityGizmoController.getSelected()) picked.add(e.getUuid());
        for (int i = 0; i < near.size(); i++) {
            Near n = near.get(i);
            if (listRow(n.label(), n.away(), "##near_" + i, picked.contains(n.id()))) {
                boolean shift = Screen.hasShiftDown();
                EntityGizmoController.pick(n.id(), shift);
                if (!shift) workspaceTab = 0;
            }
        }
        if (near.isEmpty()) note(tr("gui.entity.workspace.none_near"));
        ImGui.separator();
        if (secondaryButton(tr("gui.entity.clear_items") + "##ent_clear_items")) {
            GuiEditorPackets.bpCommand("near remove entity items");
        }
    }

    private static boolean placing(EditorState st, String kind) {
        return st.entityPlacing && kind.equals(st.displayKind);
    }

    /** A kind's button: clicks in the world place it until the button is pressed again. */
    public static void toggleKind(EditorState st, String kind) {
        st.entityPlacing = !placing(st, kind);
        st.displayKind = kind;
        if (st.entityPlacing) st.setEntityWorkspace(true);
    }

    public static String kindName(String kind) {
        return tr("armor_stand".equals(kind) ? "gui.entity.kind.armor_stand" : "gui.panel.display." + kind);
    }

    private static String icon(String kind) {
        return switch (kind) {
            case "item" -> "sword";
            case "text" -> "text";
            case "armor_stand" -> "armor_stand";
            default -> "block";
        };
    }

    private void drawNewDisplay(EditorState st) {
        if (!newContent.get().equals(st.displayContent)) newContent.set(st.displayContent == null ? "" : st.displayContent);
        if (contentBox("new", st.displayKind, newContent)) st.displayContent = newContent.get();
        if ("text".equals(st.displayKind)) {
            int picked = choice("new_al", tr("gui.entity.display.align"), "gui.entity.align.", ALIGNMENTS, ALIGNMENTS.indexOf(st.displayAlign));
            st.displayAlign = ALIGNMENTS.get(Math.max(0, picked));
        }
        ImInt scale = new ImInt(Math.max(1, Math.min(50, st.displayScaleTenths)));
        if (stepperSliderInt("disp_scl", tr("gui.panel.display.scale"), scale, 1, 50, 10, 20, 30, 40)) st.displayScaleTenths = scale.get();
        ImInt yaw = new ImInt(st.displayYaw);
        if (stepperSliderInt("disp_yaw", tr("gui.panel.display.yaw"), yaw, 0, 360, 90, 180, 270)) st.displayYaw = yaw.get();
    }

    /** The saved poses: the one picked is the next stand's. */
    private void drawNewStand(EditorState st) {
        note(tr("gui.slots.user_saved"));
        if (listRow(tr("gui.entity.pose.none"), "##np_none", newPose.isEmpty())) newPose = "";
        if (!st.poseSlots.containsKey(newPose)) newPose = "";
        int i = 0;
        for (String name : List.copyOf(st.poseSlots.keySet())) {
            if (smallButton("x##np_x" + i)) {
                st.poseSlots.remove(name);
                EditorConfigPersistenceManager.saveSettings();
            }
            ImGui.sameLine(0, 4f);
            if (listRow(name, "##np_" + i, name.equals(newPose))) newPose = name;
            i++;
        }
    }

    /** What the block, item or text is; true when it was changed. */
    private static boolean contentBox(String id, String kind, ImString input) {
        boolean text = "text".equals(kind);
        if (text) {
            note(tr("gui.panel.display.content.text"));
            return ImGui.inputTextMultiline("##content_" + id, input, Math.max(80f, ImGui.getContentRegionAvail().x),
                3f * ImGui.getTextLineHeight() + 2f * ImGui.getStyle().getFramePaddingY());
        }
        float materialW = ImGui.calcTextSize(tr("gui.entity.display.material_btn")).x + 2f * ImGui.getStyle().getFramePaddingX();
        float width = Math.max(80f, ImGui.getContentRegionAvail().x - materialW - 4f);
        boolean changed;
        if ("block".equals(kind)) {
            changed = BlockField.draw("content_" + id, tr("gui.panel.display.content.block"), input, width, null);
        } else {
            ImGui.setNextItemWidth(width);
            changed = ImGui.inputTextWithHint("##content_" + id, tr("gui.panel.display.content." + kind), input);
        }
        ImGui.sameLine(0, 4f);
        if (!smallButton(tr("gui.entity.display.material_btn") + "##material_" + id)) return changed;
        input.set(CurrentMaterial.get());
        return true;
    }

    /** A row of names under {@code title}, one of them chosen; the index chosen now. */
    private static int choice(String id, String title, String keys, List<String> values, int now) {
        note(title);
        int picked = now;
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            if (textTab(tr(keys + values.get(i)) + "##" + id + i, i == now, false, null)) picked = i;
        }
        return picked;
    }

    /** Places the chosen kind in the cell {@code at}; the controller picks it when it arrives. */
    public void place(EditorState st, BlockPos at) {
        if (!"armor_stand".equals(st.displayKind)) {
            GuiEditorPackets.displaySpawn(at, st.displayKind, st.displayContent, st.displayScaleTenths / 10f, st.displayYaw,
                "text".equals(st.displayKind) ? "align=" + st.displayAlign : "");
            return;
        }
        float[] saved = st.poseSlots.get(newPose);
        String nbt = standNbt(true, false, false, false, true, saved != null && saved.length == 18 ? saved : new float[18]);
        if (!GuiEditorPackets.entitySummon("minecraft:armor_stand", at, nbt)) st.showToast(tr("gui.entity_pose_modal.status.failed"), true);
    }

    /** The entities the editor can change, nearest first; read twice a second, as each one's data is written out. */
    private void readNear() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            near = List.of();
            return;
        }
        long now = System.currentTimeMillis() / 500;
        if (now == nearAt) return;
        nearAt = now;
        List<Entity> found = new ArrayList<>();
        for (Entity e : mc.world.getEntities()) {
            if (EntityGizmoController.isManageable(e) && e.distanceTo(mc.player) <= NEAR) found.add(e);
        }
        found.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(mc.player)));
        near = found.stream().limit(MOST_ROWS).map(e -> {
            String what = e instanceof DisplayEntity ? EntityValues.of(e).content() : "";
            String name = what.isEmpty() ? e.getName().getString() : kindName(kindOf(e)) + " " + what;
            return new Near(e.getUuid(), name, tr("gui.entity.workspace.away", Math.round(e.distanceTo(mc.player))));
        }).toList();
    }

    // ── right panel (read-only inspector) ──

    public void drawSelected(EditorState st, Consumer<String> openScreen) {
        Entity e = EntityGizmoController.getSelectedEntity();
        if (e == null) {
            shownId = null;
            note(tr("gui.entity.panel.none"));
            if (!st.entityWorkspace && secondaryButton(tr("gui.entity.panel.open_workspace") + "##ent_ws")) openScreen.accept("workspace.entities");
            return;
        }
        read(e);
        int count = EntityGizmoController.getSelected().size();
        ImGui.textUnformatted(count > 1 ? tr("gui.entity.gizmo.several", count) : txt(e.getName().getString()));
        note(tr("gui.entity.inspector.readonly_hint"));
        if (count > 1) {
            paragraph(tr("gui.entity.gizmo.several_hint"));
        } else {
            ImGui.separator();
            valueRow(tr("gui.entity.gizmo.position"), formatVec3(pos, "%.2f"), 0f);
            if (e instanceof ArmorStandEntity) {
                valueRow(tr("gui.panel.display.yaw"), String.format(Locale.ROOT, "%d°", Math.floorMod(Math.round(turn[1]), 360)), 0f);
            }
            if (shown.size() != null) {
                valueRow(tr("gui.entity.gizmo.rotation"), formatVec3(turn, "%.1f"), 0f);
                valueRow(tr("gui.entity.gizmo.size"), formatVec3(size, "%.2f"), 0f);
            }
            if (e instanceof DisplayEntity) {
                String kind = kindOf(e);
                ImGui.separator();
                valueRow(kindName(kind), content.get().isEmpty() ? "-" : content.get(), 0f);
                valueRow(tr("gui.entity.gizmo.billboard"), tr("gui.entity.billboard." + BILLBOARDS.get(Math.max(0, billboard))), 0f);
                valueRow(tr("gui.entity.gizmo.view_range"), String.format(Locale.ROOT, "%.1f", viewRange), 0f);
                valueRow(tr("gui.entity.gizmo.interpolation"), String.valueOf(interpolation), 0f);
                valueRow(tr("gui.entity.display.full_bright"), onOff(fullBright), 0f);
                if ("text".equals(kind)) {
                    String align = shown.options().getString("alignment");
                    valueRow(tr("gui.entity.display.align"), tr("gui.entity.align." + (ALIGNMENTS.contains(align) ? align : "center")), 0f);
                    valueRow(tr("gui.entity.display.line_width"), String.valueOf(lineWidth), 0f);
                    valueRow(tr("gui.entity.display.shadow"), onOff(textShadow), 0f);
                    valueRow(tr("gui.entity.display.see_through"), onOff(seeThrough), 0f);
                    String bgKey = backdrop == 0 ? "standard" : backdrop == 1 ? "none" : "color";
                    valueRow(tr("gui.entity.display.backdrop"), tr("gui.entity.backdrop." + bgKey), 0f);
                }
            } else if (e instanceof ArmorStandEntity) {
                ImGui.separator();
                valueRow(tr("gui.entity_pose_modal.toggle.arms"), onOff(arms), 0f);
                valueRow(tr("gui.entity_pose_modal.toggle.no_plate"), onOff(noPlate), 0f);
                valueRow(tr("gui.entity_pose_modal.toggle.small"), onOff(small), 0f);
                valueRow(tr("gui.entity_pose_modal.toggle.invisible"), onOff(invisible), 0f);
                valueRow(tr("gui.entity_pose_modal.toggle.no_gravity"), onOff(noGravity), 0f);
                ImGui.separator();
                for (int j = 0; j < JOINTS.length; j++) {
                    float[] joint = {pose[j * 3], pose[j * 3 + 1], pose[j * 3 + 2]};
                    valueRow(tr("gui.panel.entity.joint." + JOINTS[j]), formatVec3(joint, "%.0f"), 0f);
                }
            }
        }
        if (!st.entityWorkspace) {
            ImGui.separator();
            if (secondaryButton(tr("gui.entity.panel.open_workspace") + "##ent_ws_sel")) openScreen.accept("workspace.entities");
        }
    }

    private static String formatVec3(float[] v, String fmt) {
        return String.format(Locale.ROOT, fmt + " / " + fmt + " / " + fmt, v[0], v[1], v[2]);
    }

    private static String onOff(boolean v) {
        return tr(v ? "gui.entity.state.on" : "gui.entity.state.off");
    }

    // ── left panel (selected entity controls) ──

    private void drawSelectedEditor(Entity e, EditorState st) {
        read(e);
        int count = EntityGizmoController.getSelected().size();
        String title = count > 1 ? tr("gui.entity.gizmo.several", count) : txt(e.getName().getString());
        activeToolBanner(GuiIconResources.icon16(icon(kindOf(e))), title);
        if (count > 1) {
            drawSteps(st);
            paragraph(tr("gui.entity.gizmo.several_hint"));
            return;
        }
        if (e instanceof DisplayEntity) {
            int picked = choice("gsp", tr("gui.entity.gizmo.space"), "gui.entity.gizmo.space.", GIZMO_SPACES, st.gizmoWorldSpace ? 1 : 0);
            st.gizmoWorldSpace = picked == 1;
        }
        note(tr("gui.entity.gizmo.position"));
        if (editableFloat3("ent_pos", pos, -30_000_000f, 30_000_000f, "%.2f")) {
            GuiEditorPackets.entityTransform(e.getUuid(), String.format(Locale.ROOT, "abs=1;pos=%.4f,%.4f,%.4f", pos[0], pos[1], pos[2]));
        }
        if (e instanceof ArmorStandEntity) {
            ImInt yaw = new ImInt(Math.floorMod(Math.round(turn[1]), 360));
            if (numberRow("ent_yaw", tr("gui.panel.display.yaw"), yaw, 0, 360)) {
                GuiEditorPackets.entityTransform(e.getUuid(), EntityGizmoMath.formatTurnSpec(new float[]{turn[0], yaw.get(), 0f}));
            }
        }
        if (shown.size() != null) {
            note(tr("gui.entity.gizmo.rotation"));
            if (editableFloat3("ent_rot", turn, -360f, 360f, "%.1f")) {
                GuiEditorPackets.entityTransform(e.getUuid(), EntityGizmoMath.formatTurnSpec(turn));
            }
            note(tr("gui.entity.gizmo.size"));
            if (editableFloat3("ent_size", size, 0.05f, 16f, "%.2f")) {
                GuiEditorPackets.entityTransform(e.getUuid(), EntityGizmoMath.formatSizeSpec(size));
            }
        }
        drawRelativeTransform(e);
        drawSteps(st);
        if (e instanceof DisplayEntity) {
            ImGui.separator();
            drawDisplay(e, st);
        } else if (e instanceof ArmorStandEntity) {
            ImGui.separator();
            drawStand(e, st);
        }
    }

    private void drawRelativeTransform(Entity e) {
        if (disclosure("##ent_rel", tr("gui.entity.gizmo.relative"), relativeOpen)) relativeOpen = !relativeOpen;
        if (!relativeOpen) return;
        note(tr("gui.entity.gizmo.rel_pos"));
        editableFloat3("ent_rpos", relPos, -1000f, 1000f, "%.2f");
        if (smallButton(tr("gui.panel.display.apply") + "##ent_rpos_apply")) {
            GuiEditorPackets.entityTransform(e.getUuid(),
                EntityGizmoMath.formatMoveDeltaSpec(relPos[0], relPos[1], relPos[2]));
            relPos[0] = relPos[1] = relPos[2] = 0f;
        }
        if (shown.size() != null) {
            note(tr("gui.entity.gizmo.rel_rot"));
            editableFloat3("ent_rrot", relRot, -360f, 360f, "%.1f");
            if (smallButton(tr("gui.panel.display.apply") + "##ent_rrot_apply")) {
                GuiEditorPackets.entityTransform(e.getUuid(),
                    String.format(Locale.ROOT, "rot=%.2f,%.2f,%.2f", relRot[0], relRot[1], relRot[2]));
                relRot[0] = relRot[1] = relRot[2] = 0f;
            }
            note(tr("gui.entity.gizmo.rel_scale"));
            editableFloat3("ent_rscl", relScale, 0.05f, 16f, "%.2f");
            if (smallButton(tr("gui.panel.display.apply") + "##ent_rscl_apply")) {
                GuiEditorPackets.entityTransform(e.getUuid(),
                    String.format(Locale.ROOT, "scale=%.4f,%.4f,%.4f", relScale[0], relScale[1], relScale[2]));
                relScale[0] = relScale[1] = relScale[2] = 1f;
            }
        }
    }

    /**
     * Compact icon action bar for the picked entity (Duplicate, Delete, Copy /summon, Edit NBT, Deselect),
     * rendered in the centered viewport action bar to match the selection action bar.
     */
    public static void drawActionBar(Entity e, EditorState st, int count, float btnSz, float gap, Consumer<String> openScreen) {
        if (iconTile("##ent_dup", GuiIconResources.icon16("copy"), btnSz, tr("gui.entity.gizmo.duplicate"), null, false)) {
            EntityGizmoController.duplicateSelected();
            st.showToast(tr("gui.entity.gizmo.duplicated"), false);
        }
        ImGui.sameLine(0, gap);
        if (iconTile("##ent_del", GuiIconResources.icon16("trash"), btnSz, tr("gui.common.delete"), null, false)) {
            EntityGizmoController.deleteSelected();
        }
        if (count == 1) {
            ImGui.sameLine(0, gap);
            if (iconTile("##ent_sum", GuiIconResources.icon16("command"), btnSz, tr("gui.entity.gizmo.copy_summon"), null, false)) {
                MinecraftClient.getInstance().keyboard.setClipboard(String.format(Locale.ROOT, "/summon %s %.3f %.3f %.3f",
                    Registries.ENTITY_TYPE.getId(e.getType()), e.getX(), e.getY(), e.getZ()));
                st.showToast(tr("gui.entity.gizmo.copied_summon"), false);
            }
            ImGui.sameLine(0, gap);
            if (iconTile("##ent_nbt", GuiIconResources.icon16("edit"), btnSz, tr("gui.entity.panel.nbt"), null, false)) {
                openScreen.accept(EditorScreenId.ENTITY_EDITOR.id);
            }
        }
        ImGui.sameLine(0, gap);
        if (iconTile("##ent_desel", GuiIconResources.icon16("deselect"), btnSz, tr("gui.entity.gizmo.deselect"), null, false)) {
            EntityGizmoController.deselect();
        }
    }

    /** Whether the gizmo snaps, and to what. */
    private void drawSteps(EditorState st) {
        if (disclosure("##ent_steps", tr("gui.entity.gizmo.steps"), stepsOpen)) stepsOpen = !stepsOpen;
        if (!stepsOpen) return;
        if (toggleSwitchRow("##ent_snap", tr("gui.entity.gizmo.rests"), st.gizmoRests)) st.gizmoRests = !st.gizmoRests;
        st.gizmoMoveStep = step("mv", "gui.entity.gizmo.step.move", st.gizmoMoveStep, 0.001f, 16f, "%.4f");
        st.gizmoTurnStep = step("tn", "gui.entity.gizmo.step.turn", st.gizmoTurnStep, 0.1f, 180f, "%.1f");
        st.gizmoSizeStep = step("sz", "gui.entity.gizmo.step.size", st.gizmoSizeStep, 0.001f, 4f, "%.3f");
        note(tr("gui.entity.gizmo.step.keys"));
    }

    private static double step(String id, String key, double now, float min, float max, String fmt) {
        ImFloat value = new ImFloat((float) now);
        return floatRow("step_" + id, tr(key), value, min, max, fmt) ? value.get() : now;
    }

    private void drawDisplay(Entity e, EditorState st) {
        String kind = kindOf(e);
        contentBox("sel", kind, content);
        if (primaryButton(tr("gui.panel.display.apply") + "##disp_ed")) {
            GuiEditorPackets.displayEdit(e.getUuid(), content.get(), Math.max(size[0], Math.max(size[1], size[2])),
                Math.floorMod(Math.round(e.getYaw()), 360));
        }
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.entity.gizmo.reset_transform") + "##disp_rst")) GuiEditorPackets.entityTransform(e.getUuid(), "reset=1");
        boolean text = "text".equals(kind);
        if (text) {
            int was = Math.max(0, ALIGNMENTS.indexOf(shown.options().getString("alignment")));
            int now = choice("sel_al", tr("gui.entity.display.align"), "gui.entity.align.", ALIGNMENTS, was);
            if (now != was) GuiEditorPackets.displayEditAdvanced(e.getUuid(), kind, "align=" + ALIGNMENTS.get(now));
        }

        if (!st.alwaysShowAllOptions && disclosure("##disp_adv_tog", tr("gui.entity.gizmo.advanced"), advancedOpen)) advancedOpen = !advancedOpen;
        if (!st.alwaysShowAllOptions && !advancedOpen) return;
        if (text) {
            ImInt width = new ImInt(lineWidth);
            if (stepperSliderInt("disp_lw", tr("gui.entity.display.line_width"), width, 40, 400, 200)) lineWidth = width.get();
            if (toggleSwitchRow("##dt_shd", tr("gui.entity.display.shadow"), textShadow)) textShadow = !textShadow;
            if (toggleSwitchRow("##dt_see", tr("gui.entity.display.see_through"), seeThrough)) seeThrough = !seeThrough;
            backdrop = choice("dt_bg", tr("gui.entity.display.backdrop"), "gui.entity.backdrop.", List.of("standard", "none", "color"), backdrop);
            if (backdrop == 2) drawBackdropColor();
        }
        if (toggleSwitchRow("##d_br", tr("gui.entity.display.full_bright"), fullBright)) fullBright = !fullBright;
        billboard = choice("dbb", tr("gui.entity.gizmo.billboard"), "gui.entity.billboard.", BILLBOARDS, billboard);
        ImFloat range = new ImFloat(viewRange);
        if (stepperSliderFloat("disp_vr", tr("gui.entity.gizmo.view_range"), range, 0.1f, 8.0f, "%.1f", 1)) viewRange = range.get();
        ImInt ticks = new ImInt(interpolation);
        if (stepperSliderInt("disp_ip", tr("gui.entity.gizmo.interpolation"), ticks, 0, 40)) interpolation = ticks.get();
        if (secondaryButton(tr("gui.entity.gizmo.apply_adv") + "##disp_adv_apply")) {
            String spec = String.format(Locale.ROOT, "billboard=%s;view_range=%.2f;interp=%d", BILLBOARDS.get(Math.max(0, billboard)), viewRange, interpolation)
                + (fullBright ? ";bright_b=15;bright_s=15" : ";bright_b=-1;bright_s=-1")
                + (text ? ";line_width=" + lineWidth + ";shadow=" + (textShadow ? 1 : 0) + ";see_through=" + (seeThrough ? 1 : 0)
                    + ";background=" + (backdrop == 0 ? "standard" : Integer.toHexString(backdrop == 1 ? 0 : backdropColor)) : "");
            GuiEditorPackets.displayEditAdvanced(e.getUuid(), kind, spec);
        }
    }

    private void drawBackdropColor() {
        float[] rgba = argbFloats(backdropColor);
        if (ImGui.colorEdit4("##dt_bgc", rgba, ImGuiColorEditFlags.NoInputs | ImGuiColorEditFlags.NoLabel | ImGuiColorEditFlags.AlphaPreview)) {
            backdropColor = Math.round(rgba[3] * 255f) << 24 | Math.round(rgba[0] * 255f) << 16 | Math.round(rgba[1] * 255f) << 8 | Math.round(rgba[2] * 255f);
        }
    }

    private void drawStand(Entity e, EditorState st) {
        int curJoint = EntityGizmoController.getSelectedJoint();
        if (e instanceof ArmorStandEntity) {
            if (textTab(tr("gui.entity.kind.armor_stand") + "##asj_none", curJoint < 0, false, null)) {
                EntityGizmoController.setSelectedJoint(-1);
                curJoint = -1;
            }
            for (int j = 0; j < JOINTS.length; j++) {
                if (j % 2 != 0) ImGui.sameLine(0, 6f);
                if (textTab(tr("gui.panel.entity.joint." + JOINTS[j]) + "##asj_" + j, curJoint == j, false, null)) {
                    EntityGizmoController.setSelectedJoint(j);
                    curJoint = j;
                }
            }
        }

        // Focused live joint editor: editing immediately applies to the armor stand
        if (curJoint >= 0 && curJoint < JOINTS.length) {
            note(tr("gui.entity.pose.joint_axes", tr("gui.panel.entity.joint." + JOINTS[curJoint])));
            float[] joint = {pose[curJoint * 3], pose[curJoint * 3 + 1], pose[curJoint * 3 + 2]};
            if (editableFloat3("jp_cur_" + curJoint, joint, -180f, 180f, "%.0f")) {
                System.arraycopy(joint, 0, pose, curJoint * 3, 3);
                applyStandPose(e);
            }
        }

        // Collapsible all-joints matrix (keeps the dock compact while preserving full batch editing)
        if (disclosure("##as_allj", tr("gui.entity.pose.all_joints"), allJointsOpen)) allJointsOpen = !allJointsOpen;
        if (allJointsOpen) {
            for (int j = 0; j < JOINTS.length; j++) {
                note(tr("gui.entity.pose.joint_axes", tr("gui.panel.entity.joint." + JOINTS[j])));
                float[] joint = {pose[j * 3], pose[j * 3 + 1], pose[j * 3 + 2]};
                if (editableFloat3("jp_" + j, joint, -180f, 180f, "%.0f")) {
                    System.arraycopy(joint, 0, pose, j * 3, 3);
                    applyStandPose(e);
                }
            }
        }

        // Collapsible stand flags (every toggle applies immediately)
        if (disclosure("##as_flags", tr("gui.entity.pose.flags"), flagsOpen)) flagsOpen = !flagsOpen;
        if (flagsOpen) {
            boolean flagChanged = false;
            if (toggleSwitchRow("##as_arms", tr("gui.entity_pose_modal.toggle.arms"), arms)) { arms = !arms; flagChanged = true; }
            if (toggleSwitchRow("##as_nbp", tr("gui.entity_pose_modal.toggle.no_plate"), noPlate)) { noPlate = !noPlate; flagChanged = true; }
            if (toggleSwitchRow("##as_sml", tr("gui.entity_pose_modal.toggle.small"), small)) { small = !small; flagChanged = true; }
            if (toggleSwitchRow("##as_inv", tr("gui.entity_pose_modal.toggle.invisible"), invisible)) { invisible = !invisible; flagChanged = true; }
            if (toggleSwitchRow("##as_ngr", tr("gui.entity_pose_modal.toggle.no_gravity"), noGravity)) { noGravity = !noGravity; flagChanged = true; }
            if (flagChanged) applyStandPose(e);
        }

        if (smallButton(tr("gui.entity.pose.reset") + "##as_reset")) {
            pose = new float[18];
            applyStandPose(e);
        }

        // Collapsible saved pose slots
        if (disclosure("##as_poses", tr("gui.slots.user_saved"), posesOpen)) posesOpen = !posesOpen;
        if (posesOpen) {
            ImGui.setNextItemWidth(Math.max(80f, ImGui.getContentRegionAvail().x - 24f));
            ImGui.inputTextWithHint("##ps_name", tr("gui.slots.save_name_hint"), poseName);
            ImGui.sameLine(0, 4f);
            if (iconButtonSized("##ps_save", GuiIconResources.icon16("plus"), 14f, tr("gui.common.save"), null, false)) {
                st.poseSlots.put(ImGuiOverlayPanels.slotName(poseName.get().trim(), "gui.entity.pose.default_slot_name", st.poseSlots.keySet()), pose.clone());
                EditorConfigPersistenceManager.saveSettings();
                poseName.set("");
            }
            Map<String, float[]> poses = st.poseSlots;
            if (poses.isEmpty()) note(tr("gui.entity.pose.empty_slots"));
            String picked = ImGuiOverlayPanels.drawSlots("psl", poses);
            if (picked != null && poses.get(picked).length == 18) {
                pose = poses.get(picked).clone();
                applyStandPose(e);
            }
        }
    }

    private void applyStandPose(Entity e) {
        GuiEditorPackets.entityPose(e.getUuid(), standNbt(arms, noPlate, small, invisible, noGravity, pose));
    }

    /** Reads the entity again when it changed in the world: the gizmo, an undo, another player. */
    private void read(Entity e) {
        EntityValues now = EntityValues.of(e);
        boolean other = !e.getUuid().equals(shownId);
        if (!other && now.equals(shown)) return;
        EntityValues was = other ? null : shown;
        shownId = e.getUuid();
        shown = now;
        pos = new float[]{(float) now.pos().x, (float) now.pos().y, (float) now.pos().z};
        turn = new float[]{now.turn().x, now.turn().y, now.turn().z};
        if (now.size() != null) size = new float[]{now.size().x, now.size().y, now.size().z};
        // content typed but not applied yet stays while only the place changes; so does a pose
        if (was == null || !was.content().equals(now.content())) content.set(now.content());
        if (was != null && was.options().equals(now.options())) return;
        if (e instanceof DisplayEntity) readDisplay(now.options());
        if (e instanceof ArmorStandEntity stand) readStand(stand);
    }

    private void readDisplay(NbtCompound now) {
        billboard = Math.max(0, BILLBOARDS.indexOf(now.getString("billboard")));
        viewRange = now.getFloat("view_range");
        interpolation = now.getInt("interpolation_duration");
        fullBright = now.contains("brightness") && now.getCompound("brightness").getInt("block") == 15;
        lineWidth = now.contains("line_width") ? now.getInt("line_width") : 200;
        textShadow = now.getBoolean("shadow");
        seeThrough = now.getBoolean("see_through");
        int color = now.getInt("background");
        backdrop = now.getBoolean("default_background") || color == 0x40000000 ? 0 : color >>> 24 == 0 ? 1 : 2;
        if (backdrop == 2) backdropColor = color;
    }

    private void readStand(ArmorStandEntity stand) {
        arms = stand.shouldShowArms();
        noPlate = stand.shouldHideBasePlate();
        small = stand.isSmall();
        invisible = stand.isInvisible();
        noGravity = stand.hasNoGravity();
        EulerAngle[] angles = {stand.getHeadRotation(), stand.getBodyRotation(), stand.getLeftArmRotation(),
            stand.getRightArmRotation(), stand.getLeftLegRotation(), stand.getRightLegRotation()};
        pose = new float[18];
        for (int j = 0; j < angles.length; j++) {
            pose[j * 3] = angles[j].getPitch();
            pose[j * 3 + 1] = angles[j].getYaw();
            pose[j * 3 + 2] = angles[j].getRoll();
        }
    }

    /** For tests: what the right panel shows ("selected": the entity's id; "content", "size"). */
    public String shown(String field) {
        if (shownId == null) return "";
        return switch (field) {
            case "selected" -> shownId.toString();
            case "content" -> content.get();
            case "align" -> shown.options().getString("alignment");
            case "size" -> String.format(Locale.ROOT, "%.2f", size[0]);
            default -> "";
        };
    }

    private static String kindOf(Entity e) {
        if (e instanceof DisplayEntity.BlockDisplayEntity) return "block";
        if (e instanceof DisplayEntity.ItemDisplayEntity) return "item";
        return e instanceof DisplayEntity ? "text" : "armor_stand";
    }

    private static String standNbt(boolean arms, boolean noPlate, boolean small, boolean invisible, boolean noGravity, float[] p) {
        StringBuilder out = new StringBuilder(String.format(Locale.ROOT, "{ShowArms:%db,NoBasePlate:%db,Small:%db,Invisible:%db,NoGravity:%db,Pose:{",
            arms ? 1 : 0, noPlate ? 1 : 0, small ? 1 : 0, invisible ? 1 : 0, noGravity ? 1 : 0));
        String[] keys = {"Head", "Body", "LeftArm", "RightArm", "LeftLeg", "RightLeg"};
        for (int j = 0; j < keys.length; j++) {
            out.append(String.format(Locale.ROOT, "%s%s:[%.0ff,%.0ff,%.0ff]", j == 0 ? "" : ",", keys[j], p[j * 3], p[j * 3 + 1], p[j * 3 + 2]));
        }
        return out.append("}}").toString();
    }
}
