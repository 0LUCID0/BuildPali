package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import imgui.ImFont;
import imgui.ImFontAtlas;
import imgui.ImFontConfig;
import imgui.ImGui;
import imgui.gl3.ImGuiImplGl3;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Manages the FreeType-baked SUIT (or user custom TTF) {@link ImFontAtlas} at physical pixel resolution
 * with {@link ImGuiFontRanges} pre-baking KS X 1001 Hangul syllables and on-demand dynamic glyph capture.
 */
public final class ImGuiFontManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-imgui-font");
    private static final Identifier SUIT_ID = Identifier.of("buildpali", "font/suit_medium.ttf");
    private static final String CLASSPATH_SUIT = "/assets/buildpali/font/suit_medium.ttf";
    private static final float BASE_FONT_PX = 13.0f;

    private final ImGuiFontRanges ranges = new ImGuiFontRanges();
    private boolean dirty = true;
    private float builtScale = -1.0f;
    private String builtFontName = null;
    private byte[] cachedFontBytes = null;
    private String cachedSourceKey = null;
    private ImFont primaryFont;

    /** Records UI text so any unbaked BMP glyphs trigger an atlas rebuild before the next frame. */
    public void ensureText(CharSequence text) {
        if (ranges.recordText(text)) {
            dirty = true;
        }
    }

    public ImFont primaryFont() {
        return primaryFont;
    }

    /** Marks the atlas dirty so the next {@link #prepareFrame} rebuilds textures. */
    public void invalidate() {
        dirty = true;
    }

    /** Rebuilds the ImFontAtlas before {@code ImGui.newFrame()} when glyphs, scale, or font selection changed. */
    public void prepareFrame(ImGuiImplGl3 gl3, float scale, String customFontName) {
        float clampedScale = Math.max(1.0f, Math.min(4.0f, scale));
        String normalizedFont = customFontName == null ? "" : customFontName.trim();
        boolean scaleChanged = Math.abs(clampedScale - builtScale) > 0.01f;
        boolean fontChanged = !normalizedFont.equals(builtFontName);

        float fontSize = Math.round(BASE_FONT_PX * clampedScale) / clampedScale;
        if (!dirty && !scaleChanged && !fontChanged && primaryFont != null
                && Math.abs(primaryFont.getLegacySize() - fontSize) < 0.01f) {
            return;
        }

        byte[] fontBytes = loadFontBytes(normalizedFont);
        if (fontBytes == null || fontBytes.length == 0) {
            LOGGER.warn("[ImGui] No font bytes available; falling back to ImGui default font");
            builtScale = clampedScale;
            builtFontName = normalizedFont;
            dirty = false;
            return;
        }

        ImFontAtlas atlas = ImGui.getIO().getFonts();
        atlas.clear();
        atlas.setFreeTypeRenderer(true);

        ImFontConfig cfg = new ImFontConfig();
        try {
            cfg.setFontDataOwnedByAtlas(false);
            cfg.setOversampleH(1);
            cfg.setOversampleV(1);
            cfg.setPixelSnapH(true);
            cfg.setRasterizerDensity(clampedScale);
            short[] glyphRanges = ranges.buildRangeArray();
            cfg.setGlyphRanges(glyphRanges);
            primaryFont = atlas.addFontFromMemoryTTF(fontBytes, fontSize, cfg, glyphRanges);
        } finally {
            cfg.destroy();
        }

        atlas.build();
        gl3.destroyFontsTexture();
        gl3.createFontsTexture();

        ImGui.getIO().setFontGlobalScale(1.0f);
        ImGui.getStyle().setFontScaleMain(1.0f);
        ImGui.getStyle().setFontScaleDpi(1.0f);
        builtScale = clampedScale;
        builtFontName = normalizedFont;
        dirty = false;
    }

    private byte[] loadFontBytes(String customFontName) {
        String sourceKey = customFontName.isEmpty() ? "<bundled>" : customFontName;
        if (cachedFontBytes != null && sourceKey.equals(cachedSourceKey)) {
            return cachedFontBytes;
        }

        byte[] loaded = null;
        if (!customFontName.isEmpty()) {
            Path customPath = FabricLoader.getInstance().getConfigDir()
                .resolve("buildpali").resolve("fonts").resolve(customFontName);
            if (Files.isRegularFile(customPath)) {
                try {
                    loaded = Files.readAllBytes(customPath);
                } catch (IOException e) {
                    LOGGER.warn("[ImGui] Failed to read custom font {}: {}", customPath, e.toString());
                }
            }
        }
        if (loaded == null) {
            loaded = readBundledSuit();
        }
        if (loaded != null) {
            cachedFontBytes = loaded;
            cachedSourceKey = sourceKey;
        }
        return loaded;
    }

    private static byte[] readBundledSuit() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.getResourceManager() != null) {
            var res = mc.getResourceManager().getResource(SUIT_ID);
            if (res.isPresent()) {
                try (InputStream in = res.get().getInputStream()) {
                    return in.readAllBytes();
                } catch (IOException e) {
                    LOGGER.warn("[ImGui] Failed loading resource {}: {}", SUIT_ID, e.toString());
                }
            }
        }
        try (InputStream in = ImGuiFontManager.class.getResourceAsStream(CLASSPATH_SUIT)) {
            if (in != null) return in.readAllBytes();
        } catch (IOException e) {
            LOGGER.warn("[ImGui] Failed loading classpath font {}: {}", CLASSPATH_SUIT, e.toString());
        }
        return null;
    }

    public void dispose() {
        cachedFontBytes = null;
        cachedSourceKey = null;
        primaryFont = null;
        dirty = true;
    }
}
