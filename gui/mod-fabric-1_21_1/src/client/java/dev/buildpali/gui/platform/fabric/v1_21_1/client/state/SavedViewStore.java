package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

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
 * Saved views (Axiom's Views): named camera spots — where the eye was and where it looked —
 * kept per world or server in {@code config/buildpali/views.json}. Going to one moves the
 * free editor camera when it is on, otherwise the player (a teleport the server runs as the
 * player's /tp, so its permission applies).
 */
public final class SavedViewStore {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-gui");

    /** A camera spot: the eye's position, where it looked, in which dimension. */
    public record View(String name, double x, double y, double z, float yaw, float pitch, String dimension) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Map<String, List<View>> byWorld;

    private SavedViewStore() {}

    public static synchronized List<View> list() {
        return Collections.unmodifiableList(new ArrayList<>(views()));
    }

    /** Saves the current camera (the free camera's when it is on) under {@code name}, replacing one of that name. */
    public static synchronized boolean save(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        String n = name == null ? "" : name.trim();
        if (mc.player == null || mc.world == null || n.isEmpty() || n.length() > 48) return false;
        Vec3d eye;
        float yaw, pitch;
        if (EditorCameraManager.isActive()) {
            eye = EditorCameraManager.getInterpolatedPos(1f);
            yaw = EditorCameraManager.getYaw(1f);
            pitch = EditorCameraManager.getPitch(1f);
        } else {
            eye = mc.player.getEyePos();
            yaw = mc.player.getYaw();
            pitch = mc.player.getPitch();
        }
        List<View> list = views();
        list.removeIf(v -> v.name().equals(n));
        list.add(new View(n, eye.x, eye.y, eye.z, yaw, pitch, mc.world.getRegistryKey().getValue().toString()));
        write();
        return true;
    }

    /** Goes to the view named {@code name}; false if there is none here, or it is in another dimension. */
    public static synchronized boolean go(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return false;
        View v = views().stream().filter(x -> x.name().equals(name)).findFirst().orElse(null);
        if (v == null || !mc.world.getRegistryKey().getValue().toString().equals(v.dimension())) return false;
        if (EditorCameraManager.isActive()) {
            EditorCameraManager.setView(new Vec3d(v.x(), v.y(), v.z()), v.yaw(), v.pitch());
        } else {
            // the view is where the eye was; the player stands below it
            GuiEditorPackets.teleport(v.x(), v.y() - mc.player.getStandingEyeHeight(), v.z(), v.yaw(), v.pitch());
        }
        return true;
    }

    public static synchronized boolean delete(String name) {
        boolean removed = views().removeIf(v -> v.name().equals(name));
        if (removed) write();
        return removed;
    }

    /** This world's (or server's) views, loading the file the first time. */
    private static List<View> views() {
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
        return Path.of("config", "buildpali", "views.json");
    }

    private static Map<String, List<View>> read() {
        try {
            if (Files.isRegularFile(file())) {
                try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                    Map<String, List<View>> m = GSON.fromJson(r, new TypeToken<LinkedHashMap<String, ArrayList<View>>>() {}.getType());
                    if (m != null) return m;
                }
            }
        } catch (Exception failure) {
            LOG.warn("Could not read the saved views; starting empty", failure);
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
            LOG.warn("Could not save the saved views", failure);
        }
    }
}
