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

/** Editor harness helpers. Finding and reading the editor's owo UI: buttons, what is under a point, screenshots and pixels, chat. */
final class HarnessUi {

    private HarnessUi() {}

    /** Game messages the client got, oldest first. */
    static final List<String> CHAT = java.util.Collections.synchronizedList(new ArrayList<>());
    /** Action-bar messages the client got, oldest first. */
    static final List<String> OVERLAY = java.util.Collections.synchronizedList(new ArrayList<>());
    /** A clickable or hoverable part of a game message: what it says, "run_command:/bp help sel", and its hover text. */
    record ChatLink(String text, String click, String hover) {}
    /** Each game message's links, at the same index as {@link #CHAT} (added under its lock). */
    static final List<List<ChatLink>> CHAT_LINKS = java.util.Collections.synchronizedList(new ArrayList<>());

    /** The parts of a message that do something on click or hover. */
    static List<ChatLink> linksOf(Text message) {
        List<ChatLink> links = new ArrayList<>();
        message.visit((style, str) -> {
            var click = style.getClickEvent();
            var hover = style.getHoverEvent();
            Text hoverText = hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_TEXT);
            if (click != null || hoverText != null) {
                links.add(new ChatLink(str, click == null ? "" : click.getAction().name().toLowerCase(java.util.Locale.ROOT) + ":" + click.getValue(),
                    hoverText == null ? "" : hoverText.getString()));
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return links;
    }
    /** cmd.refusals_and_sys_answers: how many messages there were when it started. */
    static int chatMark = 0;

    /** Whether a game message after the first {@code mark} contains {@code text}. */
    static boolean chatSince(int mark, String text) {
        return chatIndex(mark, text) >= 0;
    }

    /** The first game message after the first {@code mark} that contains {@code text}; -1 for none. */
    static int chatIndex(int mark, String text) {
        synchronized (CHAT) {
            for (int i = mark; i < CHAT.size(); i++) {
                if (CHAT.get(i).contains(text)) return i;
            }
        }
        return -1;
    }

    /** Projection and view matrices of the last world frame, and how many frames have been drawn. */
    static final org.joml.Matrix4f worldProj = new org.joml.Matrix4f(), worldView = new org.joml.Matrix4f();
    static int worldFrames = 0, rayFramesAt = 0;

    static io.wispforest.owo.ui.component.ButtonComponent findButton(String label) {
        try {
            var f = io.wispforest.owo.ui.base.BaseOwoScreen.class.getDeclaredField("uiAdapter");
            f.setAccessible(true);
            var adapter = (io.wispforest.owo.ui.core.OwoUIAdapter<?>) f.get(MC.currentScreen);
            java.util.ArrayDeque<io.wispforest.owo.ui.core.Component> todo = new java.util.ArrayDeque<>();
            todo.add(adapter.rootComponent);
            while (!todo.isEmpty()) {
                var c = todo.poll();
                if (c instanceof io.wispforest.owo.ui.component.ButtonComponent b
                        && (label.equals(b.getMessage().getString())
                            || label.equals(((io.wispforest.owo.ui.core.Component) (Object) b).id())
                            || tooltipTextOf((io.wispforest.owo.ui.core.Component) (Object) b).contains(label))) return b;
                if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) todo.addAll(pc.children());
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** Joined plain text of any tooltip components attached to {@code c}. */
    static String tooltipTextOf(io.wispforest.owo.ui.core.Component c) {
        if (c == null || c.tooltip() == null || c.tooltip().isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        try {
            var textField = net.minecraft.client.gui.tooltip.OrderedTextTooltipComponent.class.getDeclaredField("text");
            textField.setAccessible(true);
            for (var tc : c.tooltip()) {
                if (tc instanceof net.minecraft.client.gui.tooltip.OrderedTextTooltipComponent ot) {
                    var ordered = (net.minecraft.text.OrderedText) textField.get(ot);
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
    static io.wispforest.owo.ui.core.ParentComponent uiRoot() {
        try {
            var f = io.wispforest.owo.ui.base.BaseOwoScreen.class.getDeclaredField("uiAdapter");
            f.setAccessible(true);
            return ((io.wispforest.owo.ui.core.OwoUIAdapter<?>) f.get(MC.currentScreen)).rootComponent;
        } catch (Throwable t) {
            return null;
        }
    }

    /** The first component of {@code type} with id {@code id} on the open screen, or null. */
    static <T extends io.wispforest.owo.ui.core.Component> T findById(Class<T> type, String id) {
        var root = uiRoot();
        return root == null ? null : root.childById(type, id);
    }

    /** The first button with id {@code id} on the open screen, or null. */
    static io.wispforest.owo.ui.component.ButtonComponent findButtonById(String id) {
        return findById(io.wispforest.owo.ui.core.Component.class, id) instanceof io.wispforest.owo.ui.component.ButtonComponent b ? b : null;
    }

    /** Saves the current frame to {@code name} in the run directory. */
    static void screenshot(String name) {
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
