package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.Surface;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * The editor's colours (Axiom's Style Editor): a preset — BuildPali dark, cyber, minimal,
 * light — with any token overridden, the accent among them, and the panel opacity.
 * Surfaces and buttons made through {@link #surface} and {@link #button} read the palette as
 * they draw, so a change shows at once; labels pick it up when their panel is rebuilt.
 * The theme tab's presets, accent and opacity used to be stored and never read.
 */
public final class EditorStyle {

    public enum Token {
        WINDOW_BG("window_bg"), ACTIVITY_BAR("activity_bar"), TOOLBAR_BG("toolbar_bg"),
        STATUS_BAR_BG("status_bar_bg"), PANEL_HEADER_BG("panel_header_bg"), POPUP_BG("popup_bg"),
        PILL_BG("pill_bg"), SECTION_BG("section_bg"), SEPARATOR("separator"), BORDER("border"),
        TEXT("text"), TEXT_MUTED("text_muted"), ACCENT("accent"),
        BUTTON("button"), BUTTON_HOVERED("button_hovered"), BUTTON_DISABLED("button_disabled"),
        CHIP_ARMED("chip_armed"), CHIP_ARMED_HOVERED("chip_armed_hovered"), CHIP_ARMED_DISABLED("chip_armed_disabled");

        public final String key;

        Token(String key) {
            this.key = key;
        }

        static Token byKey(String key) {
            for (Token t : values()) if (t.key.equals(key)) return t;
            return null;
        }
    }

    /** Preset palettes, in {@link Token} order. 0 is today's look (the colours the UI hard-coded). */
    private static final int[][] PRESETS = {
        // BuildPali dark
        {0xFF161616, 0xFF121212, 0xFF1A1A1A, 0xFF141416, 0xFF1B1B1F, 0xF018181C, 0xFF26262C, 0xFF2C2C2C,
         0xFF27272A, 0xFF3A3A3A, 0xFFEEEEEE, 0xFF888888, 0xFF4A9EFF, 0xFF2A2A2E, 0xFF3D3D44, 0xFF1A1A1C,
         0xFF1D4ED8, 0xFF2563EB, 0xFF1E3A8A},
        // cyber
        {0xFF0B0F1A, 0xFF070A12, 0xFF0E1322, 0xFF0A0E18, 0xFF111832, 0xF00C1224, 0xFF1A2244, 0xFF16203E,
         0xFF1E2A55, 0xFF2B3A70, 0xFFE6F7FF, 0xFF7C8DB5, 0xFF22D3EE, 0xFF151D38, 0xFF22305C, 0xFF0C1122,
         0xFFBE185D, 0xFFDB2777, 0xFF831843},
        // minimal
        {0xFF202020, 0xFF1C1C1C, 0xFF202020, 0xFF1C1C1C, 0xFF242424, 0xF0242424, 0xFF2A2A2A, 0xFF262626,
         0xFF2E2E2E, 0xFF303030, 0xFFDDDDDD, 0xFF9A9A9A, 0xFFB0B0B0, 0xFF2A2A2A, 0xFF363636, 0xFF1E1E1E,
         0xFF4A4A4A, 0xFF5A5A5A, 0xFF3A3A3A},
        // light
        {0xFFF2EEE9, 0xFFE6E0DA, 0xFFEDE7E2, 0xFFE9E3DD, 0xFFE3DDD7, 0xF0F6F2EE, 0xFFDAD3CC, 0xFFE0D9D2,
         0xFFD1C9C1, 0xFFC4BDB8, 0xFF2B2520, 0xFF6B6460, 0xFF1565C0, 0xFFE2DBD4, 0xFFD6CEC6, 0xFFEDE7E2,
         0xFF1565C0, 0xFF1976D2, 0xFF90A4C8},
    };
    public static final String[] PRESET_KEYS = {"dark", "cyber", "minimal", "light"};

    private static int preset = 0;
    private static final Map<Token, Integer> OVERRIDES = new EnumMap<>(Token.class);
    private static int opacityPercent = 100;
    private static String name = "";
    private static Runnable onChange;

    private EditorStyle() {}

    // ── reading ────────────────────────────────────────────────────────────

    /** The colour of {@code t} now: the override, else the preset's; the window background takes the opacity. */
    public static int get(Token t) {
        Integer o = OVERRIDES.get(t);
        int c = o != null ? o : PRESETS[preset][t.ordinal()];
        if (t == Token.WINDOW_BG && opacityPercent < 100) {
            int a = (c >>> 24) * Math.max(10, opacityPercent) / 100;
            c = (a << 24) | (c & 0x00FFFFFF);
        }
        return c;
    }

    public static int presetColor(Token t) {
        return PRESETS[preset][t.ordinal()];
    }

    public static boolean isOverridden(Token t) {
        return OVERRIDES.containsKey(t);
    }

    public static int preset() {
        return preset;
    }

    public static String name() {
        return name;
    }

    /** A background filled with {@code t}'s colour, read each frame. */
    public static Surface surface(Token t) {
        return (context, component) -> context.fill(component.x(), component.y(),
            component.x() + component.width(), component.y() + component.height(), get(t));
    }

    /**
     * Renders a panel header surface with an active accent top line if {@code isActive.getAsBoolean()} is true.
     */
    public static Surface panelHeaderSurface(java.util.function.BooleanSupplier isActive) {
        return (context, component) -> {
            int bg = get(Token.PANEL_HEADER_BG);
            int x = component.x();
            int y = component.y();
            int w = component.width();
            int h = component.height();
            context.fill(x, y, x + w, y + h, bg);
            if (isActive != null && isActive.getAsBoolean()) {
                int accent = get(Token.ACCENT);
                // Crisp 2px active indicator line at the top of the header
                context.fill(x, y, x + w, y + 2, accent);
            } else {
                int border = get(Token.BORDER);
                // Subtle 1px bottom separator line for inactive header
                context.fill(x, y + h - 1, x + w, y + h, border);
            }
        };
    }

    /** Renders a crisp 1px focus outline using the current theme's accent colour. */
    public static void drawFocusOutline(net.minecraft.client.gui.DrawContext context, int x, int y, int width, int height) {
        int accent = get(Token.ACCENT);
        context.fill(x - 1, y - 1, x + width + 1, y, accent);
        context.fill(x - 1, y + height, x + width + 1, y + height + 1, accent);
        context.fill(x - 1, y, x, y + height, accent);
        context.fill(x + width, y, x + width + 1, y + height, accent);
    }

    /** A flat button in the palette's button colours, read each frame, with focus outline when focused. */
    public static ButtonComponent.Renderer button() {
        return (context, button, delta) -> {
            ButtonComponent.Renderer
                .flat(get(Token.BUTTON), get(Token.BUTTON_HOVERED), get(Token.BUTTON_DISABLED)).draw(context, button, delta);
            io.wispforest.owo.ui.core.Component c = (io.wispforest.owo.ui.core.Component) (Object) button;
            io.wispforest.owo.ui.util.FocusHandler handler = c.focusHandler();
            if (handler != null && handler.focused() == c) {
                drawFocusOutline(context, button.getX(), button.getY(), button.getWidth(), button.getHeight());
            }
        };
    }

    /** A tool chip: armed in the chip colours, otherwise a plain button, with focus outline when focused. */
    public static ButtonComponent.Renderer chip(boolean armed) {
        if (!armed) return button();
        return (context, button, delta) -> {
            ButtonComponent.Renderer
                .flat(get(Token.CHIP_ARMED), get(Token.CHIP_ARMED_HOVERED), get(Token.CHIP_ARMED_DISABLED)).draw(context, button, delta);
            io.wispforest.owo.ui.core.Component c = (io.wispforest.owo.ui.core.Component) (Object) button;
            io.wispforest.owo.ui.util.FocusHandler handler = c.focusHandler();
            if (handler != null && handler.focused() == c) {
                drawFocusOutline(context, button.getX(), button.getY(), button.getWidth(), button.getHeight());
            }
        };
    }

    // ── changing ───────────────────────────────────────────────────────────

    /** Called after every change (the screen rebuilds its labels). */
    public static void setOnChange(Runnable r) {
        onChange = r;
    }

    public static void setPreset(int index) {
        preset = Math.max(0, Math.min(PRESETS.length - 1, index));
        changed();
    }

    public static void setOverride(Token t, int argb) {
        if (argb == PRESETS[preset][t.ordinal()]) OVERRIDES.remove(t);
        else OVERRIDES.put(t, argb);
        changed();
    }

    public static void clearOverride(Token t) {
        OVERRIDES.remove(t);
        changed();
    }

    /** Reset: back to the preset, every override gone. */
    public static void resetOverrides() {
        OVERRIDES.clear();
        changed();
    }

    public static void setOpacity(int percent) {
        opacityPercent = Math.max(10, Math.min(100, percent));
        changed();
    }

    public static void setName(String n) {
        name = n == null ? "" : n.trim();
        changed();
    }

    private static void changed() {
        Runnable r = onChange;
        if (r != null) r.run();
    }

    // ── saving and sharing ─────────────────────────────────────────────────

    /**
     * The style as one line: {@code BPStyle1;name=My theme;preset=dark;accent=FF22D3EE;...} —
     * the preset and only the overridden tokens. What Export copies and Import reads.
     */
    public static String export() {
        StringBuilder sb = new StringBuilder("BPStyle1");
        if (!name.isEmpty()) sb.append(";name=").append(name.replace(";", ",").replace("=", "-"));
        sb.append(";preset=").append(PRESET_KEYS[preset]);
        for (Map.Entry<Token, Integer> e : OVERRIDES.entrySet()) {
            sb.append(';').append(e.getKey().key).append('=').append(String.format(Locale.ROOT, "%08X", e.getValue()));
        }
        return sb.toString();
    }

    /**
     * Reads what {@link #export} wrote. Unknown tokens are skipped; a bad colour or anything
     * that isn't a BPStyle line is refused and changes nothing.
     *
     * @return null on success, else why it was refused
     */
    public static String importStyle(String text) {
        String s = text == null ? "" : text.trim();
        if (!s.startsWith("BPStyle1")) return "not a BuildPali style (it starts with BPStyle1)";
        int newPreset = 0;
        String newName = "";
        Map<Token, Integer> newOverrides = new EnumMap<>(Token.class);
        for (String part : s.split(";")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String k = part.substring(0, eq).trim().toLowerCase(Locale.ROOT), v = part.substring(eq + 1).trim();
            if (k.equals("name")) { newName = v; continue; }
            if (k.equals("preset")) {
                int idx = java.util.Arrays.asList(PRESET_KEYS).indexOf(v.toLowerCase(Locale.ROOT));
                if (idx < 0) return "unknown preset " + v;
                newPreset = idx;
                continue;
            }
            Token t = Token.byKey(k);
            if (t == null) continue;
            Integer c = parseColor(v);
            if (c == null) return "bad colour for " + k + ": " + v;
            newOverrides.put(t, c);
        }
        preset = newPreset;
        name = newName;
        OVERRIDES.clear();
        OVERRIDES.putAll(newOverrides);
        changed();
        return null;
    }

    /** "FF22D3EE", "#22D3EE" or "22D3EE" (opaque) → ARGB; null when it isn't a colour. */
    public static Integer parseColor(String v) {
        String h = v == null ? "" : v.trim();
        if (h.startsWith("#")) h = h.substring(1);
        if (h.startsWith("0x") || h.startsWith("0X")) h = h.substring(2);
        if (!h.matches("[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8}")) return null;
        long val = Long.parseLong(h, 16);
        return (int) (h.length() == 6 ? 0xFF000000L | val : val);
    }

    /** Restores the saved style (preset, accent, overrides, opacity, name) without firing the change hook. */
    public static void load(int presetIndex, String overridesLine, int accent, int opacity, String themeName) {
        preset = Math.max(0, Math.min(PRESETS.length - 1, presetIndex));
        OVERRIDES.clear();
        if (overridesLine != null && overridesLine.startsWith("BPStyle1")) {
            Runnable keep = onChange;
            onChange = null;
            importStyle(overridesLine);
            onChange = keep;
            preset = Math.max(0, Math.min(PRESETS.length - 1, presetIndex));
        }
        if (!OVERRIDES.containsKey(Token.ACCENT) && accent != 0 && accent != PRESETS[preset][Token.ACCENT.ordinal()]) {
            OVERRIDES.put(Token.ACCENT, accent);
        }
        opacityPercent = opacity <= 0 ? 100 : Math.max(10, Math.min(100, opacity));
        name = themeName == null ? "" : themeName;
    }
}
