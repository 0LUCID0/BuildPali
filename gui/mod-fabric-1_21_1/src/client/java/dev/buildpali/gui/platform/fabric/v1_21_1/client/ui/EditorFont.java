package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor.FontStorageAccessor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor.TextRendererAccessor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.Font;
import net.minecraft.client.font.FontStorage;
import net.minecraft.text.Style;
import net.minecraft.util.Identifier;

import java.util.List;

/**
 * Resolves the BuildPali editor's bundled modern UI font ({@code buildpali:editor}) or a user-loaded
 * custom font from {@code config/buildpali/fonts/} when the editor screen is open.
 */
public final class EditorFont {

    public static final Identifier EDITOR_FONT_ID = Identifier.of("buildpali", "editor");
    private static boolean resolvingFallback = false;

    private EditorFont() {}

    /** Returns a scale-matched {@link FontStorage} for bundled SUIT or a user font when active, else {@code null}. */
    public static FontStorage resolveCustomStorage(Identifier requested) {
        if (resolvingFallback || !isEditorFontActive(requested)) return null;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return null;
        EditorState st = EditorState.get();
        String customFont = st != null && st.editorCustomFont != null ? st.editorCustomFont : "";
        double scale = mc.getWindow() != null ? Math.max(EditorGuiScale.MIN_SCALE, mc.getWindow().getScaleFactor()) : 2.0;

        List<Font.FontFilterPair> fallbacks = List.of();
        if (mc.textRenderer != null) {
            resolvingFallback = true;
            try {
                FontStorage base = ((TextRendererAccessor) mc.textRenderer).buildpali$invokeGetFontStorage(EDITOR_FONT_ID);
                if (base != null) {
                    List<Font.FontFilterPair> all = ((FontStorageAccessor) base).buildpali$getAllFonts();
                    if (all != null && all.size() > 1) {
                        fallbacks = all.subList(1, all.size());
                    }
                }
            } finally {
                resolvingFallback = false;
            }
        }
        return UserFontManager.getOrLoadEditorStorage(customFont, (float) scale, fallbacks);
    }

    /** Substitutes {@link #EDITOR_FONT_ID} for vanilla's default font while the editor screen is active. */
    public static Identifier resolveFontId(Identifier requested) {
        return isEditorFontActive(requested) ? EDITOR_FONT_ID : requested;
    }

    private static boolean isEditorFontActive(Identifier requested) {
        if (requested == null || !Style.DEFAULT_FONT_ID.equals(requested)) {
            return false;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || !(mc.currentScreen instanceof BuildPaliOwoMainScreen)) {
            return false;
        }
        EditorState st = EditorState.get();
        return st != null && st.editorModernFont;
    }
}
