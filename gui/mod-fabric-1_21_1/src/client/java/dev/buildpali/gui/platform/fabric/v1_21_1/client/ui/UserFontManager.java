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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static int loadedQuarterScale = -1;
    private static FontStorage cachedStorage = null;
    private static final List<TrueTypeFont> ownedFonts = new ArrayList<>();
    /** Face address of each font this manager opened, to drop it from {@link EditorFontHinting} on close. */
    private static final Map<TrueTypeFont, Long> faceOf = new IdentityHashMap<>();

    private UserFontManager() {}

    private static void forgetFace(TrueTypeFont font) {
        Long address = faceOf.remove(font);
        if (address != null) EditorFontHinting.remove(address);
    }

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

    /** Invalidates and closes the cached custom UI {@link FontStorage} and owned TTF providers (leaving shared fallbacks untouched). */
    public static synchronized void invalidateCache() {
        loadedFontName = "";
        loadedQuarterScale = -1;
        for (TrueTypeFont owned : ownedFonts) {
            forgetFace(owned);
            try {
                owned.close();
            } catch (Exception ignored) {}
        }
        ownedFonts.clear();
        if (cachedStorage != null) {
            try {
                cachedStorage.setFonts(List.of(), Set.of());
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
        MinecraftClient mc = MinecraftClient.getInstance();
        float scale = mc != null && mc.getWindow() != null ? (float) Math.max(EditorGuiScale.MIN_SCALE, mc.getWindow().getScaleFactor()) : 2.0f;
        return getOrLoadEditorStorage(fileName, scale, List.of());
    }

    /** Integer-scale overload delegating to {@link #getOrLoadEditorStorage(String, float, List)}. */
    public static synchronized FontStorage getOrLoadEditorStorage(String fileName, int guiScale,
                                                                  List<Font.FontFilterPair> fallbackProviders) {
        return getOrLoadEditorStorage(fileName, (float) guiScale, fallbackProviders);
    }

    /**
     * Returns a crisp runtime {@link FontStorage} matched to {@code guiScale} (quantized in {@code 0.05x} steps
     * within {@code [0.5, 4.0]}, with oversample floored at {@code 1.0} so sub-1x scales stay readable)
     * for either the bundled SUIT font (when {@code fileName} is blank) or a user TTF/OTF with bundled SUIT + vanilla fallbacks.
     */
    public static synchronized FontStorage getOrLoadEditorStorage(String fileName, float guiScale,
                                                                  List<Font.FontFilterPair> fallbackProviders) {
        String key = fileName == null ? "" : fileName.trim();
        int scaleStep = Math.max(10, Math.min(80, Math.round(guiScale * 20.0f)));
        if (key.equals(loadedFontName) && scaleStep == loadedQuarterScale && cachedStorage != null) {
            return cachedStorage;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getTextureManager() == null) return null;

        List<TrueTypeFont> created = new ArrayList<>(2);
        try {
            List<Font.FontFilterPair> providers = new ArrayList<>(4);
            float oversample = Math.max(1.0f, scaleStep / 20.0f);

            if (!key.isEmpty()) {
                Path path = resolveFontFile(key);
                if (path == null) {
                    invalidateCache();
                    return null;
                }
                TrueTypeFont primary = createTrueTypeFont(Files.readAllBytes(path), path.getFileName().toString(), oversample);
                if (primary == null) return null;
                created.add(primary);
                providers.add(new Font.FontFilterPair(primary, FontFilterType.FilterMap.NO_FILTER));
            }

            TrueTypeFont suit = loadBundledSuitTrueType(oversample);
            if (suit != null) {
                created.add(suit);
                providers.add(new Font.FontFilterPair(suit, FontFilterType.FilterMap.NO_FILTER));
            }
            if (providers.isEmpty()) {
                return null;
            }
            if (fallbackProviders != null) {
                providers.addAll(fallbackProviders);
            }

            invalidateCache();
            ownedFonts.addAll(created);
            FontStorage storage = new FontStorage(mc.getTextureManager(), CUSTOM_USER_FONT_ID);
            storage.setFonts(providers, Set.of());
            cachedStorage = storage;
            loadedFontName = key;
            loadedQuarterScale = scaleStep;
            return cachedStorage;
        } catch (Exception e) {
            for (TrueTypeFont f : created) {
                forgetFace(f);
                try {
                    f.close();
                } catch (Exception ignored) {}
            }
            LOGGER.warn("Failed to load editor font '{}' at scale {}", key, scaleStep / 20.0f, e);
            return null;
        }
    }

    private static TrueTypeFont loadBundledSuitTrueType(float oversample) {
        try (InputStream in = UserFontManager.class.getResourceAsStream(BUNDLED_SUIT_RESOURCE)) {
            if (in == null) return null;
            return createTrueTypeFont(in.readAllBytes(), "suit_medium.ttf", oversample);
        } catch (IOException e) {
            return null;
        }
    }

    private static TrueTypeFont createTrueTypeFont(byte[] bytes, String debugName, float oversample) {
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
            // registered before the constructor: it already sizes the face, and glyphs load right after
            long address = face.address();
            EditorFontHinting.add(address);
            TrueTypeFont font;
            try {
                font = new TrueTypeFont(buf, face, 10.0f, oversample, 0.0f, 0.0f, "");
            } catch (Throwable t) {
                EditorFontHinting.remove(address);
                throw t;
            }
            synchronized (UserFontManager.class) {
                faceOf.put(font, address);
            }
            return font;
        } catch (Throwable t) {
            if (buf != null) MemoryUtil.memFree(buf);
            LOGGER.warn("FreeType failed for font {}", debugName, t);
            return null;
        }
    }
}
