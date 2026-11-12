package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.FontStorage;
import net.minecraft.text.Style;
import net.minecraft.util.Identifier;

/**
 * Resolves the BuildPali editor's bundled modern UI font ({@code buildpali:editor}) or a user-loaded
 * custom font from {@code config/buildpali/fonts/} when the editor screen is open.
 */
public final class EditorFont {

    public static final Identifier EDITOR_FONT_ID = Identifier.of("buildpali", "editor");

    private EditorFont() {}

    /** Returns a runtime custom {@link FontStorage} when a user font is selected and active, else {@code null}. */
    public static FontStorage resolveCustomStorage(Identifier requested) {
        if (!isEditorFontActive(requested)) return null;
        EditorState st = EditorState.get();
        if (st == null || st.editorCustomFont == null || st.editorCustomFont.isBlank()) {
            return null;
        }
        return UserFontManager.getOrLoadCustomStorage(st.editorCustomFont);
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
