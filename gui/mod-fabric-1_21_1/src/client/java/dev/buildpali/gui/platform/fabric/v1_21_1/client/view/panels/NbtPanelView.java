package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.Comparator;
import java.util.Locale;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * Right-sidebar Inspector views for {@code PROPERTIES} (unified overview) and {@code NBT_EDITOR} (TileEntity/Entity NBT,
 * Sign Board & Display Entity Inspector).
 */
public class NbtPanelView {

    /**
     * Opens the dedicated full-screen NBT studio modal on the aimed entity or block entity.
     */
    static void openEditor(BuildPaliOwoMainScreen mainScreen) {
        String target = nbtTarget();
        if (target == null) {
            EditorState.get().showToast(Text.translatable("gui.panel.nbt.no_nbt_target").getString(), true);
            return;
        }
        NbtViewStore.awaitNext(view -> {
            if (view.snbt().isEmpty() || mainScreen == null) return;
            mainScreen.modals().openNbtEditorModal(view.snbt(), text -> {
                if (!GuiEditorPackets.nbtEdit(view.target(), text)) {
                    EditorState.get().showToast(Text.translatable("gui.toast.pattern_too_long").getString(), true);
                }
            });
        });
        GuiEditorPackets.nbtEdit(target, "");
    }

    /** {@code entity:<uuid>} or {@code block:x,y,z} for what is aimed at, or null when it keeps no NBT. */
    static String nbtTarget() {
        var mc = MinecraftClient.getInstance();
        if (mc.crosshairTarget instanceof EntityHitResult hit
                && !(hit.getEntity() instanceof PlayerEntity)) {
            return "entity:" + hit.getEntity().getUuidAsString();
        }
        BlockPos t = CommandContextHelper.getCrosshairTarget();
        if (t != null && mc.world != null && mc.world.getBlockEntity(t) != null) {
            return "block:" + t.getX() + "," + t.getY() + "," + t.getZ();
        }
        return null;
    }

    /**
     * [1] PROPERTIES Panel: Unified Live Target Overview (Block + BlockState + NBT Modal Launcher + Display Inspector).
     */
    public static void buildNbtView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.header").getString()));
        content.child(new InspectorCanvases.LiveTargetBanner());
        content.child(new InspectorCanvases.StateOrientationCanvas());
        content.child(new InspectorCanvases.LiveBlockStateGrid(86));
        content.child(fullWidthBtn("★ " + Text.translatable("gui.nbt_editor.open_btn").getString(), b -> openEditor(mainScreen)));

        FlowLayout folded = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        displaySection(folded, onRebuild);
        foldSections(folded, content, "inspector.properties", Set.of(), onRebuild);
    }

    /**
     * [2] NBT_EDITOR Panel: Dedicated TileEntity / Entity NBT, Sign Board & Display Entity Inspector.
     */
    public static void buildNbtEditorView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.header").getString()));
        content.child(new InspectorCanvases.LiveTargetBanner());
        content.child(fullWidthBtn("★ " + Text.translatable("gui.nbt_editor.open_btn").getString(), b -> openEditor(mainScreen)));

        content.child(separator());
        content.child(infoLabel(Text.translatable("gui.panel.nbt.sign_editor").getString()));
        var l1 = Components.textBox(Sizing.fill(100), "BuildPali");
        var l2 = Components.textBox(Sizing.fill(100), "Studio 2.0");
        content.child(new InspectorCanvases.LiveSignBoardCanvas(l1::getText, l2::getText));
        content.child(w(l1));
        content.child(w(l2));
        content.child(fullWidthBtn(Text.translatable("gui.panel.nbt.apply_sign").getString(),
            b -> EditCommandHelper.sendSignTextUpdateCommand(l1.getText(), l2.getText(), "", "")));

        content.child(separator());
        displaySection(content, onRebuild);
    }

    /**
     * Display Entity Inspector & Editor section with live compass/scale visual widget.
     */
    public static void displaySection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.display.header").getString()));
        content.child(new InspectorCanvases.LiveDisplayCompassCanvas(onRebuild));

        String[] kinds = { "block", "item", "text" };
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.display.block").getString(),
            Text.translatable("gui.panel.display.item").getString(),
            Text.translatable("gui.panel.display.text").getString()
        }, i -> {
            st.displayKind = kinds[Math.min(i, kinds.length - 1)];
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(infoLabel(Text.translatable("gui.panel.display.content." + st.displayKind).getString()));
        var box = Components.textBox(Sizing.fill(100), st.displayContent);
        box.setMaxLength(200);
        box.onChanged().subscribe(v -> st.displayContent = v == null ? "" : v);
        content.child(w(box));
        content.child(buildSliderRow(Text.translatable("gui.panel.display.scale").getString(), 1, 40,
            Math.clamp(st.displayScaleTenths, 1, 40), v -> st.displayScaleTenths = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.display.yaw").getString(), 0, 23,
            Math.clamp(st.displayYaw / 15, 0, 23), v -> st.displayYaw = v * 15));
        content.child(fullWidthBtn(Text.translatable("gui.panel.display.place").getString(), b -> {
            BlockPos at = CommandContextHelper.getCrosshairTarget();
            if (at == null) {
                st.showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                return;
            }
            GuiEditorPackets.displaySpawn(at, st.displayKind, st.displayContent, st.displayScaleTenths / 10f, st.displayYaw);
        }));

        var mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        BlockPos centerPos = CommandContextHelper.getCrosshairTarget();
        if (centerPos == null && mc.player != null) centerPos = mc.player.getBlockPos();
        if (centerPos == null) return;
        final BlockPos sortCenter = centerPos;
        var searchBox = new Box(sortCenter).expand(24);
        var near = mc.world.getEntitiesByClass(DisplayEntity.class, searchBox, e -> true);
        near.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(sortCenter.getX(), sortCenter.getY(), sortCenter.getZ())));
        if (near.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.display.none").getString()));
        for (int i = 0; i < Math.min(8, near.size()); i++) {
            var e = near.get(i);
            boolean sel = e.getUuid().equals(st.displaySelected);
            String label = (sel ? "§e▶ " : "§7• ") + e.getType().getName().getString()
                + " §8" + String.format(Locale.ROOT, "%.0fm", Math.sqrt(e.squaredDistanceTo(sortCenter.getX(), sortCenter.getY(), sortCenter.getZ())));
            content.child(fullWidthBtn(label, b -> {
                st.displaySelected = e.getUuid();
                if (onRebuild != null) onRebuild.run();
            }));
        }
        if (st.displaySelected != null) {
            content.child(halfBtnRow(
                Text.translatable("gui.panel.display.apply").getString(),
                    b -> GuiEditorPackets.displayEdit(st.displaySelected, st.displayContent, st.displayScaleTenths / 10f, st.displayYaw),
                Text.translatable("gui.panel.display.delete").getString(), b -> {
                    GuiEditorPackets.displayDelete(st.displaySelected);
                    st.displaySelected = null;
                    if (onRebuild != null) onRebuild.run();
                }));
        }
    }
}
