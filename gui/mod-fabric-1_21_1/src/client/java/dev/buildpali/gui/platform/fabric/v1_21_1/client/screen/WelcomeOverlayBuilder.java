package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.*;
import java.util.function.Consumer;

@Environment(EnvType.CLIENT)
public final class WelcomeOverlayBuilder {

    private WelcomeOverlayBuilder() {}

    public static void setup(FlowLayout rootLayout) {
        if (rootLayout == null) return;

        FlowLayout overlay = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        overlay.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        overlay.surface(Surface.flat(0xEE080808));
        overlay.positioning(Positioning.absolute(0, 0));

        FlowLayout card = AdaptiveContainer.fluidCard(0.50, 240, 480);
        card.surface(Surface.flat(0xFF1E1E1E));
        card.padding(Insets.of(15));
        card.gap(10);
        card.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

        card.child(Components.label(Text.literal("BuildPali Viewport & Creation Setup"))
            .color(Color.ofArgb(0xFF4A9EFF))
            .sizing(Sizing.content(), Sizing.content()));

        card.child(Components.label(Text.translatable("gui.welcome.subtitle"))
            .color(Color.ofArgb(0xFFC8C8C8))
            .sizing(Sizing.content(), Sizing.content()));

        String[] cameraOptions = {
            "Minecraft / Unreal (WASD)",
            "Maya / Unity (Alt+Drag)",
            "Blender (MMB+Drag)"
        };
        FlowLayout cameraCombo = buildWelcomeComboBox(
            Text.translatable("gui.welcome.camera_style").getString(),
            cameraOptions,
            0,
            index -> {
                var state = EditorState.get();
                if (index == 0) state.activeCameraMode = EditorState.CameraControlMode.SCROLL_SPEED;
                else if (index == 1) state.activeCameraMode = EditorState.CameraControlMode.ORBIT;
                else state.activeCameraMode = EditorState.CameraControlMode.STANDARD;
            }
        );
        card.child(cameraCombo);

        String[] placeOptions = {
            "Standard Raycast",
            "Distance-Lock Raycast",
            "Drag Line/Box (SketchUp)"
        };
        FlowLayout placeCombo = buildWelcomeComboBox(
            Text.translatable("gui.welcome.place_style").getString(),
            placeOptions,
            0,
            index -> {
                var state = EditorState.get();
                if (index == 0) state.activePlaceMode = EditorState.BlockPlaceMode.STANDARD;
                else if (index == 1) state.activePlaceMode = EditorState.BlockPlaceMode.DISTANCE_LOCKED;
                else state.activePlaceMode = EditorState.BlockPlaceMode.DRAG_LINE;
            }
        );
        card.child(placeCombo);

        card.child(Components.label(Text.literal(" ")));

        FlowLayout confirmRow = Containers.horizontalFlow(Sizing.fixed(200), Sizing.fixed(24));
        confirmRow.gap(6);
        confirmRow.alignment(HorizontalAlignment.LEFT, VerticalAlignment.CENTER);

        var confirmBtn = Components.button(Text.literal("✔"), b -> {
            var state = EditorState.get();
            state.isControlConfigured = true;
            PanelConfig.saveWelcomeConfig(
                true, state.activeCameraMode.name(), state.activePlaceMode.name()
            );
            rootLayout.removeChild(overlay);
        });
        size(confirmBtn, Sizing.fixed(20), Sizing.fixed(20));
        OwoCompat.tooltip(confirmBtn, Text.translatable("gui.welcome.confirm_and_start"));

        confirmRow.child(w(confirmBtn));
        confirmRow.child(Components.label(Text.translatable("gui.welcome.confirm_and_start")).color(Color.ofArgb(0xFFFFFFFF)));
        card.child(confirmRow);

        overlay.child(card);
        rootLayout.child(overlay);
    }

    private static FlowLayout buildWelcomeComboBox(
            String labelText,
            String[] options,
            int initialIndex,
            Consumer<Integer> onSelect) {

        FlowLayout container = Containers.verticalFlow(Sizing.fixed(200), Sizing.content());
        container.gap(2);

        container.child(Components.label(Text.literal(labelText))
                .color(Color.ofArgb(0xFFBBBBBB)).sizing(Sizing.fill(), Sizing.content()));

        FlowLayout selectRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        selectRow.gap(4);
        selectRow.alignment(HorizontalAlignment.LEFT, VerticalAlignment.CENTER);

        ButtonComponent selectBtn = Components.button(Text.literal("▼"), b -> {});
        size(selectBtn, Sizing.fixed(18), Sizing.fixed(18));
        OwoCompat.tooltip(selectBtn, Text.literal(labelText + ": " + options[initialIndex]));

        var selectedLabel = Components.label(Text.literal(options[initialIndex]));
        selectedLabel.color(Color.ofArgb(0xFFE5E5EA));

        selectRow.child(w(selectBtn));
        selectRow.child(w(selectedLabel));
        container.child(selectRow);

        FlowLayout optionsPanel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        optionsPanel.surface(Surface.flat(0xFF151515));
        optionsPanel.padding(Insets.of(2));
        optionsPanel.gap(2);

        for (int i = 0; i < options.length; i++) {
            final int index = i;
            String opt = options[i];

            FlowLayout optRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            optRow.gap(4);
            optRow.alignment(HorizontalAlignment.LEFT, VerticalAlignment.CENTER);

            ButtonComponent optBtn = Components.button(Text.literal("•"), b -> {
                selectedLabel.text(Text.literal(opt));
                OwoCompat.tooltip(selectBtn, Text.literal(labelText + ": " + opt));
                onSelect.accept(index);
                container.removeChild(optionsPanel);
            });
            size(optBtn, Sizing.fixed(18), Sizing.fixed(18));
            OwoCompat.tooltip(optBtn, Text.translatable("gui.welcome.select_opt", opt));

            optRow.child(w(optBtn));
            optRow.child(Components.label(Text.literal(opt)).color(Color.ofArgb(0xFF9CA3AF)));
            optionsPanel.child(optRow);
        }


        selectBtn.onPress(b -> {
            if (container.children().contains(optionsPanel)) {
                container.removeChild(optionsPanel);
            } else {
                container.child(optionsPanel);
            }
        });

        return container;
    }
}
