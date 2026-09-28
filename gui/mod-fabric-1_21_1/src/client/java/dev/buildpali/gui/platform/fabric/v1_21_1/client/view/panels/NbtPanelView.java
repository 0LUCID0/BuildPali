package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.Comparator;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class NbtPanelView {

    /**
     * The NBT editor on what is aimed at: an entity (not a player), else a block entity. The server
     * sends its NBT and the editor opens on it; Apply merges the edit into it and the server says so.
     */
    static void openEditor(BuildPaliOwoMainScreen mainScreen) {
        String target = nbtTarget();
        if (target == null) {
            EditorState.get().showToast(Text.translatable("gui.panel.nbt.no_nbt_target").getString(), true);
            return;
        }
        NbtViewStore.awaitNext(view -> {
            if (view.snbt().isEmpty() || mainScreen == null) return;   // the server said why in chat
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
        if (mc.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit
                && !(hit.getEntity() instanceof net.minecraft.entity.player.PlayerEntity)) {
            return "entity:" + hit.getEntity().getUuidAsString();
        }
        BlockPos t = CommandContextHelper.getCrosshairTarget();
        if (t != null && mc.world != null && mc.world.getBlockEntity(t) != null) {
            return "block:" + t.getX() + "," + t.getY() + "," + t.getZ();
        }
        return null;
    }

    public static void buildNbtView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.header").getString()));
        content.child(fullWidthBtn("🏷 " + Text.translatable("gui.nbt_editor.open_btn").getString(), b -> openEditor(mainScreen)));

        var mc = MinecraftClient.getInstance();
        BlockPos target = CommandContextHelper.getCrosshairTarget();

        if (mc.world != null && target != null) {
            var state = mc.world.getBlockState(target);
            var block = state.getBlock();
            Identifier id = Registries.BLOCK.getId(block);

            // Block Target Info Card
            FlowLayout infoCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            infoCard.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            infoCard.padding(Insets.of(4));
            infoCard.gap(2);

            infoCard.child(Components.label(Text.literal("§6" + block.getName().getString() + " §8(" + id.getPath() + ")")));
            infoCard.child(Components.label(Text.literal("§7" + GuiText.tr("gui.common.pos", target.getX(), target.getY(), target.getZ()).getString())));
            content.child(infoCard);

            // Properties list
            var props = state.getProperties();
            if (!props.isEmpty()) {
                content.child(infoLabel(Text.translatable("gui.panel.nbt.properties_header").getString()));
                for (var prop : props) {
                    var val = state.get(prop);
                    FlowLayout propRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
                    propRow.gap(4);
                    propRow.verticalAlignment(VerticalAlignment.CENTER);

                    propRow.child(Components.label(Text.literal("§b" + prop.getName() + ": §f" + val.toString())).sizing(Sizing.expand(), Sizing.content()));

                    var cycleBtn = Components.button(Text.literal("⟳"), b -> {
                        EditCommandHelper.sendQuickStateFlipCommand(prop.getName());
                        if (onRebuild != null) onRebuild.run();
                    });
                    size(cycleBtn, Sizing.fixed(24), Sizing.fixed(18));
                    propRow.child(w(cycleBtn));
                    content.child(propRow);
                }
            } else {
                content.child(infoLabel(Text.translatable("gui.panel.nbt.no_properties").getString()));
            }

            // Tile Entity check
            var be = mc.world.getBlockEntity(target);
            if (be != null) {
                Identifier beId = Registries.BLOCK_ENTITY_TYPE.getId(be.getType());
                content.child(separator());
                content.child(sectionHeader(Text.translatable("gui.panel.nbt.block_entity").getString()));
                content.child(infoLabel("§e" + (beId != null ? beId.toString() : "Block Entity")));
            }
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.nbt.no_target_hint").getString()));
        }

        // Quick state flip shortcuts
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.nbt.quick_flip_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.nbt.flip_half").getString(), b -> EditCommandHelper.sendQuickStateFlipCommand("half"),
            Text.translatable("gui.panel.nbt.rotate_facing").getString(), b -> EditCommandHelper.sendQuickStateFlipCommand("facing")
        ));
        content.child(halfBtnRow(
            "Axis ⟳", b -> EditCommandHelper.sendQuickStateFlipCommand("axis"),
            "Waterlogged ⟳", b -> EditCommandHelper.sendQuickStateFlipCommand("waterlogged")
        ));

        // Sign text editor
        content.child(separator());
        content.child(infoLabel(Text.translatable("gui.panel.nbt.sign_editor").getString()));
        var l1 = Components.textBox(Sizing.fill(100), "BuildPali");
        var l2 = Components.textBox(Sizing.fill(100), "Studio 2.0");
        content.child(w(l1));
        content.child(w(l2));
        content.child(fullWidthBtn(Text.translatable("gui.panel.nbt.apply_sign").getString(), b -> EditCommandHelper.sendSignTextUpdateCommand(l1.getText(), l2.getText(), "", "")));

        // Display Entity section
        displaySection(content, onRebuild);
    }

    public static void displaySection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.display.header").getString()));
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
        // the displays near targeted block or camera
        var mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        BlockPos centerPos = CommandContextHelper.getCrosshairTarget();
        if (centerPos == null) return;
        final BlockPos sortCenter = centerPos;
        var searchBox = new Box(sortCenter).expand(24);
        var near = mc.world.getEntitiesByClass(DisplayEntity.class, searchBox, e -> true);
        near.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(sortCenter.getX(), sortCenter.getY(), sortCenter.getZ())));
        if (near.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.display.none").getString()));
        for (int i = 0; i < Math.min(8, near.size()); i++) {
            var e = near.get(i);
            boolean sel = e.getUuid().equals(st.displaySelected);
            String label = (sel ? "§e▸ " : "§7• ") + e.getType().getName().getString()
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
