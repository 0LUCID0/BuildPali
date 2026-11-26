package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.Comparator;
import java.util.Locale;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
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
            mainScreen.modals().openNbtEditorModal(view.snbt(), view.target(), text -> {
                if (!GuiEditorPackets.nbtEdit(view.target(), text)) {
                    EditorState.get().showToast(Text.translatable("gui.toast.pattern_too_long").getString(), true);
                    return false;
                }
                return true;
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
        FlowLayout openRow1 = iconRow(3);
        openRow1.child(w(squareIconBtn(GuiIconResources.CODE, 22, "panel.nbt.open_editor",
            Text.translatable("gui.nbt_editor.open_btn"), b -> openEditor(mainScreen))));
        content.child(openRow1);

        FlowLayout folded = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        signBoardSection(folded);
        displaySection(folded, onRebuild);
        foldSections(folded, content, "inspector.properties", Set.of(), onRebuild);
    }

    private static void signBoardSection(FlowLayout content) {
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.sign_editor").getString()));
        var l1 = Components.textBox(Sizing.fill(100), "BuildPali");
        var l2 = Components.textBox(Sizing.fill(100), "Studio 2.0");
        content.child(new InspectorVisualCanvases.LiveSignBoardCanvas(l1::getText, l2::getText));
        content.child(w(l1));
        content.child(w(l2));
        FlowLayout signRow = iconRow(3);
        signRow.child(w(squareIconBtn(GuiIconResources.SIGN, 22, "panel.nbt.apply_sign",
            Text.translatable("gui.panel.nbt.apply_sign"),
            b -> EditCommandHelper.sendSignTextUpdateCommand(l1.getText(), l2.getText(), "", ""))));
        content.child(signRow);
    }

    /**
     * [2] NBT_EDITOR Panel: Dedicated TileEntity / Entity NBT, Sign Board & Display Entity Inspector.
     */
    public static void buildNbtEditorView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.header").getString()));
        content.child(new InspectorCanvases.LiveTargetBanner());
        FlowLayout openRow2 = iconRow(3);
        openRow2.child(w(squareIconBtn(GuiIconResources.CODE, 22, "panel.nbt.open_editor",
            Text.translatable("gui.nbt_editor.open_btn"), b -> openEditor(mainScreen))));
        content.child(openRow2);

        content.child(separator());
        content.child(infoLabel(Text.translatable("gui.panel.nbt.sign_editor").getString()));
        var l1 = Components.textBox(Sizing.fill(100), "BuildPali");
        var l2 = Components.textBox(Sizing.fill(100), "Studio 2.0");
        content.child(new InspectorVisualCanvases.LiveSignBoardCanvas(l1::getText, l2::getText));
        content.child(w(l1));
        content.child(w(l2));
        FlowLayout signRow = iconRow(3);
        signRow.child(w(squareIconBtn(GuiIconResources.SIGN, 22, "panel.nbt.apply_sign",
            Text.translatable("gui.panel.nbt.apply_sign"),
            b -> EditCommandHelper.sendSignTextUpdateCommand(l1.getText(), l2.getText(), "", ""))));
        content.child(signRow);

        content.child(separator());
        displaySection(content, onRebuild);
    }

    /**
     * Display Entity Inspector & Editor section with live compass/scale visual widget.
     */
    public static void displaySection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.display.header").getString()));
        content.child(new InspectorVisualCanvases.LiveDisplayCompassCanvas(onRebuild));

        String[] kinds = { "block", "item", "text" };
        Identifier[] kindIcons = { GuiIconResources.CUBE, GuiIconResources.PACKAGE, GuiIconResources.TEXT };
        FlowLayout kindRow = iconRow(3);
        for (int i = 0; i < kinds.length; i++) {
            final String k = kinds[i];
            kindRow.child(w(squareToggleBtn(kindIcons[i], 22, "panel.display.kind." + k,
                Text.translatable("gui.panel.display." + k), () -> k.equals(st.displayKind), b -> {
                    st.displayKind = k;
                    if (onRebuild != null) onRebuild.run();
                })));
        }
        content.child(kindRow);
        content.child(infoLabel(Text.translatable("gui.panel.display.content." + st.displayKind).getString()));
        var box = Components.textBox(Sizing.fill(100), st.displayContent);
        box.setMaxLength(200);
        box.onChanged().subscribe(v -> st.displayContent = v == null ? "" : v);
        content.child(w(box));
        content.child(buildSliderRow(Text.translatable("gui.panel.display.scale").getString(), 1, 40,
            Math.clamp(st.displayScaleTenths, 1, 40), v -> st.displayScaleTenths = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.display.yaw").getString(), 0, 23,
            Math.clamp(st.displayYaw / 15, 0, 23), v -> st.displayYaw = v * 15));
        FlowLayout placeRow = iconRow(3);
        placeRow.child(w(squareIconBtn(GuiIconResources.DISPLAY, 22, "panel.display.place",
            Text.translatable("gui.panel.display.place"), b -> {
                BlockPos at = CommandContextHelper.getCrosshairTarget();
                if (at == null) {
                    st.showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                    return;
                }
                GuiEditorPackets.displaySpawn(at, st.displayKind, st.displayContent, st.displayScaleTenths / 10f, st.displayYaw);
            })));
        content.child(placeRow);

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
            String label = e.getType().getName().getString()
                + " " + String.format(Locale.ROOT, "%.0fm", Math.sqrt(e.squaredDistanceTo(sortCenter.getX(), sortCenter.getY(), sortCenter.getZ())));
            var dBtn = Components.button(Text.literal(label), b -> {
                st.displaySelected = e.getUuid();
                if (onRebuild != null) onRebuild.run();
            });
            size(dBtn, Sizing.fill(100), Sizing.fixed(18));
            dBtn.renderer(EditorStyle.chip(sel));
            dBtn.textShadow(false);
            content.child(w(dBtn));
        }
        if (st.displaySelected != null) {
            FlowLayout selRow = iconRow(3);
            selRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.display.apply",
                Text.translatable("gui.panel.display.apply"),
                b -> GuiEditorPackets.displayEdit(st.displaySelected, st.displayContent, st.displayScaleTenths / 10f, st.displayYaw))));
            selRow.child(w(squareIconBtn(GuiIconResources.CLOSE, 22, "panel.display.delete",
                Text.translatable("gui.panel.display.delete"), b -> {
                    GuiEditorPackets.displayDelete(st.displaySelected);
                    st.displaySelected = null;
                    if (onRebuild != null) onRebuild.run();
                })));
            content.child(selRow);
        }
    }
}
