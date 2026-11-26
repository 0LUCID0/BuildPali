package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/**
 * The editor's icons: 16x16 white line drawings (1px lines, 2px for the plain glyphs like close and check, a
 * pixel of margin), tinted when drawn and drawn whole at 16px ({@link #draw}). They replaced 64px pictures drawn
 * at 12 or 14 out of a stated 16 (so a quarter or an eighth of each was cut off, and lines came and went) and the
 * emoji, symbols and vanilla items the tool buttons mixed. {@link #icon(String)} is the old 64px set, kept for
 * anything still asking for it.
 */
public final class GuiIconResources {

    public static final Identifier TOOLS = icon16("tools");
    public static final Identifier BRUSH = icon16("brush");
    public static final Identifier MATERIAL = icon16("blocks");
    public static final Identifier PALETTE = icon16("palette");
    public static final Identifier WORLD = icon16("sun");
    public static final Identifier TERRAIN = icon16("mountain");
    public static final Identifier SETTINGS = icon16("settings");   // it was a dot (action_option_bullet)
    public static final Identifier AI = icon16("sparkles");
    public static final Identifier CHAT_AGENT = icon16("chat_hammer");
    public static final Identifier CLIPBOARD = icon16("copy");
    public static final Identifier HISTORY = icon16("history");
    public static final Identifier HELP = icon16("help");
    public static final Identifier UNDO = icon16("undo");
    public static final Identifier REDO = icon16("redo");
    public static final Identifier CLOSE = icon16("close");
    public static final Identifier CLEAR = icon16("trash");
    public static final Identifier SEARCH = icon16("search");
    public static final Identifier MONITORING = icon16("monitoring");
    public static final Identifier CUBE = icon16("cube");
    public static final Identifier PLAY = icon16("play");
    public static final Identifier PAUSE = icon16("pause");
    public static final Identifier STOP = icon16("stop");
    public static final Identifier RECORD = icon16("record");
    public static final Identifier PLUS = icon16("plus");
    public static final Identifier MINUS = icon16("minus");
    public static final Identifier CHECK = icon16("check");
    public static final Identifier CAMERA = icon16("camera");
    public static final Identifier REFRESH = icon16("refresh");
    public static final Identifier SAVE = icon16("save");
    public static final Identifier FOLDER = icon16("folder");
    public static final Identifier EYE = icon16("eye");
    public static final Identifier WARNING = icon16("warning");
    public static final Identifier INFO = icon16("info");
    public static final Identifier STAR = icon16("star");
    public static final Identifier PIN = icon16("pin");
    public static final Identifier LOCK = icon16("lock");
    public static final Identifier SWAP = icon16("swap");
    public static final Identifier PASTE = icon16("paste");
    public static final Identifier EXPAND = icon16("expand");
    public static final Identifier CONTRACT = icon16("contract");

