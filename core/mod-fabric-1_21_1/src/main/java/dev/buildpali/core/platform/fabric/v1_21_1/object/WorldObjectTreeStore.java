package dev.buildpali.core.platform.fabric.v1_21_1.object;

import dev.buildpali.api.io.SafeFiles;
import dev.buildpali.core.logic.object.ObjectHierarchyTree;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.WorldSavePath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persists each dimension's {@link ObjectHierarchyTree} under the world save folder via {@link SafeFiles}.
 */
public final class WorldObjectTreeStore {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-object-tree");
    private static final Map<String, ObjectHierarchyTree> BY_WORLD = new ConcurrentHashMap<>();
    private static boolean registered;

    private WorldObjectTreeStore() {}

    /** Registers load/unload lifecycle hooks once during mod initialization. */
    public static void register() {
        if (registered) return;
        registered = true;
        ServerWorldEvents.LOAD.register((server, world) -> load(world));
        ServerWorldEvents.UNLOAD.register((server, world) -> save(world));
    }

    /** Returns the hierarchy tree for {@code world}, loading it from disk on first access. */
    public static ObjectHierarchyTree of(ServerWorld world) {
        String key = worldKey(world);
        return BY_WORLD.computeIfAbsent(key, k -> readFromDisk(fileFor(world)));
    }

    /** Saves the current hierarchy tree for {@code world} atomically through {@link SafeFiles}. */
    public static void save(ServerWorld world) {
        ObjectHierarchyTree tree = BY_WORLD.get(worldKey(world));
        if (tree == null) return;
        Path path = fileFor(world);
        try {
            SafeFiles.write(path, tree.toJson());
        } catch (IOException e) {
            LOGGER.warn("Failed to save object hierarchy tree to {}: {}", path, e.getMessage());
        }
    }

    private static void load(ServerWorld world) {
        BY_WORLD.put(worldKey(world), readFromDisk(fileFor(world)));
    }

    private static ObjectHierarchyTree readFromDisk(Path path) {
        if (!Files.isRegularFile(path)) return new ObjectHierarchyTree();
        try {
            return ObjectHierarchyTree.fromJson(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException e) {
            LOGGER.warn("Failed to read object hierarchy tree from {}: {}", path, e.getMessage());
            return new ObjectHierarchyTree();
        }
    }

    private static Path fileFor(ServerWorld world) {
        MinecraftServer server = world.getServer();
        Path root = server.getSavePath(WorldSavePath.ROOT).resolve("buildpali").resolve("object_trees");
        String safeName = world.getRegistryKey().getValue().toString().replace(':', '_').replace('/', '_');
        return root.resolve(safeName + ".json");
    }

    private static String worldKey(ServerWorld world) {
        return world.getServer().getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize()
            + "|" + world.getRegistryKey().getValue();
    }
}
