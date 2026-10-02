package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.RuleTileGrid;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WorldSlice;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.BedDetail;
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
    /** The drawer the picture has open under it ("steve", "bed", "snow", "mobs", "server"), or null. */
    private static String openDrawer;
    /** Whether the dial is unfolded above the picture. */
    private static boolean dialOpen;
    /** The detail screen shown in place of the picture ("bed"), or null for the picture. */
    private static String detail;
    /** A detail screen's component ids start with this (its boxes: DETAIL_ID + "-" + the box). */
    public static final String DETAIL_ID = "world-detail";

    /** Unfolds or folds the dial (the harness opens it before using it; the panel then has to be rebuilt). */
    public static void setDialOpen(boolean open) {
        dialOpen = open;
    }
    /** The building aids' tiles (the harness clicks them). */
    public static final String CAP_GRID_ID = "world-cap-tiles";

    public static void buildWorldView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.world.header").getString()));
        // the dial, folded above the picture until its sky is clicked (the sky is the clock: drag the sun or the
        // moon; the dial is for the minute, the ticks and winding through days)
        FlowLayout dialBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        content.child(dialBox);
        fillDial(dialBox);
        // the rules as one picture, a cross-section of a world: each rule a thing in it, in colour when on (a click
        // flips it); a few things open a drawer under the picture. Shown as the server last said (it says when the
        // panel opens and after every change)
        GuiEditorPackets.world("rules", "");
        FlowLayout scene = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        FlowLayout drawer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        drawer.gap(2);
        drawer.id(SLICE_ID + "-drawer");
        content.child(scene);
        content.child(drawer);
        fillScene(scene, drawer, dialBox);
        fillDrawer(drawer);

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
     * The picture, or the detail screen of the thing clicked in it (the bed: its numbers as boxes, its scene showing
     * them); the detail screen's ← brings the picture back.
     */
    private static void fillScene(FlowLayout scene, FlowLayout drawer, FlowLayout dialBox) {
        scene.clearChildren();
        if (detail != null) {
            Runnable back = () -> {
                detail = null;
                fillScene(scene, drawer, dialBox);
            };
            DetailScreen screen = switch (detail) {
                default -> new BedDetail(WorldRuleStore::number, WorldRuleStore::on, WorldPanelView::setValue, back);
            };
            var built = screen.build(DETAIL_ID);
            screen.id(DETAIL_ID);
            scene.child(built);
            return;
        }
        var slice = new WorldSlice(WorldRuleStore::on, WorldRuleStore::number, WorldPanelView::setRule, id -> {
            if (id.equals("bed")) {   // things with numbers open their detail screen in place of the picture
                detail = id;
                openDrawer = null;
                fillDrawer(drawer);
                fillScene(scene, drawer, dialBox);
                return;
            }
            openDrawer = id.equals(openDrawer) ? null : id;
            fillDrawer(drawer);
        }, () -> openDrawer, ticks -> GuiEditorPackets.world("time", String.valueOf(ticks)),
            weather -> GuiEditorPackets.world("weather", weather), () -> {
                dialOpen = !dialOpen;
                fillDial(dialBox);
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

    /** The dial above the picture when it's unfolded: noon at the top, the hour, minute and ticks in the middle. */
    private static void fillDial(FlowLayout dialBox) {
        dialBox.clearChildren();
        if (!dialOpen) return;
        dialBox.child(TimeDial.panel(TIME_DIAL_ID, ticks -> GuiEditorPackets.world("time", String.valueOf(ticks)),
            weather -> GuiEditorPackets.world("weather", weather), WorldRuleStore::on, WorldPanelView::setRule));
    }

    /** The drawer under the picture: what the open thing holds (nothing when none is). */
    private static void fillDrawer(FlowLayout drawer) {
        drawer.clearChildren();
        if (openDrawer == null) return;
        drawer.child(infoLabel(Text.translatable("gui.panel.world.slice." + openDrawer).getString()));
        switch (openDrawer) {
            case "steve" -> drawer.child(capsGrid());
            case "snow" -> drawer.child(numberRow("snowAccumulationHeight", 8));
            case "mobs" -> {
                for (String r : new String[]{"doPatrolSpawning", "doTraderSpawning", "doWardenSpawning", "disableRaids",
                        "universalAnger", "forgiveDeadPlayers", "mobExplosionDropDecay", "tntExplosionDropDecay",
                        "blockExplosionDropDecay"}) drawer.child(ruleLever(r));
                drawer.child(numberRow("maxEntityCramming", 1000));
            }
            case "server" -> {
                for (String r : new String[]{"commandBlockOutput", "sendCommandFeedback", "logAdminCommands", "reducedDebugInfo",
                        "announceAdvancements", "showDeathMessages", "globalSoundEvents", "spectatorsGenerateChunks",
                        "disableElytraMovementCheck"}) drawer.child(ruleLever(r));
                drawer.child(numberRow("maxCommandChainLength", 1_000_000));
                drawer.child(numberRow("maxCommandForkCount", 1_000_000));
                drawer.child(numberRow("commandModificationBlockLimit", 1_000_000));
                drawer.child(numberRow("playersNetherPortalDefaultDelay", 100_000));
                drawer.child(numberRow("playersNetherPortalCreativeDelay", 100_000));
            }
            default -> { }
        }
    }

    /** A lever for an on/off game rule, named by the game ("gamerule.<name>"). */
    private static FlowLayout ruleLever(String rule) {
        return leverRow(Text.translatable("gamerule." + rule).getString(), () -> WorldRuleStore.on(rule), on -> setRule(rule, on));
    }

    /**
     * A number game rule: its name and a box showing the value the server last said (kept up to date while it isn't
     * being typed in); Enter or leaving the box sets what it says, 0..{@code max} (anything else is put back).
     */
    private static FlowLayout numberRow(String rule, int max) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        row.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
        row.gap(4);
        var label = Components.label(Text.translatable("gamerule." + rule));
        label.horizontalSizing(Sizing.expand());
        row.child(label);
        var box = new io.wispforest.owo.ui.component.TextBoxComponent(Sizing.fixed(46)) {
            @Override
            public void renderWidget(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
                if (!isFocused()) {
                    Integer n = WorldRuleStore.number(rule);
                    String shown = n == null ? "" : String.valueOf(n);
                    if (!getText().equals(shown)) setText(shown);
                }
                super.renderWidget(context, mouseX, mouseY, delta);
            }
        };
        box.setMaxLength(7);
        Runnable commit = () -> {
            String t = box.getText().trim();
            Integer n = WorldRuleStore.number(rule);
            if (t.matches("\\d{1,7}") && Integer.parseInt(t) <= max && (n == null || n != Integer.parseInt(t))) {
                WorldRuleStore.assume(rule, t);
                GuiEditorPackets.world("rule", rule + "=" + t);
            }
        };
        var c = (io.wispforest.owo.ui.core.Component) (Object) box;
        c.keyPress().subscribe((key, scan, mods) -> {
            if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                commit.run();
                return true;
            }
            return false;
        });
        c.focusLost().subscribe(commit::run);
        c.id("world-rule-" + rule);
        row.child(c);
        return row;
    }

    /** Steve's drawer: the building aids, one tile each in three groups. */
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
