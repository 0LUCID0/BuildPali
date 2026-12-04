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

    /** A camera spot: eye position, orientation, dimension, optional visibility layers, and pinned state. */
    public record View(
        String name,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        String dimension,
        Boolean showSelection,
        Boolean showGhost,
        Boolean showNotes,
        Boolean pinned,
        Boolean showSymmetry,
        Integer sliceHeight
    ) {
        public View(String name, double x, double y, double z, float yaw, float pitch, String dimension) {
            this(name, x, y, z, yaw, pitch, dimension, null, null, null, null, null, null);
        }

        public View(String name, double x, double y, double z, float yaw, float pitch, String dimension,
                    Boolean showSelection, Boolean showGhost, Boolean showNotes, Boolean pinned) {
            this(name, x, y, z, yaw, pitch, dimension, showSelection, showGhost, showNotes, pinned, null, null);
        }

        public boolean isPinned() {
            return Boolean.TRUE.equals(pinned);
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Map<String, List<View>> byWorld;

    private SavedViewStore() {}

    public static synchronized List<View> list() {
        return Collections.unmodifiableList(new ArrayList<>(views()));
    }

    /** Saves the current camera and visibility layers under {@code name}, replacing in-place and preserving pin state. */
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
        EditorState st = EditorState.get();
        Boolean showSel = st != null ? st.showSelectionHud : null;
        Boolean showGhost = st != null ? st.ghostPreview : null;
        Boolean showNotes = AnnotationStore.isVisible();
        Boolean showSymmetry = st != null ? st.showSymmetryPlanes : null;
        Integer sliceHeight = st != null ? st.viewSliceHeight : null;
        String dim = mc.world.getRegistryKey().getValue().toString();

        List<View> list = views();
        int existingIdx = -1;
        Boolean wasPinned = null;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).name().equals(n)) {
                existingIdx = i;
                wasPinned = list.get(i).pinned();
                break;
            }
        }
        View next = new View(n, eye.x, eye.y, eye.z, yaw, pitch, dim,
            showSel, showGhost, showNotes, wasPinned, showSymmetry, sliceHeight);
        if (existingIdx >= 0) {
            list.set(existingIdx, next);
        } else {
            list.add(next);
        }
        write();
        return true;
    }

    /** Goes to the view named {@code name} and applies stored visibility layers; false if missing or wrong dimension. */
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
        EditorState st = EditorState.get();
        if (st != null) {
            if (v.showSelection() != null) st.showSelectionHud = v.showSelection();
            if (v.showGhost() != null) st.ghostPreview = v.showGhost();
            if (v.showSymmetry() != null) st.showSymmetryPlanes = v.showSymmetry();
            st.viewSliceHeight = v.sliceHeight();
        }
        if (v.showNotes() != null) {
            AnnotationStore.setVisible(v.showNotes());
        }
        return true;
    }

    public static synchronized boolean rename(String oldName, String newName) {
        String n = newName == null ? "" : newName.trim();
        if (oldName == null || n.isEmpty() || n.length() > 48 || oldName.equals(n)) return false;
        List<View> list = views();
        for (View v : list) {
            if (v.name().equals(n)) return false;
        }
        for (int i = 0; i < list.size(); i++) {
            View v = list.get(i);
            if (v.name().equals(oldName)) {
                list.set(i, new View(n, v.x(), v.y(), v.z(), v.yaw(), v.pitch(), v.dimension(),
                    v.showSelection(), v.showGhost(), v.showNotes(), v.pinned(), v.showSymmetry(), v.sliceHeight()));
                write();
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean togglePinned(String name) {
        if (name == null) return false;
        List<View> list = views();
        for (int i = 0; i < list.size(); i++) {
            View v = list.get(i);
            if (v.name().equals(name)) {
                list.set(i, new View(v.name(), v.x(), v.y(), v.z(), v.yaw(), v.pitch(), v.dimension(),
                    v.showSelection(), v.showGhost(), v.showNotes(), !v.isPinned(), v.showSymmetry(), v.sliceHeight()));
                write();
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean updateLayers(String name, Boolean showSel, Boolean showGhost, Boolean showNotes) {
        if (name == null) return false;
        View existing = views().stream().filter(x -> x.name().equals(name)).findFirst().orElse(null);
        return updateLayers(name, showSel, showGhost, showNotes,
            existing != null ? existing.showSymmetry() : null,
            existing != null ? existing.sliceHeight() : null);
    }

    public static synchronized boolean updateLayers(String name, Boolean showSel, Boolean showGhost, Boolean showNotes,
                                                    Boolean showSymmetry, Integer sliceHeight) {
        if (name == null) return false;
        List<View> list = views();
        for (int i = 0; i < list.size(); i++) {
            View v = list.get(i);
            if (v.name().equals(name)) {
                list.set(i, new View(v.name(), v.x(), v.y(), v.z(), v.yaw(), v.pitch(), v.dimension(),
                    showSel, showGhost, showNotes, v.pinned(), showSymmetry, sliceHeight));
                write();
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean reorder(String fromName, String toName) {
        boolean moved = reorderList(views(), fromName, toName);
        if (moved) write();
        return moved;
    }

    static boolean reorderList(List<View> list, String fromName, String toName) {
        if (list == null || fromName == null || toName == null || fromName.equals(toName)) return false;
        int fromIdx = -1;
        int toIdx = -1;
        for (int i = 0; i < list.size(); i++) {
            String nm = list.get(i).name();
            if (fromIdx < 0 && fromName.equals(nm)) fromIdx = i;
            if (toIdx < 0 && toName.equals(nm)) toIdx = i;
        }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return false;
        View moved = list.remove(fromIdx);
        list.add(toIdx, moved);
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
