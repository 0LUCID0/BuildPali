package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildScaledSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;

/**
 * Settings: the editor camera (F4). Its flight speed and how much holding the sprint key speeds
 * it up; the camera modes, pivot, lens and noclip rows that were here set nothing and are gone.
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
        bodyFlight.child(flightSpeedRow);

        var shiftRow = buildScaledSliderRow(Text.translatable("gui.settings.cam.shift_mult.label").getString(), 20, 80, (int) Math.round(state.shiftSpeedMultiplier * 10.0), 0.1, 1, Text.translatable("gui.settings.cam.shift_mult.unit").getString(), v -> state.shiftSpeedMultiplier = v / 10.0);
        tooltip(shiftRow, Text.translatable("gui.settings.cam.shift_mult.tip"));
        bodyFlight.child(shiftRow);

        panel.child(accFlight.getContainer());
        return panel;
    }
}
