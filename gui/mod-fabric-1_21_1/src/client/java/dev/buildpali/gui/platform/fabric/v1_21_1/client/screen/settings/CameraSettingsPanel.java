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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.leverRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.InputChord;
import io.wispforest.owo.ui.component.Components;
import net.minecraft.client.MinecraftClient;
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

        panel.child(buildMouseSection(state).getContainer());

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

    /**
     * The mouse: its scheme (what each drag and the wheel do; the key presets change keys only), which way the drags
     * go, and the drags the scheme gives, read from the same MouseScheme the viewport follows.
     */
    private static AccordionSection buildMouseSection(EditorState state) {
        AccordionSection acc = new AccordionSection(Text.translatable("gui.settings.mouse.header").getString(), true);
        FlowLayout body = acc.getBody();
        body.gap(3);
        String scheme = MouseScheme.normalize(state.mouseScheme);

        FlowLayout schemes = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        schemes.gap(4);
        for (String s : MouseScheme.SCHEMES) {
            boolean on = s.equals(scheme);
            var btn = Components.button(Text.translatable("gui.settings.mouse.scheme." + s), b -> {
                state.mouseScheme = s;
                EditorConfigPersistenceManager.autoSaveSettings();
                relayout();
            });
            size(btn, Sizing.expand(50), Sizing.fixed(18));
            btn.renderer(EditorStyle.chip(on));
            UIButtonStyler.markCustomRenderer(btn);
            tooltip(btn, Text.translatable("gui.settings.mouse.scheme." + s + ".tip"));
            schemes.child(w(btn));
        }
        body.child(schemes);

        body.child(pair(
            leverRow(Text.translatable("gui.settings.mouse.invert_x").getString(), () -> state.mouseInvertX, v -> {
                state.mouseInvertX = v;
                EditorConfigPersistenceManager.autoSaveSettings();
            }),
            leverRow(Text.translatable("gui.settings.mouse.invert_y").getString(), () -> state.mouseInvertY, v -> {
                state.mouseInvertY = v;
                EditorConfigPersistenceManager.autoSaveSettings();
            }),
            VerticalAlignment.CENTER));
        body.child(pair(
            leverRow(Text.translatable("gui.settings.mouse.pan_invert").getString(), () -> state.mousePanInvert, v -> {
                state.mousePanInvert = v;
                EditorConfigPersistenceManager.autoSaveSettings();
            }),
            leverRow(Text.translatable("gui.settings.mouse.dolly_invert").getString(), () -> state.mouseDollyInvert, v -> {
                state.mouseDollyInvert = v;
                EditorConfigPersistenceManager.autoSaveSettings();
            }),
            VerticalAlignment.CENTER));

        // what each drag does in this scheme: the key and the button as icons ([Ctrl] + middle button), the word in
        // its tooltip
        // the drags each scheme uses (the Minecraft one keeps Shift and Ctrl for flying: Alt is its camera key)
        String[][] drags = MouseScheme.BLENDER.equals(scheme)
            ? new String[][] { { "0", "", "drag.left" }, { "1", "", "drag.right" }, { "2", "", "drag.middle" },
                { "2", "shift", "drag.shift_middle" }, { "2", "ctrl", "drag.ctrl_middle" }, { "0", "alt", "drag.alt_left" } }
            : new String[][] { { "0", "", "drag.left" }, { "1", "", "drag.right" }, { "2", "", "drag.middle" },
                { "1", "alt", "drag.alt_right" }, { "0", "alt", "drag.alt_left" } };
        String[] buttonIcon = { "mouse_left", "mouse_right", "mouse_middle" };
        java.util.List<io.wispforest.owo.ui.core.Component> rows = new java.util.ArrayList<>();
        for (String[] d : drags) {
            int button = Integer.parseInt(d[0]);
            MouseScheme.Action a = MouseScheme.drag(scheme, button, "alt".equals(d[1]), "shift".equals(d[1]),
                "ctrl".equals(d[1]), true);
            String note = "drag.left".equals(d[2]) ? Text.translatable("gui.settings.mouse.no_tool").getString() : null;
            rows.add(chordRow(Text.translatable("gui.settings.mouse.action." + a.name().toLowerCase(java.util.Locale.ROOT)),
                InputChord.row(new String[]{ d[1] }, buttonIcon[button], note), Text.translatable("gui.settings.mouse." + d[2])));
        }
        rows.add(chordRow(Text.translatable(MouseScheme.wheelDollies(scheme) ? "gui.settings.mouse.action.dolly" : "gui.settings.cam.ctrl.speed"),
            InputChord.row(new String[0], "mouse_wheel", null), Text.translatable("gui.settings.mouse.wheel")));
        if (MouseScheme.altWheelDollies(scheme)) {
            rows.add(chordRow(Text.translatable("gui.settings.mouse.action.dolly_step"),
                InputChord.row(new String[]{ "alt" }, "mouse_wheel", null), Text.translatable("gui.settings.mouse.alt_wheel")));
        }
        for (int i = 0; i < rows.size(); i += 2) {
            body.child(pair(rows.get(i), i + 1 < rows.size() ? rows.get(i + 1) : null, VerticalAlignment.CENTER));
        }
        return acc;
    }

    /** An action and its chord: the name on the left, the keycaps and mouse icon on the right, the words in a tooltip. */
    private static FlowLayout chordRow(Text action, FlowLayout chord, Text words) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.verticalAlignment(VerticalAlignment.CENTER);
        var name = Components.label(action);
        name.color(io.wispforest.owo.ui.core.Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        name.horizontalSizing(Sizing.expand());
        row.child(name);
        row.child(chord);
        tooltip(row, words);
        return row;
    }

    private static void relayout() {
        MinecraftClient.getInstance().send(() -> {
            if (MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr) scr.relayoutSettingsModal();
        });
    }
}
