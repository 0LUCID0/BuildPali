package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import imgui.internal.ImGuiContext;
import com.mojang.blaze3d.systems.RenderSystem;
import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.callback.ImStrConsumer;
import imgui.callback.ImStrSupplier;
import imgui.gl3.ImGuiImplGl3;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * Owns the lazy Dear ImGui context and {@link ImGuiImplGl3} renderer, wiring clipboard,
 * dynamic font preparation, display scaling, and GL state save/restore around Minecraft Blaze3D.
 * Never installs {@code ImGuiImplGlfw} callbacks so vanilla GLFW input handlers remain intact.
 */
public final class ImGuiContextManager {

    private static boolean initialized = false;
    private static final class Surface {
        ImGuiContext context;
        ImGuiImplGl3 renderer;
        final ImGuiFontManager fonts = new ImGuiFontManager();
        long lastFrameNanos;
    }

    private static final Surface editor = new Surface();
    private static Surface workspace;
    private static Surface current = editor;


    private ImGuiContextManager() {}

    public static boolean isInitialized() {
        return initialized;
    }

    public static ImGuiFontManager fonts() {
        return current.fonts;
    }

    /** Records visible strings so any unbaked glyphs trigger a font atlas rebuild before the next frame. */
    public static void ensureText(CharSequence text) {
        current.fonts.ensureText(text);
    }

    public static void ensureInitialized() {
        if (initialized && editor.context != null && editor.renderer != null) return;
        initializeSurface(editor);
        ImGuiThemeBridge.attachListener();
        initialized = true;
    }

    private static void initializeSurface(Surface surface) {
        current = surface;
        surface.context = ImGui.createContext();
        ImGui.setCurrentContext(surface.context);
        ImGuiIO io = ImGui.getIO();
        io.setIniFilename(null);
        io.setSetClipboardTextFn(new ImStrConsumer() {
            @Override
            public void accept(String s) {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc != null && mc.keyboard != null) {
                    mc.keyboard.setClipboard(s == null ? "" : s);
                }
            }
        });
        io.setGetClipboardTextFn(new ImStrSupplier() {
            @Override
            public String get() {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc != null && mc.keyboard != null) {
                    String clip = mc.keyboard.getClipboard();
                    return clip == null ? "" : clip;
                }
                return "";
            }
        });
        current.renderer = new ImGuiImplGl3();
        current.renderer.init("#version 150");
        ImGuiThemeBridge.apply(ImGui.getStyle());
        current.lastFrameNanos = System.nanoTime();
    }

    public static void useEditorSurface() {
        ensureInitialized();
        current = editor;
        ImGui.setCurrentContext(editor.context);
    }

    public static void useWorkspaceSurface() {
        if (workspace == null) {
            workspace = new Surface();
            initializeSurface(workspace);
        } else {
            current = workspace;
            ImGui.setCurrentContext(workspace.context);
        }
    }

    public static void closeWorkspaceSurface() {
        if (workspace == null) return;
        useWorkspaceSurface();
        workspace.fonts.dispose();
        workspace.renderer.shutdown();
        ImGui.destroyContext(workspace.context);
        workspace = null;
        useEditorSurface();
    }

    public static void beginFrame(int logicalW, int logicalH, double scaleFactor, String customFont) {
        ensureInitialized();
        float scale = (float) Math.max(1.0, Math.min(4.0, scaleFactor));
        current.fonts.prepareFrame(current.renderer, scale, customFont);

        ImGuiIO io = ImGui.getIO();
        io.setDisplaySize(Math.max(1.0f, logicalW), Math.max(1.0f, logicalH));
        io.setDisplayFramebufferScale(scale, scale);

        long now = System.nanoTime();
        float dt = (now - current.lastFrameNanos) / 1_000_000_000.0f;
        current.lastFrameNanos = now;
        if (dt <= 0.0f || dt > 0.25f) dt = 1.0f / 60.0f;
        io.setDeltaTime(dt);

        ImGuiThemeBridge.syncIfNeeded();
        current.renderer.newFrame();
        ImGui.newFrame();
    }

    public static void endFrameAndRender(DrawContext drawContext) {
        if (!initialized) return;
        if (drawContext != null) {
            drawContext.draw();
        }
        ImGui.render();
        current.renderer.renderDrawData(ImGui.getDrawData());
        restoreMinecraftGlState();
    }

    private static void restoreMinecraftGlState() {
        GL30.glBindVertexArray(0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
        GL20.glUseProgram(0);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableScissor();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void dispose() {
        if (!initialized) return;
        closeWorkspaceSurface();
        ImGuiMinecraftOverlay.dispose();
        current.fonts.dispose();
        if (current.renderer != null) {
            current.renderer.shutdown();
            current.renderer = null;
        }
        ImGui.destroyContext();
        initialized = false;
    }
}
