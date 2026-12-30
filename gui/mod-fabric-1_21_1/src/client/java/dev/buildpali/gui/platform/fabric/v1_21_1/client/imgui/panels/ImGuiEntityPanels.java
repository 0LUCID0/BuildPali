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
    private boolean arms = true;
    private boolean noPlate;
    private boolean small;
    private boolean invisible;
    private boolean noGravity = true;
    private float[] pose = new float[18];
    private final ImString poseName = new ImString("", 48);

    // ── left dock ──

    public void drawWorkspace(EditorState st) {
        note(tr("gui.entity.workspace.create"));
        for (int i = 0; i < KINDS.size(); i++) {
            String kind = KINDS.get(i);
            if (i > 0) ImGui.sameLine(0, 4f);
            if (actionTile("##ew_" + kind, GuiIconResources.icon16(icon(kind)), kindName(kind), null, placing(st, kind))) toggleKind(st, kind);
        }
        note(tr(st.entityPlacing ? "gui.entity.workspace.place_hint" : "gui.entity.workspace.pick_hint"));
        if ("armor_stand".equals(st.displayKind)) drawNewStand(st);
        else drawNewDisplay(st);

        ImGui.separator();
        readNear();
        note(tr("gui.panel.entity.nearby_count", near.size()));
        Set<UUID> picked = new HashSet<>();
        for (Entity e : EntityGizmoController.getSelected()) picked.add(e.getUuid());
        for (int i = 0; i < near.size(); i++) {
            Near n = near.get(i);
            if (listRow(n.label(), n.away(), "##near_" + i, picked.contains(n.id()))) {
                EntityGizmoController.pick(n.id(), Screen.hasShiftDown());
            }
        }
        if (near.isEmpty()) note(tr("gui.entity.workspace.none_near"));
        ImGui.separator();
        if (actionTile("##ent_butcher", GuiIconResources.icon16("butcher"), tr("gui.entity.butcher_items"),
            "/bp near remove entity items", false)) {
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

    // ── right panel ──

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
        drawActions(e, st, count);
        drawSteps(st);
        if (count > 1) {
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
        if (e instanceof DisplayEntity) {
            ImGui.separator();
            drawDisplay(e, st);
        } else if (e instanceof ArmorStandEntity) {
            ImGui.separator();
            drawStand(e, st);
        }
        ImGui.separator();
        if (secondaryButton(tr("gui.entity.panel.nbt") + "##ent_nbt")) openScreen.accept(EditorScreenId.ENTITY_EDITOR.id);
    }

    private static void drawActions(Entity e, EditorState st, int count) {
        if (smallButton(tr("gui.entity.gizmo.duplicate") + "##ent_dup")) {
            EntityGizmoController.duplicateSelected();
            st.showToast(tr("gui.entity.gizmo.duplicated"), false);
        }
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.common.delete") + "##ent_del")) EntityGizmoController.deleteSelected();
        if (count == 1) ImGui.sameLine(0, 4f);
        if (count == 1 && smallButton(tr("gui.entity.gizmo.copy_summon") + "##ent_sum")) {
            MinecraftClient.getInstance().keyboard.setClipboard(String.format(Locale.ROOT, "/summon %s %.3f %.3f %.3f",
                Registries.ENTITY_TYPE.getId(e.getType()), e.getX(), e.getY(), e.getZ()));
            st.showToast(tr("gui.entity.gizmo.copied_summon"), false);
        }
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.entity.gizmo.deselect") + "##ent_desel")) EntityGizmoController.deselect();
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
        if (toggleSwitchRow("##as_arms", tr("gui.entity_pose_modal.toggle.arms"), arms)) arms = !arms;
        if (toggleSwitchRow("##as_nbp", tr("gui.entity_pose_modal.toggle.no_plate"), noPlate)) noPlate = !noPlate;
        if (toggleSwitchRow("##as_sml", tr("gui.entity_pose_modal.toggle.small"), small)) small = !small;
        if (toggleSwitchRow("##as_inv", tr("gui.entity_pose_modal.toggle.invisible"), invisible)) invisible = !invisible;
        if (toggleSwitchRow("##as_ngr", tr("gui.entity_pose_modal.toggle.no_gravity"), noGravity)) noGravity = !noGravity;
        for (int j = 0; j < JOINTS.length; j++) {
            note(tr("gui.entity.pose.joint_axes", tr("gui.panel.entity.joint." + JOINTS[j])));
            float[] joint = {pose[j * 3], pose[j * 3 + 1], pose[j * 3 + 2]};
            if (editableFloat3("jp_" + j, joint, -180f, 180f, "%.0f")) System.arraycopy(joint, 0, pose, j * 3, 3);
        }
        if (primaryButton(tr("gui.entity.gizmo.apply_pose") + "##as_apply_sel")) {
            GuiEditorPackets.entityPose(e.getUuid(), standNbt(arms, noPlate, small, invisible, noGravity, pose));
        }
        ImGui.sameLine(0, 8f);
        if (smallButton(tr("gui.entity.pose.reset") + "##as_reset")) pose = new float[18];

        note(tr("gui.slots.user_saved"));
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
        if (picked != null && poses.get(picked).length == 18) pose = poses.get(picked).clone();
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
