package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.RuleTileGrid;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WorldSlice;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.BedDetail;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailHeader;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.SteveDetail;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ServerDetail;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.MobDetail;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.FarmDetail;
import io.wispforest.owo.ui.container.Containers;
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
    /** The cross-section's component id (the harness clicks its things). */
    public static final String SLICE_ID = "world-slice";
    /** Whether the clock's screen (the dial) is shown in the picture's place. */
    private static boolean dialOpen;
    /** The clock screen's header (its ← folds the dial back into the picture). */
    public static final String CLOCK_HEADER_ID = "world-clock-header";
    /** The detail screen shown in place of the picture ("bed"), or null for the picture. */
    private static String detail;
    /** The detail screen each thing in the picture opens (the farmland and the snow share the field's). */
    private static final java.util.Map<String, String> DETAIL_OF = java.util.Map.of("bed", "bed", "ticks", "farm", "snow", "farm",
        "steve", "steve", "mobs", "mobs", "server", "server");
    /** A detail screen's component ids start with this (its boxes: DETAIL_ID + "-" + the box). */
    public static final String DETAIL_ID = "world-detail";

    /** Shows the clock's screen or the picture (the harness opens it before using it; the panel then has to be rebuilt). */
    public static void setDialOpen(boolean open) {
        dialOpen = open;
    }
    /** The building aids' tiles (the harness clicks them). */
    public static final String CAP_GRID_ID = "world-cap-tiles";

    public static void buildWorldView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.world.header").getString()));
        // the rules as one picture, a cross-section of a world: each rule a thing in it, in colour when on (a click
        // flips it); things with more to set open their detail screen in its place. Shown as the server last said (it says when the
        // panel opens and after every change)
        GuiEditorPackets.world("rules", "");
        FlowLayout scene = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        FlowLayout drawer = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(1));   // under the picture: where a scroll to its foot goes
        drawer.id(SLICE_ID + "-drawer");
        content.child(scene);
        content.child(drawer);
        fillScene(scene, drawer);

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

    /** The random tick speed the farmland turns back on to: the last one it was switched off from (the game's 3 at first). */
    private static int lastTickSpeed = 3;

    /** Sets a rule from the panel: shown at once, then as the server answers. Random ticks: on = the speed it had. */
    private static void setRule(String rule, boolean on) {
        String value = String.valueOf(on);
        if ("randomTickSpeed".equals(rule)) {
            if (!on) {
                Integer n = WorldRuleStore.number(rule);
                if (n != null && n > 0) lastTickSpeed = n;
            }
            value = on ? String.valueOf(lastTickSpeed) : "0";
        }
        WorldRuleStore.assume(rule, value);
        GuiEditorPackets.world("rule", rule + "=" + value);
    }

    /**
     * The picture, or a detail screen in its place: the clock's (the dial, when the open sky is clicked) or the one of
     * the thing clicked (the bed: its numbers as boxes, its scene showing them). A detail screen's ← brings the picture
     * back.
     */
    private static void fillScene(FlowLayout scene, FlowLayout drawer) {
        dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliDockManager.dropFocusIn(scene);
        scene.clearChildren();
        if (dialOpen) {   // the clock: a header with ← over the dial (the minute, the ticks, winding through days)
            var header = new DetailHeader("gui.panel.world.slice.clock", () -> {
                dialOpen = false;
                fillScene(scene, drawer);
            });
            header.id(CLOCK_HEADER_ID);
            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            row.horizontalAlignment(io.wispforest.owo.ui.core.HorizontalAlignment.CENTER);
            row.child(header);
            scene.child(row);
            scene.child(TimeDial.panel(TIME_DIAL_ID, ticks -> GuiEditorPackets.world("time", String.valueOf(ticks)),
                weather -> GuiEditorPackets.world("weather", weather), WorldRuleStore::on, WorldPanelView::setRule));
            return;
        }
        if (detail != null) {
            Runnable back = () -> {
                detail = null;
                fillScene(scene, drawer);
            };
            DetailScreen screen = switch (detail) {
                case "farm" -> new FarmDetail(WorldRuleStore::number, WorldRuleStore::on, WorldPanelView::setValue, back);
                case "mobs" -> new MobDetail(WorldRuleStore::number, WorldRuleStore::on, WorldPanelView::setValue, back);
                case "server" -> new ServerDetail(WorldRuleStore::number, WorldRuleStore::on, WorldPanelView::setValue, back);
                case "steve" -> new SteveDetail(WorldRuleStore::number, WorldRuleStore::on, WorldPanelView::setValue, back, capsGrid());
                default -> new BedDetail(WorldRuleStore::number, WorldRuleStore::on, WorldPanelView::setValue, back);
            };
            var built = screen.build(DETAIL_ID);
            screen.id(DETAIL_ID);
            scene.child(built);
            return;
        }
        var slice = new WorldSlice(WorldRuleStore::on, WorldRuleStore::number, WorldPanelView::setRule, id -> {
            String screen = DETAIL_OF.get(id);
            if (screen != null) {   // a thing with more to set opens its detail screen in place of the picture
                detail = screen;
                fillScene(scene, drawer);
            }
        }, () -> detail, ticks -> GuiEditorPackets.world("time", String.valueOf(ticks)),
            weather -> GuiEditorPackets.world("weather", weather), () -> {
                dialOpen = true;   // the open sky: the clock's screen in the picture's place
                fillScene(scene, drawer);
            }, () -> dialOpen);
        slice.id(SLICE_ID);
        scene.child(slice);
    }

    /** Sets a rule to a value from a detail screen: "true"/"false" for an on/off rule, else a count. */
    private static void setValue(String rule, String value) {
        if (value.equals("true") || value.equals("false")) {
            setRule(rule, Boolean.parseBoolean(value));
            return;
        }
        WorldRuleStore.assume(rule, value);
        GuiEditorPackets.world("rule", rule + "=" + value);
    }

    /** Opens a detail screen (or the picture, for null) before the panel is built: for the harness. */
    public static void setDetail(String id) {
        detail = id;
    }

    /** The building aids, one tile each in three groups (under Steve's detail screen). */
    private static RuleTileGrid capsGrid() {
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
        return caps;
    }

    // ── Forwarding for full backward compatibility ──

    public static void buildBiomeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BiomePanelView.buildBiomeView(content, mainScreen, onRebuild);
    }

    public static String biomeName(String id) {
        return BiomePanelView.biomeName(id);
    }
}
