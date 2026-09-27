package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 패턴 모달 내 구성된 블록 슬라이더 및 속성 조작 행 렌더러.
 */
public final class BlockPatternEntryListView {

    private BlockPatternEntryListView() {}

    public static void populateEntriesList(
            FlowLayout entriesListContainer,
            BlockPatternModel model,
            Runnable onRebuildEntries,
            Runnable playClickSound
    ) {
        if (entriesListContainer == null) return;
        entriesListContainer.clearChildren();

        List<BlockPatternModel.PatternEntry> entries = model.getEntries();
        for (int i = 0; i < entries.size(); i++) {
            final int index = i;
            final BlockPatternModel.PatternEntry entry = entries.get(i);

            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            row.surface(Surface.flat(0xFF22222A));
            row.padding(Insets.of(2, 4, 2, 4));
            row.verticalAlignment(VerticalAlignment.CENTER);
            row.gap(4);

            String cleanId = entry.getBlockId();
            String displayName = cleanId;
            Block blockObj = Blocks.STONE;
            try {
                Block b = Registries.BLOCK.get(Identifier.of("minecraft", cleanId));
                if (b != null && b != Blocks.AIR) {
                    blockObj = b;
                    displayName = b.getName().getString();
                }
            } catch (Exception ignored) {}

            ItemStack entryStack = new ItemStack(blockObj.asItem());
            if (entryStack.isEmpty()) {
                if (blockObj == Blocks.WATER) entryStack = new ItemStack(Items.WATER_BUCKET);
                else if (blockObj == Blocks.LAVA) entryStack = new ItemStack(Items.LAVA_BUCKET);
                else if (blockObj == Blocks.POWDER_SNOW) entryStack = new ItemStack(Items.POWDER_SNOW_BUCKET);
                else entryStack = new ItemStack(blockObj);
            }
            final ItemStack finalStack = entryStack;
            final int blkCol = BlockColorHelper.getColor(entry.getBlockId());

            // 3D 실물 블록 아이콘 슬롯
            var slotIcon = Containers.horizontalFlow(Sizing.fixed(20), Sizing.fixed(20));
            slotIcon.surface((context, component) -> {
                int x = component.x();
                int y = component.y();
                int w = component.width();
                int h = component.height();
                context.fill(x, y, x + w, y + h, 0xFF353540);
                context.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF1C1C22);
                if (!finalStack.isEmpty()) {
                    context.drawItem(finalStack, x + 2, y + 2);
                } else {
                    context.fill(x + 3, y + 3, x + w - 3, y + h - 3, blkCol);
                }
            });
            row.child(slotIcon);

            var nameLabel = Components.label(Text.literal(displayName));
            tooltip(nameLabel, Text.literal("§7ID: " + cleanId));
            size(nameLabel, Sizing.fixed(80), Sizing.content());
            row.child(w(nameLabel));

            // 슬라이더 (0~100%)
            FlowLayout sliderRow = BPViewBuilder.buildSteppedSliderRow(
                    "", 0, 100, (int) Math.round(entry.getWeight()), 1, "%",
                    newVal -> {
                        entry.setWeight(newVal);
                        model.notifyChanged();
                    }
            );
            row.child(sliderRow);

            // BlockState 속성 토글 버튼 (속성이 있는 블록인 경우)
            try {
                Block block = Registries.BLOCK.get(Identifier.of("minecraft", cleanId));
                if (block != null && !block.getDefaultState().getProperties().isEmpty()) {
                    var propBtn = Components.button(Text.translatable("gui.pattern.btn.properties"), b -> {
                        cycleBlockProperty(entry, block, model);
                        if (playClickSound != null) playClickSound.run();
                        if (onRebuildEntries != null) onRebuildEntries.run();
                    });
                    size(propBtn, Sizing.content(), Sizing.fixed(16));
                    propBtn.renderer(ButtonComponent.Renderer.flat(0xFF2C3E50, 0xFF34495E, 0xFF1A252F));
                    tooltip(propBtn, Text.translatable("gui.pattern.tip.properties"));
                    row.child(w(propBtn));
                }
            } catch (Exception ignored) {}

            // 삭제 버튼 (항목이 2개 이상일 때만 허용)
            if (entries.size() > 1) {
                var delBtn = Components.button(Text.literal("✖"), b -> {
                    model.removeEntry(index);
                    if (playClickSound != null) playClickSound.run();
                    if (onRebuildEntries != null) onRebuildEntries.run();
                });
                size(delBtn, Sizing.fixed(16), Sizing.fixed(16));
                delBtn.renderer(ButtonComponent.Renderer.flat(0xFF402020, 0xFF602828, 0xFF281414));
                tooltip(delBtn, Text.translatable("gui.pattern.tip.remove"));
                row.child(w(delBtn));
            }

            entriesListContainer.child(row);
        }
    }

    public static void cycleBlockProperty(BlockPatternModel.PatternEntry entry, Block block, BlockPatternModel model) {
        if (entry == null || block == null) return;
        var properties = block.getDefaultState().getProperties();
        if (properties.isEmpty()) return;

        Property<?> prop = properties.iterator().next();
        String currentId = entry.getBlockId();

        if (!currentId.contains("[")) {
            Object firstVal = prop.getValues().iterator().next();
            entry.setBlockId(currentId + "[" + prop.getName() + "=" + firstVal + "]");
        } else {
            String baseId = currentId.substring(0, currentId.indexOf('['));
            entry.setBlockId(baseId);
        }
        model.notifyChanged();
    }
}
