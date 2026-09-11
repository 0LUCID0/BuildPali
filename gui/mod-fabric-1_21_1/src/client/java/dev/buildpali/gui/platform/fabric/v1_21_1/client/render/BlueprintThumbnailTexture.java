package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * The blueprint browser's picture of the picked blueprint: one dynamic texture whose
 * pixels are replaced in place, so the browser can draw it before the server's
 * thumbnail arrives (transparent until then) and show it without a rebuild after.
 * Render thread only.
 */
public final class BlueprintThumbnailTexture {

    public static final Identifier ID = Identifier.of("buildpali", "blueprint_thumbnail");
    private static final int DEFAULT_SIZE = 32;

    private static NativeImageBackedTexture texture;
    private static int size;

    private BlueprintThumbnailTexture() {}

    /** Replaces the picture with {@code abgr} (size*size, row-major). */
    public static void upload(int newSize, int[] abgr) {
        if (newSize <= 0) return;
        ensure(newSize);
        NativeImage image = texture.getImage();
        if (image == null) return;
        for (int y = 0; y < newSize; y++) {
            for (int x = 0; x < newSize; x++) {
                int i = y * newSize + x;
                image.setColor(x, y, abgr != null && i < abgr.length ? abgr[i] : 0);
            }
        }
        texture.upload();
    }

    /** Transparent, e.g. while a newly picked blueprint's picture is on its way. */
    public static void clear() {
        upload(size > 0 ? size : DEFAULT_SIZE, null);
    }

    /** The texture exists (so drawing ID never shows the missing-texture pattern). */
    public static void ensureRegistered() {
        if (texture == null) clear();
    }

    private static void ensure(int newSize) {
        if (texture != null && size == newSize) return;
        texture = new NativeImageBackedTexture(newSize, newSize, true);
        size = newSize;
        MinecraftClient.getInstance().getTextureManager().registerTexture(ID, texture);
    }
}
