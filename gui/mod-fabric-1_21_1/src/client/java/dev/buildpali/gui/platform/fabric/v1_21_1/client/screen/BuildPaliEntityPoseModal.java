package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import org.lwjgl.glfw.GLFW;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🧍 아머스탠드 3축 관절 포징 스튜디오 모달 (BuildPaliEntityPoseModal)
 */
public final class BuildPaliEntityPoseModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private LabelComponent statusLabel;

    private int headPitch = 0, headYaw = 0, headRoll = 0;
    private int bodyPitch = 0, bodyYaw = 0, bodyRoll = 0;
    private int rArmPitch = -15, rArmYaw = 0, rArmRoll = 10;
    private int lArmPitch = 0, lArmYaw = 0, lArmRoll = -10;
    private int rLegPitch = 0, rLegYaw = 0, rLegRoll = 0;
    private int lLegPitch = 0, lLegYaw = 0, lLegRoll = 0;

    private boolean showArms = true;
    private boolean noBasePlate = true;
    private boolean noGravity = true;
    private boolean isSmall = false;
    private boolean isInvisible = false;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliEntityPoseModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
    }

    public FlowLayout buildModal() {
        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) {
            sw = win.getScaledWidth();
            sh = win.getScaledHeight();
        }

        overlay = Containers.verticalFlow(Sizing.fixed(sw), Sizing.fixed(sh));
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK);
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            if (btn == 0 && onClose != null) {
                onClose.run();
                return true;
            }
            return false;
        });

        FlowLayout root = AdaptiveContainer.autoCard(0.85, 0.85, 540, 720, 380, 520);
        root.surface(Surface.flat(0xF0181A20));
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);
        root.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                if (onClose != null) onClose.run();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                spawnOrApplyArmorStand();
                playClickSound();
                return true;
            }
            return false;
        });

        // 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(8));

        LabelComponent title = Components.label(Text.literal("🧍 " + Text.translatable("gui.entity_pose_modal.title").getString()));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.literal("  [" + Text.translatable("gui.entity_pose_modal.status_precision").getString() + "]"));
        statusLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        ButtonComponent closeBtn = Components.button(Text.literal("✕"), btn -> {
            if (onClose != null) onClose.run();
        });
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));

        header.child(w(title));
        header.child(w(statusLabel));
        header.child(w(spacer));
        header.child(w(closeBtn));
        root.child(header);

        // 프리셋 바
        FlowLayout presetBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetBar.verticalAlignment(VerticalAlignment.CENTER);
        presetBar.margins(Insets.bottom(8));
        presetBar.gap(4);

        LabelComponent pLbl = Components.label(Text.translatable("gui.entity_pose_modal.preset_label"));
        pLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetBar.child(w(pLbl));

        ButtonComponent pStand = Components.button(Text.literal("🧍 " + Text.translatable("gui.entity_pose_modal.preset.standing").getString()), b -> loadPoseStanding());
        size(pStand, Sizing.content(), Sizing.fixed(18));
        presetBar.child(w(pStand));

        ButtonComponent pRun = Components.button(Text.literal("🏃 " + Text.translatable("gui.entity_pose_modal.preset.running").getString()), b -> loadPoseRunning());
        size(pRun, Sizing.content(), Sizing.fixed(18));
        presetBar.child(w(pRun));

        ButtonComponent pSword = Components.button(Text.literal("⚔️ " + Text.translatable("gui.entity_pose_modal.preset.combat").getString()), b -> loadPoseSword());
        size(pSword, Sizing.content(), Sizing.fixed(18));
        presetBar.child(w(pSword));

        ButtonComponent pSalute = Components.button(Text.literal("🫡 " + Text.translatable("gui.entity_pose_modal.preset.salute").getString()), b -> loadPoseSalute());
        size(pSalute, Sizing.content(), Sizing.fixed(18));
        presetBar.child(w(pSalute));

        ButtonComponent pSit = Components.button(Text.literal("🪑 " + Text.translatable("gui.entity_pose_modal.preset.sitting").getString()), b -> loadPoseSitting());
        size(pSit, Sizing.content(), Sizing.fixed(18));
        presetBar.child(w(pSit));

        root.child(presetBar);

        // 속성 토글 바
        FlowLayout toggleBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        toggleBar.surface(Surface.flat(0x30000000));
        toggleBar.padding(Insets.of(4));
        toggleBar.margins(Insets.bottom(8));
        toggleBar.gap(6);
        toggleBar.verticalAlignment(VerticalAlignment.CENTER);

        ButtonComponent tArms = Components.button(Text.literal((showArms ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.arms").getString()), b -> {
            showArms = !showArms;
            b.setMessage(Text.literal((showArms ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.arms").getString()));
        });
        size(tArms, Sizing.content(), Sizing.fixed(18));
        toggleBar.child(w(tArms));

        ButtonComponent tPlate = Components.button(Text.literal((noBasePlate ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.no_plate").getString()), b -> {
            noBasePlate = !noBasePlate;
            b.setMessage(Text.literal((noBasePlate ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.no_plate").getString()));
        });
        size(tPlate, Sizing.content(), Sizing.fixed(18));
        toggleBar.child(w(tPlate));

        ButtonComponent tGrav = Components.button(Text.literal((noGravity ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.no_gravity").getString()), b -> {
            noGravity = !noGravity;
            b.setMessage(Text.literal((noGravity ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.no_gravity").getString()));
        });
        size(tGrav, Sizing.content(), Sizing.fixed(18));
        toggleBar.child(w(tGrav));

        ButtonComponent tSmall = Components.button(Text.literal((isSmall ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.small").getString()), b -> {
            isSmall = !isSmall;
            b.setMessage(Text.literal((isSmall ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.small").getString()));
        });
        size(tSmall, Sizing.content(), Sizing.fixed(18));
        toggleBar.child(w(tSmall));

        ButtonComponent tInvis = Components.button(Text.literal((isInvisible ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.invisible").getString()), b -> {
            isInvisible = !isInvisible;
            b.setMessage(Text.literal((isInvisible ? "☑ " : "☐ ") + Text.translatable("gui.entity_pose_modal.toggle.invisible").getString()));
        });
        size(tInvis, Sizing.content(), Sizing.fixed(18));
        toggleBar.child(w(tInvis));

        root.child(toggleBar);

        // 6개 관절 3축 회전 컨트롤 (스크롤)
        FlowLayout jointList = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        jointList.gap(4);

        jointList.child(buildJointRow(Text.translatable("gui.panel.entity.joint.head").getString() + " (Head)", headPitch, headYaw, headRoll, (p, y, r) -> { headPitch = p; headYaw = y; headRoll = r; }));
        jointList.child(buildJointRow(Text.translatable("gui.panel.entity.joint.body").getString() + " (Body)", bodyPitch, bodyYaw, bodyRoll, (p, y, r) -> { bodyPitch = p; bodyYaw = y; bodyRoll = r; }));
        jointList.child(buildJointRow(Text.translatable("gui.panel.entity.joint.right_arm").getString() + " (Right Arm)", rArmPitch, rArmYaw, rArmRoll, (p, y, r) -> { rArmPitch = p; rArmYaw = y; rArmRoll = r; }));
        jointList.child(buildJointRow(Text.translatable("gui.panel.entity.joint.left_arm").getString() + " (Left Arm)", lArmPitch, lArmYaw, lArmRoll, (p, y, r) -> { lArmPitch = p; lArmYaw = y; lArmRoll = r; }));
        jointList.child(buildJointRow(Text.translatable("gui.panel.entity.joint.right_leg").getString() + " (Right Leg)", rLegPitch, rLegYaw, rLegRoll, (p, y, r) -> { rLegPitch = p; rLegYaw = y; rLegRoll = r; }));
        jointList.child(buildJointRow(Text.translatable("gui.panel.entity.joint.left_leg").getString() + " (Left Leg)", lLegPitch, lLegYaw, lLegRoll, (p, y, r) -> { lLegPitch = p; lLegYaw = y; lLegRoll = r; }));

        ScrollContainer<FlowLayout> jointScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), jointList);
        jointScroll.surface(Surface.flat(0x20000000));
        jointScroll.padding(Insets.of(6));
        root.child(w(jointScroll));

        // 하단 실행 버튼
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        ButtonComponent spawnBtn = Components.button(Text.literal("✨ " + Text.translatable("gui.entity_pose_modal.spawn_btn").getString()), b -> {
            spawnOrApplyArmorStand();
            playClickSound();
        });
        size(spawnBtn, Sizing.content(), Sizing.fixed(22));
        footer.child(w(spawnBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = Components.button(Text.literal(Text.translatable("gui.modal.close").getString()), b -> {
            if (onClose != null) onClose.run();
        });
        size(closeBottomBtn, Sizing.fixed(60), Sizing.fixed(22));
        footer.child(w(closeBottomBtn));

        root.child(footer);

        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    interface JointCallback {
        void onChange(int pitch, int yaw, int roll);
    }

    private FlowLayout buildJointRow(String name, int p, int y, int r, JointCallback cb) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        row.surface(Surface.flat(0x35101520));
        row.padding(Insets.of(2, 2, 6, 6));
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(8);

        LabelComponent nameLbl = Components.label(Text.literal(name));
        nameLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        size(nameLbl, Sizing.fixed(140), Sizing.fixed(16));
        row.child(w(nameLbl));

        // Pitch X
        row.child(w(Components.label(Text.literal("X: ")).color(Color.ofRgb(0xFF6B6B))));
        TextBoxComponent pBox = Components.textBox(Sizing.fixed(40));
        pBox.text(String.valueOf(p));
        size(pBox, Sizing.fixed(40), Sizing.fixed(18));
        row.child(w(pBox));

        // Yaw Y
        row.child(w(Components.label(Text.literal("Y: ")).color(Color.ofRgb(0x55FF55))));
        TextBoxComponent yBox = Components.textBox(Sizing.fixed(40));
        yBox.text(String.valueOf(y));
        size(yBox, Sizing.fixed(40), Sizing.fixed(18));
        row.child(w(yBox));

        // Roll Z
        row.child(w(Components.label(Text.literal("Z: ")).color(Color.ofRgb(0x4A90E2))));
        TextBoxComponent rBox = Components.textBox(Sizing.fixed(40));
        rBox.text(String.valueOf(r));
        size(rBox, Sizing.fixed(40), Sizing.fixed(18));
        row.child(w(rBox));

        Runnable updateCb = () -> {
            try {
                int np = Integer.parseInt(pBox.getText().trim());
                int ny = Integer.parseInt(yBox.getText().trim());
                int nr = Integer.parseInt(rBox.getText().trim());
                cb.onChange(np, ny, nr);
            } catch (Exception ignored) {}
        };

        pBox.onChanged().subscribe(v -> updateCb.run());
        yBox.onChanged().subscribe(v -> updateCb.run());
        rBox.onChanged().subscribe(v -> updateCb.run());

        return row;
    }

    private void loadPoseStanding() {
        headPitch = 0; headYaw = 0; headRoll = 0;
        bodyPitch = 0; bodyYaw = 0; bodyRoll = 0;
        rArmPitch = -10; rArmYaw = 0; rArmRoll = 10;
        lArmPitch = -10; lArmYaw = 0; lArmRoll = -10;
        rLegPitch = 0; rLegYaw = 0; rLegRoll = 0;
        lLegPitch = 0; lLegYaw = 0; lLegRoll = 0;
        showStatus(Text.translatable("gui.entity_pose_modal.status.standing").getString(), 0x55FF55);
    }

    private void loadPoseRunning() {
        headPitch = -10; headYaw = 0; headRoll = 0;
        bodyPitch = 15; bodyYaw = 0; bodyRoll = 0;
        rArmPitch = -55; rArmYaw = 0; rArmRoll = 10;
        lArmPitch = 45; lArmYaw = 0; lArmRoll = -10;
        rLegPitch = 45; rLegYaw = 0; rLegRoll = 0;
        lLegPitch = -45; lLegYaw = 0; lLegRoll = 0;
        showStatus(Text.translatable("gui.entity_pose_modal.status.running").getString(), 0x55FF55);
    }

    private void loadPoseSword() {
        headPitch = -5; headYaw = -10; headRoll = 0;
        bodyPitch = 5; bodyYaw = -15; bodyRoll = 0;
        rArmPitch = -75; rArmYaw = 35; rArmRoll = 0;
        lArmPitch = -45; lArmYaw = -20; lArmRoll = -15;
        rLegPitch = 20; rLegYaw = 0; rLegRoll = 5;
        lLegPitch = -20; lLegYaw = 0; lLegRoll = -5;
        showStatus(Text.translatable("gui.entity_pose_modal.status.combat").getString(), 0x55FF55);
    }

    private void loadPoseSalute() {
        headPitch = -5; headYaw = 0; headRoll = 0;
        bodyPitch = 0; bodyYaw = 0; bodyRoll = 0;
        rArmPitch = -115; rArmYaw = 45; rArmRoll = 25;
        lArmPitch = 0; lArmYaw = 0; lArmRoll = -5;
        rLegPitch = 0; rLegYaw = 0; rLegRoll = 0;
        lLegPitch = 0; lLegYaw = 0; lLegRoll = 0;
        showStatus(Text.translatable("gui.entity_pose_modal.status.salute").getString(), 0x55FF55);
    }

    private void loadPoseSitting() {
        headPitch = 0; headYaw = 0; headRoll = 0;
        bodyPitch = 0; bodyYaw = 0; bodyRoll = 0;
        rArmPitch = -15; rArmYaw = 0; rArmRoll = 10;
        lArmPitch = -15; lArmYaw = 0; lArmRoll = -10;
        rLegPitch = -90; rLegYaw = 10; rLegRoll = 0;
        lLegPitch = -90; lLegYaw = -10; lLegRoll = 0;
        showStatus(Text.translatable("gui.entity_pose_modal.status.sitting").getString(), 0x55FF55);
    }

    private void spawnOrApplyArmorStand() {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target == null) target = BlockPos.ORIGIN;

        String poseSnbt = String.format(
                "{ShowArms:%db,NoBasePlate:%db,NoGravity:%db,Small:%db,Invisible:%db,Pose:{" +
                        "Head:[%df,%df,%df]," +
                        "Body:[%df,%df,%df]," +
                        "RightArm:[%df,%df,%df]," +
                        "LeftArm:[%df,%df,%df]," +
                        "RightLeg:[%df,%df,%df]," +
                        "LeftLeg:[%df,%df,%df]" +
                        "}}",
                showArms ? 1 : 0, noBasePlate ? 1 : 0, noGravity ? 1 : 0, isSmall ? 1 : 0, isInvisible ? 1 : 0,
                headPitch, headYaw, headRoll,
                bodyPitch, bodyYaw, bodyRoll,
                rArmPitch, rArmYaw, rArmRoll,
                lArmPitch, lArmYaw, lArmRoll,
                rLegPitch, rLegYaw, rLegRoll,
                lLegPitch, lLegYaw, lLegRoll
        );

        // the editor packet, as the player's own /summon (their permission applies)
        dev.buildpali.gui.integration.GuiEditorPackets.entitySummon("minecraft:armor_stand", target.up(), poseSnbt);
        showStatus(Text.translatable("gui.entity_pose_modal.status.spawned", target.up().toShortString()).getString(), 0x55FF55);
    }

    private void showStatus(String msg, int colorRgb) {
        if (statusLabel != null) {
            statusLabel.text(Text.literal("  " + msg));
            statusLabel.color(Color.ofRgb(colorRgb));
        }
    }

    private void playClickSound() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
