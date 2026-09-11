package dev.buildpali.gui.integration;

import net.minecraft.util.math.BlockPos;

import java.lang.reflect.Method;

/**
 * Reflection bridge from the GUI module to the core client's
 * {@code EditorActionPacketSender}. The editor GUI talks to the server through
 * a structured C2S packet (AXIOM-style) rather than {@code /bp} chat commands;
 * reflection keeps the gui↔core modules compile-isolated (same approach as
 * {@code SculptModeHandler}).
 */
public final class GuiEditorPackets {

    private GuiEditorPackets() {}

    private static Method sendMethod;
    private static boolean resolved = false;

    private static synchronized Method sender() {
        if (!resolved) {
            resolved = true;
            try {
                Class<?> c = Class.forName(
                    "dev.buildpali.core.platform.fabric.v1_21_1.client.EditorActionPacketSender");
                sendMethod = c.getMethod("send",
                    String.class, String.class, String.class, String.class,
                    int.class, int.class, BlockPos.class, String.class);
            } catch (Throwable t) {
                sendMethod = null;
            }
        }
        return sendMethod;
    }

    private static void send(String tool, String action, String brushType, String block,
                             int radius, int amount, BlockPos center, String mask) {
        Method m = sender();
        if (m == null) return;
        try {
            m.invoke(null, tool, action, brushType, block, radius, amount, center, mask);
        } catch (Throwable ignored) {}
    }

    /** Bind the GUI brush server-side. */
    public static void configureBrush(String brushType, String block, int radius, int amount, String mask) {
        send("brush", "configure", brushType, block, radius, amount, BlockPos.ORIGIN, mask);
    }

    /** Trigger the bound GUI brush at a world position, optionally mask-filtered. */
    public static void applyBrush(BlockPos center, String mask) {
        send("brush", "apply", "sphere", "stone", 1, 1, center, mask);
    }

    /** Place a shape primitive at a world position. */
    public static void applyShape(String shapeType, String block, int radius, int height, BlockPos center) {
        send("shape", "apply", shapeType, block, radius, height, center, "");
    }

    /**
     * Ask the server for a real-block snapshot of the current selection, keyed by
     * offset from its min corner. Sent when a Move/Clone builder grab starts so the
     * drag preview can show actual block textures instead of a bare wireframe.
     */
    public static void builderSnapshot() {
        send("builder", "snapshot", "sphere", "stone", 1, 1, BlockPos.ORIGIN, "");
    }

    /** Ask the server for the schematic (blueprint) list. */
    public static void schemList() {
        send("schem", "list", "sphere", "", 1, 1, BlockPos.ORIGIN, "");
    }

    /** Load a schematic into the clipboard and get its blocks for the paste preview. */
    public static void schemLoad(String name) {
        send("schem", "load", "sphere", name == null ? "" : name, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Save the player's current clipboard as a named blueprint. */
    public static void schemSave(String name) {
        send("schem", "save", "sphere", name == null ? "" : name, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Save the current <em>selection</em> as a blueprint, captured server-side in one step. */
    public static void schemSaveSelection(String name) {
        send("schem", "save_selection", "sphere", name == null ? "" : name, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Delete a blueprint from BuildPali's folder (WorldEdit's folder is never touched). */
    public static void schemDelete(String name) {
        send("schem", "delete", "sphere", name == null ? "" : name, 1, 1, BlockPos.ORIGIN, "");
    }

    /** World properties: {@code what} is time (ticks), weather (clear/rain/thunder) or rule (name=value). */
    public static void world(String what, String value) {
        send("world", what, "", value == null ? "" : value, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Magic Select: select the blocks of {@code clicked}'s kind connected to it (at most 50000). */
    public static void magicSelect(BlockPos clicked) {
        send("op", "magic_select", "", "", 1, 50_000, clicked, "");
    }

    /** Paste the clipboard with its min corner at {@code target}. */
    public static void pasteAt(BlockPos target) {
        send("op", "paste_at", "", "", 1, 1, target, "");
    }

    public static void strokeBegin() {
        send("brush", "stroke_begin", "sphere", "stone", 1, 1, BlockPos.ORIGIN, "");
    }

    public static void strokeEnd() {
        send("brush", "stroke_end", "sphere", "stone", 1, 1, BlockPos.ORIGIN, "");
    }

    /** Set the player's selection pos1 (index 1) or pos2 (index 2) to a world block. */
    public static void selectPos(int index, BlockPos pos) {
        send("select", index == 1 ? "sel_pos1" : "sel_pos2", "sphere", "stone", 1, 1, pos, "");
    }

    /**
     * A whole-selection / clipboard operation (set, replace, walls, stack, move,
     * expand, copy, paste, rotate, flip, sel_union, …). {@code arg} is the block
     * / pattern (or empty), {@code amount} a count/degree, {@code dir} a
     * direction/axis/mode, {@code mask} the replace "from".
     */
    public static void op(String opId, String arg, int amount, String dir, String mask) {
        // NOTE: the packet's {@code brushType} slot doubles as the op's
        // direction/axis/mode field ({@code ServerEditorActionHandler.runOp}
        // reads {@code p.brushType()} as {@code dir}). It must carry {@code dir},
        // not a hardcoded placeholder, or stack/move/flip/expand lose their axis.
        send("op", opId, dir == null ? "" : dir, arg == null ? "" : arg, 1, amount, BlockPos.ORIGIN, mask == null ? "" : mask);
    }

    /** Positional generation tools: set a biome / plant a tree at a world point. */
    public static void applyBiome(String biomeId, BlockPos center) {
        applyBiome(biomeId, center, 4);
    }

    /** Set a biome in a cuboid of {@code radius} around a clicked world point. */
    public static void applyBiome(String biomeId, BlockPos center, int radius) {
        send("biome", "apply", "sphere", biomeId, Math.max(0, radius), 1, center, "");
    }

    public static void applyTree(String treeType, BlockPos center) {
        send("tree", "apply", "sphere", treeType, 1, 1, center, "");
    }

    public static void op(String opId) { op(opId, "", 1, "", ""); }
    public static void op(String opId, String arg) { op(opId, arg, 1, "", ""); }
    public static void op(String opId, int amount) { op(opId, "", amount, "", ""); }
    public static void op(String opId, int amount, String dir) { op(opId, "", amount, dir, ""); }
}
