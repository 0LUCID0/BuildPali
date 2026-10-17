package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Locale;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * Right-sidebar Entity Manager ({@code ENTITY_MANAGER}).
 */
public class EntityManagerPanelView {

    private static int entityScanRadius = 16;
    private static String entityFilterType = "all";

    private static int standHeadPitch = 0, standHeadYaw = 0, standHeadRoll = 0;
    private static int standBodyPitch = 0, standBodyYaw = 0, standBodyRoll = 0;
    private static int standRArmPitch = -15, standRArmYaw = 0, standRArmRoll = 10;
    private static int standLArmPitch = 0, standLArmYaw = 0, standLArmRoll = -10;
    private static int standRLegPitch = 0, standRLegYaw = 0, standRLegRoll = 0;
    private static int standLLegPitch = 0, standLLegYaw = 0, standLLegRoll = 0;
    private static int selectedJoint = 0; // 0: Head, 1: Body, 2: R Arm, 3: L Arm, 4: R Leg, 5: L Leg
    private static boolean standShowArms = true;
    private static boolean standNoBase = true;
    private static boolean standSmall = false;

    public static void buildEntityManagerView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.entity.header").getString()));

        content.child(new EntityInspectorCanvases.LiveEntityRadarCanvas(
            () -> entityScanRadius, () -> entityFilterType, f -> entityFilterType = f));