    // Extended icons16 mappings (existing textures)
    public static final Identifier AIR = icon16("air");
    public static final Identifier BIOME = icon16("biome");
    public static final Identifier CHAT = icon16("chat");
    public static final Identifier CHUNK = icon16("chunk");
    public static final Identifier CIRCLE = icon16("circle");
    public static final Identifier COMMAND = icon16("command");
    public static final Identifier CONE = icon16("cone");
    public static final Identifier CUT = icon16("cut");
    public static final Identifier CYLINDER = icon16("cylinder");
    public static final Identifier DESELECT = icon16("deselect");
    public static final Identifier DOME = icon16("dome");
    public static final Identifier EDIT = icon16("edit");
    public static final Identifier ELLIPSOID = icon16("ellipsoid");
    public static final Identifier EXTRUDE = icon16("extrude");
    public static final Identifier FILL = icon16("fill");
    public static final Identifier FILTER = icon16("filter");
    public static final Identifier FILTER_COLOR = icon16("filter_color");
    public static final Identifier FLIP = icon16("flip");
    public static final Identifier FREEHAND = icon16("freehand");
    public static final Identifier INTERSECT = icon16("intersect");
    public static final Identifier LASSO = icon16("lasso");
    public static final Identifier LINE = icon16("line");
    public static final Identifier MAGIC = icon16("magic");
    public static final Identifier MOVE = icon16("move");
    public static final Identifier NOISE = icon16("noise");
    public static final Identifier PACKAGE = icon16("package");
    public static final Identifier PATH = icon16("path");
    public static final Identifier PERSON = icon16("person");
    public static final Identifier PYRAMID = icon16("pyramid");
    public static final Identifier REGION = icon16("region");
    public static final Identifier REPLACE = icon16("replace");
    public static final Identifier ROTATE = icon16("rotate");
    public static final Identifier RULER = icon16("ruler");
    public static final Identifier SHADE = icon16("shade");
    public static final Identifier SHAPE = icon16("shape");
    public static final Identifier SMOOTH = icon16("smooth");
    public static final Identifier SPHERE = icon16("sphere");
    public static final Identifier SPRAY = icon16("spray");
    public static final Identifier STACK = icon16("stack");
    public static final Identifier SUBTRACT = icon16("subtract");
    public static final Identifier SUN = icon16("sun");
    public static final Identifier SWORD = icon16("sword");
    public static final Identifier TAG = icon16("tag");
    public static final Identifier TEXT = icon16("text");
    public static final Identifier TORUS = icon16("torus");
    public static final Identifier TREE = icon16("tree");
    public static final Identifier UNION = icon16("union");
    public static final Identifier EYEDROPPER = icon16("eyedropper");
    public static final Identifier FLATTEN = icon16("flatten");
    public static final Identifier SNOWFLAKE = icon16("snowflake");
    public static final Identifier SNOW_DRIFT = icon16("snow_drift");
    public static final Identifier SHATTER = icon16("shatter");
    public static final Identifier SCATTER = icon16("scatter");
    public static final Identifier GRADIENT = icon16("gradient");
    public static final Identifier CHECKERBOARD = icon16("checkerboard");
    public static final Identifier SCRIPT = icon16("script");
    public static final Identifier SURFACE = icon16("surface");
    public static final Identifier SWEEP = icon16("sweep");
    public static final Identifier WELD = icon16("weld");
    public static final Identifier BLEND = icon16("blend");
    public static final Identifier DILATE = icon16("dilate");
    public static final Identifier EROSION = icon16("erosion");
    public static final Identifier MELT = icon16("melt");

