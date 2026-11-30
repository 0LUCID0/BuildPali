package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ModernUiKit;
import org.lwjgl.glfw.GLFW;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.UiFrameCache;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.NonScrollableDiscreteSlider;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.font.TextRenderer;

/**
 * AXIOM 스타일 순수 UI 컴포넌트 빌더 유틸리티 (BPViewBuilder)
 */
public class BPViewBuilder {

    public static final int PANEL_WIDTH = 260;

    /** The id every {@link #sectionHeader} carries, so {@link #foldSections} can find them. */
    public static final String SECTION_ID = "bp-section";

    public static FlowLayout sectionHeader(String label) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG)).padding(Insets.of(3, 6, 3, 6));
        row.child(Components.label(Text.literal(label)).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT))));
        row.id(SECTION_ID);
        return row;
    }

    /** Opens the folded section {@code title} of {@code key} (a panel asked for that is now that section). */
    public static void openFold(String key, String title) {
        FOLD_OPEN.put(key + "/" + title, true);
    }

    /** Opens or shuts the folded section {@code title} of {@code key}. */
    public static void setFold(String key, String title, boolean open) {
        FOLD_OPEN.put(key + "/" + title, open);
        if (open) scrollToFold = key + "/" + title;   // as a click opening it would
    }

    /** The folded section just opened ("key/title"), to scroll to once laid out; null for none. */
    private static String scrollToFold;

    /**
     * A row of no height right after a section just opened (where it is drawn: a scrolling panel draws only what is in
     * view, so one at the section's end would never run) that, the first time it is drawn, scrolls the panel as little
     * as brings the section's last row {@code last[0]} into view - never past its header, so what stands above it (a
     * Generate button) stays in view as far as it can.
     */
    private static FlowLayout scrollMarker(FlowLayout header, Component[] last) {
        return new FlowLayout(Sizing.fill(100), Sizing.fixed(0), FlowLayout.Algorithm.HORIZONTAL) {
            private boolean done;

            @Override
            public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
                super.draw(context, mouseX, mouseY, partialTicks, delta);
                if (done) return;
                done = true;
                scrollToFold = null;
                for (var p = parent(); p != null; p = p.parent()) {
                    if (p instanceof ScrollContainer<?> sc) {
                        var content = sc.child();
                        int view = sc.height(), max = content.height() - view;
                        if (max <= 0) break;
                        // positions in the content, whatever the scroll now
                        var end0 = last[0];
                        int offset = sc.y() - content.y(), top = header.y() - content.y();
                        int end = end0.y() + end0.height() - content.y();
                        if (top >= offset && end <= offset + view) break;   // already all in view
                        int want = Math.max(0, Math.min(end - view, top));
                        sc.scrollTo(Math.min(1.0, want / (double) max));   // a share of the furthest scroll
                        break;
                    }
                }
            }
        };
    }

    public static final int SCROLL_MARKER_ZERO = 0;

    /**
     * Vertical scroll container supporting instant programmatic jump (zero lerp lag when jumping to a tool group
     * or revealing a tool button).
     */
    public static final class DockScrollContainer extends ScrollContainer<FlowLayout> {
        public DockScrollContainer(Sizing horizontalSizing, Sizing verticalSizing, FlowLayout child) {
            super(ScrollDirection.VERTICAL, horizontalSizing, verticalSizing, child);
        }

        public double getScrollOffset() {
            return this.scrollOffset;
        }

        public void restoreScrollOffset(double pixelOffset) {
            if (pixelOffset <= 0) return;
            this.scrollOffset = pixelOffset;
            this.currentScrollPosition = pixelOffset;
        }

        public void jumpTo(double fraction) {
            jumpToPixel(Math.max(0.0, Math.min(1.0, fraction)) * maxScroll);
        }

        public void jumpToPixel(double pixelOffset) {
            double target = Math.max(0.0, Math.min(maxScroll, pixelOffset));
            this.scrollOffset = target;
            this.currentScrollPosition = target;
            this.child.updateY(this.y - (int) Math.round(target) + this.padding.get().top() + this.child.margins().get().top());
            UiFrameCache.markDirty();
        }
    }

    /** Which folded sections are open, by "key/title"; a section never toggled is open if its title was asked for. */
    private static final Map<String, Boolean> FOLD_OPEN = new HashMap<>();

    /**
     * Moves what {@code built} holds into {@code target} with each section (a {@link #sectionHeader} and what follows it
     * up to the next) folding: its header shows ▾ or ▸ and a click opens or shuts it. For a long list of sections in a
     * small dock. Sections whose title is in {@code openTitles} start open; the rest start shut.
     */
    public static void foldSections(FlowLayout built, FlowLayout target, String key, Set<String> openTitles, Runnable onRebuild) {
        List<Component> kids = new ArrayList<>(built.children());
        built.clearChildren();
        boolean open = true;
        // the section just opened: a marker after its header (drawn: the header is in view), told its last row
        Component[] lastOfOpened = null;
        for (var c : kids) {
            if (c instanceof FlowLayout header && SECTION_ID.equals(header.id()) && !header.children().isEmpty()
                    && header.children().get(0) instanceof LabelComponent label) {
                String title = label.text().getString();
                String k = key + "/" + title;
                open = FOLD_OPEN.getOrDefault(k, openTitles.contains(title));
                // the fold mark is drawn in the header's left padding (a unicode arrow in the text breaks at scale 1)
                final boolean shownOpen = open;
                header.padding(Insets.of(3, 6, 13, 6));
                header.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG).and((ctx, comp) -> {
                    int color = EditorStyle.get(EditorStyle.Token.ACCENT);
                    int cy = comp.y() + comp.height() / 2;
                    if (shownOpen) ModernUiKit.drawCaret(ctx, comp.x() + 6, cy, color);
                    else ModernUiKit.drawCaretRight(ctx, comp.x() + 6, cy, color);
                }));
                boolean now = open;
                header.mouseDown().subscribe((x, y, b) -> {
                    FOLD_OPEN.put(k, !now);
                    // opened: brought to the top of the scrolling panel once it is laid out, so what it holds shows
                    scrollToFold = now ? null : k;
                    if (onRebuild != null) onRebuild.run();
                    return true;
                });
                header.id("fold:" + title);
                target.child(header);
                lastOfOpened = null;
                if (open && k.equals(scrollToFold)) {
                    lastOfOpened = new Component[]{header};
                    target.child(scrollMarker(header, lastOfOpened));
                }
                continue;
            }
            if (open) {
                target.child(c);
                if (lastOfOpened != null) lastOfOpened[0] = c;
            }
        }
    }

    public static FlowLayout separator() {
        FlowLayout line = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        line.surface(EditorStyle.surface(EditorStyle.Token.BORDER));
        return line;
    }

    public static FlowLayout infoLabel(String text) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(1, 0, 3, 2));
        // as wide as the row, so a long line wraps (content width ran past the dock and off the screen)
        var label = Components.label(Text.literal(text)).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        label.horizontalSizing(Sizing.fill(100));
        row.child(label);
        return row;
    }

    /**
     * {@link #infoLabel(String)} that reads {@code text} as it is drawn: a value that changes while the panel stands
     * (the selection's size while a box is dragged, the ruler's length) shows as it is, not as it was when the panel
     * was built (it changed only when the panel happened to rebuild - a window resize, another tool).
     */
    public static FlowLayout liveInfoLabel(Supplier<String> source) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(1, 0, 3, 2));
        String first = source.get();
        var label = new LabelComponent(Text.literal(first == null ? "" : first)) {
            private String shown = first;

            @Override
            public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
                String now = source.get();   // ("text" is the label's own field here)
                if (now == null) now = "";
                if (!now.equals(shown)) {
                    shown = now;
                    text(Text.literal(now));
                }
                super.draw(context, mouseX, mouseY, partialTicks, delta);
            }
        };
        label.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        label.horizontalSizing(Sizing.fill(100));
        row.child(label);
        // the editor's UI is redrawn from its buffer only when it can have changed: this value redraws it the frame it
        // changes (a box being dragged, the ruler's length), and updates the label even when scrolled past the viewport
        UiFrameCache.watch(label, () -> {
            String now = source.get();
            if (now == null) now = "";
            if (!now.equals(label.text().getString())) label.text(Text.literal(now));
            return now;
        });
        return row;
    }

    public static final int SQUARE_ICON_SIZE = 22;

    /** Creates a square pure-icon action button with 16x16 white line art, border, id, and tooltip. */
    public static ButtonComponent squareIconBtn(Identifier icon, int sizePx, String id,
                                                Text tooltipText, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress::accept);
        size(btn, Sizing.fixed(sizePx), Sizing.fixed(sizePx));
        GuiIconResources.styleSquareIconButton(btn, icon);
        if (id != null && !id.isEmpty()) w(btn).id(id);
        if (tooltipText != null) tooltip(btn, tooltipText);
        return btn;
    }

    public static ButtonComponent squareIconBtn(Identifier icon, String id,
                                                Text tooltipText, Consumer<ButtonComponent> onPress) {
        return squareIconBtn(icon, SQUARE_ICON_SIZE, id, tooltipText, onPress);
    }

    public static ButtonComponent squareIconBtn(Identifier icon, String id,
                                                String tooltipText, Consumer<ButtonComponent> onPress) {
        return squareIconBtn(icon, SQUARE_ICON_SIZE, id, Text.literal(tooltipText), onPress);
    }

    /** Creates a square pure-icon toggle button that lights up when {@code active} returns true. */
    public static ButtonComponent squareToggleBtn(Identifier icon, int sizePx, String id,
                                                  Text tooltipText, BooleanSupplier active,
                                                  Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress::accept);
        size(btn, Sizing.fixed(sizePx), Sizing.fixed(sizePx));
        GuiIconResources.styleSquareToggleButton(btn, icon, active);
        if (id != null && !id.isEmpty()) w(btn).id(id);
        if (tooltipText != null) tooltip(btn, tooltipText);
        return btn;
    }

    public static ButtonComponent squareToggleBtn(Identifier icon, String id, Text tooltipText,
                                                  BooleanSupplier active, Consumer<ButtonComponent> onPress) {
        return squareToggleBtn(icon, SQUARE_ICON_SIZE, id, tooltipText, active, onPress);
    }

    /** Creates a semantic-colored square icon button (e.g., confirm/cancel/danger). */
    public static ButtonComponent squareSemanticBtn(Identifier icon, int sizePx, String id,
                                                    Text tooltipText, int idleBg, int hoverBg, int borderColor,
                                                    Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress::accept);
        size(btn, Sizing.fixed(sizePx), Sizing.fixed(sizePx));
        GuiIconResources.styleSemanticSquareButton(btn, icon, idleBg, hoverBg, borderColor);
        if (id != null && !id.isEmpty()) w(btn).id(id);
        if (tooltipText != null) tooltip(btn, tooltipText);
        return btn;
    }

    /** Creates a theme-accent Primary CTA square icon button following {@link GuiIconResources#stylePrimarySquareButton}. */
    public static ButtonComponent squarePrimaryBtn(Identifier icon, int sizePx, String id,
                                                   Text tooltipText, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress::accept);
        size(btn, Sizing.fixed(sizePx), Sizing.fixed(sizePx));
        GuiIconResources.stylePrimarySquareButton(btn, icon);
        if (id != null && !id.isEmpty()) w(btn).id(id);
        if (tooltipText != null) tooltip(btn, tooltipText);
        return btn;
    }

    /** Creates a Danger semantic square icon button for destructive actions. */
    public static ButtonComponent squareDangerBtn(Identifier icon, int sizePx, String id,
                                                  Text tooltipText, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress::accept);
        size(btn, Sizing.fixed(sizePx), Sizing.fixed(sizePx));
        GuiIconResources.styleDangerSquareButton(btn, icon);
        if (id != null && !id.isEmpty()) w(btn).id(id);
        if (tooltipText != null) tooltip(btn, tooltipText);
        return btn;
    }

    /** Transparent empty cell matching an icon button's footprint to pad incomplete centered rows. */
    public static FlowLayout emptySlot(int sizePx) {
        FlowLayout slot = Containers.verticalFlow(Sizing.fixed(sizePx), Sizing.fixed(sizePx));
        slot.surface(Surface.BLANK);
        return slot;
    }

    /**
     * Responsive wrapping icon grid: as many icons a row as fit, the last row short, from the left edge. Grids of the
     * same icon size in one dock so have the same columns (it balanced the rows and centred them: five icons went three
     * and two under a row of four).
     */
    public static FlowLayout iconGrid(int gap) {
        return new AlignedIconGrid(gap, 1);
    }

    /**
     * {@link #iconGrid(int)} whose columns go by {@code step}: the icons come in groups of that many that should stay
     * on one row (the 16 colours by 4, an axis's - and + by 2), so a row holds a whole number of groups.
     */
    public static FlowLayout iconGrid(int gap, int step) {
        return new AlignedIconGrid(gap, Math.max(1, step));
    }

    private static final class AlignedIconGrid extends FlowLayout {
        private final int step;

        AlignedIconGrid(int gap, int step) {
            super(Sizing.fill(100), Sizing.content(), Algorithm.LTR_TEXT);
            this.step = step;
            this.gap(gap).padding(Insets.of(2, 0, 2, 0));
        }

        @Override
        public void layout(Size space) {
            super.layout(space);
            int n = children.size();
            if (n <= 1) return;
            int cellW = 0, cellH = 0;
            for (Component c : children) {
                var fs = c.fullSize();
                cellW = Math.max(cellW, fs.width());
                cellH = Math.max(cellH, fs.height());
            }
            if (cellW <= 0 || cellH <= 0) return;
            int g = this.gap.get();
            var pad = this.padding.get();
            int availW = Math.max(cellW, this.width - pad.horizontal());
            int maxCols = Math.max(1, (availW + g) / (cellW + g));
            if (n <= maxCols) return;
            int cols = maxCols >= step ? maxCols - maxCols % step : maxCols;
            int rows = (n + cols - 1) / cols;
            int gridW = cols * cellW + Math.max(0, cols - 1) * g;
            int gridH = rows * cellH + Math.max(0, rows - 1) * g;
            this.contentSize = Size.of(Math.max(this.contentSize.width(), gridW), gridH);
            int startX = this.x + pad.left();
            int startY = this.y + pad.top();
            for (int i = 0; i < n; i++) {
                Component c = children.get(i);
                int r = i / cols, col = i % cols;
                var fs = c.fullSize();
                int cx = startX + col * (cellW + g) + (cellW - fs.width()) / 2;
                int cy = startY + r * (cellH + g) + (cellH - fs.height()) / 2;
                var m = c.margins().get();
                c.mount(this, cx + m.left(), cy + m.top());
            }
        }
    }

    /** Compact single-line horizontal strip of square icons. */
    public static FlowLayout iconRow(int gap) {
        FlowLayout row = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        row.gap(gap);
        row.verticalAlignment(VerticalAlignment.CENTER);
        return row;
    }

    public static FlowLayout fullWidthBtn(String label, Consumer<ButtonComponent> onPress) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.padding(Insets.of(0, 0, 2, 0));
        var btn = Components.button(Text.literal(label), onPress::accept);
        size(btn, Sizing.fill(100), Sizing.fixed(20));
        row.child(w(btn));
        return row;
    }

    public static FlowLayout halfBtnRow(String lbl1, Consumer<ButtonComponent> p1, String lbl2, Consumer<ButtonComponent> p2) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4); row.padding(Insets.of(0, 0, 2, 0));
        // 고정 픽셀(PANEL_WIDTH) 대신 실제 행 너비를 gap 포함해 균등 분배(expand)한다.
        // 독 패널은 150~600px로 리사이즈 가능하므로 동적 분배가 필수.
        // expand(n) is n% of the space left, per child: two expand(100) pushed the second
        // button off the dock (only the first ever showed)
        var btn1 = Components.button(Text.literal(lbl1), p1::accept);
        size(btn1, Sizing.expand(50), Sizing.fixed(20));
        var btn2 = Components.button(Text.literal(lbl2), p2::accept);
        size(btn2, Sizing.expand(50), Sizing.fixed(20));
        row.child(w(btn1));
        row.child(w(btn2));
        return row;
    }

    /**
     * 폭에 따른 반응형 버튼 행:
     * 좁은 독 너비(thresholdWidth 미만)에서는 세로 2줄로 배치하여 글자 잘림을 방지하고,
     * 일반/넓은 독 너비에서는 가로 2분할 행으로 나란히 배치한다.
     */
    public static FlowLayout responsiveBtnRow(int dockWidth, int thresholdWidth,
                                              String lbl1, Consumer<ButtonComponent> p1,
                                              String lbl2, Consumer<ButtonComponent> p2) {
        if (dockWidth > 0 && dockWidth < thresholdWidth) {
            FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            col.gap(2).padding(Insets.of(0, 0, 2, 0));
            col.child(fullWidthBtn(lbl1, p1));
            col.child(fullWidthBtn(lbl2, p2));
            return col;
        } else {
            return halfBtnRow(lbl1, p1, lbl2, p2);
        }
    }

    /** Wraps canvas hint text vertically centered within {@code boxH} instead of mid-sentence clipping. */
    public static void drawWrappedCanvasText(OwoUIDrawContext ctx,
                                             TextRenderer font,
                                             String text, int x, int y, int maxW, int boxH, int color) {
        if (text == null || text.isEmpty() || maxW <= 8) return;
        var lines = font.wrapLines(Text.literal(text), maxW);
        int lineH = 10;
        int maxLines = Math.max(1, boxH / lineH);
        int count = Math.min(lines.size(), maxLines);
        int startY = y + Math.max(0, (boxH - count * lineH) / 2);
        for (int i = 0; i < count; i++) {
            ctx.drawText(font, lines.get(i), x, startY + i * lineH, color, false);
        }
    }

    /** One on/off lever across the row, for what used to be an "X off" | "X on" button pair. */
    public static FlowLayout leverRow(String label, Supplier<Boolean> state, Consumer<Boolean> onSet) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.padding(Insets.of(0, 0, 2, 0));
        var lever = new LeverComponent(Text.literal(label), state, onSet);
        size(lever, Sizing.fill(100), Sizing.fixed(18));
        row.child(w(lever));
        return row;
    }

    /** A lever as wide as its label, word and switch: for a row with other levers or buttons. */
    public static Component fitLever(String label, Supplier<Boolean> state,
                                                               Consumer<Boolean> onSet) {
        var lever = new LeverComponent(Text.literal(label), state, onSet);
        size(lever, Sizing.fixed(LeverComponent.fitWidth(Text.literal(label))),
            Sizing.fixed(18));
        return w(lever);
    }

    public static FlowLayout buildSliderRow(String label, int min, int max, int current, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, "", 1.0, 0, onChanged);
    }

    public static FlowLayout buildSliderRow(String label, int min, int max, int current, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, unit, 1.0, 0, onChanged);
    }

    /**
     * 표시 배율 슬라이더: 슬라이더는 정수로 동작하되 값박스에는 (값 * scale)을
     * decimals 자리수로 표시한다. 예: 0.1 단위 -> scale=0.1, decimals=1 이면 10이 1.0으로 보임.
     */
    public static FlowLayout buildScaledSliderRow(String label, int min, int max, int current, double scale, int decimals, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, unit, scale, decimals, onChanged);
    }

    /** 구조: 라벨은 위 줄, 아래 전체폭 컨트롤 행 [--][-] <슬라이더> [+][++] <수치> <단위>. */
    private static FlowLayout sliderRowCore(String label, int min, int max, int current, int step, String unit, double dispScale, int dispDecimals, Consumer<Integer> onChanged) {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(2).padding(Insets.of(0, 0, 4, 0));

        final int stp = Math.max(1, step);
        final int lo = min, hi = max;
        final IntUnaryOperator snap = x -> {
            int c = Math.max(lo, Math.min(hi, x));
            int s = lo + (int) Math.round((c - lo) / (double) stp) * stp;
            return Math.max(lo, Math.min(hi, s));
        };
        final int[] val = { snap.applyAsInt(current) };
        final int bigStep = Math.max(stp, (int) (Math.round((hi - lo) / 10.0 / stp) * stp));
        final boolean[] updating = { false };

        final IntFunction<String> disp = v ->
                dispDecimals > 0 ? String.format("%." + dispDecimals + "f", v * dispScale) : String.valueOf(v);

        DiscreteSliderComponent slider = new NonScrollableDiscreteSlider(Sizing.expand(), min, max)
                .setFromDiscreteValue(val[0]).decimalPlaces(0);
        slider.message(v -> Text.empty());

        // wide enough for the largest value: a fixed 32 px showed 500000 as "500"
        var font = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        int boxWidth = font == null ? 32 : Math.max(32, font.getWidth(disp.apply(hi)) + 12);
        var valueBox = Components.textBox(Sizing.fixed(boxWidth), disp.apply(val[0]));
        ((Component) (Object) valueBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                FocusHandler handler = ((Component) (Object) valueBox).focusHandler();
                if (handler != null) handler.focus(null, Component.FocusSource.KEYBOARD_CYCLE);
                return true;
            }
            return false;
        });

        final IntConsumer setValue = target -> {
            if (updating[0]) return;
            updating[0] = true;
            val[0] = snap.applyAsInt(target);
            slider.setFromDiscreteValue(val[0]);
            valueBox.setText(disp.apply(val[0]));
            onChanged.accept(val[0]);
            updating[0] = false;
        };

        slider.onChanged().subscribe(v -> {
            if (updating[0]) return;
            updating[0] = true;
            val[0] = snap.applyAsInt((int) Math.round(v));
            slider.setFromDiscreteValue(val[0]);
            valueBox.setText(disp.apply(val[0]));
            onChanged.accept(val[0]);
            updating[0] = false;
        });

        valueBox.onChanged().subscribe(s -> {
            if (updating[0]) return;
            try {
                double typed = Double.parseDouble(s.trim());
                int iv = (int) Math.round(dispScale != 0 ? typed / dispScale : typed);
                updating[0] = true;
                val[0] = snap.applyAsInt(iv);
                slider.setFromDiscreteValue(val[0]);
                onChanged.accept(val[0]);
                updating[0] = false;
            } catch (NumberFormatException ignored) {
            }
        });

        appendSliderHeader(col, label, w(valueBox), unit, disp.apply(current), () -> setValue.accept(current));

        // 2행: [-] 슬라이더 [+]
        FlowLayout sliderRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        sliderRow.gap(2);
        sliderRow.verticalAlignment(VerticalAlignment.CENTER);

        sliderRow.child(w(stepBtn("-", () -> setValue.accept(val[0] - stp))));
        sliderRow.child(w(slider));
        sliderRow.child(w(stepBtn("+", () -> setValue.accept(val[0] + stp))));

        col.child(sliderRow);
        return col;
    }

    /** Builds slider header: stacks full-width label above controls when label is wider than 48px so 130px docks never clip. */
    private static void appendSliderHeader(FlowLayout col, String label, Component valueBox, String unit, String resetDisplay, Runnable onReset) {
        var mc = MinecraftClient.getInstance();
        var tr = mc != null ? mc.textRenderer : null;
        boolean hasLabel = label != null && !label.isEmpty();
        boolean stackLabel = hasLabel && (tr != null ? tr.getWidth(label) > 48 : label.length() > 5);

        if (stackLabel) {
            var nameLabel = Components.label(Text.literal(label));
            nameLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            nameLabel.sizing(Sizing.fill(100), Sizing.content());
            col.child(w(nameLabel));
        }

        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        header.gap(2);
        header.verticalAlignment(VerticalAlignment.CENTER);

        if (hasLabel && !stackLabel) {
            var nameLabel = Components.label(Text.literal(label));
            nameLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            nameLabel.sizing(Sizing.expand(), Sizing.content());
            header.child(w(nameLabel));
        }

        header.child(w(valueBox));

        if (unit != null && !unit.isEmpty()) {
            var unitLabel = Components.label(Text.literal(unit));
            unitLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            unitLabel.sizing(Sizing.content(), Sizing.content());
            header.child(w(unitLabel));
        }

        if (stackLabel) {
            header.child(w(Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1))));
        }

        var resetBtn = Components.button(Text.empty(), b -> {
            if (MinecraftClient.getInstance() != null && MinecraftClient.getInstance().getSoundManager() != null) {
                MinecraftClient.getInstance().getSoundManager().play(
                        PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.2f));
            }
            onReset.run();
        });
        size(resetBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleThemedIconButton(resetBtn, GuiIconResources.REFRESH);
        tooltip(resetBtn, Text.translatable("gui.builder.reset_tooltip", resetDisplay + (unit != null && !unit.isEmpty() ? " " + unit : "")));
        header.child(w(resetBtn));
        col.child(header);
    }
    public static FlowLayout buildPow2SliderRow(String label, int minPow, int maxPow, int current, String unit, Consumer<Integer> onChanged) {
        int n = Math.max(1, maxPow - minPow + 1);
        int[] stops = new int[n];
        for (int i = 0; i < n; i++) stops[i] = 1 << (minPow + i);
        return stopsRowCore(label, stops, current, unit, onChanged);
    }

    private static int nearestStopIndex(int[] stops, int value) {
        int idx = 0; long best = Long.MAX_VALUE;
        for (int i = 0; i < stops.length; i++) {
            long d = Math.abs((long) stops[i] - value);
            if (d < best) { best = d; idx = i; }
        }
        return idx;
    }

    private static FlowLayout stopsRowCore(String label, int[] stops, int current, String unit, Consumer<Integer> onChanged) {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(2).padding(Insets.of(0, 0, 4, 0));

        final int[] table = stops;
        final int n = Math.max(1, table.length);
        final int[] idx = { nearestStopIndex(table, current) };
        final boolean[] updating = { false };

        DiscreteSliderComponent slider = new NonScrollableDiscreteSlider(Sizing.expand(), 0, n - 1)
                .setFromDiscreteValue(idx[0]).decimalPlaces(0);
        slider.message(v -> Text.empty());

        var valueBox = Components.textBox(Sizing.fixed(32), String.valueOf(table[idx[0]]));
        ((Component) (Object) valueBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                FocusHandler handler = ((Component) (Object) valueBox).focusHandler();
                if (handler != null) handler.focus(null, Component.FocusSource.KEYBOARD_CYCLE);
                return true;
            }
            return false;
        });

        final IntConsumer setIndex = target -> {
            if (updating[0]) return;
            updating[0] = true;
            idx[0] = Math.max(0, Math.min(n - 1, target));
            slider.setFromDiscreteValue(idx[0]);
            valueBox.setText(String.valueOf(table[idx[0]]));
            onChanged.accept(table[idx[0]]);
            updating[0] = false;
        };

        slider.onChanged().subscribe(v -> {
            if (updating[0]) return;
            updating[0] = true;
            idx[0] = Math.max(0, Math.min(n - 1, (int) Math.round(v)));
            slider.setFromDiscreteValue(idx[0]);
            valueBox.setText(String.valueOf(table[idx[0]]));
            onChanged.accept(table[idx[0]]);
            updating[0] = false;
        });

        valueBox.onChanged().subscribe(s -> {
            if (updating[0]) return;
            try {
                int typed = Integer.parseInt(s.trim());
                updating[0] = true;
                idx[0] = nearestStopIndex(table, typed);
                slider.setFromDiscreteValue(idx[0]);
                onChanged.accept(table[idx[0]]);
                updating[0] = false;
            } catch (NumberFormatException ignored) {
            }
        });

        final int defaultIndex = nearestStopIndex(table, current);
        appendSliderHeader(col, label, w(valueBox), unit, String.valueOf(current), () -> setIndex.accept(defaultIndex));

        // 2행: [-] 슬라이더 [+]
        FlowLayout sliderRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        sliderRow.gap(2);
        sliderRow.verticalAlignment(VerticalAlignment.CENTER);

        sliderRow.child(w(stepBtn("-", () -> setIndex.accept(idx[0] - 1))));
        sliderRow.child(w(slider));
        sliderRow.child(w(stepBtn("+", () -> setIndex.accept(idx[0] + 1))));

        col.child(sliderRow);
        return col;
    }
    private static ButtonComponent stepBtn(String glyph, Runnable onPress) {
        Identifier icon = "+".equals(glyph) ? GuiIconResources.PLUS : GuiIconResources.MINUS;
        var btn = Components.button(Text.empty(), b -> onPress.run());
        size(btn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareIconButton(btn, icon);
        tooltip(btn, Text.literal(glyph));
        return btn;
    }
    public static FlowLayout buildFloatSliderRow(String label, int min, int max, int currentDiscrete, Consumer<Integer> onChanged) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.gap(4).padding(Insets.of(0, 0, 4, 0));
        DiscreteSliderComponent slider = new NonScrollableDiscreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(currentDiscrete).decimalPlaces(0);
        slider.message(v -> Text.literal(label + " " + String.format("%.1f", Double.parseDouble(v) / 10.0)));
        slider.onChanged().subscribe(v -> onChanged.accept((int) Math.round(v)));
        row.child(w(slider));
        return row;
    }

    public static ButtonComponent armChip(String label, boolean armed, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.literal(label), onPress::accept);
        size(btn, Sizing.content(), Sizing.fixed(16));
        btn.renderer(EditorStyle.chip(armed));
        btn.textShadow(false);
        return btn;
    }

    /**
     * One chip per choice with the chosen one lit, for a few choices shown at once (in place of a button that went
     * round them): {@code selected} says which is chosen, {@code onPick} chooses; the row lights the new one itself,
     * so screens that aren't rebuilt on a click can use it.
     */
    public static FlowLayout liveChips(String[] labels, IntSupplier selected, IntConsumer onPick) {
        return liveChips(labels, selected, onPick, true);
    }

    /**
     * {@link #liveChips(String[], java.util.function.IntSupplier, IntConsumer)}; {@code wrap} false: one line as wide
     * as its chips, for a row of other things (a wrapping flow must be given its width: content width throws, and a
     * modal that did that crashed the game when it opened).
     */
    public static FlowLayout liveChips(String[] labels, IntSupplier selected, IntConsumer onPick,
                                       boolean wrap) {
        FlowLayout row = wrap ? Containers.ltrTextFlow(Sizing.fill(100), Sizing.content())
            : Containers.horizontalFlow(Sizing.content(), Sizing.content());
        row.gap(3);
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            row.clearChildren();
            int sel = selected.getAsInt();
            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                row.child(w(armChip(labels[i], i == sel, b -> {
                    onPick.accept(idx);
                    // not while the click is being handled by these very children: next on the client's queue
                    MinecraftClient.getInstance().send(fill[0]);
                })));
            }
        };
        fill[0].run();
        return row;
    }

    /** 옵션 뷰 공용: 라벨 칩 그룹(세부 종류 선택). */
    /** {@link #optionChips(String[], IntConsumer)} with chip {@code selected} shown chosen. */
    public static FlowLayout optionChips(String[] labels, int selected, IntConsumer onPick) {
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            var btn = Components.button(Text.literal(labels[i]), b -> onPick.accept(idx));
            size(btn, Sizing.content(), Sizing.fixed(16));
            btn.renderer(selected < 0 ? EditorStyle.button() : EditorStyle.chip(i == selected));
            btn.textShadow(false);
            row.child(w(btn));
        }
        return row;
    }

    public static FlowLayout optionChips(String[] labels, IntConsumer onPick) {
        return optionChips(labels, -1, onPick);
    }
}