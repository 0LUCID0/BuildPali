package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.function.IntConsumer;

/**
 * The colour picker's eyedropper: armed by its button, the next left click anywhere on the editor screen takes the
 * colour of that screen pixel instead of clicking. Any other button or Esc cancels.
 */
public final class ScreenColorPick {

    private static IntConsumer target;
    private static Object owner;

    private ScreenColorPick() {}

    /** Arms the pick for {@code owner}; the colour goes to {@code onPicked}. Pressing it again for the same owner disarms. */
    public static void toggle(Object owner, IntConsumer onPicked) {
        if (ScreenColorPick.owner == owner) {
            cancel();
            return;
        }
        ScreenColorPick.owner = owner;
        target = onPicked;
    }

    public static boolean armedBy(Object who) {
        return owner != null && owner == who;
    }

    public static boolean armed() {
        return target != null;
    }

    /** Disarms; true when it was armed (so Esc is used up). */
    public static boolean cancel() {
        boolean was = target != null;
        target = null;
        owner = null;
        return was;
    }

    /** A click while armed: a left click picks the pixel under the cursor, any other cancels. True when used up. */
    public static boolean handleClick(double mouseX, double mouseY, int button) {
        if (target == null) return false;
        IntConsumer to = target;
        cancel();
        if (button != 0) return true;
        Integer argb = readPixel(mouseX, mouseY);
        if (argb != null) to.accept(argb);
        return true;
    }

    /** The colour of the main framebuffer at the GUI point (x, y), as the last frame drew it. */
    private static Integer readPixel(double x, double y) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return null;
        Framebuffer fb = mc.getFramebuffer();
        double s = mc.getWindow().getScaleFactor();
        int px = (int) Math.floor(x * s);
        int py = fb.textureHeight - 1 - (int) Math.floor(y * s);
        if (px < 0 || py < 0 || px >= fb.textureWidth || py >= fb.textureHeight) return null;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer rgba = stack.malloc(4);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fb.fbo);
            GL11.glReadPixels(px, py, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgba);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
            int r = rgba.get(0) & 0xFF, g = rgba.get(1) & 0xFF, b = rgba.get(2) & 0xFF;
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
    }
}
