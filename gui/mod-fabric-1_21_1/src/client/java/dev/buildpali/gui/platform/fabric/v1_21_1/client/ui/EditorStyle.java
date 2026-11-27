package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.Surface;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * 빌드빨리 (BuildPali) 변경 가능 테마 색상 관리기 (Mutable Theme Colors — Axiom's Style Editor).
 *
 * <p>프리셋({@code dark}, {@code light}, {@code contrast}) 및 프리셋별 사용자 토큰 오버라이드,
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

    /**
     * Preset palettes, in {@link Token} order. Three, each with one accent that the armed chips share: dark (neutral
     * grey, blue), light (cool grey, not paper, so the fields read), high contrast (black and white, yellow).
     */
    private static final int[][] PRESETS = {
        // dark
        {0xFF18181A, 0xFF131315, 0xFF1C1C1F, 0xFF151517, 0xFF1E1E22, 0xF01A1A1E, 0xFF27272C, 0xFF2A2A2F,
         0xFF2E2E33, 0xFF3C3C43, 0xFFECECEE, 0xFF9C9CA3, 0xFF4A9EFF, 0xFF2A2A30, 0xFF3A3A42, 0xFF1C1C20,
         0xFF2563EB, 0xFF3B82F6, 0xFF1E3A8A},
        // light
        {0xFFF3F4F6, 0xFFE5E7EB, 0xFFECEEF1, 0xFFE5E7EB, 0xFFE7E9ED, 0xF0FAFAFB, 0xFFDCDFE4, 0xFFE2E5EA,
         0xFFD1D5DB, 0xFFB8BEC7, 0xFF1F2328, 0xFF565D67, 0xFF1D5FD1, 0xFFE1E4E9, 0xFFD3D7DE, 0xFFECEEF1,
         0xFF1D5FD1, 0xFF2B6FE3, 0xFF9DB5DE},
        // high contrast
        {0xFF000000, 0xFF000000, 0xFF0A0A0A, 0xFF000000, 0xFF111111, 0xF80A0A0A, 0xFF1A1A1A, 0xFF141414,
         0xFF5A5A5A, 0xFF8A8A8A, 0xFFFFFFFF, 0xFFC8C8C8, 0xFFFFD60A, 0xFF1C1C1C, 0xFF333333, 0xFF0E0E0E,
         0xFFFFD60A, 0xFFFFE34D, 0xFF6B5A05},
    };
    public static final String[] PRESET_KEYS = {"dark", "light", "contrast"};
    public static final int DARK = 0, LIGHT = 1, CONTRAST = 2;

    /** A preset name from before there were three (a saved or shared line): cyber and minimal were dark ones. */
    private static int presetByKey(String key) {
        String k = key.toLowerCase(Locale.ROOT);
        if (k.equals("cyber") || k.equals("minimal")) return DARK;
        return Arrays.asList(PRESET_KEYS).indexOf(k);
    }

    private static int preset = 0;
    /**
     * The colours the user changed, one set per preset: a colour changed under dark stays dark's (one shared set
     * carried it into cyber, minimal and light, where it rarely fit).
     */
    @SuppressWarnings("unchecked")
    private static final Map<Token, Integer>[] OVERRIDES_BY_PRESET = new Map[PRESETS.length];
    static {
        for (int i = 0; i < OVERRIDES_BY_PRESET.length; i++) OVERRIDES_BY_PRESET[i] = new EnumMap<>(Token.class);
    }

    /** The current preset's overrides. */
    private static Map<Token, Integer> ov() {
        return OVERRIDES_BY_PRESET[preset];
    }
    private static int opacityPercent = 100;
    private static String name = "";
    private static Runnable onChange;

    private EditorStyle() {}

    // ── reading ────────────────────────────────────────────────────────────

    /** The colour of {@code t} now: the override, else the preset's; the window background takes the opacity. */
    public static int get(Token t) {
        Integer o = ov().get(t);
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
        return ov().containsKey(t);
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
    public static void withPhysicalPixels(DrawContext ctx, IntConsumer physicalDraw) {
        EditorStyleChrome.withPhysicalPixels(ctx, physicalDraw);
    }

    /** Crisp physical-1px rectangular bordered surface resolving {@code fill} and {@code border} per frame. */
    public static Surface borderedSurface(Token fill, Token border) {
        return EditorStyleChrome.borderedSurface(fill, border);
    }

    /** Crisp rectangular card with dynamic fill, physical-1px outline and slim left accent bar. */
    public static Surface accentStripeSurface(IntSupplier fillFn, IntSupplier borderFn, IntSupplier stripeFn) {
        return EditorStyleChrome.accentStripeSurface(fillFn, borderFn, stripeFn);
    }

    /** Whether the active theme background is bright (e.g. light paper preset). */
    public static boolean isLightTheme() {
        int bg = get(Token.WINDOW_BG);
        double lum = (0.299 * ((bg >>> 16) & 0xFF) + 0.587 * ((bg >>> 8) & 0xFF) + 0.114 * (bg & 0xFF)) / 255.0;
        return lum > 0.52;
    }

    /** Returns {@code argb} with its alpha channel replaced by {@code alpha} (clamped 0..255). */
    public static int withAlpha(int argb, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | (argb & 0x00FFFFFF);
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

    /** Renders a panel header surface with an active accent top line if {@code isActive.getAsBoolean()} is true. */
    public static Surface panelHeaderSurface(BooleanSupplier isActive) {
        return EditorStyleChrome.panelHeaderSurface(isActive);
    }

    /** Renders a crisp physical-1px focus outline using the current theme's accent colour. */
    public static void drawFocusOutline(DrawContext context, int x, int y, int width, int height) {
        EditorStyleChrome.drawFocusOutline(context, x, y, width, height);
    }

    /** Draws a physical-1px corner-notched chamfered 2D frame with an optional physical-1px top bevel highlight. */
    public static void drawChamferedFrame(DrawContext ctx, int x, int y, int w, int h,
                                          int bg, int border, int topHighlight) {
        EditorStyleChrome.drawChamferedFrame(ctx, x, y, w, h, bg, border, topHighlight);
    }

    /** Subtle elevated card background for dock option cards (layered above WINDOW_BG across all 4 presets). */
    public static Surface softCardSurface() {
        return EditorStyleChrome.softCardSurface();
    }

    /** Background color used by {@link #softBadgeSurface()} so callers can match contrast text automatically. */
    public static int softBadgeBgArgb() {
        return tone(Token.CHIP_ARMED, Token.PANEL_HEADER_BG, 0.35f);
    }

    /** Tinted active-tool header badge with a crisp left accent indicator stripe. */
    public static Surface softBadgeSurface() {
        return EditorStyleChrome.softBadgeSurface();
    }

    /** Renders chamfered modern button/tile chrome with hover state, physical-hairline active bar, and focus outline. */
    public static void drawModernButtonChrome(DrawContext context, ButtonComponent button, boolean armed) {
        EditorStyleChrome.drawModernButtonChrome(context, button, armed);
    }

    /** A modern chamfered button in the palette's button colours, read each frame, with focus outline when focused. */
    public static ButtonComponent.Renderer button() {
        return (context, button, delta) -> EditorStyleChrome.drawModernButtonChrome(context, button, false);
    }

    /** Renders a tool chip: armed in the chip colours with an accent stripe, otherwise a chamfered button. */
    public static ButtonComponent.Renderer chip(boolean armed) {
        if (!armed) return button();
        return (context, button, delta) -> EditorStyleChrome.drawModernButtonChrome(context, button, true);
    }

    /** Crisp modal dialog card surface using POPUP_BG and a physical-1px BORDER outline. */
    public static Surface modalCardSurface() {
        return borderedSurface(Token.POPUP_BG, Token.BORDER);
    }

    /** Elevated modal section surface with a physical-1px SEPARATOR border, distinct from POPUP_BG. */
    public static Surface modalSectionSurface() {
        return EditorStyleChrome.modalSectionSurface();
    }

    /** Inset well surface (scroll areas, code/metadata boxes) using WINDOW_BG and physical-1px SEPARATOR border. */
    public static Surface modalInsetSurface() {
        return borderedSurface(Token.WINDOW_BG, Token.SEPARATOR);
    }

    /** WCAG-AA readable semantic Danger text color for the current theme. */
    public static int semanticDangerText() {
        return isLightTheme() ? 0xFFA61B1B : 0xFFF87171;
    }

    /** WCAG-AA readable semantic Warning text color for the current theme. */
    public static int semanticWarningText() {
        return isLightTheme() ? 0xFF92400E : 0xFFFBBF24;
    }

    /** WCAG-AA readable semantic Success status text color for the current theme. */
    public static int semanticSuccessText() {
        return isLightTheme() ? 0xFF065F46 : 0xFF34D399;
    }

    /** WCAG-AA readable 3D coordinate axis label color ('X', 'Y', or 'Z') for the current theme. */
    public static int axisColor(char axis) {
        return switch (Character.toUpperCase(axis)) {
            case 'X' -> isLightTheme() ? 0xFFB71C1C : 0xFFFF6B6B;
            case 'Y' -> isLightTheme() ? 0xFF1B5E20 : EditorFixedColors.Overlay3D.AXIS_Y_GREEN;
            case 'Z' -> isLightTheme() ? 0xFF0D47A1 : 0xFF60A5FA;
            default -> get(Token.TEXT);
        };
    }

    /** Renders chamfered semantic button chrome with hover, disabled, top bevel highlight, and focus outline. */
    public static void drawSemanticButtonChrome(DrawContext context, ButtonComponent button,
                                                int idleBg, int hoverBg, int borderColor) {
        EditorStyleChrome.drawSemanticButtonChrome(context, button, idleBg, hoverBg, borderColor);
    }

    /** Theme-adaptive Primary CTA button renderer using CHIP_ARMED tokens. */
    public static ButtonComponent.Renderer primaryButton() {
        return chip(true);
    }

    /** Theme-consistent semantic Danger button renderer for destructive modal actions. */
    public static ButtonComponent.Renderer dangerButton() {
        return (context, button, delta) -> drawSemanticButtonChrome(
            context, button,
            EditorFixedColors.Semantic.DANGER_PRESSED,
            EditorFixedColors.Semantic.DANGER_HOVER,
            EditorFixedColors.Semantic.DANGER);
    }

    /** Returns {@code text} tinted for maximum legibility on neutral or armed theme buttons. */
    public static Text styledButtonText(Text text, boolean armed) {
        return styledTextOn(text, get(armed ? Token.CHIP_ARMED : Token.BUTTON));
    }

    /** Returns {@code text} tinted via {@link #contrastTextOn(int)} against {@code bgArgb}. */
    public static Text styledTextOn(Text text, int bgArgb) {
        if (text == null) return Text.empty();
        int fg = contrastTextOn(bgArgb);
        return Text.literal(text.getString()).styled(s -> s.withColor(fg));
    }

    /** Returns {@code text} tinted for maximum legibility on {@link #dangerButton()} chrome. */
    public static Text styledDangerText(Text text) {
        return styledTextOn(text, EditorFixedColors.Semantic.DANGER_PRESSED);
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
        if (argb == PRESETS[preset][t.ordinal()]) ov().remove(t);
        else ov().put(t, argb);
        changed();
    }

    public static void clearOverride(Token t) {
        ov().remove(t);
        changed();
    }

    /** Reset: back to the preset, every override gone. */
    public static void resetOverrides() {
        ov().clear();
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
        for (Map.Entry<Token, Integer> e : ov().entrySet()) {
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
                int idx = presetByKey(v);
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
        ov().clear();
        ov().putAll(newOverrides);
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

    /**
     * Every preset's changed colours, for the settings file: one {@link #export} line per preset that has any, the
     * current one first (it carries the name), split by newlines. {@link #restoreAll} reads it back.
     */
    public static String exportAll() {
        StringBuilder sb = new StringBuilder(export());
        int current = preset;
        try {
            for (int i = 0; i < PRESETS.length; i++) {
                if (i == current || OVERRIDES_BY_PRESET[i].isEmpty()) continue;
                preset = i;
                sb.append('\n').append(export());
            }
        } finally {
            preset = current;
        }
        return sb.toString();
    }

    /**
     * Puts back what {@link #exportAll} wrote (an older single line too: its colours go to the preset it names), and
     * the preset and name of its first line. No change hook.
     */
    public static void restoreAll(String text) {
        for (Map<Token, Integer> m : OVERRIDES_BY_PRESET) m.clear();
        if (text == null || text.isBlank()) return;
        Runnable keep = onChange;
        onChange = null;
        try {
            String[] lines = text.trim().split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {   // the first line last: its preset and name stay
                if (lines[i].trim().startsWith("BPStyle1")) importStyle(lines[i]);
            }
        } finally {
            onChange = keep;
        }
    }

    /** Restores the saved style (preset, accent, overrides, opacity, name) without firing the change hook. */
    public static void load(int presetIndex, String overridesLine, int accent, int opacity, String themeName) {
        restoreAll(overridesLine);
        // the saved line names its preset ("preset=light"), which outlasts the index: the four old presets were
        // dark, cyber, minimal, light (an old 3 is light; cyber and minimal lines read as dark)
        if (overridesLine == null || !overridesLine.contains("preset=")) {
            preset = presetIndex == 3 ? LIGHT : Math.max(0, Math.min(PRESETS.length - 1, presetIndex));
        }
        // the accent saved apart counts only for settings from before the style line (with one, it is in there, and
        // an old preset's accent, cyber's cyan, would stick to dark)
        boolean noLine = overridesLine == null || overridesLine.isBlank();
        if (noLine && !ov().containsKey(Token.ACCENT) && accent != 0 && accent != PRESETS[preset][Token.ACCENT.ordinal()]) {
            ov().put(Token.ACCENT, accent);
        }
        opacityPercent = opacity <= 0 ? 100 : Math.max(10, Math.min(100, opacity));
        name = themeName == null ? "" : themeName;
    }
}