    // Newly generated pixel-art 16x16 icons
    public static final Identifier CHEVRON_LEFT = icon16("chevron_left");
    public static final Identifier CHEVRON_RIGHT = icon16("chevron_right");
    public static final Identifier CHEVRONS_LEFT = icon16("chevrons_left");
    public static final Identifier CHEVRONS_RIGHT = icon16("chevrons_right");
    public static final Identifier ARROW_UP = icon16("arrow_up");
    public static final Identifier ARROW_DOWN = icon16("arrow_down");
    public static final Identifier STEP_FORWARD = icon16("step_forward");
    public static final Identifier EXPORT = icon16("export");
    public static final Identifier HOLLOW = icon16("hollow");
    public static final Identifier SOLID = icon16("solid");
    public static final Identifier WALL = icon16("wall");
    public static final Identifier OUTLINE = icon16("outline");
    public static final Identifier FACES = icon16("faces");
    public static final Identifier CENTER = icon16("center");
    public static final Identifier ARCH = icon16("arch");
    public static final Identifier PILLAR = icon16("pillar");
    public static final Identifier SPIRAL = icon16("spiral");
    public static final Identifier WEDGE = icon16("wedge");
    public static final Identifier INSET = icon16("inset");
    public static final Identifier OUTSET = icon16("outset");
    public static final Identifier EXTEND_BOTH = icon16("extend_both");
    public static final Identifier FALL = icon16("fall");
    public static final Identifier NATURALIZE = icon16("naturalize");
    public static final Identifier REGEN = icon16("regen");
    public static final Identifier THAW = icon16("thaw");
    public static final Identifier LIGHT_BULB = icon16("light_bulb");
    public static final Identifier BUTCHER = icon16("butcher");
    public static final Identifier DRAIN = icon16("drain");
    public static final Identifier GROW = icon16("grow");
    public static final Identifier ORE = icon16("ore");
    public static final Identifier CAVE = icon16("cave");
    public static final Identifier LAY = icon16("lay");
    public static final Identifier DISTORT = icon16("distort");
    public static final Identifier UNLOCK = icon16("unlock");
    public static final Identifier ARMOR_STAND = icon16("armor_stand");
    public static final Identifier POSE_STAND = icon16("pose_stand");
    public static final Identifier POSE_RUN = icon16("pose_run");
    public static final Identifier POSE_SALUTE = icon16("pose_salute");
    public static final Identifier POSE_SIT = icon16("pose_sit");
    public static final Identifier CODE = icon16("code");
    public static final Identifier FORMAT_CODE = icon16("format_code");
    public static final Identifier DISPLAY = icon16("display");
    public static final Identifier SIGN = icon16("sign");
    public static final Identifier CHEST = icon16("chest");
    public static final Identifier SPAWN = icon16("spawn");
    public static final Identifier NORMALIZE = icon16("normalize");
    public static final Identifier EQUALIZE = icon16("equalize");
    public static final Identifier CHAT_NEW = icon16("chat_new");
    public static final Identifier BACK = icon16("back");
    public static final Identifier CONNECT = icon16("connect");
    public static final Identifier DISCONNECT = icon16("disconnect");
    public static final Identifier KEYBOARD = icon16("keyboard");
    public static final Identifier LAYERS = icon16("layers");
    public static final Identifier GRID = icon16("grid");
    public static final Identifier LIST_VIEW = icon16("list_view");
    public static final Identifier HALF_SLAB = icon16("half_slab");
    public static final Identifier WATERLOG = icon16("waterlog");
    public static final Identifier FACING_DIR = icon16("facing_dir");
    public static final Identifier AXIS_X = icon16("axis_x");
    public static final Identifier AXIS_Y = icon16("axis_y");
    public static final Identifier AXIS_Z = icon16("axis_z");

    /** An icon's size, the only one it's drawn at (whole pixels: no lines lost to scaling). */
    public static final int SIZE = 16;
    private static final int ICON_SIZE = SIZE;
    private static final int ICON_TEX_SIZE = SIZE;

    private GuiIconResources() {}

    /** One of the 16x16 line icons (textures/gui/icons16). */
    public static Identifier icon16(String name) {
        return Identifier.of("buildpali", "textures/gui/icons16/" + name + ".png");
    }

    /** Draws {@code icon} whole at 16px with its top-left at (x, y), as it is (white). */
    public static void draw(DrawContext context, Identifier icon, int x, int y) {
        drawn++;
        if (drawWholeTexels(context, icon, x, y)) return;
        context.drawTexture(icon, x, y, 0, 0, SIZE, SIZE, SIZE, SIZE);
    }

    /**
     * At a fractional GUI scale, draws the icon at a whole number of screen pixels per texel, centred in its 16px box
     * and starting on a whole screen pixel. Drawn at 16 GUI pixels, a 16-texel icon at 1.25x covers 20 screen pixels:
     * some texels took 1 pixel and some 2, so thin diagonal lines (the eyedropper) came out broken. At 1.25x it is
     * now 16 screen pixels (a little smaller). Returns false where the plain path applies (integer scales, rotated or
     * scaled matrices).
     */
    private static boolean drawWholeTexels(DrawContext context, Identifier icon, int x, int y) {
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return false;
        double s = mc.getWindow().getScaleFactor();
        if (!(s > 0) || Math.abs(s - Math.rint(s)) < 1e-6) return false;
        org.joml.Matrix4f pm = context.getMatrices().peek().getPositionMatrix();
        if (pm.m00() != 1f || pm.m11() != 1f || pm.m01() != 0f || pm.m10() != 0f) return false;
        int perTexel = Math.max(1, (int) Math.floor(s + 1e-6));
        double size = SIZE * perTexel / s;                       // GUI pixels the icon covers
        double gx = x + (SIZE - size) / 2.0, gy = y + (SIZE - size) / 2.0;
        double sx = Math.floor((gx + pm.m30()) * s + 0.5) / s - pm.m30();
        double sy = Math.floor((gy + pm.m31()) * s + 0.5) / s - pm.m31();
        var matrices = context.getMatrices();
        matrices.push();
        matrices.translate(sx, sy, 0);
        float k = (float) (perTexel / s);
        matrices.scale(k, k, 1f);
        context.drawTexture(icon, 0, 0, 0, 0, SIZE, SIZE, SIZE, SIZE);
        matrices.pop();
        return true;
    }

