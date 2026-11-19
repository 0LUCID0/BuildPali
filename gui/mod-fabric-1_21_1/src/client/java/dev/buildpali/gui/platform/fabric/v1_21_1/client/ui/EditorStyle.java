package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.Surface;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.util.FocusHandler;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * 빌드빨리 (BuildPali) 변경 가능 테마 색상 관리기 (Mutable Theme Colors — Axiom's Style Editor).
 *
 * <p>프리셋({@code dark}, {@code cyber}, {@code minimal}, {@code light}) 및 사용자 토큰 오버라이드,
 * 액센트 색상, 창 투명도를 관리합니다. {@link #surface}와 {@link #button}을 통해 생성된 컴포넌트는
 * 매 프레임 현재 팔레트를 읽어 즉시 반영되며, 테마와 무관하게 고정되어야 하는 시맨틱·3D 축·하늘 시뮬레이션 색상은
 * {@link EditorFixedColors}가 전담합니다.</p>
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

    /** Current window GUI scale factor as an exact double (>= 0.5), returning 1.0 in headless test runs. */
    public static double guiScaleExact() {
        var mc = MinecraftClient.getInstance();
        return mc == null || mc.getWindow() == null ? 1.0 : Math.max(EditorGuiScale.MIN_SCALE, mc.getWindow().getScaleFactor());
    }

    /** Current window GUI scale factor floored to int (>= 1), returning 1 in headless test runs. */
    public static int guiScale() {
        return Math.max(1, (int) Math.floor(guiScaleExact()));
    }

    /** Executes {@code physicalDraw} in physical-pixel coordinates (1 unit = 1 screen pixel) on integer scales > 1, or logical pixels at 1x/fractional scales. */
    public static void withPhysicalPixels(DrawContext ctx,
                                          IntConsumer physicalDraw) {
        double exact = guiScaleExact();
        if (exact <= 1.0 || Math.abs(exact - Math.rint(exact)) > 1e-4) {
            physicalDraw.accept(1);
            return;
        }
        int s = (int) Math.rint(exact);
        var m = ctx.getMatrices();
        m.push();
        m.scale(1f / s, 1f / s, 1f);
        try {
            physicalDraw.accept(s);
        } finally {
            m.pop();
        }
    }

    /** Crisp physical-1px rectangular bordered surface resolving {@code fill} and {@code border} per frame. */
    public static Surface borderedSurface(Token fill, Token border) {
        return (context, c) -> withPhysicalPixels(context, s -> {
            int px = c.x() * s, py = c.y() * s, pw = c.width() * s, ph = c.height() * s;
            context.fill(px, py, px + pw, py + ph, get(fill));
            int b = get(border);
            context.fill(px, py, px + pw, py + 1, b);
            context.fill(px, py + ph - 1, px + pw, py + ph, b);
            context.fill(px, py, px + 1, py + ph, b);
            context.fill(px + pw - 1, py, px + pw, py + ph, b);
        });
    }

    /** Crisp rectangular card with dynamic fill, physical-1px outline and slim left accent bar. */
    public static Surface accentStripeSurface(IntSupplier fillFn,
                                              IntSupplier borderFn,
                                              IntSupplier stripeFn) {
        return (context, c) -> withPhysicalPixels(context, s -> {
            int px = c.x() * s, py = c.y() * s, pw = c.width() * s, ph = c.height() * s;
            int stripeW = s <= 1 ? 2 : 3;
            context.fill(px, py, px + pw, py + ph, fillFn.getAsInt());
            int b = borderFn.getAsInt();
            context.fill(px, py, px + pw, py + 1, b);
            context.fill(px, py + ph - 1, px + pw, py + ph, b);
            context.fill(px + pw - 1, py, px + pw, py + ph, b);
            context.fill(px, py, px + stripeW, py + ph, stripeFn.getAsInt());
        });
    }

    /** Whether the active theme background is bright (e.g. light paper preset). */
    public static boolean isLightTheme() {
        int bg = get(Token.WINDOW_BG);
        double lum = (0.299 * ((bg >>> 16) & 0xFF) + 0.587 * ((bg >>> 8) & 0xFF) + 0.114 * (bg & 0xFF)) / 255.0;
        return lum > 0.52;
    }

    /** Interpolates RGB channels between {@code baseArgb} and {@code overlayArgb}, keeping base alpha. */
    public static int blend(int baseArgb, int overlayArgb, float ratio) {
        float t = Math.max(0f, Math.min(1f, ratio));
        float inv = 1f - t;
        int r = Math.round(((baseArgb >>> 16) & 0xFF) * inv + ((overlayArgb >>> 16) & 0xFF) * t);
        int g = Math.round(((baseArgb >>> 8) & 0xFF) * inv + ((overlayArgb >>> 8) & 0xFF) * t);
        int b = Math.round((baseArgb & 0xFF) * inv + (overlayArgb & 0xFF) * t);
        return (baseArgb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /** Blends two theme tokens dynamically for subtle tinting across dark, cyber, minimal and light presets. */
    public static int tone(Token base, Token overlay, float ratio) {
        return blend(get(base), get(overlay), ratio);
    }

    /** High-contrast foreground colour (near-black or white) readable on {@code bgArgb}. */
    public static int contrastTextOn(int bgArgb) {
        double lum = (0.299 * ((bgArgb >>> 16) & 0xFF) + 0.587 * ((bgArgb >>> 8) & 0xFF) + 0.114 * (bgArgb & 0xFF)) / 255.0;
        return lum > 0.55 ? 0xFF1A1A1A : 0xFFFFFFFF;
    }

    /**
     * Renders a panel header surface with an active accent top line if {@code isActive.getAsBoolean()} is true.
     */
    public static Surface panelHeaderSurface(BooleanSupplier isActive) {
        return (context, c) -> withPhysicalPixels(context, s -> {
            int px = c.x() * s, py = c.y() * s, pw = c.width() * s, ph = c.height() * s;
            context.fill(px, py, px + pw, py + ph, get(Token.PANEL_HEADER_BG));
            if (isActive != null && isActive.getAsBoolean()) {
                context.fill(px, py, px + pw, py + 2, get(Token.ACCENT));
            } else {
                context.fill(px, py + ph - 1, px + pw, py + ph, get(Token.BORDER));
            }
        });
    }

    /** Renders a crisp physical-1px focus outline using the current theme's accent colour. */
    public static void drawFocusOutline(DrawContext context, int x, int y, int width, int height) {
        withPhysicalPixels(context, s -> {
            int px = x * s, py = y * s, pw = width * s, ph = height * s, accent = get(Token.ACCENT);
            context.fill(px - 1, py - 1, px + pw + 1, py, accent);
            context.fill(px - 1, py + ph, px + pw + 1, py + ph + 1, accent);
            context.fill(px - 1, py, px, py + ph, accent);
            context.fill(px + pw, py, px + pw + 1, py + ph, accent);
        });
    }

    /** Draws a physical-1px corner-notched chamfered 2D frame with an optional physical-1px top bevel highlight. */
    public static void drawChamferedFrame(DrawContext ctx,
                                          int x, int y, int w, int h,
                                          int bg, int border, int topHighlight) {
        if (w <= 0 || h <= 0) return;
        withPhysicalPixels(ctx, s -> {
            int px = x * s, py = y * s, pw = w * s, ph = h * s;
            if (pw < 6 || ph < 6) {
                ctx.fill(px, py, px + pw, py + ph, bg);
                if (pw >= 3 && ph >= 3) ctx.drawBorder(px, py, pw, ph, border);
                return;
            }
            ctx.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, bg);
            ctx.fill(px + 1, py, px + pw - 1, py + 1, border);
            ctx.fill(px + 1, py + ph - 1, px + pw - 1, py + ph, border);
            ctx.fill(px, py + 1, px + 1, py + ph - 1, border);
            ctx.fill(px + pw - 1, py + 1, px + pw, py + ph - 1, border);
            if (topHighlight != 0 && ph >= 8) {
                ctx.fill(px + 1, py + 1, px + pw - 1, py + 2, topHighlight);
            }
        });
    }

    /** Subtle elevated card background for dock option cards (layered above WINDOW_BG across all 4 presets). */
    public static Surface softCardSurface() {
        return (context, component) -> {
            int bg = tone(Token.WINDOW_BG, Token.PANEL_HEADER_BG, isLightTheme() ? 0.55f : 0.45f);
            int border = tone(Token.BORDER, Token.SEPARATOR, 0.35f);
            int hi = blend(bg, get(Token.TEXT), isLightTheme() ? 0.16f : 0.06f);
            drawChamferedFrame(context, component.x(), component.y(), component.width(), component.height(), bg, border, hi);
        };
    }

    /** Background color used by {@link #softBadgeSurface()} so callers can match contrast text automatically. */
    public static int softBadgeBgArgb() {
        return tone(Token.CHIP_ARMED, Token.PANEL_HEADER_BG, 0.35f);
    }

    /** Tinted active-tool header badge with a crisp left accent indicator stripe. */
    public static Surface softBadgeSurface() {
        return (context, component) -> {
            int x = component.x(), y = component.y(), w = component.width(), h = component.height();
            int bg = softBadgeBgArgb();
            int border = tone(Token.ACCENT, Token.BORDER, 0.45f);
            int hi = blend(bg, get(Token.TEXT), isLightTheme() ? 0.18f : 0.08f);
            drawChamferedFrame(context, x, y, w, h, bg, border, hi);
            withPhysicalPixels(context, s -> {
                int ph = h * s;
                if (ph >= 8) {
                    int px = x * s, py = y * s;
                    int inset = s <= 1 ? 2 : 3;
                    int stripeW = s <= 1 ? 2 : 3;
                    context.fill(px + inset, py + inset, px + inset + stripeW, py + ph - inset, get(Token.ACCENT));
                }
            });
        };
    }

    /** Renders chamfered modern button/tile chrome with hover state, physical-hairline active bar, and focus outline. */
    public static void drawModernButtonChrome(DrawContext context, ButtonComponent button, boolean armed) {
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        int bg;
        if (!button.active()) {
            bg = get(armed ? Token.CHIP_ARMED_DISABLED : Token.BUTTON_DISABLED);
        } else if (armed) {
            bg = button.isHovered() ? get(Token.CHIP_ARMED_HOVERED) : get(Token.CHIP_ARMED);
        } else {
            bg = button.isHovered() ? get(Token.BUTTON_HOVERED) : get(Token.BUTTON);
        }
        int border = armed ? get(Token.ACCENT)
            : (button.isHovered() ? get(Token.BORDER) : get(Token.SEPARATOR));
        int hi = button.active() ? blend(bg, get(Token.TEXT), isLightTheme() ? 0.22f : 0.08f) : 0;
        drawChamferedFrame(context, x, y, w, h, bg, border, hi);
        if (armed && w >= 8 && h >= 8) {
            withPhysicalPixels(context, s -> context.fill(
                x * s + 2, (y + h) * s - 2, (x + w) * s - 2, (y + h) * s - 1, get(Token.ACCENT)));
        }
        Component c = (Component) (Object) button;
        FocusHandler handler = c.focusHandler();
        if (handler != null && handler.focused() == c) {
            drawFocusOutline(context, x, y, w, h);
        }
    }

    /** A modern chamfered button in the palette's button colours, read each frame, with focus outline when focused. */
    public static ButtonComponent.Renderer button() {
        return (context, button, delta) -> drawModernButtonChrome(context, button, false);
    }

    /** A tool chip: armed in the chip colours with an accent stripe, otherwise a chamfered button. */
    public static ButtonComponent.Renderer chip(boolean armed) {
        if (!armed) return button();
        return (context, button, delta) -> drawModernButtonChrome(context, button, true);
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
                int idx = Arrays.asList(PRESET_KEYS).indexOf(v.toLowerCase(Locale.ROOT));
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
