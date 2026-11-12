package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.Font;
import net.minecraft.client.font.FontFilterType;
import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.FreeTypeUtil;
import net.minecraft.client.font.TrueTypeFont;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FreeType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Discovers and loads user-provided {@code .ttf}/{@code .otf} fonts from
 * {@code config/buildpali/fonts/} at runtime for both the editor UI and the Text tool.
 */
public final class UserFontManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-fonts");
    public static final Identifier CUSTOM_USER_FONT_ID = Identifier.of("buildpali", "custom_user");
    private static final String BUNDLED_SUIT_RESOURCE = "/assets/buildpali/font/suit_medium.ttf";

    private static String loadedFontName = "";
    private static FontStorage cachedStorage = null;

    private UserFontManager() {}

    /** Returns {@code config/buildpali/fonts}, creating it if missing. */
    public static Path getFontsDir() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("fonts");
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            LOGGER.warn("Could not create fonts directory {}", dir, e);
        }
        return dir;
    }

    /** Opens {@code config/buildpali/fonts} in the OS file explorer. */
    public static void openFontsFolder() {
        Util.getOperatingSystem().open(getFontsDir().toFile());
    }

    /** Lists sorted {@code .ttf}/{@code .otf} filenames in {@code config/buildpali/fonts}. */
    public static List<String> listAvailableFonts() {
        Path dir = getFontsDir();
        if (!Files.isDirectory(dir)) return List.of();
        List<String> out = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(UserFontManager::isSupportedFontFilename)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .forEach(out::add);
        } catch (IOException e) {
            LOGGER.warn("Failed to list user fonts in {}", dir, e);
        }
        return out;
    }

    /** Resolves a safe filename inside {@code config/buildpali/fonts}, or {@code null} if invalid/missing. */
    public static Path resolveFontFile(String fileName) {
        if (fileName == null || fileName.isBlank()) return null;
        if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) return null;
        if (!isSupportedFontFilename(fileName)) return null;
        Path candidate = getFontsDir().resolve(fileName).normalize();
        if (!candidate.startsWith(getFontsDir().normalize()) || !Files.isRegularFile(candidate)) return null;
        return candidate;
    }

    public static boolean isSupportedFontFilename(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".ttf") || lower.endsWith(".otf");
    }

    /** Shortens a font filename for compact UI buttons (strips extension). */
    public static String displayLabel(String fileName) {
        if (fileName == null || fileName.isBlank()) return "SUIT";
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    /** Invalidates and closes the cached custom UI {@link FontStorage}. */
    public static synchronized void invalidateCache() {
        loadedFontName = "";
        if (cachedStorage != null) {
            try {
                cachedStorage.close();
            } catch (Exception ignored) {}
            cachedStorage = null;
        }
    }

    /**
     * Returns a runtime {@link FontStorage} for {@code fileName} (with bundled SUIT fallback),
     * or {@code null} if {@code fileName} is blank or fails to load.
     */
    public static synchronized FontStorage getOrLoadCustomStorage(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            invalidateCache();
            return null;
        }
        if (fileName.equals(loadedFontName) && cachedStorage != null) {
            return cachedStorage;
        }
        Path path = resolveFontFile(fileName);
        if (path == null) {
            invalidateCache();
            return null;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getTextureManager() == null) return null;

        try {
            byte[] primaryBytes = Files.readAllBytes(path);
            TrueTypeFont primary = createTrueTypeFont(primaryBytes, path.getFileName().toString());
            if (primary == null) return null;

            List<Font.FontFilterPair> providers = new ArrayList<>(2);
            providers.add(new Font.FontFilterPair(primary, FontFilterType.FilterMap.NO_FILTER));

            // Fallback to bundled SUIT so missing glyphs (e.g., Hangul in an English-only TTF) still render cleanly.
            TrueTypeFont fallback = loadBundledSuitTrueType();
            if (fallback != null) {
                providers.add(new Font.FontFilterPair(fallback, FontFilterType.FilterMap.NO_FILTER));
            }

            invalidateCache();
            FontStorage storage = new FontStorage(mc.getTextureManager(), CUSTOM_USER_FONT_ID);
            storage.setFonts(providers, Set.of());
            cachedStorage = storage;
            loadedFontName = fileName;
            return cachedStorage;
        } catch (Exception e) {
            LOGGER.warn("Failed to load user font {}", path, e);
            return null;
        }
    }

    private static TrueTypeFont loadBundledSuitTrueType() {
        try (InputStream in = UserFontManager.class.getResourceAsStream(BUNDLED_SUIT_RESOURCE)) {
            if (in == null) return null;
            return createTrueTypeFont(in.readAllBytes(), "suit_medium.ttf");
        } catch (IOException e) {
            return null;
        }
    }

    private static TrueTypeFont createTrueTypeFont(byte[] bytes, String debugName) {
        if (bytes == null || bytes.length == 0) return null;
        ByteBuffer buf = null;
        try {
            buf = MemoryUtil.memAlloc(bytes.length);
            buf.put(bytes);
            buf.flip();
            FT_Face face;
            synchronized (FreeTypeUtil.LOCK) {
                long lib = FreeTypeUtil.initialize();
                PointerBuffer ptr = MemoryUtil.memAllocPointer(1);
                try {
                    int err = FreeType.FT_New_Memory_Face(lib, buf, 0L, ptr);
                    if (FreeTypeUtil.checkError(err, "Loading user font " + debugName)) {
                        MemoryUtil.memFree(buf);
                        return null;
                    }
                    face = FT_Face.create(ptr.get(0));
                } finally {
                    MemoryUtil.memFree(ptr);
                }
            }
            return new TrueTypeFont(buf, face, 10.0f, 4.0f, 0.0f, 0.5f, "");
        } catch (Throwable t) {
            if (buf != null) MemoryUtil.memFree(buf);
            LOGGER.warn("FreeType failed for font {}", debugName, t);
            return null;
        }
    }
}