        content.child(buildSliderRow(Text.translatable("gui.panel.entity.radius").getString(), 2, 64, entityScanRadius, "m", v -> entityScanRadius = v));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.entity.actions_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.entity.count_btn").getString(),
                b -> GuiEditorPackets.entityCount(entityFilterType, entityScanRadius, CommandContextHelper.getCrosshairTarget(), false),
            Text.translatable("gui.panel.entity.kill_radius_btn").getString(),
                b -> GuiEditorPackets.entityRemove(entityFilterType, entityScanRadius, CommandContextHelper.getCrosshairTarget(), false)
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.entity.kill_sel_btn").getString(),
                b -> GuiEditorPackets.entityRemove(entityFilterType, entityScanRadius, null, true),
            Text.translatable("gui.panel.entity.kill_items_btn").getString(),
                b -> GuiEditorPackets.entityRemove("items", entityScanRadius, CommandContextHelper.getCrosshairTarget(), false)
        ));

        content.child(separator());
        content.child(fullWidthBtn("★ " + Text.translatable("gui.entity_pose_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openEntityPoseModal();
        }));

        FlowLayout folded = Containers.verticalFlow(Sizing.fill(100), Sizing.content());

        folded.child(sectionHeader(Text.translatable("gui.panel.entity.spawn_header").getString()));
        FlowLayout spawnRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        spawnRow1.gap(2);
        var villagerBtn = Components.button(Text.translatable("entity.minecraft.villager"), b -> summonAtCrosshair("minecraft:villager", ""));
        size(villagerBtn, Sizing.expand(33), Sizing.fixed(20));
        var zombieBtn = Components.button(Text.translatable("entity.minecraft.zombie"), b -> summonAtCrosshair("minecraft:zombie", ""));
        size(zombieBtn, Sizing.expand(33), Sizing.fixed(20));
        var armorStandBtn = Components.button(Text.translatable("entity.minecraft.armor_stand"), b -> summonAtCrosshair("minecraft:armor_stand", ""));
        size(armorStandBtn, Sizing.expand(34), Sizing.fixed(20));
        spawnRow1.child(w(villagerBtn));
        spawnRow1.child(w(zombieBtn));
        spawnRow1.child(w(armorStandBtn));
        folded.child(spawnRow1);

        FlowLayout spawnRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        spawnRow2.gap(2);
        var displayBtn = Components.button(Text.translatable("entity.minecraft.block_display"),
            b -> summonAtCrosshair("minecraft:block_display", "{block_state:{Name:\"minecraft:stone\"}}"));
        size(displayBtn, Sizing.expand(50), Sizing.fixed(20));
        var textDisplayBtn = Components.button(Text.translatable("entity.minecraft.text_display"),
            b -> summonAtCrosshair("minecraft:text_display", "{text:'\"BuildPali\"',billboard:\"center\"}"));
        size(textDisplayBtn, Sizing.expand(50), Sizing.fixed(20));
        spawnRow2.child(w(displayBtn));
        spawnRow2.child(w(textDisplayBtn));
        folded.child(spawnRow2);

        folded.child(sectionHeader(Text.translatable("gui.entity_pose_modal.title").getString()));
        folded.child(new EntityInspectorCanvases.LiveArmorStandMannequinCanvas(
            () -> selectedJoint, j -> selectedJoint = j,
            () -> new int[]{standHeadPitch, standBodyPitch, standRArmPitch, standLArmPitch, standRLegPitch, standLLegPitch},
            onRebuild));

        folded.child(halfBtnRow(
            Text.translatable("gui.panel.entity.preset.salute").getString(), b -> {
                standHeadPitch = -5; standHeadYaw = 0; standHeadRoll = 0;
                standBodyPitch = 0; standBodyYaw = 0; standBodyRoll = 0;
                standRArmPitch = -115; standRArmYaw = 45; standRArmRoll = 25;
                standLArmPitch = 0; standLArmYaw = 0; standLArmRoll = -5;
                standRLegPitch = 0; standRLegYaw = 0; standRLegRoll = 0;
                standLLegPitch = 0; standLLegYaw = 0; standLLegRoll = 0;
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.entity.preset.run").getString(), b -> {
                standHeadPitch = 0; standHeadYaw = 0; standHeadRoll = 0;
                standBodyPitch = 15; standBodyYaw = 0; standBodyRoll = 0;
                standRArmPitch = -45; standRArmYaw = 0; standRArmRoll = 10;
                standLArmPitch = 45; standLArmYaw = 0; standLArmRoll = -10;
                standRLegPitch = 45; standRLegYaw = 0; standRLegRoll = 0;
                standLLegPitch = -45; standLLegYaw = 0; standLLegRoll = 0;
                if (onRebuild != null) onRebuild.run();
            }
        ));
        folded.child(halfBtnRow(
            "⚔ " + Text.translatable("gui.panel.entity.preset.combat").getString(), b -> {
                standHeadPitch = -5; standHeadYaw = -10; standHeadRoll = 0;
                standBodyPitch = 5; standBodyYaw = -15; standBodyRoll = 0;
                standRArmPitch = -75; standRArmYaw = 35; standRArmRoll = 0;
                standLArmPitch = -45; standLArmYaw = -20; standLArmRoll = -15;
                standRLegPitch = 20; standRLegYaw = 0; standRLegRoll = 5;
                standLLegPitch = -20; standLLegYaw = 0; standLLegRoll = -5;
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.entity.preset.sit").getString(), b -> {
                standHeadPitch = 0; standHeadYaw = 0; standHeadRoll = 0;
                standBodyPitch = 0; standBodyYaw = 0; standBodyRoll = 0;
                standRArmPitch = -15; standRArmYaw = 0; standRArmRoll = 10;
                standLArmPitch = -15; standLArmYaw = 0; standLArmRoll = -10;
                standRLegPitch = -90; standRLegYaw = 10; standRLegRoll = 0;
                standLLegPitch = -90; standLLegYaw = -10; standLLegRoll = 0;
                if (onRebuild != null) onRebuild.run();
            }
        ));

        int curPitch, curYaw, curRoll;
        switch (selectedJoint) {
            case 1 -> { curPitch = standBodyPitch; curYaw = standBodyYaw; curRoll = standBodyRoll; }
            case 2 -> { curPitch = standRArmPitch; curYaw = standRArmYaw; curRoll = standRArmRoll; }
            case 3 -> { curPitch = standLArmPitch; curYaw = standLArmYaw; curRoll = standLArmRoll; }
            case 4 -> { curPitch = standRLegPitch; curYaw = standRLegYaw; curRoll = standRLegRoll; }
            case 5 -> { curPitch = standLLegPitch; curYaw = standLLegYaw; curRoll = standLLegRoll; }
            default -> { curPitch = standHeadPitch; curYaw = standHeadYaw; curRoll = standHeadRoll; }
        }

        folded.child(buildSliderRow(Text.translatable("gui.panel.entity.slider.pitch").getString(), -180, 180, curPitch, "°", v -> {
            switch (selectedJoint) {
                case 1 -> standBodyPitch = v;
                case 2 -> standRArmPitch = v;
                case 3 -> standLArmPitch = v;
                case 4 -> standRLegPitch = v;
                case 5 -> standLLegPitch = v;
                default -> standHeadPitch = v;
            }
        }));
        folded.child(buildSliderRow(Text.translatable("gui.panel.entity.slider.yaw").getString(), -180, 180, curYaw, "°", v -> {
            switch (selectedJoint) {
                case 1 -> standBodyYaw = v;
                case 2 -> standRArmYaw = v;
                case 3 -> standLArmYaw = v;
                case 4 -> standRLegYaw = v;
                case 5 -> standLLegYaw = v;
                default -> standHeadYaw = v;
            }
        }));
        folded.child(buildSliderRow(Text.translatable("gui.panel.entity.slider.roll").getString(), -180, 180, curRoll, "°", v -> {
            switch (selectedJoint) {
                case 1 -> standBodyRoll = v;
                case 2 -> standRArmRoll = v;
                case 3 -> standLArmRoll = v;
                case 4 -> standRLegRoll = v;
                case 5 -> standLLegRoll = v;
                default -> standHeadRoll = v;
            }
        }));

        folded.child(leverRow(Text.translatable("gui.panel.entity.show_arms").getString(),
            () -> standShowArms, v -> standShowArms = v));
        folded.child(leverRow(Text.translatable("gui.panel.entity.no_base").getString(),
            () -> standNoBase, v -> standNoBase = v));

        folded.child(fullWidthBtn("★ " + Text.translatable("gui.panel.entity.summon_pose").getString(), b -> {
            BlockPos targetPos = CommandContextHelper.getCrosshairTarget();
            if (targetPos == null) targetPos = BlockPos.ORIGIN;
            String poseSnbt = String.format(
                Locale.ROOT,
                "{ShowArms:%db,NoBasePlate:%db,NoGravity:1b,Small:%db,Invisible:0b,Pose:{" +
                    "Head:[%df,%df,%df]," +
                    "Body:[%df,%df,%df]," +
                    "RightArm:[%df,%df,%df]," +
                    "LeftArm:[%df,%df,%df]," +
                    "RightLeg:[%df,%df,%df]," +
                    "LeftLeg:[%df,%df,%df]" +
                    "}}",
                standShowArms ? 1 : 0, standNoBase ? 1 : 0, standSmall ? 1 : 0,
                standHeadPitch, standHeadYaw, standHeadRoll,
                standBodyPitch, standBodyYaw, standBodyRoll,
                standRArmPitch, standRArmYaw, standRArmRoll,
                standLArmPitch, standLArmYaw, standLArmRoll,
                standRLegPitch, standRLegYaw, standRLegRoll,
                standLLegPitch, standLLegYaw, standLLegRoll
            );
            boolean sent = GuiEditorPackets.entitySummon("minecraft:armor_stand", targetPos.up(), poseSnbt);
            EditorState.get().showToast(Text.translatable(sent ? "gui.entity_pose_modal.status.spawned" : "gui.toast.pattern_too_long",
                targetPos.up().toShortString()).getString(), !sent);
        }));

        foldSections(folded, content, "inspector.entity", Set.of(), onRebuild);
    }

    private static void summonAtCrosshair(String entityId, String snbt) {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target == null) {
            EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            return;
        }
        GuiEditorPackets.entitySummon(entityId, target.up(), snbt);
    }
}