    /** Icons and item icons drawn this frame, and in the last whole frame (the editor's drawing cost, for the harness). */
    public static int drawn, items, lastDrawn, lastItems;

    public static void frameDone() {
        lastDrawn = drawn;
        lastItems = items;
        drawn = 0;
        items = 0;
    }

    /** Draws {@code icon} whole at 16px tinted {@code argb} (the icons are white, so this is their colour). */
    public static void draw(DrawContext context, Identifier icon, int x, int y, int argb) {
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f,
            (argb & 0xFF) / 255f, ((argb >>> 24) & 0xFF) / 255f);
        draw(context, icon, x, y);
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    /** Draws {@code icon} centred in the box (x, y, w, h). */
    public static void drawCentered(DrawContext context, Identifier icon, int x, int y, int w, int h,
                                    int argb) {
        draw(context, icon, x + (w - SIZE) / 2, y + (h - SIZE) / 2, argb);
    }

    public static Identifier icon(String fileName) {
        return Identifier.of("buildpali", "textures/gui/icons/" + fileName + ".png");
    }

    public static ButtonComponent.Renderer flatWithIcon(Identifier icon, int color, int hoveredColor, int disabledColor) {
        return (context, button, delta) -> {
            int bg = button.active()
                ? (button.isHovered() ? hoveredColor : color)
                : disabledColor;
            context.fill(button.getX(), button.getY(), button.getX() + button.getWidth(), button.getY() + button.getHeight(), bg);

            drawCentered(context, icon, button.getX(), button.getY(), button.getWidth(), button.getHeight(),
                button.active() ? EditorStyle.contrastTextOn(bg) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
        };
    }

    public static ButtonComponent.Renderer themedFlatWithIcon(Identifier icon) {
        return (context, button, delta) -> {
            int bg = !button.active() ? EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED)
                : (button.isHovered() ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED) : EditorStyle.get(EditorStyle.Token.BUTTON));
            EditorStyle.drawModernButtonChrome(context, button, false);
            int iconColor = button.active() ? EditorStyle.contrastTextOn(bg) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            drawCentered(context, icon, button.getX(), button.getY(), button.getWidth(), button.getHeight(), iconColor);
        };
    }

    /**
     * Configures {@code button} as a pure 16x16 icon button (clears text label so no Unicode glyph is drawn on top,
     * attaches {@link #flatWithIcon}, and registers with {@link UIButtonStyler#markCustomRenderer}).
     */
    public static ButtonComponent styleIconButton(ButtonComponent button, Identifier icon,
                                                  int color, int hoveredColor, int disabledColor) {
        button.setMessage(Text.empty());
        button.renderer(flatWithIcon(icon, color, hoveredColor, disabledColor));
        button.textShadow(false);
        UIButtonStyler.markCustomRenderer(button);
        return button;
    }

    public static ButtonComponent styleThemedIconButton(ButtonComponent button, Identifier icon) {
        button.setMessage(Text.empty());
        button.renderer((context, btn, delta) -> {
            int bg = !btn.active() ? EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED)
                : (btn.isHovered() ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED) : EditorStyle.get(EditorStyle.Token.BUTTON));
            EditorStyle.drawModernButtonChrome(context, btn, false);
            int iconColor = btn.active() ? EditorStyle.contrastTextOn(bg) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            drawCentered(context, icon, btn.getX(), btn.getY(), btn.getWidth(), btn.getHeight(), iconColor);
        });
        button.textShadow(false);
        UIButtonStyler.markCustomRenderer(button);
        return button;
    }

    public static ButtonComponent styleCloseButton(ButtonComponent button) {
        button.setMessage(Text.empty());
        button.renderer((context, btn, delta) -> {
            int idleBg = EditorStyle.get(EditorStyle.Token.BUTTON);
            int hoverBg = EditorFixedColors.Semantic.DANGER_HOVER;
            int border = btn.isHovered() ? EditorFixedColors.Semantic.DANGER : EditorStyle.get(EditorStyle.Token.SEPARATOR);
            EditorStyle.drawSemanticButtonChrome(context, btn, idleBg, hoverBg, border);
            int bg = !btn.active() ? EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED) : (btn.isHovered() ? hoverBg : idleBg);
            int iconColor = btn.active() ? EditorStyle.contrastTextOn(bg) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            drawCentered(context, CLOSE, btn.getX(), btn.getY(), btn.getWidth(), btn.getHeight(), iconColor);
        });
        button.textShadow(false);
        UIButtonStyler.markCustomRenderer(button);
        return button;
    }

    /** Styles a bordered, focus-aware square pure-icon action button with theme colors. */
    public static ButtonComponent styleSquareIconButton(ButtonComponent button, Identifier icon) {
        return styleSquareToggleButton(button, icon, () -> false);
    }

    /** Styles a theme-accent Primary CTA square icon button. */
    public static ButtonComponent stylePrimarySquareButton(ButtonComponent button, Identifier icon) {
        return styleSquareToggleButton(button, icon, () -> true);
    }

    /** Styles a semantic Danger square icon button for destructive modal actions. */
    public static ButtonComponent styleDangerSquareButton(ButtonComponent button, Identifier icon) {
        return styleSemanticSquareButton(button, icon,
            EditorFixedColors.Semantic.DANGER_PRESSED,
            EditorFixedColors.Semantic.DANGER_HOVER,
            EditorFixedColors.Semantic.DANGER);
    }

    /** Styles a bordered square icon button that switches between idle and armed/selected palette. */
    public static ButtonComponent styleSquareToggleButton(ButtonComponent button, Identifier icon,
                                                          BooleanSupplier activeSupplier) {
        button.setMessage(Text.empty());
        button.renderer((context, btn, delta) -> {
            boolean armed = activeSupplier != null && activeSupplier.getAsBoolean();
            EditorStyle.drawModernButtonChrome(context, btn, armed);
            int bg = !btn.active() ? EditorStyle.get(armed ? EditorStyle.Token.CHIP_ARMED_DISABLED : EditorStyle.Token.BUTTON_DISABLED)
                : EditorStyle.get(armed ? EditorStyle.Token.CHIP_ARMED : EditorStyle.Token.BUTTON);
            int iconColor = btn.active() ? EditorStyle.contrastTextOn(bg) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            drawCentered(context, icon, btn.getX(), btn.getY(), btn.getWidth(), btn.getHeight(), iconColor);
        });
        button.textShadow(false);
        UIButtonStyler.markCustomRenderer(button);
        return button;
    }

    /** Styles a bordered square icon button with explicit semantic fill colors (e.g., confirm/cancel/danger). */
    public static ButtonComponent styleSemanticSquareButton(ButtonComponent button, Identifier icon,
                                                            int idleBg, int hoverBg, int borderColor) {
        button.setMessage(Text.empty());
        button.renderer((context, btn, delta) -> {
            EditorStyle.drawSemanticButtonChrome(context, btn, idleBg, hoverBg, borderColor);
            int bg = !btn.active() ? EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED) : (btn.isHovered() ? hoverBg : idleBg);
            int iconColor = btn.active() ? EditorStyle.contrastTextOn(bg) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            drawCentered(context, icon, btn.getX(), btn.getY(), btn.getWidth(), btn.getHeight(), iconColor);
        });
        button.textShadow(false);
        UIButtonStyler.markCustomRenderer(button);
        return button;
    }

    /** Styles a square button that renders a 16x16 vanilla ItemStack centered inside. */
    public static ButtonComponent styleItemSquareButton(ButtonComponent button, ItemStack stack) {
        return styleItemSquareToggleButton(button, stack, null);
    }

    /** Styles a square button that renders a 16x16 vanilla ItemStack with optional active/armed toggle highlight. */
    public static ButtonComponent styleItemSquareToggleButton(ButtonComponent button, ItemStack stack,
                                                              BooleanSupplier activeSupplier) {
        button.setMessage(Text.empty());
        button.renderer((context, btn, delta) -> {
            boolean armed = activeSupplier != null && activeSupplier.getAsBoolean();
            EditorStyle.drawModernButtonChrome(context, btn, armed);
            if (stack != null && !stack.isEmpty()) {
                items++;
                context.drawItem(stack, btn.getX() + (btn.getWidth() - 16) / 2, btn.getY() + (btn.getHeight() - 16) / 2);
            } else {
                int bg = EditorStyle.get(armed ? EditorStyle.Token.CHIP_ARMED : EditorStyle.Token.BUTTON);
                int c = btn.active() ? EditorStyle.contrastTextOn(bg) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
                drawCentered(context, AIR, btn.getX(), btn.getY(), btn.getWidth(), btn.getHeight(), c);
            }
        });
        button.textShadow(false);
        UIButtonStyler.markCustomRenderer(button);
        return button;
    }

    /** Styles a square button showing a From -> To block pair (or AIR icon when air) for quick replace rules. */
    public static ButtonComponent styleDualItemSquareButton(ButtonComponent button,
                                                            ItemStack from,
                                                            ItemStack to) {
        button.setMessage(Text.empty());
        button.renderer((context, btn, delta) -> {
            EditorStyle.drawModernButtonChrome(context, btn, false);
            drawMiniItemOrAir(context, from, btn.getX() + 2, btn.getY() + 2);
            drawMiniItemOrAir(context, to, btn.getX() + btn.getWidth() - 12, btn.getY() + btn.getHeight() - 12);
        });
        button.textShadow(false);
        UIButtonStyler.markCustomRenderer(button);
        return button;
    }

    private static void drawMiniItemOrAir(DrawContext context,
                                          ItemStack stack, int x, int y) {
        if (stack != null && !stack.isEmpty()) {
            items++;
            var m = context.getMatrices();
            m.push();
            m.translate(x, y, 0);
            m.scale(0.625f, 0.625f, 1f);
            context.drawItem(stack, 0, 0);
            m.pop();
        } else {
            context.fill(x + 2, y + 2, x + 8, y + 8, 0x33FFFFFF);
            context.drawBorder(x + 2, y + 2, 6, 6, EditorFixedColors.Semantic.ICON_ACTIVE);
        }
    }

    /** Styles a pure square color swatch button with optional active selection outline. */
    public static ButtonComponent styleColorSwatchButton(ButtonComponent button, int argb,
                                                           BooleanSupplier selected) {
        button.setMessage(Text.empty());
        button.renderer((context, btn, delta) -> {
            int x = btn.getX();
            int y = btn.getY();
            int w = btn.getWidth();
            int h = btn.getHeight();
            boolean isSel = selected != null && selected.getAsBoolean();
            context.fill(x, y, x + w, y + h, argb);
            context.drawBorder(x, y, w, h,
                isSel ? EditorFixedColors.Semantic.ICON_WHITE
                    : (btn.isHovered() ? EditorStyle.get(EditorStyle.Token.ACCENT) : EditorStyle.get(EditorStyle.Token.BORDER)));
            if (isSel && w > 4 && h > 4) {
                context.drawBorder(x + 1, y + 1, w - 2, h - 2, 0xFF000000);
            }
        });
        button.textShadow(false);
        UIButtonStyler.markCustomRenderer(button);
        return button;
    }
}
