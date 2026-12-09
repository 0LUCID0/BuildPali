package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import org.joml.Matrix4f;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;

/**
 * Editor harness helpers: screen-ID-based UI control, screenshots, matrices, and chat capture.
 */
public final class HarnessUi {

    private HarnessUi() {}

    /** Game messages the client got, oldest first. */
    public static final List<String> CHAT = Collections.synchronizedList(new ArrayList<>());
    /** Action-bar messages the client got, oldest first. */
    public static final List<String> OVERLAY = Collections.synchronizedList(new ArrayList<>());
    /** A clickable or hoverable part of a game message: what it says, "run_command:/bp help selection", and its hover text. */
    public record ChatLink(String text, String click, String hover) {}
    /** Each game message's links, at the same index as {@link #CHAT} (added under its lock). */
    public static final List<List<ChatLink>> CHAT_LINKS = Collections.synchronizedList(new ArrayList<>());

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

    public static int chatMark = 0;

    public static boolean chatSince(int mark, String text) {
        return chatIndex(mark, text) >= 0;
    }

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

    /** Active editor UI surface if open, else null. */
    public static EditorUiSurface editor() {
        return MC.currentScreen instanceof EditorUiSurface surface ? surface : null;
    }

    /** Opens a tool, section, right panel, popup, modal, or window by screen ID or alias. */
    public static boolean openScreen(String screenId) {
        EditorUiSurface surface = editor();
        return surface != null && surface.openScreen(screenId);
    }

    /** Closes an open popup, modal, or window by screen ID. */
    public static boolean closeOverlay(String screenId) {
        EditorUiSurface surface = editor();
        return surface != null && surface.closeOverlay(screenId);
    }

    /** Whether the given screen/tool/panel/overlay ID is currently active or open. */
    public static boolean isScreenOpen(String screenId) {
        EditorUiSurface surface = editor();
        return surface != null && surface.isScreenOpen(screenId);
    }

    /** Triggers an editor action or widget control by ID. */
    public static boolean invokeAction(String actionId) {
        EditorUiSurface surface = editor();
        return surface != null && surface.invokeAction(actionId);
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
