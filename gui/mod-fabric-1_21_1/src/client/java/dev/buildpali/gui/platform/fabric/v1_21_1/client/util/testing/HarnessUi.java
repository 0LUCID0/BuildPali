package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import io.wispforest.owo.ui.core.ParentComponent;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.gui.tooltip.OrderedTextTooltipComponent;
import net.minecraft.text.OrderedText;
import org.joml.Matrix4f;

/** Editor harness helpers. Finding and reading the editor's owo UI: buttons, what is under a point, screenshots and pixels, chat. */
public final class HarnessUi {

    private HarnessUi() {}

    /** Game messages the client got, oldest first. */
    public static final List<String> CHAT = Collections.synchronizedList(new ArrayList<>());
    /** Action-bar messages the client got, oldest first. */
    public static final List<String> OVERLAY = Collections.synchronizedList(new ArrayList<>());
    /** A clickable or hoverable part of a game message: what it says, "run_command:/bp help sel", and its hover text. */
    public record ChatLink(String text, String click, String hover) {}
    /** Each game message's links, at the same index as {@link #CHAT} (added under its lock). */
    public static final List<List<ChatLink>> CHAT_LINKS = Collections.synchronizedList(new ArrayList<>());

    /** The parts of a message that do something on click or hover. */
    public static List<ChatLink> linksOf(Text message) {
        List<ChatLink> links = new ArrayList<>();
        message.visit((style, str) -> {
            var click = style.getClickEvent();
            var hover = style.getHoverEvent();
            Text hoverText = hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_TEXT);
            if (click != null || hoverText != null) {
                links.add(new ChatLink(str, click == null ? "" : click.getAction().name().toLowerCase(Locale.ROOT) + ":" + click.getValue(),
                    hoverText == null ? "" : hoverText.getString()));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return links;
    }
    /** cmd.refusals_and_sys_answers: how many messages there were when it started. */
    public static int chatMark = 0;

    /** Whether a game message after the first {@code mark} contains {@code text}. */
    public static boolean chatSince(int mark, String text) {
        return chatIndex(mark, text) >= 0;
    }

    /** The first game message after the first {@code mark} that contains {@code text}; -1 for none. */
    public static int chatIndex(int mark, String text) {
        synchronized (CHAT) {
            for (int i = mark; i < CHAT.size(); i++) {
                if (CHAT.get(i).contains(text)) return i;
            }
        }
        return -1;
    }

    /** Projection and view matrices of the last world frame, and how many frames have been drawn. */
    public static final Matrix4f worldProj = new Matrix4f(), worldView = new Matrix4f();
    public static int worldFrames = 0, rayFramesAt = 0;

    public static ButtonComponent findButton(String label) {
        try {
            var f = BaseOwoScreen.class.getDeclaredField("uiAdapter");
            f.setAccessible(true);
            var adapter = (OwoUIAdapter<?>) f.get(MC.currentScreen);
            ArrayDeque<Component> todo = new ArrayDeque<>();
            todo.add(adapter.rootComponent);
            while (!todo.isEmpty()) {
                var c = todo.poll();
                if (c instanceof ButtonComponent b
                        && (label.equals(b.getMessage().getString())
                            || label.equals(((Component) (Object) b).id())
                            || tooltipTextOf((Component) (Object) b).contains(label))) return b;
                if (c instanceof ParentComponent pc) todo.addAll(pc.children());
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** Joined plain text of any tooltip components attached to {@code c}. */
    public static String tooltipTextOf(Component c) {
        if (c == null || c.tooltip() == null || c.tooltip().isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        try {
            var textField = OrderedTextTooltipComponent.class.getDeclaredField("text");
            textField.setAccessible(true);
            for (var tc : c.tooltip()) {
                if (tc instanceof OrderedTextTooltipComponent ot) {
                    var ordered = (OrderedText) textField.get(ot);
                    if (ordered != null) {
                        if (!sb.isEmpty()) sb.append('\n');
                        ordered.accept((idx, style, cp) -> {
                            sb.appendCodePoint(cp);
                            return true;
                        });
                    }
                }
            }
        } catch (Throwable ignored) {}
        return sb.toString();
    }

    /** The open screen's owo root, or null. */
    public static ParentComponent uiRoot() {
        try {
            var f = BaseOwoScreen.class.getDeclaredField("uiAdapter");
            f.setAccessible(true);
            return ((OwoUIAdapter<?>) f.get(MC.currentScreen)).rootComponent;
        } catch (Throwable t) {
            return null;
        }
    }

    /** The first component of {@code type} with id {@code id} on the open screen, or null. */
    public static <T extends Component> T findById(Class<T> type, String id) {
        var root = uiRoot();
        return root == null ? null : root.childById(type, id);
    }

    /** The first button with id {@code id} on the open screen, or null. */
    public static ButtonComponent findButtonById(String id) {
        return findById(Component.class, id) instanceof ButtonComponent b ? b : null;
    }

    /** Saves the current frame to {@code name} in the run directory. */
    public static void screenshot(String name) {
        try {
            NativeImage img = ScreenshotRecorder.takeScreenshot(MC.getFramebuffer());
            File shot = new File(name);
            File parent = shot.getParentFile();
            if (parent != null) parent.mkdirs();
            img.writeTo(shot);
            img.close();
            LOGGER.info("[EditorTest] screenshot: {}", shot.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] screenshot failed: {}", t.toString());
        }
    }
}

