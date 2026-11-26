package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildScaledSliderRow;
import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsLayout.keyRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsLayout.pair;

/**
 * Settings: the editor camera (F4). Its flight speed and how much holding the sprint key speeds it up, side by
 * side, and the keys that fly it: the bound ones read from their bindings, the fixed flight keys as the code reads
 * them. The camera modes, pivot, lens and noclip rows that were here set nothing and are gone.
 */
public final class CameraSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        AccordionSection accFlight = new AccordionSection(Text.translatable("gui.settings.cam.sec.flight").getString(), true);
        FlowLayout bodyFlight = accFlight.getBody();

        var flightSpeedRow = buildScaledSliderRow(Text.translatable("gui.settings.cam.flight_speed.label").getString(), 1, 160, (int) Math.round(state.flightSpeed * 10.0), 0.1, 1, Text.translatable("gui.settings.cam.flight_speed.unit").getString(), v -> {
            state.flightSpeed = v / 10.0;
            FirstPersonToolMode.setFlightSpeedMultiplier((float) state.flightSpeed);
        });
        tooltip(flightSpeedRow, Text.translatable("gui.settings.cam.flight_speed.tip"));
        flightSpeedRow.padding(Insets.of(0));   // the shared slider row is inset 4 px

        var shiftRow = buildScaledSliderRow(Text.translatable("gui.settings.cam.shift_mult.label").getString(), 20, 80, (int) Math.round(state.shiftSpeedMultiplier * 10.0), 0.1, 1, Text.translatable("gui.settings.cam.shift_mult.unit").getString(), v -> state.shiftSpeedMultiplier = v / 10.0);
        tooltip(shiftRow, Text.translatable("gui.settings.cam.shift_mult.tip"));
        shiftRow.padding(Insets.of(0));

        bodyFlight.child(pair(flightSpeedRow, shiftRow, VerticalAlignment.TOP));
        panel.child(accFlight.getContainer());

        // ── the keys that fly it ──
        AccordionSection accKeys = new AccordionSection(Text.translatable("gui.settings.cam.sec.controls").getString(), true);
        FlowLayout bodyKeys = accKeys.getBody();
        bodyKeys.gap(2);
        var keys = BuildPaliKeybindingManager.get();
        Text cameraKey = GuiEventHandler.inGameKeyNames()[4];   // the editor camera binding (Minecraft's Controls)
        bodyKeys.child(pair(
            keyRow(Text.translatable("gui.settings.cam.ctrl.toggle"), cameraKey),
            keyRow(Text.translatable("gui.settings.cam.ctrl.speed"), Text.translatable("gui.settings.cam.ctrl.wheel")),
            VerticalAlignment.CENTER));
        // W/A/S/D, Space, Left Shift and Left Ctrl are read as fixed keys (EditorCameraFlightHandler)
        bodyKeys.child(pair(
            keyRow(Text.translatable("gui.settings.cam.ctrl.move"), Text.literal("W A S D")),
            keyRow(Text.translatable("gui.settings.cam.ctrl.updown"), Text.translatable("gui.settings.cam.ctrl.updown_keys")),
            VerticalAlignment.CENTER));
        bodyKeys.child(pair(
            keyRow(Text.translatable("gui.settings.cam.ctrl.boost"), Text.translatable("gui.settings.cam.ctrl.boost_key")),
            keyRow(Text.translatable("gui.key.precision_zoom"), Text.literal(keys.getDisplay("precision_zoom"))),
            VerticalAlignment.CENTER));
        bodyKeys.child(pair(
            keyRow(Text.translatable("gui.key.camera_teleport"), Text.literal(keys.getDisplay("camera_teleport"))),
            keyRow(Text.translatable("gui.key.camera_return"), Text.literal(keys.getDisplay("camera_return"))),
            VerticalAlignment.CENTER));
        panel.child(accKeys.getContainer());
        return panel;
    }
}
