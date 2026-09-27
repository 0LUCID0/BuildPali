package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.function.BiFunction;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * Panel view for world environment (time, weather, gamerules), animated rebuild, capabilities, annotations, and saved views.
 */
public class WorldPanelView {

    public static void buildWorldView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.world.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.world.time").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.world.sunrise").getString(), b -> GuiEditorPackets.world("time", "0"),
            Text.translatable("gui.panel.world.noon").getString(), b -> GuiEditorPackets.world("time", "6000")));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.world.sunset").getString(), b -> GuiEditorPackets.world("time", "12000"),
            Text.translatable("gui.panel.world.midnight").getString(), b -> GuiEditorPackets.world("time", "18000")));
        content.child(infoLabel(Text.translatable("gui.panel.world.weather").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.world.clear").getString(), b -> GuiEditorPackets.world("weather", "clear"),
            Text.translatable("gui.panel.world.rain").getString(), b -> GuiEditorPackets.world("weather", "rain")));
        content.child(fullWidthBtn(Text.translatable("gui.panel.world.thunder").getString(),
            b -> GuiEditorPackets.world("weather", "thunder")));
        // One lever per game rule, showing where the rule stands (the server says on request and
        // after every change); on = the rule's true. Growth is random ticks: on = speed 3.
        GuiEditorPackets.world("rules", "");
        content.child(infoLabel(Text.translatable("gui.panel.world.freeze").getString()));
        String[][] rules = {
            {"doDaylightCycle", "gui.panel.world.rule.sun"},
            {"doWeatherCycle", "gui.panel.world.rule.weather"},
            {"doFireTick", "gui.panel.world.rule.fire"},
            {"doMobSpawning", "gui.panel.world.rule.mobs"},
            {"randomTickSpeed", "gui.panel.world.rule.ticks"},
        };
        for (String[] rule : rules) content.child(ruleLever(rule[0], rule[1]));

        content.child(infoLabel(Text.translatable("gui.panel.world.blocks").getString()));
        String[][] toggles = {
            {"doTileDrops", "gui.panel.world.rule.drops"},
            {"buildpaliDoBlockGravity", "gui.panel.world.rule.gravity"},
            {"buildpaliDoTrampleFarmland", "gui.panel.world.rule.trample"},
            {"buildpaliPlayerInvulnerability", "gui.panel.world.rule.invulnerable"},
        };
        for (String[] rule : toggles) content.child(ruleLever(rule[0], rule[1]));

        // Animated rebuild
        content.child(sectionHeader(Text.translatable("gui.panel.rebuild.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.rebuild.hint").getString()));
        EditorState rst = EditorState.get();
        content.child(buildSliderRow(Text.translatable("gui.panel.rebuild.speed").getString(), 1, 200,
            Math.clamp(AnimatedRebuild.speed, 1, 200),
            v -> AnimatedRebuild.speed = v));
        String[] orderKeys = {"bottom_up", "center_out", "random"};
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.rebuild.order.bottom_up").getString(),
            Text.translatable("gui.panel.rebuild.order.center_out").getString(),
            Text.translatable("gui.panel.rebuild.order.random").getString()
        }, i -> {
            var order = AnimatedRebuild.Order.values()[Math.min(i, orderKeys.length - 1)];
            if (rst.selectionPos1 == null || rst.selectionPos2 == null) {
                rst.showToast(Text.translatable("gui.panel.rebuild.no_selection").getString(), true);
                return;
            }
            int n = AnimatedRebuild.start(
                rst.selectionPos1, rst.selectionPos2, order, AnimatedRebuild.speed);
            rst.showToast(n < 0
                ? Text.translatable("gui.panel.rebuild.too_big", AnimatedRebuild.MAX_BLOCKS).getString()
                : Text.translatable("gui.panel.rebuild.started", n).getString(), n < 0);
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.rebuild.stop").getString(),
            b -> AnimatedRebuild.stop()));

        // Capabilities
        content.child(sectionHeader(Text.translatable("gui.panel.cap.header").getString()));
        String capOn = Text.translatable("gui.panel.sym.on").getString(), capOff = Text.translatable("gui.panel.sym.off").getString();
        BiFunction<String, Boolean, String> capLabel =
            (key, on) -> Text.translatable(key, on ? capOn : capOff).getString();
        content.child(halfBtnRow(
            capLabel.apply("gui.panel.cap.reach", CapabilityState.infiniteReach), b -> {
                CapabilityState.setInfiniteReach(!CapabilityState.infiniteReach);
                if (onRebuild != null) onRebuild.run();
            },
            capLabel.apply("gui.panel.cap.bulldozer", CapabilityState.bulldozer), b -> {
                CapabilityState.bulldozer = !CapabilityState.bulldozer;
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(halfBtnRow(
            capLabel.apply("gui.panel.cap.fast_place", CapabilityState.fastPlace), b -> {
                CapabilityState.fastPlace = !CapabilityState.fastPlace;
                if (onRebuild != null) onRebuild.run();
            },
            capLabel.apply("gui.panel.cap.angel", CapabilityState.angelPlacement), b -> {
                CapabilityState.angelPlacement = !CapabilityState.angelPlacement;
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(halfBtnRow(
            capLabel.apply("gui.panel.cap.replace", CapabilityState.replaceMode), b -> {
                CapabilityState.replaceMode = !CapabilityState.replaceMode;
                if (onRebuild != null) onRebuild.run();
            },
            capLabel.apply("gui.panel.cap.tinker", CapabilityState.tinker), b -> {
                CapabilityState.tinker = !CapabilityState.tinker;
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(fullWidthBtn(capLabel.apply("gui.panel.cap.force", CapabilityState.forcePlace), b -> {
            CapabilityState.forcePlace = !CapabilityState.forcePlace;
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(capLabel.apply("gui.panel.cap.no_clip", CapabilityState.noClip), b -> {
            CapabilityState.setNoClip(!CapabilityState.noClip);
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(capLabel.apply("gui.panel.cap.phantom", CapabilityState.phantom), b -> {
            CapabilityState.setPhantom(!CapabilityState.phantom);
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(capLabel.apply("gui.panel.cap.no_updates", CapabilityState.noUpdates), b -> {
            CapabilityState.setNoUpdates(!CapabilityState.noUpdates);
            if (onRebuild != null) onRebuild.run();
        }));

        // Annotations
        content.child(sectionHeader(Text.translatable("gui.panel.notes.header").getString()));
        var noteBox = Components.textBox(Sizing.fill(100), "");
        noteBox.setMaxLength(64);
        noteBox.setSuggestion(Text.translatable("gui.panel.notes.hint").getString());
        noteBox.onChanged().subscribe(v -> noteBox.setSuggestion(v == null || v.isEmpty()
            ? Text.translatable("gui.panel.notes.hint").getString() : null));
        content.child(w(noteBox));
        boolean shown = AnnotationStore.isVisible();
        content.child(halfBtnRow(
            Text.translatable("gui.panel.notes.add").getString(), b -> {
                BlockPos at = CommandContextHelper.getCrosshairTarget();
                if (at == null) {
                    EditorState.get().showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                    return;
                }
                if (AnnotationStore.add(noteBox.getText(), at)
                        && onRebuild != null) onRebuild.run();
            },
            Text.translatable(shown ? "gui.panel.notes.hide" : "gui.panel.notes.show").getString(), b -> {
                AnnotationStore.setVisible(!shown);
                if (onRebuild != null) onRebuild.run();
            }));
        for (var note : AnnotationStore.list()) {
            content.child(halfBtnRow(
                "✎ " + note.text(), b -> { },
                Text.translatable("gui.panel.views.delete").getString(), b -> {
                    AnnotationStore.remove(note);
                    if (onRebuild != null) onRebuild.run();
                }));
        }

        // Saved views
        content.child(sectionHeader(Text.translatable("gui.panel.views.header").getString()));
        var viewName = Components.textBox(Sizing.fill(100), "view_1");
        content.child(w(viewName));
        content.child(fullWidthBtn(Text.translatable("gui.panel.views.save").getString(), b -> {
            if (SavedViewStore.save(viewName.getText())) {
                EditorState.get().showToast(Text.translatable("gui.panel.views.saved", viewName.getText().trim()).getString(), false);
            }
            if (onRebuild != null) onRebuild.run();
        }));
        var views = SavedViewStore.list();
        if (views.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.views.none").getString()));
        for (var v : views) {
            content.child(halfBtnRow(
                "▶ " + v.name(), b -> {
                    if (!SavedViewStore.go(v.name())) {
                        EditorState.get().showToast(Text.translatable("gui.panel.views.elsewhere").getString(), true);
                    }
                },
                Text.translatable("gui.panel.views.delete").getString(), b -> {
                    SavedViewStore.delete(v.name());
                    if (onRebuild != null) onRebuild.run();
                }));
        }
    }

    /** A lever for game rule {@code rule}; its tooltip names the rule. */
    private static FlowLayout ruleLever(String rule, String labelKey) {
        boolean ticks = "randomTickSpeed".equals(rule);
        FlowLayout row = leverRow(Text.translatable(labelKey).getString(),
            () -> WorldRuleStore.on(rule),
            on -> {
                String value = ticks ? (on ? "3" : "0") : String.valueOf(on);
                WorldRuleStore.assume(rule, value);
                GuiEditorPackets.world("rule", rule + "=" + value);
            });
        row.children().get(0).tooltip(Text.literal("/gamerule " + rule));
        return row;
    }

    // ── Forwarding for full backward compatibility ──

    public static void buildBiomeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BiomePanelView.buildBiomeView(content, mainScreen, onRebuild);
    }

    public static String biomeName(String id) {
        return BiomePanelView.biomeName(id);
    }
}
