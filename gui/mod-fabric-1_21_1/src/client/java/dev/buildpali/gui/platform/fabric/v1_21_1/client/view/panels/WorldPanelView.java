package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.RuleTileGrid;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import java.util.List;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDial;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;


import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * Panel view for world environment (time, weather, gamerules), animated rebuild, capabilities, annotations, and saved views.
 */
public class WorldPanelView {

    /** The time dial's component id (the harness drags it). */
    public static final String TIME_DIAL_ID = "world-time-dial";
    /** The rule tiles' component id (the harness clicks them). */
    public static final String RULE_GRID_ID = "world-rule-tiles";
    /** The building aids' tiles (the harness clicks them). */
    public static final String CAP_GRID_ID = "world-cap-tiles";

    public static void buildWorldView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.world.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.world.time").getString()));
        // the dial: noon at the top, midnight at the bottom, sunrise and sunset on the sides (marks to click); wind
        // the handle, or type the hour, minute or ticks in the middle (arrows step them); the weather in its corner
        // under the ring: the time flows / the weather changes (game rules, as the levers below)
        var dial = TimeDial.panel(TIME_DIAL_ID, ticks -> GuiEditorPackets.world("time", String.valueOf(ticks)),
            weather -> GuiEditorPackets.world("weather", weather), WorldRuleStore::on, (rule, on) -> {
                WorldRuleStore.assume(rule, String.valueOf(on));
                GuiEditorPackets.world("rule", rule + "=" + on);
            });
        content.child(dial);
        // One tile per game rule, showing where the rule stands (the server says on request and after every
        // change); on = the rule's true. Growth is random ticks: on = speed 3. (The time's and the weather's own
        // changes: the switches under the dial.)
        GuiEditorPackets.world("rules", "");
        content.child(infoLabel(Text.translatable("gui.panel.world.rules").getString()));
        var tiles = new RuleTileGrid(List.of(
            new RuleTileGrid.Group("gui.panel.world.freeze", List.of(
                ruleTile("doFireTick", "rule_fire", "gui.panel.world.rule.fire"),
                ruleTile("doMobSpawning", "rule_mobs", "gui.panel.world.rule.mobs"),
                ruleTile("randomTickSpeed", "rule_growth", "gui.panel.world.rule.ticks"))),
            new RuleTileGrid.Group("gui.panel.world.blocks", List.of(
                ruleTile("doTileDrops", "rule_drops", "gui.panel.world.rule.drops"),
                ruleTile("buildpaliDoBlockGravity", "rule_gravity", "gui.panel.world.rule.gravity"),
                ruleTile("buildpaliDoTrampleFarmland", "rule_trample", "gui.panel.world.rule.trample"),
                ruleTile("buildpaliPlayerInvulnerability", "rule_invulnerable", "gui.panel.world.rule.invulnerable")))));
        tiles.id(RULE_GRID_ID);
        content.child(tiles);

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
        // one tile each, in three groups (they read the state every frame, so nothing needs rebuilding)
        var caps = new RuleTileGrid(List.of(
            new RuleTileGrid.Group("gui.panel.cap.group.place", List.of(
                capTile("angel", () -> CapabilityState.angelPlacement, v -> CapabilityState.angelPlacement = v),
                capTile("replace", () -> CapabilityState.replaceMode, v -> CapabilityState.replaceMode = v),
                capTile("force", () -> CapabilityState.forcePlace, v -> CapabilityState.forcePlace = v),
                capTile("fast_place", () -> CapabilityState.fastPlace, v -> CapabilityState.fastPlace = v))),
            new RuleTileGrid.Group("gui.panel.cap.group.hand", List.of(
                capTile("reach", () -> CapabilityState.infiniteReach, CapabilityState::setInfiniteReach),
                capTile("bulldozer", () -> CapabilityState.bulldozer, v -> CapabilityState.bulldozer = v),
                capTile("tinker", () -> CapabilityState.tinker, v -> CapabilityState.tinker = v))),
            new RuleTileGrid.Group("gui.panel.cap.group.body", List.of(
                capTile("no_clip", () -> CapabilityState.noClip, CapabilityState::setNoClip),
                capTile("phantom", () -> CapabilityState.phantom, CapabilityState::setPhantom),
                capTile("no_updates", () -> CapabilityState.noUpdates, CapabilityState::setNoUpdates)))));
        caps.id(CAP_GRID_ID);
        content.child(caps);

        // Annotations
        content.child(sectionHeader(Text.translatable("gui.panel.notes.header").getString()));
        var noteBox = Components.textBox(Sizing.fill(100), "");
        noteBox.setMaxLength(64);
        noteBox.setSuggestion(Text.translatable("gui.panel.notes.hint").getString());
        noteBox.onChanged().subscribe(v -> noteBox.setSuggestion(v == null || v.isEmpty()
            ? Text.translatable("gui.panel.notes.hint").getString() : null));
        content.child(w(noteBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.notes.add").getString(), b -> {
            BlockPos at = CommandContextHelper.getCrosshairTarget();
            if (at == null) {
                EditorState.get().showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                return;
            }
            if (AnnotationStore.add(noteBox.getText(), at)
                    && onRebuild != null) onRebuild.run();
        }));
        content.child(leverRow(Text.translatable("gui.panel.notes.visible").getString(),
            AnnotationStore::isVisible, AnnotationStore::setVisible));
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

    /** A building aid's tile: id {@code name}, icon cap_{@code name}, named by gui.panel.cap.{@code name}. */
    private static RuleTileGrid.Tile capTile(String name, java.util.function.Supplier<Boolean> on,
                                             java.util.function.Consumer<Boolean> set) {
        return new RuleTileGrid.Tile(name, GuiIconResources.icon16("cap_" + name), "gui.panel.cap." + name, on, set);
    }

    /** A tile for game rule {@code rule}: shown as the server last said, set at once (the server then answers). */
    private static RuleTileGrid.Tile ruleTile(String rule, String icon, String labelKey) {
        boolean ticks = "randomTickSpeed".equals(rule);
        return new RuleTileGrid.Tile(rule, GuiIconResources.icon16(icon), labelKey, () -> WorldRuleStore.on(rule), on -> {
            String value = ticks ? (on ? "3" : "0") : String.valueOf(on);
            WorldRuleStore.assume(rule, value);
            GuiEditorPackets.world("rule", rule + "=" + value);
        });
    }

    // ── Forwarding for full backward compatibility ──

    public static void buildBiomeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BiomePanelView.buildBiomeView(content, mainScreen, onRebuild);
    }

    public static String biomeName(String id) {
        return BiomePanelView.biomeName(id);
    }
}
