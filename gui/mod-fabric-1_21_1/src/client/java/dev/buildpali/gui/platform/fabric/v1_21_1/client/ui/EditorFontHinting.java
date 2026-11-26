package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which FreeType faces load their glyphs with light hinting: the ones {@link UserFontManager} opens for the editor.
 *
 * <p>Vanilla's normal hinting fits each glyph to the pixel grid on both axes, which at {@code 13 px} widens SUIT's
 * {@code e} from 7.16 to 8 pixels and leaves visible gaps (after {@code K}). Light hinting snaps only vertically and
 * rounds advances to the nearest whole pixel, so spacing stays within half a pixel of the design and every advance is
 * a whole number of screen pixels, which {@link GlyphPixelSnap} needs. Faces of other fonts keep vanilla's flags.</p>
 */
public final class EditorFontHinting {

    /** The render-target bits of FreeType load flags ({@code FT_LOAD_TARGET_*}, which LWJGL does not define). */
    static final int FT_LOAD_TARGET_MASK = 0xF << 16;
    /** {@code FT_LOAD_TARGET_(FT_RENDER_MODE_LIGHT)}. */
    static final int FT_LOAD_TARGET_LIGHT = 1 << 16;

    /** Native addresses of the faces; glyphs load on font loading threads as well as the render thread. */
    private static final Set<Long> lightFaces = ConcurrentHashMap.newKeySet();

    private EditorFontHinting() {}

    static void add(long faceAddress) {
        lightFaces.add(faceAddress);
    }

    static void remove(long faceAddress) {
        lightFaces.remove(faceAddress);
    }

    /** FreeType load flags for a glyph of {@code faceAddress}. */
    public static int loadFlags(long faceAddress, int flags) {
        return lightFaces.contains(faceAddress) ? lightFlags(flags) : flags;
    }

    /** {@code flags} with the render target swapped for light hinting; the other bits stay. */
    static int lightFlags(int flags) {
        return (flags & ~FT_LOAD_TARGET_MASK) | FT_LOAD_TARGET_LIGHT;
    }
}
