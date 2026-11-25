package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.client.gui.DrawContext;

/**
 * A thing's detail screen in the world panel, in place of the cross-section: a header (← back, the name) over the
 * thing's own scene, drawn with the game's textures to show its numbers (the bed's spawn ring as big as the radius...). Each number is a box
 * on a plate with ▲ above and ▼ below, as on the time dial: typing and Enter (or leaving the box) sets it, the arrows
 * and the ↑/↓ keys step it; while it isn't typed in it shows what the server last said. On/off rules are things in
 * the scene, in colour when on and dimmed when off, flipped by a click. Hovering names a box or a thing, with its
 * value, on the line under the screen.
 * <p>
 * A screen says where its boxes and things are ({@link #plates()}, {@link #toggles()}) and draws its scene
 * ({@link #paintScene}); {@link #build} puts it together as a canvas with the boxes over it, and under it a lever
 * for each of its plain on/off rules ({@link #leverRules()}, as the left sidebar lists its settings) and anything
 * else it holds ({@link #extras()}).
 */
public abstract class DetailScreen extends BaseComponent {

    public static final int W = 136, HEADER = 13, CAPTION = 11;

    /**
     * A number box: id, top-left (relative to the screen), width; the rule, its range and its arrows' step; a suffix;
     * {@code side}: its arrows beside it (▼ left, ▲ right) rather than above and below, for a list of boxes.
     */
    public record Plate(String id, int x, int y, int w, String rule, int max, int step, String suffix, boolean side) {
        public Plate(String id, int x, int y, int w, String rule, int max, int step, String suffix) {
            this(id, x, y, w, rule, max, step, suffix, false);
        }

        /** The middle of its ▲ ({@code up}) or ▼, relative to the screen. */
        int[] arrow(boolean up) {
            if (side) return new int[]{up ? x + w + 8 : x - 8, y + 5};
            return new int[]{x + w / 2, up ? y - 5 : y + 15};
        }
    }

    /** Draws a thing at (x, y) in its own pixels (w x h), in {@code tint} ({@link GameArt#ON} or {@link GameArt#OFF}). */
    @FunctionalInterface
    public interface Art {
        void draw(OwoUIDrawContext ctx, int x, int y, float[] tint);
    }

    /**
     * An on/off thing: id, where, its size (w x h, its own pixels), what it looks like (the game's art: in its colours
     * when the rule is on, dimmed when off), the rule it flips, drawn {@code scale} times.
     */
    public record Toggle(String id, int x, int y, int w, int h, Art art, String rule, int scale) {
        public Toggle(String id, int x, int y, int w, int h, Art art, String rule) {
            this(id, x, y, w, h, art, rule, 1);
        }

        int sw() {
            return w * scale;
        }

        int sh() {
            return h * scale;
        }
    }

    private static final int ARROW_W = 12, ARROW_H = 7;

    protected final Function<String, Integer> ruleNumber;
    protected final Function<String, Boolean> ruleOn;
    private final BiConsumer<String, String> setValue;
    private final Runnable onBack;
    private final Map<String, TextBoxComponent> boxes = new LinkedHashMap<>();

    protected DetailScreen(Function<String, Integer> ruleNumber, Function<String, Boolean> ruleOn,
                           BiConsumer<String, String> setValue, Runnable onBack) {
        this.ruleNumber = ruleNumber;
        this.ruleOn = ruleOn;
        this.setValue = setValue;
        this.onBack = onBack;
    }

    /** The screen's height, header to the bottom of its scene (the caption line is under it). */
    protected abstract int sceneHeight();

    /** Its name (lang key) for the header. */
    protected abstract String titleKey();

    protected abstract List<Plate> plates();

    protected abstract List<Toggle> toggles();

    /** Draws the scene under the header at ({@code bx}, {@code by}) (the screen's top left): the boxes come on top. */
    protected abstract void paintScene(OwoUIDrawContext ctx, int bx, int by, float partialTicks);

    /** On/off rules with no thing of their own: a lever each under the scene. */
    protected List<String> leverRules() {
        return List.of();
    }

    /** More under the scene (the building aids' tiles under Steve's). */
    protected List<Component> extras() {
        return List.of();
    }

    /** The name a rule goes by: the game's own, or BuildPali's for its rules. */
    protected String ruleLabel(String rule) {
        return Text.translatable("gamerule." + rule).getString();
    }

    /** A rule's number now, or {@code fallback} before the server has said. */
    protected int number(String rule, int fallback) {
        Integer n = ruleNumber.apply(rule);
        return n == null ? fallback : n;
    }

