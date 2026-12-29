package dev.buildpali.core.logic.command;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.EditorShapes;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * The /bp line of an editor button: the server runs it and the editor shows it, so what is shown is what ran.
 *
 * <p>Lines come without the leading {@code /bp}. Null means there is no typed form that does the same.</p>
 */
public final class EditorOpLine {

    private EditorOpLine() {}

    /** The packet's slots as they are sent; {@code at} is the block a point tool clicked (null for the ops without one). */
    public static String of(String op, String blockArg, String dirArg, String maskArg, int amount, int radius, BlockPos3i at) {
        String block = blockArg == null ? "" : blockArg.trim();
        String dir = dirArg == null ? "" : dirArg.trim();
        String mask = maskArg == null ? "" : maskArg.trim();
        int amt = Math.max(1, amount);

        switch (op) {
            case "set":
            case "fill": return block.isEmpty() ? null : "edit set " + block;
            case "replace": return block.isEmpty() || mask.isEmpty() ? null : "edit replace " + mask + " " + block;
            case "walls":
            case "faces":
            case "overlay": return block.isEmpty() ? null : "edit " + op + " " + block;
            case "naturalize": return "edit naturalize";
            case "hollow":
            case "smooth": return "edit " + op + " " + amt;
            case "deform": return block.isEmpty() ? null : "edit deform " + quoteIfSpaced(block);
            case "stack": return "edit stack " + amt + " " + or(dir, "up");
            // the selection goes with the blocks (it stayed behind on the emptied cells, as if they had been deleted);
            // its air stays behind (moved, it cleared what stood where the blocks went)
            case "move": return "edit move " + amt + " " + or(dir, "up") + " -s -a";
            case "clone": return "edit clone " + amt + " " + or(dir, "up");
            case "count": return block.isEmpty() ? null : "selection count " + block;
            case "distr": return "selection distribution";
            case "expand":
            case "contract": return "selection " + op + " " + amt + after(dir);
            case "sel_shift": return "selection shift " + amt + after(dir);
            case "sel_clear": return "selection clear";
            case "sel_union": return "selection union";
            case "sel_intersect": return "selection intersect";
            case "sel_subtract": return "selection subtract";
            case "sel_mode": return dir.isEmpty() ? null : "selection wand mode " + dir;
            case "hpos1": return "selection pos1 aim";
            case "hpos2": return "selection pos2 aim";
            case "copy": return "clipboard copy";
            case "cut": return "clipboard cut";
            case "paste": return "clipboard paste";
            case "rotate": return "clipboard rotate " + amount;
            case "clip_scale": return "clipboard scale " + String.format(Locale.ROOT, "%.2f", clamp(amt, 25, 400) / 100.0);
            case "flip": return "clipboard flip " + or(dir, "x");
            case "undo": return "history undo";
            case "redo": return "history redo";
            case "undo_to": return "history undo block " + amt;
            case "redo_to": return "history redo block " + amt;
            // the selection turned, mirrored or pushed out in place (the builder handles): the same edit commands
            case "rotate_sel": return "edit rotate " + angle(block, amount) + " " + or(dir, "y");
            case "flip_sel": return "edit flip " + or(dir, "x");
            case "extrude_sel": return amount == 0 ? null : "edit extrude " + amount + " " + or(dir, "up");
            // the path tools: their own points (x,y,z;...) in the block slot, the pattern in the mask slot
            case "path": return block.isEmpty() ? null : "generate path line " + or(mask, "stone") + " " + ratio(clamp(amount, 0, 100))
                + " " + clamp(radius, 0, 8) + " points=" + noSpaces(block);
            case "surface": return block.isEmpty() ? null : "generate path surface " + or(dir, "smart") + " " + or(mask, "stone")
                + " " + clamp(radius, 1, 8) + " points=" + noSpaces(block);
            case "physics": return "on".equals(dir) || "off".equals(dir) ? "system configuration physics " + dir : null;
            // the selection as displays turned by any angle, and the selection edits of the edit panel
            case "rotate_display": return "edit rotate " + angle(block, amount) + " " + or(dir, "y") + " displays=true";
            case "palette_replace": return replacePairs(block + mask);
            case "distort": return "edit distort " + clamp(radius, 2, 64) + " " + clamp(amount, 1, 8);
            case "shatter": return "edit shatter " + clamp(amount, 2, 64) + " " + clamp(radius, 1, 4);
            case "autoshade": return block.isEmpty() ? null : "edit autoshade " + noSpaces(block) + " " + or(dir, "up");
            default: return at == null ? null : atPoint(op, blockArg, block, dir, mask, amount, radius, at);
        }
    }

    /** The point tools: the clicked block as {@code at=}. */
    private static String atPoint(String op, String typed, String block, String dir, String mask, int amount, int radius, BlockPos3i at) {
        switch (op) {
            case "paste_at": return "clipboard paste" + at(at);
            case "clentaminate": return dress(dir, block, radius, amount) + at(at);
            case "text": return block.isEmpty() ? null : text(typed, mask, amount, radius, dir) + at(at);
            case "state_flip": return dir.matches("[a-z_]+") ? "near state " + dir + at(at) : null;
            case "sign_text": return sign(typed) + at(at);
            case "symmetry": return dir.matches("x?y?z?(r2|r4)?") ? "tool symmetry " + or(dir, "off") + at(at) : null;
            default: return null;
        }
    }

    public static String tree(String type, BlockPos3i at) {
        return "generate tree " + type.trim() + at(at);
    }

