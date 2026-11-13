package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Annotations (Axiom's): short notes pinned to blocks, drawn floating in the world while
 * building. Kept per world or server in {@code config/buildpali/annotations.json}; they are
 * the builder's own notes, not something the server stores or shows other players.
 */
public final class AnnotationStore {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-gui");

    /** A note at a block, in a dimension. */
    public record Annotation(String text, int x, int y, int z, String dimension) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Map<String, List<Annotation>> byWorld;
    /** Whether they are drawn. */
    private static boolean visible = true;

    private AnnotationStore() {}

    private static volatile List<Annotation> cachedList = null;

    public static synchronized List<Annotation> list() {
        if (cachedList == null) {
            cachedList = List.copyOf(annotations());
        }
        return cachedList;
    }

    /** Pins {@code text} (at most 64 characters) to {@code pos}; replaces a note already there. */
    public static synchronized boolean add(String text, BlockPos pos) {
        MinecraftClient mc = MinecraftClient.getInstance();
        String t = text == null ? "" : text.trim();
        if (mc.world == null || pos == null || t.isEmpty()) return false;
        if (t.length() > 64) t = t.substring(0, 64);
        String dim = mc.world.getRegistryKey().getValue().toString();
        List<Annotation> list = annotations();
        list.removeIf(a -> a.x() == pos.getX() && a.y() == pos.getY() && a.z() == pos.getZ() && a.dimension().equals(dim));
        list.add(new Annotation(t, pos.getX(), pos.getY(), pos.getZ(), dim));
        cachedList = null;
        write();
        return true;
    }

    public static synchronized boolean remove(Annotation a) {
        boolean removed = annotations().remove(a);
        if (removed) {
            cachedList = null;
            write();
        }
        return removed;
    }

    public static boolean isVisible() {
        return visible;
    }

    public static void setVisible(boolean v) {
        visible = v;
    }

    private static List<Annotation> annotations() {
        if (byWorld == null) byWorld = read();
        return byWorld.computeIfAbsent(worldKey(), k -> new ArrayList<>());
    }

    private static String worldKey() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getServer() != null) return "sp:" + mc.getServer().getSaveProperties().getLevelName();
        if (mc.getCurrentServerEntry() != null) return "mp:" + mc.getCurrentServerEntry().address;
        return "unknown";
    }

    private static Path file() {
        return Path.of("config", "buildpali", "annotations.json");
    }

    private static Map<String, List<Annotation>> read() {
        try {
            if (Files.isRegularFile(file())) {
                try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                    Map<String, List<Annotation>> m = GSON.fromJson(r, new TypeToken<LinkedHashMap<String, ArrayList<Annotation>>>() {}.getType());
                    if (m != null) return m;
                }
            }
        } catch (Exception failure) {
            LOG.warn("Could not read the annotations; starting empty", failure);
        }
        return new LinkedHashMap<>();
    }

    private static void write() {
        try {
            Files.createDirectories(file().getParent());
            try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
                GSON.toJson(byWorld, w);
            }
        } catch (Exception failure) {
            LOG.warn("Could not save the annotations", failure);
        }
    }
}
