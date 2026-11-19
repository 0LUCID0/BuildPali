package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliDockManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.BedDetail;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailHeader;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.FarmDetail;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.MobDetail;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.RuleTileGrid;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ServerDetail;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.SteveDetail;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WorldSlice;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.util.Identifier;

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
    private static final Map<String, String> DETAIL_OF = Map.of("bed", "bed", "ticks", "farm", "snow", "farm",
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
        GuiEditorPackets.world("rules", "");
        FlowLayout scene = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        FlowLayout drawer = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(1));
        drawer.id(SLICE_ID + "-drawer");
        content.child(scene);
        content.child(drawer);
        fillScene(scene, drawer);

        // Animated rebuild
        content.child(sectionHeader(Text.translatable("gui.panel.rebuild.header").getString()));
        content.child(new WorldTelemetryCanvases.LiveRebuildTelemetryCanvas());
        content.child(infoLabel(Text.translatable("gui.panel.rebuild.hint").getString()));
        EditorState rst = EditorState.get();
        content.child(buildSliderRow(Text.translatable("gui.panel.rebuild.speed").getString(), 1, 200,
            Math.clamp(AnimatedRebuild.speed, 1, 200),
            v -> AnimatedRebuild.speed = v));
        String[] orderKeys = {"bottom_up", "center_out", "random"};
        Identifier[] orderIcons = {GuiIconResources.ARROW_UP, GuiIconResources.CENTER, GuiIconResources.NOISE};
        FlowLayout orderRow = iconRow(3);
        for (int oi = 0; oi < orderKeys.length; oi++) {
            final int idx = oi;
            orderRow.child(w(squareIconBtn(orderIcons[oi], 22, "world.rebuild." + orderKeys[oi],
                    Text.translatable("gui.panel.rebuild.order." + orderKeys[oi]), b -> {
                        var order = AnimatedRebuild.Order.values()[Math.min(idx, orderKeys.length - 1)];
                        if (rst.selectionPos1 == null || rst.selectionPos2 == null) {
                            rst.showToast(Text.translatable("gui.panel.rebuild.no_selection").getString(), true);
                            return;
                        }
                        int n = AnimatedRebuild.start(
                            rst.selectionPos1, rst.selectionPos2, order, AnimatedRebuild.speed);
                        rst.showToast(n < 0
                            ? Text.translatable("gui.panel.rebuild.too_big", AnimatedRebuild.MAX_BLOCKS).getString()
                            : Text.translatable("gui.panel.rebuild.started", n).getString(), n < 0);
                    })));
        }
        orderRow.child(w(squareSemanticBtn(GuiIconResources.STOP, 22, "world.rebuild.stop",
                Text.translatable("gui.panel.rebuild.stop"),
                0xFF991B1B, 0xFFDC2626, 0xFF7F1D1D, b -> AnimatedRebuild.stop())));
        content.child(orderRow);

        // Annotations & Saved Views Telemetry
        content.child(sectionHeader(Text.translatable("gui.panel.notes.header").getString()));
        content.child(new WorldTelemetryCanvases.LiveCameraWaypointCanvas());
        FlowLayout noteInputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        noteInputRow.gap(3);
        noteInputRow.verticalAlignment(VerticalAlignment.CENTER);
        var noteBox = Components.textBox(Sizing.expand(), "");
        noteBox.setMaxLength(64);
        noteBox.setSuggestion(Text.translatable("gui.panel.notes.hint").getString());
        noteBox.onChanged().subscribe(v -> noteBox.setSuggestion(v == null || v.isEmpty()
            ? Text.translatable("gui.panel.notes.hint").getString() : null));
        noteInputRow.child(w(noteBox));
        noteInputRow.child(w(squareIconBtn(GuiIconResources.PLUS, 20, "world.notes.add",
                Text.translatable("gui.panel.notes.add"), b -> {
                    BlockPos at = CommandContextHelper.getCrosshairTarget();
                    if (at == null) {
                        EditorState.get().showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                        return;
                    }
                    if (AnnotationStore.add(noteBox.getText(), at)
                            && onRebuild != null) onRebuild.run();
                })));
        content.child(noteInputRow);
        content.child(leverRow(Text.translatable("gui.panel.notes.visible").getString(),
            AnnotationStore::isVisible, AnnotationStore::setVisible));
        for (var note : AnnotationStore.list()) {
            FlowLayout nRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
            nRow.gap(2);
            nRow.verticalAlignment(VerticalAlignment.CENTER);
            var nBtn = Components.button(Text.literal(note.text()),
                    b -> GuiEditorPackets.teleport(note.x() + 0.5, note.y() + 1.0, note.z() + 0.5, 0f, 0f));
            Sizing expandH = Sizing.expand();
            OwoCompat.size(nBtn, expandH, Sizing.fixed(18));
            nRow.child(w(nBtn));
            nRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 18, "world.notes.del",
                    Text.translatable("gui.panel.views.delete"), b -> {
                        AnnotationStore.remove(note);
                        if (onRebuild != null) onRebuild.run();
                    })));
            content.child(nRow);
        }

        // Saved views
        content.child(sectionHeader(Text.translatable("gui.panel.views.header").getString()));
        FlowLayout viewInputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        viewInputRow.gap(3);
        viewInputRow.verticalAlignment(VerticalAlignment.CENTER);
        var viewName = Components.textBox(Sizing.expand(), "view_1");
        viewInputRow.child(w(viewName));
        viewInputRow.child(w(squareIconBtn(GuiIconResources.SAVE, 20, "world.views.save",
                Text.translatable("gui.panel.views.save"), b -> {
                    if (SavedViewStore.save(viewName.getText())) {
                        EditorState.get().showToast(Text.translatable("gui.panel.views.saved", viewName.getText().trim()).getString(), false);
                    }
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(viewInputRow);
        var views = SavedViewStore.list();
        if (views.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.views.none").getString()));
        for (var v : views) {
            FlowLayout vRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
            vRow.gap(2);
            vRow.verticalAlignment(VerticalAlignment.CENTER);
            var vBtn = Components.button(Text.literal(v.name()), b -> {
                if (!SavedViewStore.go(v.name())) {
                    EditorState.get().showToast(Text.translatable("gui.panel.views.elsewhere").getString(), true);
                }
            });
            OwoCompat.size(vBtn, Sizing.expand(), Sizing.fixed(18));
            vRow.child(w(vBtn));
            vRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 18, "world.views.del",
                    Text.translatable("gui.panel.views.delete"), b -> {
                        SavedViewStore.delete(v.name());
                        if (onRebuild != null) onRebuild.run();
                    })));
            content.child(vRow);
        }
        content.child(w(squareIconBtn(GuiIconResources.CAMERA, 22, "world.camera_settings",
                Text.translatable("gui.settings.cat.camera"),
                b -> BuildPaliOwoMainScreen.openSettings(BuildPaliSettingsModal.CAT_CAMERA))));
    }

    /** A building aid's tile: id {@code name}, icon by shape {@code iconName}, named by gui.panel.cap.{@code name}. */
    private static RuleTileGrid.Tile capTile(String name, String iconName, Supplier<Boolean> on, Consumer<Boolean> set) {
        return new RuleTileGrid.Tile(name, GuiIconResources.icon16(iconName), "gui.panel.cap." + name, on, set);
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

    private static void fillScene(FlowLayout scene, FlowLayout drawer) {
        BuildPaliDockManager.dropFocusIn(scene);
        scene.clearChildren();
        if (dialOpen) {
            var header = new DetailHeader("gui.panel.world.slice.clock", () -> {
                dialOpen = false;
                fillScene(scene, drawer);
            });
            header.id(CLOCK_HEADER_ID);
            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            row.horizontalAlignment(HorizontalAlignment.CENTER);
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
            if (screen != null) {
                detail = screen;
                fillScene(scene, drawer);
            }
        }, () -> detail, ticks -> GuiEditorPackets.world("time", String.valueOf(ticks)),
            weather -> GuiEditorPackets.world("weather", weather), () -> {
                dialOpen = true;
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
        var caps = new RuleTileGrid(List.of(
            new RuleTileGrid.Group("gui.panel.cap.group.place", List.of(
                capTile("angel", "winged_block", () -> CapabilityState.angelPlacement, v -> CapabilityState.angelPlacement = v),
                capTile("replace", "block_to_block", () -> CapabilityState.replaceMode, v -> CapabilityState.replaceMode = v),
                capTile("force", "alert_block", () -> CapabilityState.forcePlace, v -> CapabilityState.forcePlace = v),
                capTile("fast_place", "speed_block", () -> CapabilityState.fastPlace, v -> CapabilityState.fastPlace = v))),
            new RuleTileGrid.Group("gui.panel.cap.group.hand", List.of(
                capTile("reach", "target_ray", () -> CapabilityState.infiniteReach, CapabilityState::setInfiniteReach),
                capTile("bulldozer", "cracked_block", () -> CapabilityState.bulldozer, v -> CapabilityState.bulldozer = v),
                capTile("tinker", "curved_arrow_block", () -> CapabilityState.tinker, v -> CapabilityState.tinker = v))),
            new RuleTileGrid.Group("gui.panel.cap.group.body", List.of(
                capTile("no_clip", "wall_pass_arrow", () -> CapabilityState.noClip, CapabilityState::setNoClip),
                capTile("phantom", "ghost", () -> CapabilityState.phantom, CapabilityState::setPhantom),
                capTile("no_updates", "block_pause", () -> CapabilityState.noUpdates, CapabilityState::setNoUpdates)))));
        caps.id(CAP_GRID_ID);
        return caps;
    }
}
