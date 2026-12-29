package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockStateText;
import imgui.ImGui;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.note;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/** One row per state a block has (facing, half, waterlogged), under the names the game's commands use. */
public final class BlockStateRows {

    /** Up to this many values stand side by side; more go into a list. */
    private static final int SIDE_BY_SIDE = 6;

    /** The middle of each value's button as drawn last, for tests. */
    private static final Map<String, float[]> VALUES = new HashMap<>();

    private BlockStateRows() {}

    public static float[] valueAt(String state, String value) {
        return VALUES.get(state + "=" + value);
    }

    /** The block {@code text} names; null when it is not one block or the game has none of that name. */
    static Block blockOf(String text) {
        if (!BlockStateText.isBlock(text)) return null;
        Identifier id = Identifier.tryParse(BlockStateText.id(text));
        return id != null && Registries.BLOCK.containsId(id) ? Registries.BLOCK.get(id) : null;
    }

    /** The block's name in the player's language, its states behind it; the text itself when it is not a block. */
    static String nameOf(String text) {
        Block block = blockOf(text);
        if (block == null) return text;
        Map<String, String> states = BlockStateText.states(text);
        return block.getName().getString() + (states.isEmpty() ? "" : " " + String.join(" ", states.values()));
    }

    static boolean hasStates(String text) {
        Block block = blockOf(text);
        return block != null && !block.getStateManager().getProperties().isEmpty();
    }

    /** Draws the rows; the block with the state clicked now, or null. A state at its default is not written out. */
    static String draw(String text) {
        Block block = blockOf(text);
        if (block == null) return null;
        Map<String, String> written = BlockStateText.states(text);
        String next = null;
        for (Property<?> property : block.getStateManager().getProperties()) {
            String name = property.getName(), usual = usual(block, property);
            String now = written.getOrDefault(name, usual), picked = null;
            if (property instanceof BooleanProperty) {
                if (toggleSwitchRow("##state_" + name, txt(name), "true".equals(now))) picked = "true".equals(now) ? "false" : "true";
            } else {
                note(txt(name));
                picked = pick(name, values(property), now);
            }
            if (picked != null) next = BlockStateText.with(text, name, picked.equals(usual) ? null : picked);
        }
        if (!written.isEmpty() && smallButton(tr("gui.pattern.state.reset") + "##state_reset")) {
            next = text;
            for (String name : written.keySet()) next = BlockStateText.with(next, name, null);
        }
        return next;
    }

    private static String pick(String name, List<String> values, String now) {
        String picked = null;
        if (values.size() <= SIDE_BY_SIDE) {
            for (String v : values) {
                if (!v.equals(values.get(0))) ImGui.sameLine(0, 4f);
                if (ImGuiWidgets.pill(v, "##state_" + name + "_" + v, v.equals(now))) picked = v;
                VALUES.put(name + "=" + v, new float[]{(ImGui.getItemRectMinX() + ImGui.getItemRectMaxX()) / 2, (ImGui.getItemRectMinY() + ImGui.getItemRectMaxY()) / 2});
            }
            return picked;
        }
        ImGui.setNextItemWidth(Math.max(60f, ImGui.getContentRegionAvail().x));
        if (ImGui.beginCombo("##state_" + name, txt(now))) {
            for (String v : values) if (ImGui.selectable(txt(v) + "##sv_" + v, v.equals(now))) picked = v;
            ImGui.endCombo();
        }
        return picked;
    }

    private static <T extends Comparable<T>> List<String> values(Property<T> property) {
        return property.getValues().stream().map(property::name).toList();
    }

    private static <T extends Comparable<T>> String usual(Block block, Property<T> property) {
        return property.name(block.getDefaultState().get(property));
    }
}