    /** The screen as a responsive canvas: scales down proportionally on narrow docks so nothing clips. */
    public FlowLayout build(String idPrefix) {
        this.sizing(Sizing.fill(100), Sizing.fixed(sceneHeight() + CAPTION));
        this.positioning(Positioning.absolute(0, 0));
        FlowLayout canvas = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(sceneHeight() + CAPTION));
        this.canvasContainer = canvas;
        canvas.child(this);
        for (Plate p : plates()) {
            TextBoxComponent box = box(p);
            Component c = (Component) (Object) box;
            c.id(idPrefix + "-" + p.id());
            c.positioning(Positioning.absolute(p.x(), p.y()));
            canvas.child(c);
            boxes.put(p.id(), box);
        }
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.horizontalAlignment(HorizontalAlignment.LEFT);
        row.child(canvas);
        if (leverRules().isEmpty() && extras().isEmpty()) return row;
        FlowLayout all = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        all.gap(2);
        all.child(row);
        for (String rule : leverRules()) {
            var lever = new LeverComponent(Text.literal(ruleLabel(rule)), () -> ruleOn.apply(rule),
                on -> setValue.accept(rule, String.valueOf(on)));
            Component lc = (Component) (Object) lever;
            lc.sizing(Sizing.fill(100), Sizing.fixed(18));
            all.child(lc);
        }
        for (Component c : extras()) all.child(c);
        return all;
    }

    private TextBoxComponent box(Plate p) {
        var box = new TextBoxComponent(Sizing.fixed(p.w())) {
            @Override
            public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
                if (!isFocused()) {   // what the server last said, while it isn't being typed in
                    Integer n = ruleNumber.apply(p.rule());
                    String shown = n == null ? "" : String.valueOf(n);
                    if (!getText().equals(shown)) {
                        setText(shown);
                        setCursorToStart(false);
                    }
                }
                super.renderWidget(context, mouseX, mouseY, delta);
            }
        };
        Component c = (Component) (Object) box;
        c.sizing(Sizing.fixed(p.w()), Sizing.fixed(10));
        box.setDrawsBackground(false);
        box.setMaxLength(String.valueOf(p.max()).length());
        Runnable commit = () -> commit(p, box.getText());
        c.keyPress().subscribe((key, scan, mods) -> {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                commit.run();
                return true;
            }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
                step(p, key == GLFW.GLFW_KEY_UP ? 1 : -1);
                box.setText(String.valueOf(number(p.rule(), 0)));
                return true;
            }
            return false;
        });
        c.focusLost().subscribe(commit::run);
        return box;
    }

    /** Sets what a box says, if it's a count in range and not what the rule already is. */
    private void commit(Plate p, String text) {
        String t = text == null ? "" : text.trim();
        if (!t.matches("\\d{1,9}")) return;
        long v = Long.parseLong(t);
        if (v > p.max() || ruleNumber.apply(p.rule()) != null && ruleNumber.apply(p.rule()) == v) return;
        setValue.accept(p.rule(), String.valueOf(v));
    }

    /** An arrow (or ↑/↓): the rule one step on or back, within 0..max. */
    public void step(Plate p, int dir) {
        long v = Math.max(0, Math.min(p.max(), (long) number(p.rule(), 0) + (long) dir * p.step()));
        if (v != number(p.rule(), 0)) setValue.accept(p.rule(), String.valueOf(v));
    }

    // ── where things are (relative to the screen) ──

    private int scaledBoxesW = -1;
    private FlowLayout canvasContainer;

    /** Quantized scale in 1/16 steps so 16px block textures map onto exact integer pixels without seams. */
    private float scale() {
        if (width <= 0 || width >= W) return 1f;
        int steps = Math.max(8, (int) Math.floor(width * 16.0 / W));
        return Math.min(1f, steps / 16f);
    }

    private int drawnW() {
        return Math.round(W * scale());
    }

    private int left() {
        return Math.max(0, (width - drawnW()) / 2);
    }

    private int[] scaled(int px, int py) {
        float sc = scale();
        return new int[]{left() + Math.round(px * sc), Math.round(py * sc)};
    }

    private Plate plate(String id) {
        for (Plate p : plates()) if (p.id().equals(id)) return p;
        return null;
    }

    /** The middle of box {@code id}'s ▲ or ▼, relative to the screen (for the harness), or null. */
    public int[] arrowPoint(String id, boolean up) {
        Plate p = plate(id);
        if (p == null) return null;
        int[] a = p.arrow(up);
        return scaled(a[0], a[1]);
    }

    /** The middle of thing {@code id}, relative to the screen (for the harness), or null. */
    public int[] togglePoint(String id) {
        for (Toggle t : toggles()) if (t.id().equals(id)) return scaled(t.x() + t.sw() / 2, t.y() + t.sh() / 2);
        return null;
    }

    /** The middle of box {@code id} itself, relative to the screen (for the harness), or null. */
    public int[] platePoint(String id) {
        Plate p = plate(id);
        return p == null ? null : scaled(p.x() + p.w() / 2, p.y() + 5);
    }

    /** The middle of ← back, relative to the screen (for the harness). */
    public int[] backPoint() {
        return scaled(6, HEADER / 2);
    }

    /** What is at a point relative to the screen: "back", "up:<plate>", "down:<plate>", "toggle:<id>", or null. */
    private String at(double mx, double my) {
        if (my < HEADER && mx < 14) return "back";
        for (Plate p : plates()) {
            for (boolean up : new boolean[]{true, false}) {
                int[] a = p.arrow(up);
                if (Math.abs(mx - a[0]) <= ARROW_W / 2.0 && Math.abs(my - a[1]) <= ARROW_H / 2.0 + 1) return (up ? "up:" : "down:") + p.id();
            }
        }
        for (Toggle t : toggles()) {
            if (mx >= t.x() - 1 && mx < t.x() + t.sw() + 1 && my >= t.y() - 1 && my < t.y() + t.sh() + 1) return "toggle:" + t.id();
        }
        return null;
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        super.onMouseDown(mouseX, mouseY, button);
        if (button != 0) return false;
        float sc = scale();
        String hit = at((mouseX - left()) / sc, mouseY / sc);
        if (hit == null) return false;
        if (hit.equals("back")) {
            onBack.run();
        } else if (hit.startsWith("up:") || hit.startsWith("down:")) {
            Plate p = plate(hit.substring(hit.indexOf(':') + 1));
            if (p != null) step(p, hit.startsWith("up:") ? 1 : -1);
        } else {
            for (Toggle t : toggles()) {
                if (("toggle:" + t.id()).equals(hit)) {
                    setValue.accept(t.rule(), String.valueOf(!Boolean.TRUE.equals(ruleOn.apply(t.rule()))));
                }
            }
        }
        return true;
    }

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        var font = MinecraftClient.getInstance().textRenderer;
        float sc = scale();
        int ox = left();
        if (width > 0 && width != scaledBoxesW) {
            scaledBoxesW = width;
            int scaledH = Math.round(sceneHeight() * sc) + CAPTION;
            this.verticalSizing(Sizing.fixed(scaledH));
            if (canvasContainer != null) {
                canvasContainer.verticalSizing(Sizing.fixed(scaledH));
            }
            for (Plate p : plates()) {
                TextBoxComponent box = boxes.get(p.id());
                if (box != null) {
                    Component c = (Component) (Object) box;
                    c.positioning(Positioning.absolute(ox + Math.round(p.x() * sc), Math.round(p.y() * sc)));
                    c.sizing(Sizing.fixed(Math.max(16, Math.round(p.w() * sc))), Sizing.fixed(Math.max(9, Math.round(10 * sc))));
                }
            }
        }
        String hit = isInBoundingBox(mouseX, mouseY) ? at((mouseX - (x + ox)) / sc, (mouseY - y) / sc) : null;
        var matrices = ctx.getMatrices();
        matrices.push();
        matrices.translate(x + ox, y, 0);
        if (sc < 1f) matrices.scale(sc, sc, 1f);
        paintScene(ctx, 0, 0, partialTicks);
        // the header
        int headerBg = EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG);
        int onHeader = EditorStyle.contrastTextOn(headerBg);
        int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
        ctx.fill(0, 0, W, HEADER, headerBg);
        ctx.drawText(font, "←", 3, 3, "back".equals(hit) ? accent : onHeader, false);
        ctx.drawText(font, font.trimToWidth(Text.translatable(titleKey()).getString(), W - 18), 14, 3, onHeader, false);
        // the things
        for (Toggle t : toggles()) {
            boolean on = Boolean.TRUE.equals(ruleOn.apply(t.rule()));
            matrices.push();
            matrices.translate(t.x(), t.y(), 0);
            matrices.scale(t.scale(), t.scale(), 1);
            t.art().draw(ctx, 0, 0, GameArt.tint(on));
            matrices.pop();
            if (("toggle:" + t.id()).equals(hit)) outline(ctx, t.x() - 2, t.y() - 2, t.x() + t.sw() + 1, t.y() + t.sh() + 1);
        }
        // the plates and their arrows (the boxes are drawn over the plates)
        for (Plate p : plates()) {
            TextBoxComponent box = boxes.get(p.id());
            boolean typing = box != null && box.isFocused();
            boolean over = box != null && ((Component) (Object) box).isInBoundingBox(mouseX, mouseY);
            int x0 = p.x() - 2, y0 = p.y() - 1, x1 = p.x() + p.w() + 1, y1 = p.y() + 11;
            int plateBg = typing || over
                ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED)
                : EditorStyle.get(EditorStyle.Token.SECTION_BG);
            int plateBorder = typing
                ? accent
                : over ? EditorStyle.get(EditorStyle.Token.TEXT_MUTED) : EditorStyle.get(EditorStyle.Token.BORDER);
            ctx.fill(x0, y0, x1, y1, plateBg);
            ctx.fill(x0, y1 - 1, x1, y1, plateBorder);
            if (!p.suffix().isEmpty()) ctx.drawText(font, p.suffix(), x1 + 2, p.y() + 1, EditorStyle.get(EditorStyle.Token.TEXT), false);
            int[] up = p.arrow(true), down = p.arrow(false);
            arrow(ctx, up[0], up[1], true, ("up:" + p.id()).equals(hit));
            arrow(ctx, down[0], down[1], false, ("down:" + p.id()).equals(hit));
        }
        GameArt.sealOpaqueAlpha(ctx, 0, 0, W, sceneHeight());
        matrices.pop();
        // the caption: what's under the mouse
        String line = null;
        if (hit != null && hit.startsWith("toggle:")) {
            for (Toggle t : toggles()) {
                if (("toggle:" + t.id()).equals(hit)) {
                    Boolean on = ruleOn.apply(t.rule());
                    line = ruleLabel(t.rule()) + " · " + (on == null ? "…"
                        : Text.translatable(on ? "gui.panel.world.dial.on" : "gui.panel.world.dial.off").getString());
                }
            }
        } else if (hit != null && (hit.startsWith("up:") || hit.startsWith("down:"))) {
            Plate p = plate(hit.substring(hit.indexOf(':') + 1));
            if (p != null) line = ruleLabel(p.rule()) + " · " + number(p.rule(), 0) + (hit.startsWith("up:") ? " ▲" : " ▼") + p.step();
        } else {
            for (Plate p : plates()) {
                TextBoxComponent box = boxes.get(p.id());
                if (box != null && ((Component) (Object) box).isInBoundingBox(mouseX, mouseY)) {
                    line = ruleLabel(p.rule()) + " · 0 … " + p.max();
                }
            }
        }
        if (line != null) {
            ctx.drawText(font, font.trimToWidth(line, width), x + ox, y + Math.round(sceneHeight() * sc) + 2,
                EditorStyle.get(EditorStyle.Token.TEXT), false);
        }
    }

    private static void outline(OwoUIDrawContext ctx, int x0, int y0, int x1, int y1) {
        int col = EditorStyle.get(EditorStyle.Token.ACCENT);
        ctx.fill(x0, y0, x1 + 1, y0 + 1, col);
        ctx.fill(x0, y1, x1 + 1, y1 + 1, col);
        ctx.fill(x0, y0, x0 + 1, y1, col);
        ctx.fill(x1, y0, x1 + 1, y1, col);
    }

    /** A ▲ or ▼ centred at ({@code ax}, {@code ay}), lit under the mouse (the dial's). */
    private static void arrow(OwoUIDrawContext ctx, int ax, int ay, boolean up, boolean over) {
        if (over) {
            ctx.fill(ax - ARROW_W / 2, ay - ARROW_H / 2 - 1, ax + ARROW_W / 2 + 1, ay + ARROW_H / 2 + 2,
                EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
        }
        int color = over ? EditorStyle.get(EditorStyle.Token.ACCENT) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        for (int row = 0; row < 4; row++) {
            int half = up ? row : 3 - row;
            int yy = ay - 2 + row;
            ctx.fill(ax - half, yy, ax + half + 1, yy + 1, color);
        }
    }

    /**
     * A block as the game draws it, at {@code size} px: its own texture from the block atlas ({@code name}, e.g.
     * "command_block_front"), the one the player's game has, animated where the game animates it.
     */
    protected static void drawBlock(OwoUIDrawContext ctx, String name, int x, int y, int size) {
        GameArt.blockSized(ctx, name, x, y, size, GameArt.ON);
    }

    /** A filled disc (for scenes). */
    protected static void disc(OwoUIDrawContext ctx, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int hw = (int) Math.floor(Math.sqrt(r * r - dy * dy + 0.5));
            ctx.fill(cx - hw, cy + dy, cx + hw + 1, cy + dy + 1, color);
        }
    }

    /** A 1 px ellipse outline (for scenes): the bed's spawn ring. */
    protected static void ellipse(OwoUIDrawContext ctx, int cx, int cy, int rx, int ry, int color) {
        List<int[]> pts = new ArrayList<>();
        int n = Math.max(48, (rx + ry) * 8);   // dense enough for a solid line (3 per pixel left gaps)
        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / n;
            pts.add(new int[]{(int) Math.round(cx + rx * Math.cos(a)), (int) Math.round(cy + ry * Math.sin(a))});
        }
        for (int[] p : pts) ctx.fill(p[0], p[1], p[0] + 1, p[1] + 1, color);
    }
}
