package dev.buildpali.core.logic.edit;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import dev.buildpali.core.logic.texture.SideKinds;

/**
 * Block colours as the textures draw them: per block id its top, side and bottom face's representative
 * colour (linear-light mean, see {@link Oklab}). Textures live only on clients, so the server has two kinds:
 * <ul>
 *   <li>{@link #vanilla()}: the game's default resources, measured by the client's face table and kept as
 *       a resource ({@code vanilla_block_colors.txt}; the harness case {@code color.vanilla_table} checks it
 *       against the running game and writes a fresh copy when it is out of date);</li>
 *   <li>a player's own, sent by their client from the pack they use ({@link #receive}); the colour patterns
 *       and pictures they run pick from it ({@link #forPlayer}).</li>
 * </ul>
 * Text form, one block per line: {@code minecraft:stone 7E7E7E 7E7E7E 7E7E7E S 2.7} (top, side, bottom, {@code -}
 * for a face with no colour, then optionally how the four sides relate: {@code S} same, {@code T} turned,
 * {@code F} a front apart, {@code M} mixed, see {@link SideKinds}, {@code -} unknown; then optionally the top face's
 * contrast, its pattern's mean distance from its colour in Oklab ×100: 0.2 for concrete, 5 for bricks);
 * {@code #} starts a comment. The side is the
 * one that stands for the four (for a furnace one of its plain sides, not the front).
 */
public final class BlockColorTable {

    public static final int TOP = 0, SIDE = 1, BOTTOM = 2;
    /** Most blocks one table holds, and most characters a player's table may take on its way in. */
    static final int MAX_ENTRIES = 16384;
    static final int MAX_TEXT = 1 << 20;
    private static final String RESOURCE = "vanilla_block_colors.txt";

    private static volatile BlockColorTable vanilla;
    private static final Map<String, BlockColorTable> PLAYERS = new ConcurrentHashMap<String, BlockColorTable>();
    private static final Map<String, StringBuilder> INCOMING = new ConcurrentHashMap<String, StringBuilder>();

    private final Map<String, int[]> faces;
    private final Map<Object, Object> derived = new ConcurrentHashMap<Object, Object>();

    private BlockColorTable(Map<String, int[]> faces) {
        this.faces = Collections.unmodifiableMap(faces);
    }

    /** The game's default resources' colours (empty when the resource is missing). */
    public static BlockColorTable vanilla() {
        BlockColorTable t = vanilla;
        if (t == null) {
            synchronized (BlockColorTable.class) {
                t = vanilla;
                if (t == null) {
                    t = parse(readResource());
                    vanilla = t;
                }
            }
        }
        return t;
    }