    public static String biome(String biome, int radius, BlockPos3i at) {
        String id = biome.trim();
        return "near biome " + (id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id) + " " + Math.max(0, radius) + at(at);
    }

    /** The shape tool's click ("hsphere" is the hollow one), with the sizes {@code EditorShapes} gives each shape. */
    public static String shape(String type, String pattern, int radius, int height, BlockPos3i at) {
        String t = type == null || type.isEmpty() ? "sphere" : type;
        boolean hollow = EditorShapes.hollow(t);
        String base = hollow ? t.substring(1) : t;
        int r = Math.max(1, radius), h = Math.max(1, height);
        String size;
        switch (base) {
            case "cylinder":
            case "cone": size = r + " " + h; break;
            case "ellipsoid": size = r + " " + r + " " + r; break;
            case "torus": size = r + " " + plain(Math.max(1, Math.round(r / 3.0 * 1000) / 1000.0)); break;
            case "cuboid": size = r * 2 + " " + h + " " + r * 2; break;
            case "dome":
            case "pyramid":
            case "circle":
            case "sphere": size = String.valueOf(r); break;
            default: return null;
        }
        return "generate " + base + " " + or(pattern == null ? "" : pattern.trim(), "stone") + " " + size
            + (hollow ? " hollow=true" : "") + at(at);
    }

    /** The option that names a block: {@code " at=x,y,z"}. */
    public static String at(BlockPos3i c) {
        return " at=" + c.getX() + "," + c.getY() + "," + c.getZ();
    }

    private static String or(String s, String otherwise) {
        return s.isEmpty() ? otherwise : s;
    }

    private static String after(String s) {
        return s.isEmpty() ? "" : " " + s;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static String plain(double v) {
        return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }

    private static String ratio(int percent) {
        return BigDecimal.valueOf(percent).movePointLeft(2).stripTrailingZeros().toPlainString();
    }

    private static String noSpaces(String s) {
        return s.replaceAll("\\s+", "");
    }

    /** A brigadier quoted string: the text as typed, with quote and backslash escaped. */
    private static String quoted(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String quoteIfSpaced(String raw) {
        if (raw.length() >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) return raw;
        return raw.equals(noSpaces(raw)) ? raw : "\"" + raw.replace("\"", "\\\"") + "\"";
    }

    /** The palette panel's "from>to; from>to" as {@code edit replace pairs from to from to}. */
    private static String replacePairs(String mapping) {
        StringBuilder out = new StringBuilder();
        for (String pair : mapping.split("[;\\n]")) {
            int gt = pair.indexOf('>');
            if (gt <= 0 || gt == pair.length() - 1) continue;
            String from = noSpaces(pair.substring(0, gt)), to = noSpaces(pair.substring(gt + 1));
            if (from.isEmpty() || to.isEmpty()) continue;
            out.append(' ').append(from).append(' ').append(to);
        }
        return out.length() == 0 ? null : "edit replace pairs" + out;
    }

    /** The Clentaminator's mode and option (ground, "tall", crop[:grown]) as {@code near dress}. */
    private static String dress(String mode, String option, int radius, int density) {
        String r = " " + Math.max(1, radius) + " density=" + ratio(clamp(density, 1, 100));
        String opt = noSpaces(option).toLowerCase(Locale.ROOT);
        switch (mode) {
            case "terrain": return "near dress terrain" + r + (opt.isEmpty() ? "" : " ground=" + opt);
            case "crops": return "near dress crops " + (opt.isEmpty() ? "wheat" : opt.replace(":grown", "")) + r
                + (opt.endsWith(":grown") ? " grown=true" : "");
            case "clear": return "near dress clear" + r;
            default: return "near dress decorations" + r + (opt.contains("tall") ? " tall=true" : "");
        }
    }

    /** The text tool's "floor|wall:facing:font" with its text, pattern, scale and depth as {@code generate text}. */
    private static String text(String text, String pattern, int scale, int depth, String how) {
        String[] h = how.split(":", 3);
        String facing = h.length > 1 && h[1].matches("north|south|east|west") ? h[1] : "me";
        String font = h.length > 2 ? h[2] : "pixel";
        return "generate text " + or(noSpaces(pattern), "stone") + " " + quoted(text)
            + " scale=" + clamp(scale, 1, 6) + " depth=" + clamp(depth, 1, 8) + " dir=" + facing
            + ("floor".equals(h[0]) ? " floor=true" : "")
            + (font.isEmpty() || "pixel".equals(font) || font.matches(".*\\s.*") ? "" : " font=" + font);
    }

    /** The sign editor's newline-separated lines (four at most) as {@code near sign "line" ...}. */
    private static String sign(String lines) {
        String[] l = (lines == null ? "" : lines).split("\n", -1);
        StringBuilder out = new StringBuilder("near sign");
        for (int i = 0; i < Math.min(4, l.length); i++) out.append(' ').append(quoted(l[i]));
        return out.toString();
    }

    /** The angle the builder sent: the block slot's number when it has one (any angle, "22.5"), else whole degrees. */
    private static String angle(String block, int amount) {
        if (!block.isEmpty()) {
            try {
                double d = Double.parseDouble(block);
                if (!Double.isNaN(d) && !Double.isInfinite(d)) return plain(d);
            } catch (NumberFormatException ignored) {
                // not a number: the whole degrees
            }
        }
        return String.valueOf(amount);
    }
}
