package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.pattern;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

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
        // the segment picked on the bar: its block, share, lock, replace, state, remove
        int sel = PatternBar.selected;
        if (sel < 0 || sel >= entries.size()) {
            var pickLbl = Components.label(Text.translatable("gui.pattern.pick_segment"));
            pickLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            entriesListContainer.child(w(pickLbl));
            return;
        }
        for (int i = sel; i <= sel; i++) {
            final int index = i;
            final BlockPatternModel.PatternEntry entry = entries.get(i);

            FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());   // wraps: a narrow column cut the buttons off
            row.surface(EditorStyle.modalInsetSurface());
            row.padding(Insets.of(2, 4, 2, 4));
            row.verticalAlignment(VerticalAlignment.CENTER);
            row.gap(4);

            String cleanId = baseId(entry.getBlockId());
            String displayName = entry.getBlockId();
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
                context.fill(x, y, x + w, y + h, EditorStyle.get(EditorStyle.Token.SEPARATOR));
                context.fill(x + 1, y + 1, x + w - 1, y + h - 1, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
                if (!finalStack.isEmpty()) {
                    context.drawItem(finalStack, x + 2, y + 2);
                } else {
                    context.fill(x + 3, y + 3, x + w - 3, y + h - 3, blkCol);
                }
            });
            row.child(slotIcon);

            var nameLabel = Components.label(Text.literal(displayName));
            nameLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            tooltip(nameLabel, Text.literal("ID: " + entry.getBlockId())
                    .styled(s -> s.withColor(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
            // as wide as the name (a fixed 80 px cut long ones); the row wraps, so a long name moves the share down a line
            size(nameLabel, Sizing.content(), Sizing.content());
            row.child(w(nameLabel));

            // its share, typed: whole units, or percent (the others make up 100)
            double total = model.getTotalWeight();
            String shown = BlockPatternModel.integerMode ? String.valueOf(Math.round(entry.getWeight()))
                : String.format(Locale.ROOT, "%.1f", total > 0 ? entry.getWeight() / total * 100 : 0);
            var shareBox = Components.textBox(Sizing.fixed(46), shown);
            shareBox.onChanged().subscribe(v -> {
                try {
                    double d = Double.parseDouble(v.trim());
                    if (d > 0) model.setShare(index, d);
                } catch (NumberFormatException ignored) { }
            });
            ((Component) (Object) shareBox).id("pattern.share");
            row.child(w(shareBox));
            var pctLbl = Components.label(Text.literal(BlockPatternModel.integerMode ? "" : "%"));
            pctLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            row.child(w(pctLbl));
            var lockBtn = BPViewBuilder.squareToggleBtn(
                    entry.isLocked() ? GuiIconResources.LOCK : GuiIconResources.UNLOCK, 18,
                    "pattern.entry.lock." + index, Text.translatable("gui.pattern.tip.lock"),
                    entry::isLocked, b -> {
                entry.setLocked(!entry.isLocked());
                model.notifyChanged();
                if (onRebuildEntries != null) onRebuildEntries.run();
            });
            row.child(w(lockBtn));

            // the block's state: a button opening every property with its values as chips under the row
            Block stateBlock = null;
            try {
                Block block = Registries.BLOCK.get(Identifier.of("minecraft", cleanId));
                if (block != null && block != Blocks.AIR && !block.getDefaultState().getProperties().isEmpty()) {
                    stateBlock = block;
                    var propBtn = BPViewBuilder.squareToggleBtn(
                            GuiIconResources.EDIT, 18, "pattern.entry.props." + index,
                            Text.translatable("gui.pattern.tip.properties"),
                            () -> OPEN.contains(entry), b -> {
                        if (!OPEN.remove(entry)) OPEN.add(entry);
                        if (playClickSound != null) playClickSound.run();
                        if (onRebuildEntries != null) onRebuildEntries.run();
                    });
                    row.child(w(propBtn));
                }
            } catch (Exception ignored) {}

            // 삭제 버튼 (항목이 2개 이상일 때만 허용)
            if (entries.size() > 1) {
                var delBtn = GuiIconResources.styleCloseButton(
                    Components.button(Text.empty(), b -> {
                        model.removeEntry(index);
                        int maxIdx = Math.max(0, model.getEntries().size() - 1);
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar.selected =
                                Math.max(0, Math.min(dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar.selected, maxIdx));
                        if (playClickSound != null) playClickSound.run();
                        if (onRebuildEntries != null) onRebuildEntries.run();
                    })
                );
                size(delBtn, Sizing.fixed(16), Sizing.fixed(16));
                tooltip(delBtn, Text.translatable("gui.pattern.tip.remove"));
                row.child(w(delBtn));
            }

            entriesListContainer.child(row);
            if (stateBlock != null && OPEN.contains(entry)) entriesListContainer.child(stateEditor(entry, stateBlock, model));
        }
    }

    /** Entries whose state editor is open (weakly held: a removed entry goes). */
    private static final Set<BlockPatternModel.PatternEntry> OPEN =
        Collections.newSetFromMap(new WeakHashMap<>());

    /** One line per property of {@code block}: "default" (left to the game) and each value, the chosen one lit. */
    private static FlowLayout stateEditor(BlockPatternModel.PatternEntry entry, Block block, BlockPatternModel model) {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.surface(EditorStyle.modalInsetSurface());
        box.padding(Insets.of(3, 4, 26, 4));
        box.gap(2);
        String def = Text.translatable("gui.pattern.prop.default").getString();
        for (Property<?> prop : block.getDefaultState().getProperties()) {
            List<String> values = new ArrayList<>();
            for (Object v : prop.getValues()) values.add(valueName(prop, v));
            String[] labels = new String[values.size() + 1];
            labels[0] = def;
            for (int i = 0; i < values.size(); i++) labels[i + 1] = values.get(i);
            var name = Components.label(Text.literal(prop.getName()));
            name.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            box.child(name);
            box.child(BPViewBuilder.liveChips(labels, () -> {
                String cur = parseState(entry.getBlockId()).get(prop.getName());
                return cur == null ? 0 : values.indexOf(cur) + 1;
            }, i -> {
                var state = parseState(entry.getBlockId());
                if (i == 0) state.remove(prop.getName());
                else state.put(prop.getName(), values.get(i - 1));
                entry.setBlockId(withState(baseId(entry.getBlockId()), state));
                model.notifyChanged();
            }));
        }
        return box;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String valueName(Property prop, Object value) {
        return prop.name((Comparable) value);
    }

    /** "oak_stairs[facing=east]" -> "oak_stairs". */
    static String baseId(String id) {
        int b = id == null ? -1 : id.indexOf('[');
        return b < 0 ? id : id.substring(0, b);
    }

    /** The "[k=v,...]" part of an id, in order. */
    static LinkedHashMap<String, String> parseState(String id) {
        var map = new LinkedHashMap<String, String>();
        int b = id == null ? -1 : id.indexOf('[');
        int e = id == null ? -1 : id.lastIndexOf(']');
        if (b < 0 || e <= b) return map;
        for (String pair : id.substring(b + 1, e).split(",")) {
            int eq = pair.indexOf('=');
            if (eq > 0) map.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
        }
        return map;
    }

    static String withState(String base, Map<String, String> state) {
        if (state.isEmpty()) return base;
        StringBuilder sb = new StringBuilder(base).append('[');
        boolean first = true;
        for (var e : state.entrySet()) {
            if (!first) sb.append(',');
            sb.append(e.getKey()).append('=').append(e.getValue());
            first = false;
        }
        return sb.append(']').toString();
    }
}