    private static String readResource() {
        InputStream in = BlockColorTable.class.getResourceAsStream(RESOURCE);
        if (in == null) return "";
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
                // nothing to do
            }
        }
    }

    /** Reads the text form; lines it can't read are skipped. */
    public static BlockColorTable parse(String text) {
        Map<String, int[]> out = new TreeMap<String, int[]>();
        if (text != null) {
            for (String raw : text.split("\n")) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\s+");
                if (p.length < 4 || p.length > 6 || p[0].length() > 256 || p[0].indexOf(':') < 1) continue;
                int[] c = new int[5];
                boolean ok = true;
                for (int i = 0; i < 3 && ok; i++) {
                    c[i] = colour(p[i + 1]);
                    ok = c[i] != -2;
                }
                c[3] = p.length >= 5 ? kind(p[4]) : -1;
                c[4] = p.length == 6 ? tenths(p[5]) : -1;
                if (!ok || c[3] == -2 || c[4] == -2) continue;
                out.put(p[0].toLowerCase(Locale.ROOT), c);
                if (out.size() >= MAX_ENTRIES) break;
            }
        }
        return new BlockColorTable(out);
    }

    private static final String KINDS = "STFM";

    /** "S", "T", "F", "M" → the kind's ordinal; "-" → -1; anything else → -2. */
    private static int kind(String s) {
        if ("-".equals(s)) return -1;
        int k = s.length() == 1 ? KINDS.indexOf(s.charAt(0)) : -1;
        return k < 0 ? -2 : k;
    }

    /** "2.7" → 27 (tenths), "-" → -1; anything else (or negative, or past 1000) → -2. */
    private static int tenths(String s) {
        if ("-".equals(s)) return -1;
        try {
            double v = Double.parseDouble(s);
            return v < 0 || v > 1000 || Double.isNaN(v) ? -2 : (int) Math.round(v * 10);
        } catch (NumberFormatException e) {
            return -2;
        }
    }

    /** "RRGGBB" → 0xRRGGBB, "-" → -1, anything else → -2. */
    private static int colour(String s) {
        if ("-".equals(s)) return -1;
        if (s.length() != 6) return -2;
        try {
            return Integer.parseInt(s, 16);
        } catch (NumberFormatException e) {
            return -2;
        }
    }

    /**
     * Builds a table from id → {top, side, bottom}, {.., side kind ordinal} or {.., side kind, contrast in tenths}
     * (-1 for none).
     */
    public static BlockColorTable of(Map<String, int[]> faces) {
        Map<String, int[]> out = new TreeMap<String, int[]>();
        for (Map.Entry<String, int[]> e : faces.entrySet()) {
            int[] v = e.getValue();
            out.put(e.getKey(), new int[]{v[0], v[1], v[2], v.length > 3 ? v[3] : -1, v.length > 4 ? v[4] : -1});
        }
        return new BlockColorTable(out);
    }

    /** The text form, sorted by id. */
    public String format() {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, int[]> e : faces.entrySet()) {
            int[] v = e.getValue();
            b.append(e.getKey());
            for (int i = 0; i < 3; i++) b.append(' ').append(v[i] < 0 ? "-" : String.format(Locale.ROOT, "%06X", v[i]));
            if (v[3] >= 0 || v[4] >= 0) b.append(' ').append(v[3] >= 0 ? String.valueOf(KINDS.charAt(v[3])) : "-");
            if (v[4] >= 0) b.append(' ').append(v[4] / 10).append('.').append(v[4] % 10);
            b.append('\n');
        }
        return b.toString();
    }

    /** {@code face}'s colour (TOP, SIDE or BOTTOM) of {@code blockId} ("minecraft:stone"), or -1. */
    public int face(String blockId, int face) {
        int[] c = blockId == null ? null : faces.get(blockId);
        return c == null ? -1 : c[face];
    }

    /** The top face's contrast (Oklab ×100; 0 is one flat colour), or -1 when the table doesn't say. */
    public double contrast(String blockId) {
        int[] c = blockId == null ? null : faces.get(blockId);
        return c == null || c[4] < 0 ? -1 : c[4] / 10.0;
    }

    /** How {@code blockId}'s four sides relate, or null when the table doesn't say. */
    public SideKinds.Kind sideKind(String blockId) {
        int[] c = blockId == null ? null : faces.get(blockId);
        return c == null || c[3] < 0 ? null : SideKinds.Kind.values()[c[3]];
    }

    /** The top face's colour, or -1: what a block looks like from above, the colour patterns' colour. */
    public int top(String blockId) {
        return face(blockId, TOP);
    }

    public Set<String> ids() {
        return faces.keySet();
    }

    public int size() {
        return faces.size();
    }

    public boolean isEmpty() {
        return faces.isEmpty();
    }

    /**
     * Something worked out from this table once and kept with it (a palette's Oklab values), under
     * {@code key}; a new table, as when a player's pack changes, starts again.
     */
    @SuppressWarnings("unchecked")
    <T> T derived(Object key, Supplier<T> make) {
        Object v = derived.get(key);
        if (v == null) {
            v = make.get();
            derived.put(key, v);
        }
        return (T) v;
    }

    // ------------------------------------------------------------------ per player

    /** The table {@code playerId} sent, or {@link #vanilla()} when none (or no player). */
    public static BlockColorTable forPlayer(String playerId) {
        BlockColorTable t = playerId == null ? null : PLAYERS.get(playerId);
        return t != null ? t : vanilla();
    }

    /** Whether {@code playerId} has sent a table. */
    public static boolean hasPlayerTable(String playerId) {
        return playerId != null && PLAYERS.containsKey(playerId);
    }

    /**
     * One piece of a player's table on its way in (a table can take more than one packet). {@code first}
     * starts it again; on {@code last} it replaces what they had. A table past {@link #MAX_TEXT} characters
     * is dropped.
     */
    public static void receive(String playerId, boolean first, boolean last, String chunk) {
        if (playerId == null) return;
        StringBuilder b = first ? new StringBuilder() : INCOMING.get(playerId);
        if (b == null) return;   // a piece without its start
        if (chunk != null) b.append(chunk);
        if (b.length() > MAX_TEXT) {
            INCOMING.remove(playerId);
            return;
        }
        if (!last) {
            INCOMING.put(playerId, b);
            return;
        }
        INCOMING.remove(playerId);
        BlockColorTable t = parse(b.toString());
        if (t.isEmpty()) PLAYERS.remove(playerId);
        else PLAYERS.put(playerId, t);
    }

    /** Forgets a player's table (they left). */
    public static void forget(String playerId) {
        if (playerId == null) return;
        PLAYERS.remove(playerId);
        INCOMING.remove(playerId);
    }
}
