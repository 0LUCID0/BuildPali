package dev.buildpali.gui.integration;

import net.minecraft.util.math.BlockPos;

import java.lang.reflect.Method;
import net.minecraft.util.math.Direction;
import dev.buildpali.gui.common.macro.ActionSequenceStore;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;

/**
 * Reflection bridge from the GUI module to the core client's
 * {@code EditorActionPacketSender}. The editor GUI talks to the server through
 * a structured C2S packet (AXIOM-style) rather than {@code /bp} chat commands;
 * reflection keeps the gui↔core modules compile-isolated (same approach as
 * {@code SculptModeHandler}).
 * <p>Parts: reflective sender lookup and server-support check · log of executed commands · one send method per editor
 * action (schematics, brushes, selection, entities, capabilities, queries)
 */
public final class GuiEditorPackets {

    private GuiEditorPackets() {}

    private static Method sendMethod;
    private static Method canSendMethod;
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
                canSendMethod = c.getMethod("canSend");
            } catch (Throwable t) {
                sendMethod = null;
                canSendMethod = null;
            }
        }
        return sendMethod;
    }

    /**
     * Returns true when connected server supports the BuildPali editor packet channel (or if core packet sender
     * isn't loaded in standalone unit/screen contexts).
     */
    public static boolean isServerSupported() {
        sender();
        if (canSendMethod == null) return true;
        try {
            return Boolean.TRUE.equals(canSendMethod.invoke(null));
        } catch (Throwable t) {
            return true;
        }
    }

    private static void send(String tool, String action, String brushType, String block,
                             int radius, int amount, BlockPos center, String mask) {
        // the payload's limits (tool, action 16; brushType 32; block 4096; mask 128): a longer one
        // fails to encode, and a packet that fails to encode disconnects the client
        if (len(tool) > 16 || len(action) > 16 || len(brushType) > 32 || len(block) > MAX_BLOCK || len(mask) > 128) {
            LoggerFactory.getLogger("buildpali-gui").warn(
                "editor packet not sent, a field is over its limit: {} {} ({}/{}/{})", tool, action,
                len(brushType), len(block), len(mask));
            return;
        }
        Method m = sender();
        if (m == null) return;
        try {
            m.invoke(null, tool, action, brushType, block, radius, amount, center, mask);
        } catch (Throwable ignored) {}
    }

    /** Longest block / pattern text one action carries (the core payload's limit). */
    public static final int MAX_BLOCK = 4096;

    private static int len(String s) {
        return s == null ? 0 : s.length();
    }

    /** Longest share code one install packet carries (the core payload's limit). */
    public static final int MAX_BLUEPRINT_CODE = 32_000;

    /**
     * Axiom's Clipboard Installation: sends a blueprint share code ({@code /bp schematic code}) for the
     * server to install into the library. Through the core client's sender, by reflection.
     */
    public static boolean installBlueprint(String code) {
        try {
            Class<?> c = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.client.BlueprintInstallPacketSender");
            return Boolean.TRUE.equals(c.getMethod("send", String.class).invoke(null, code));
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * NBT editor: ask for {@code target}'s NBT ({@code block:x,y,z} or {@code entity:<uuid>};
     * empty {@code snbt}), or merge {@code snbt} into it. Through the core client's sender.
     */
    public static boolean nbtEdit(String target, String snbt) {
        try {
            Class<?> c = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.client.NbtEditPacketSender");
            return Boolean.TRUE.equals(c.getMethod("send", String.class, String.class).invoke(null, target, snbt));
        } catch (Throwable t) {
            return false;
        }
    }

    /** Bind the GUI brush server-side. */
    public static void configureBrush(String brushType, String block, int radius, int amount, String mask) {
        send("brush", "configure", brushType, block, radius, amount, BlockPos.ORIGIN, mask);
    }

    /** Trigger the bound GUI brush at a world position, optionally mask-filtered. */
    public static void applyBrush(BlockPos center, String mask) {
        // the typed form applies at the looked-at block; the packet carries the clicked one
        if (center != null) recordExecutedCommand("/bp tool apply");
        send("brush", "apply", "sphere", "stone", 1, 1, center, mask);
    }

    /** Place a shape primitive at a world position. */
    public static void applyShape(String shapeType, String block, int radius, int height, BlockPos center) {
        recordExecutedCommand("/bp generate " + (shapeType == null ? "sphere" : shapeType)
            + " " + (block == null || block.isBlank() ? "stone" : block) + " " + radius);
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
        recordExecutedCommand("/bp schematic load " + (name == null ? "" : name));
        send("schem", "load", "sphere", name == null ? "" : name, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Save the current <em>selection</em> as a blueprint, captured server-side in one step. */
    public static void schemSaveSelection(String name) {
        recordExecutedCommand("/bp schematic save " + (name == null ? "" : name));
        send("schem", "save_selection", "sphere", name == null ? "" : name, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Delete a blueprint from BuildPali's folder (WorldEdit's folder is never touched). */
    public static void schemDelete(String name) {
        recordExecutedCommand("/bp schematic delete " + (name == null ? "" : name));
        send("schem", "delete", "sphere", name == null ? "" : name, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Executed /bp command entry recorded for the copyable History command log (§9.6). */
    public record CommandLogEntry(long timestampMs, String command) {}

    private static final int MAX_COMMAND_LOG = 100;
    private static final ArrayDeque<CommandLogEntry> COMMAND_LOG = new ArrayDeque<>();
    private static volatile String lastExecutedCommand = "";
    private static volatile long lastExecutedCommandMs = 0L;

    /** Last executed or GUI-dispatched /bp command line for Status Bar transparency. */
    public static String lastExecutedCommand() {
        return lastExecutedCommand;
    }

    /** Epoch millis when {@link #lastExecutedCommand()} was updated. */
    public static long lastExecutedCommandMs() {
        return lastExecutedCommandMs;
    }

    /** Snapshot of recorded executed /bp commands, newest first. */
    public static synchronized List<CommandLogEntry> commandLog() {
        return List.copyOf(COMMAND_LOG);
    }

    /** Clears recorded command log entries and resets last-command status pill. */
    public static synchronized void clearCommandLog() {
        COMMAND_LOG.clear();
        lastExecutedCommand = "";
        lastExecutedCommandMs = 0L;
    }

    private static synchronized void recordExecutedCommand(String cmd) {
        if (auditTap != null || cmd == null || cmd.isBlank()) return;
        String clean = cmd.replace('\r', ' ').replace('\n', ' ').trim();
        if (!clean.startsWith("/")) {
            clean = clean.startsWith("bp ") || "bp".equals(clean) ? "/" + clean : "/bp " + clean;
        }
        long now = System.currentTimeMillis();
        lastExecutedCommand = clean;
        lastExecutedCommandMs = now;
        COMMAND_LOG.addFirst(new CommandLogEntry(now, clean));
        while (COMMAND_LOG.size() > MAX_COMMAND_LOG) {
            COMMAND_LOG.removeLast();
        }
    }

    /**
     * While set, GUI /bp commands are handed to it instead of sent: the editor test harness
     * collects what every button would run and parses it against the server's command tree.
     */
    public static volatile Consumer<String> auditTap;

    /**
     * A /bp command from the GUI, which the server runs as the player: the GUI never types in
     * chat. Up to {@link #MAX_BLOCK} (4096) characters (the payload's block field limit).
     */
    public static void bpCommand(String command) {
        String c = command == null ? "" : command.replace('\r', ' ').replace('\n', ' ').trim();
        Consumer<String> tap = auditTap;
        if (tap != null) { tap.accept(c); return; }
        if (c.isEmpty()) return;
        if (c.length() > MAX_BLOCK) {
            c = c.substring(0, MAX_BLOCK);
        }
        recordExecutedCommand(c);
        ActionSequenceStore.recordBpCommand(c);
        send("op", "bp_command", "", c, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Teleports the player (free camera 'T', saved views); the server runs it as the player's /tp. */
    public static void teleport(double x, double y, double z, float yaw, float pitch) {
        send("op", "teleport", "", String.format(Locale.ROOT, "%.3f,%.3f,%.3f,%.2f,%.2f", x, y, z, yaw, pitch),
            1, 1, BlockPos.ORIGIN, "");
    }

    /** Turns one state property (half, facing, ...) of the block at {@code pos}; undoable. */
    public static void stateFlip(BlockPos pos, String property) {
        recordExecutedCommand("/bp near state " + (property == null ? "" : property));
        send("op", "state_flip", property == null ? "" : property, "", 1, 1, pos, "");
    }

    /** Sets the front text of the sign at {@code pos}: up to four newline-separated lines; undoable. */
    public static void signText(BlockPos pos, String lines) {
        send("op", "sign_text", "", lines == null ? "" : lines, 1, 1, pos, "");
    }

    /**
     * Symmetry: brush dabs and shape placements are repeated mirrored across the given axes,
     * through the centre of the {@code origin} block. All false turns it off.
     */
    public static void symmetry(boolean x, boolean y, boolean z, BlockPos origin) {
        symmetry(x, y, z, 1, origin);
    }

    /** As above, plus {@code rotation} copies (2 or 4) turned about the origin's vertical axis. */
    public static void symmetry(boolean x, boolean y, boolean z, int rotation, BlockPos origin) {
        String axes = (x ? "x" : "") + (y ? "y" : "") + (z ? "z" : "") + (rotation > 1 ? "r" + rotation : "");
        recordExecutedCommand("/bp tool symmetry " + (axes.isEmpty() ? "off" : axes));
        send("op", "symmetry", axes, "", 1, 1, origin == null ? BlockPos.ORIGIN : origin, "");
    }

    /**
     * Text tool: {@code text} in blocks of {@code pattern}, centred on {@code anchor}, facing a
     * reader who looks {@code facing} (north/south/east/west). Standing, or lying on the floor.
     */
    public static void text(String text, String pattern, int scale, int depth, boolean floor, String facing, BlockPos anchor) {
        text(text, pattern, scale, depth, floor, facing, anchor, "pixel");
    }

    public static void text(String text, String pattern, int scale, int depth, boolean floor, String facing, BlockPos anchor, String fontSpec) {
        String t = text == null ? "" : text;
        if (t.isBlank() || t.length() > 256) return;
        String safeFont = (fontSpec == null || fontSpec.isBlank()) ? "pixel" : fontSpec.replace(':', '_');
        recordExecutedCommand("/bp generate text " + t);
        send("op", "text", (floor ? "floor:" : "wall:") + (facing == null ? "north" : facing) + ":" + safeFont, t,
            depth, scale, anchor, pattern == null ? "" : (pattern.length() > 128 ? pattern.substring(0, 128) : pattern));
    }

    /**
     * Lasso: the clicked columns, in order, as the selection polygon from minY to maxY. As many
     * points as fit the payload's two text fields (about 28); the rest are dropped.
     */
    public static void lasso(List<BlockPos> points, int minY, int maxY) {
        StringBuilder sb = new StringBuilder();
        for (BlockPos p : points) {
            String next = p.getX() + "," + p.getZ() + ";";
            if (sb.length() + next.length() > 384) break;
            sb.append(next);
        }
        String all = sb.toString();
        String head = all.length() > 256 ? all.substring(0, all.lastIndexOf(';', 255) + 1) : all;
        String tail = all.substring(head.length());
        recordExecutedCommand("/bp selection lasso");
        send("op", "lasso", "", head, maxY, minY, BlockPos.ORIGIN, tail);
    }

    /** Filter Selection: keep only the selected blocks that match {@code mask}. */
    public static void selFilter(String mask) {
        String m = mask == null ? "" : mask.trim();
        if (m.isEmpty()) return;
        recordExecutedCommand("/bp selection filter " + m);
        send("op", "sel_filter", "", m.length() > 256 ? m.substring(0, 256) : m, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Freehand Select: add the blocks under a sphere to the painted selection ({@code fresh}: start over). */
    public static void selPaint(BlockPos center, int radius, boolean fresh) {
        send("op", "sel_paint", "", "", radius, fresh ? 1 : 0, center, "");
    }

    /** Autoshade the selection: {@code palette} darkest first, lit from {@code light} (up, north...). */
    public static void autoshade(String palette, String light) {
        recordExecutedCommand("/bp edit autoshade " + (palette == null ? "" : palette.trim()) + " " + (light == null ? "up" : light));
        send("op", "autoshade", light == null ? "up" : light, palette == null ? "" : palette, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Palette Replace: "from>to; from>to; ..." over the selection (up to 384 characters). */
    public static void paletteReplace(String mapping) {
        String m = mapping == null ? "" : mapping.trim();
        if (m.isEmpty() || m.length() > MAX_BLOCK) return;
        recordExecutedCommand("/bp edit replace pairs " + m.replace(">", " ").replace(";", " ").replaceAll("\\s+", " "));
        send("op", "palette_replace", "", m, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Distort Selection: blocks shift up to {@code strength} along a noise with bends {@code scale} long. */
    public static void distort(int strength, int scale) {
        recordExecutedCommand("/bp edit distort " + scale + " " + strength);
        send("op", "distort", "", "", scale, strength, BlockPos.ORIGIN, "");
    }

    /** Path tool: a smooth path through {@code points} (as many as fit 256 characters) in {@code pattern}. */
    public static void path(List<BlockPos> points, String pattern, int thickness, double tension) {
        StringBuilder sb = new StringBuilder();
        for (BlockPos q : points) {
            String next = q.getX() + "," + q.getY() + "," + q.getZ() + ";";
            if (sb.length() + next.length() > 256) break;
            sb.append(next);
        }
        String pat = pattern == null || pattern.isBlank() ? "stone" : pattern.trim();
        recordExecutedCommand("/bp tool brush spline " + pat + " " + thickness);
        send("op", "path", "", sb.toString(), thickness, (int) Math.round(tension * 100), BlockPos.ORIGIN,
            pat.length() > 128 ? pat.substring(0, 128) : pat);
    }

    /** Axiom's modelling tool: a {@code type} surface (smart, flat, bezier, catmull) through the path points. */
    public static void surface(List<BlockPos> points, String pattern, int thickness, String type) {
        StringBuilder sb = new StringBuilder();
        for (BlockPos q : points) {
            String next = q.getX() + "," + q.getY() + "," + q.getZ() + ";";
            if (sb.length() + next.length() > 256) break;
            sb.append(next);
        }
        String pat = pattern == null || pattern.isBlank() ? "stone" : pattern.trim();
        String stype = type == null ? "smart" : type;
        recordExecutedCommand("/bp edit surface " + stype + " " + pat);
        send("op", "surface", stype, sb.toString(), Math.max(1, thickness), 0, BlockPos.ORIGIN,
            pat.length() > 128 ? pat.substring(0, 128) : pat);
    }

    /** Shatter the selection into {@code pieces} fragments with cracks {@code crack} blocks wide. */
    public static void shatter(int pieces, int crack) {
        recordExecutedCommand("/bp edit shatter " + pieces + " " + crack);
        send("op", "shatter", "", "", crack, pieces, BlockPos.ORIGIN, "");
    }

    /** Places a block, item or text display at {@code at}; undoable. */
    public static void displaySpawn(BlockPos at, String kind, String content, float scale, int yaw) {
        String c = content == null ? "" : (content.length() > 256 ? content.substring(0, 256) : content);
        recordExecutedCommand("/bp display spawn " + (kind == null ? "block" : kind) + " " + c);
        send("op", "display_spawn", kind == null ? "block" : kind, c, Math.round(scale * 100), yaw, at, "");
    }

    /** Changes a display's content (blank keeps it), size and turn; undoable. */
    public static void displayEdit(UUID id, String content, float scale, int yaw) {
        String c = content == null ? "" : (content.length() > 256 ? content.substring(0, 256) : content);
        recordExecutedCommand("/bp display edit " + id);
        send("op", "display_edit", "", c, Math.round(scale * 100), yaw, BlockPos.ORIGIN, id.toString());
    }

    /** Removes a display; undoable. */
    public static void displayDelete(UUID id) {
        recordExecutedCommand("/bp display delete " + id);
        send("op", "display_delete", "", "", 1, 1, BlockPos.ORIGIN, id.toString());
    }

    /** Transforms an entity (pos/rot/scale/reset) with undo (§9.12). */
    public static void entityTransform(UUID id, String spec) {
        if (id == null || spec == null || spec.isBlank()) return;
        send("op", "entity_xform", "", spec, 1, 1, BlockPos.ORIGIN, id.toString());
    }

    /** Duplicates a manageable entity with undo (§9.12). */
    public static void entityDuplicate(UUID id) {
        if (id == null) return;
        recordExecutedCommand("/bp entity duplicate " + id);
        send("op", "entity_dup", "", "", 1, 1, BlockPos.ORIGIN, id.toString());
    }

    /** Deletes a Display/ArmorStand/Marker entity with undo (§9.12). */
    public static void entityDelete(UUID id) {
        if (id == null) return;
        recordExecutedCommand("/bp entity delete " + id);
        send("op", "entity_del", "", "", 1, 1, BlockPos.ORIGIN, id.toString());
    }

    /** Applies pose & visibility flags from SNBT onto an existing ArmorStand (§9.12). */
    public static void entityPose(UUID id, String snbt) {
        if (id == null || snbt == null || snbt.isBlank()) return;
        recordExecutedCommand("/data merge entity " + id + " " + snbt);
        send("op", "entity_pose", "", snbt, 1, 1, BlockPos.ORIGIN, id.toString());
    }

    /** Edits common and type-specific advanced DisplayEntity options (§9.12). */
    public static void displayEditAdvanced(UUID id, String kind, String spec) {
        if (id == null || spec == null || spec.isBlank()) return;
        send("op", "display_adv", kind == null ? "" : kind, spec, 1, 1, BlockPos.ORIGIN, id.toString());
    }

    /** No Clip, Phantom or No Updates ("no_clip", "phantom", "no_updates") on or off for this player. */
    public static void capFlag(String flag, boolean on) {
        send("op", "cap_flag", flag, "", 1, on ? 1 : 0, BlockPos.ORIGIN, "");
    }

    /** Infinite Reach on or off (the server grows the player's reach). */
    public static void capReach(boolean on) {
        send("op", "cap_reach", "", "", 1, on ? 1 : 0, BlockPos.ORIGIN, "");
    }

    /** Synchronizes player flight and walk speed multiplier (encoded as percentage, e.g. 100 = 1.0x) to server abilities. */
    public static void capSpeed(float multiplier) {
        int pct = Math.max(10, Math.min(1600, Math.round(multiplier * 100f)));
        send("op", "cap_speed", "", "", 1, pct, BlockPos.ORIGIN, "");
    }

    /** Replace Mode: the block at {@code pos} (clicked on {@code side}) becomes the held block. */
    public static void capReplace(BlockPos pos, Direction side) {
        send("op", "cap_replace", side == null ? "up" : side.asString(), "", 1, 1, pos, "");
    }

    /**
     * Clentaminator: terrain dressing sprayed in a ball of {@code radius} around {@code pos}.
     * {@code mode} is terrain, decorations, crops or clear; {@code density} a percentage.
     */
    public static void clentaminate(String mode, String option, int radius, int density, BlockPos pos) {
        send("op", "clentaminate", mode == null ? "decorations" : mode, option == null ? "" : option, radius, density, pos, "");
    }

    /** Force Place: the held block against {@code side} of {@code pos}, ignoring placement rules. */
    public static void capForce(BlockPos pos, Direction side) {
        send("op", "cap_force", side == null ? "up" : side.asString(), "", 1, 1, pos, "");
    }

    /** Angel Placement: the held block at {@code pos}, in mid-air. */
    public static void capAngel(BlockPos pos) {
        send("op", "cap_angel", "", "", 1, 1, pos, "");
    }

    /** Tinker: turn the block at {@code pos} (sneaking: flip it). */
    public static void capTinker(BlockPos pos, boolean sneaking) {
        send("op", "cap_tinker", sneaking ? "sneak" : "", "", 1, 1, pos, "");
    }

    /**
     * Entity panel: count what {@code filter} (all|monsters|animals|items|displays) takes within
     * {@code radius} blocks of {@code center} (null: the player), or in the selection.
     */
    public static void entityCount(String filter, int radius, BlockPos center, boolean inSelection) {
        send("op", "entity_count", filter, inSelection ? "sel" : "", 1, radius, center == null ? BlockPos.ORIGIN : center, "");
    }

    /** Entity panel: remove (no drops) what {@link #entityCount} would count. */
    public static void entityRemove(String filter, int radius, BlockPos center, boolean inSelection) {
        send("op", "entity_remove", filter, inSelection ? "sel" : "", 1, radius, center == null ? BlockPos.ORIGIN : center, "");
    }

    /** Summon {@code type} at {@code at} with {@code nbt} (SNBT, 256 characters at most), as the player's /summon. */
    public static boolean entitySummon(String type, BlockPos at, String nbt) {
        String n = nbt == null ? "" : nbt.trim();
        if (n.length() > 256 || type == null || type.length() > 32) return false;
        send("op", "entity_summon", type, n, 1, 1, at == null ? BlockPos.ORIGIN : at, "");
        return true;
    }

    /** Ask for the server's clipboard history (answered after the player's queued edits). */
    public static void clipHistoryList() {
        send("op", "cliphist_list", "", "", 1, 1, BlockPos.ORIGIN, "");
    }

    /** Ask for the player's jobs and the server's tick time (answered at once). */
    public static void jobList() {
        send("op", "job_list", "", "", 1, 1, BlockPos.ORIGIN, "");
    }

    /** Ask for the history view's rows (answered after the player's queued edits). */
    public static void historyList() {
        send("op", "history_list", "", "", 1, 1, BlockPos.ORIGIN, "");
    }

    /** World properties: {@code what} is time (ticks), weather (clear/rain/thunder) or rule (name=value). */
    public static void world(String what, String value) {
        recordExecutedCommand("/bp util " + (what == null ? "" : what)
            + (value != null && !value.isBlank() ? " " + value.trim() : ""));
        send("world", what, "", value == null ? "" : value, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Magic Select: select the blocks of {@code clicked}'s kind connected to it (at most 50000). */
    public static void magicSelect(BlockPos clicked) {
        send("op", "magic_select", "", "", 1, 50_000, clicked, "");
    }

    /**
     * Magic select with the tool's options: {@code anyBlock} joins every non-air block, {@code edges} joins at edges and
     * corners too, at most {@code limit} blocks, the result new / added / taken out ({@code mode}).
     */
    public static void magicSelect(BlockPos clicked, boolean anyBlock, boolean edges, int limit, String mode) {
        magicSelect(clicked, (anyBlock ? "|any" : "") + (edges ? "|edges" : ""), limit, mode);
    }

    /** Magic select with the options as words ({@code FuzzySelector.words}), at most {@code limit}, in {@code mode}. */
    public static void magicSelect(BlockPos clicked, String optionWords, int limit, String mode) {
        String opts = "m" + (optionWords == null ? "" : optionWords)
            + ("union".equals(mode) ? "|union" : "subtract".equals(mode) ? "|subtract" : "intersect".equals(mode) ? "|intersect" : "");
        send("op", "magic_select", opts, "", 1, Math.max(1, limit), clicked, "");
    }

    /** One freehand dab with the tool's mode ("new" starts over on a stroke's first dab). */
    public static void selPaint(BlockPos center, int radius, boolean fresh, String mode) {
        send("op", "sel_paint", mode == null ? "new" : mode, "", radius, fresh ? 1 : 0, center, "");
    }

    /**
     * A set of blocks as the selection (the lasso's), new / added / taken out: runs along +x from the set's first
     * block, as big-endian shorts (dx, dy, dz, length) in base64, as many as fit a packet; the first packet carries
     * the mode, the rest add to it (or take out, for "subtract").
     */
    public static void selSet(Collection<BlockPos> blocks, String mode) {
        if (blocks.isEmpty()) return;
        List<BlockPos> sorted = new ArrayList<>(blocks);
        sorted.sort(Comparator.comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX));
        BlockPos origin = sorted.get(0);
        List<int[]> runs = new ArrayList<>();
        for (BlockPos p : sorted) {
            int[] last = runs.isEmpty() ? null : runs.get(runs.size() - 1);
            if (last != null && last[1] == p.getY() - origin.getY() && last[2] == p.getZ() - origin.getZ()
                    && last[0] + last[3] == p.getX() - origin.getX() && last[3] < 4096) {
                last[3]++;
            } else {
                int dx = p.getX() - origin.getX(), dy = p.getY() - origin.getY(), dz = p.getZ() - origin.getZ();
                if (Math.abs(dx) > 32000 || Math.abs(dy) > 32000 || Math.abs(dz) > 32000) continue;
                runs.add(new int[]{dx, dy, dz, 1});
            }
        }
        // 288 bytes (36 runs) a packet: 384 base64 characters, the block (256) and mask (128) fields together
        String m = mode == null ? "new" : mode;
        for (int i = 0; i < runs.size(); i += 36) {
            ByteBuffer buf = ByteBuffer.allocate(Math.min(36, runs.size() - i) * 8);
            for (int k = i; k < Math.min(i + 36, runs.size()); k++) {
                int[] r = runs.get(k);
                buf.putShort((short) r[0]).putShort((short) r[1]).putShort((short) r[2]).putShort((short) r[3]);
            }
            String b64 = Base64.getEncoder().encodeToString(buf.array());
            String head = b64.length() > 256 ? b64.substring(0, 256) : b64, tail = b64.substring(head.length());
            boolean first = i == 0;
            send("op", "sel_set", first ? m : ("new".equals(m) ? "union" : m), head, 1, first ? 1 : 0, origin, tail);
        }
    }

    /** Paste the clipboard with its min corner at {@code target}. */
    public static void pasteAt(BlockPos target) {
        if (target != null) {
            recordExecutedCommand("/bp clipboard paste at=" + target.getX() + "," + target.getY() + "," + target.getZ());
        }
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
        if (auditTap == null) {
            ActionSequenceStore.recordEditorOp(opId, arg, amount, dir, mask);
            StringBuilder summary = new StringBuilder("/bp ").append(opId == null ? "op" : opId);
            if (mask != null && !mask.isBlank()) summary.append(' ').append(mask.trim());
            if (arg != null && !arg.isBlank()) summary.append(' ').append(arg.trim());
            if (dir != null && !dir.isBlank()) summary.append(' ').append(dir.trim());
            if (amount > 1) summary.append(' ').append(amount);
            recordExecutedCommand(summary.toString());
        }
        send("op", opId, dir == null ? "" : dir, arg == null ? "" : arg, 1, amount, BlockPos.ORIGIN, mask == null ? "" : mask);
    }

    /** Positional generation tools: set a biome / plant a tree at a world point. */
    public static void applyBiome(String biomeId, BlockPos center) {
        applyBiome(biomeId, center, 4);
    }

    /** Set a biome in a cuboid of {@code radius} around a clicked world point. */
    public static void applyBiome(String biomeId, BlockPos center, int radius) {
        recordExecutedCommand("/bp generate biome " + (biomeId == null ? "" : biomeId) + " " + Math.max(0, radius));
        send("biome", "apply", "sphere", biomeId, Math.max(0, radius), 1, center, "");
    }

    /** The editor camera is in {@code chunkCorner}'s chunk (null: it is off): the chunks sent follow it. */
    public static void editorCamera(BlockPos chunkCorner) {
        if (chunkCorner == null) send("camera", "off", "sphere", "", 1, 1, BlockPos.ORIGIN, "");
        else send("camera", "pos", "sphere", "", 1, 1, chunkCorner, "");
    }

    /** Asks the server for every id of a registry the client lacks ("feature", "structure"): a registry_ids reply. */
    public static void registryList(String kind) {
        send("registry", "list", "sphere", kind == null ? "" : kind, 1, 1, BlockPos.ORIGIN, "");
    }

    /** Queries the server for land-protected blocks inside {@code [origin, origin + size)} (§9.5). */
    public static void queryProtection(BlockPos origin, int sizeX, int sizeY, int sizeZ) {
        send("protection", "query", "", sizeX + "," + sizeY + "," + sizeZ, 0, 0, origin, "");
    }

    public static void applyTree(String treeType, BlockPos center) {
        recordExecutedCommand("/bp generate tree " + (treeType == null ? "oak" : treeType));
        send("tree", "apply", "sphere", treeType, 1, 1, center, "");
    }

    public static void op(String opId) { op(opId, "", 1, "", ""); }
    public static void op(String opId, String arg) { op(opId, arg, 1, "", ""); }
    public static void op(String opId, int amount) { op(opId, "", amount, "", ""); }
    public static void op(String opId, int amount, String dir) { op(opId, "", amount, dir, ""); }
}
