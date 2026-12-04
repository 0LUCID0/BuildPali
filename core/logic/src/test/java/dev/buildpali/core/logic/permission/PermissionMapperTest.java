package dev.buildpali.core.logic.permission;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Vector3f;
import java.util.UUID;


import dev.buildpali.api.identity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that permissions.csv maps command paths to permission nodes, a missing file maps nothing, and checks use the node.
 */
public class PermissionMapperTest {

    private Path tempDir;

    @AfterEach
    public void cleanup() throws IOException {
        if (tempDir != null && Files.exists(tempDir)) {
            Files.walk(tempDir)
                    .sorted((a, b) -> b.compareTo(a))
                    .forEach(p -> p.toFile().delete());
        }
    }

    @Test
    public void loadFrom_missingFile_returnsEmpty() {
        try {
            tempDir = Files.createTempDirectory("permtest");
            PermissionMapper pm = PermissionMapper.loadFrom(tempDir);
            assertNotNull(pm);
            assertTrue(pm.asMap().isEmpty());
            assertEquals(Optional.empty(), pm.getPermission("some.path"));
        } catch (IOException e) {
            fail(e);
        }
    }

    @Test
    public void loadFrom_parsesCsvAndPredicateWorks() {
        try {
            tempDir = Files.createTempDirectory("permtest");
            Path bp = tempDir.resolve("buildpali");
            Files.createDirectories(bp);
            Path file = bp.resolve("permissions.csv");
            String content = "# comment\nmy.command.start,buildpali.start\nother.cmd,buildpali.other\n";
            Files.write(file, content.getBytes(StandardCharsets.UTF_8));

            PermissionMapper pm = PermissionMapper.loadFrom(tempDir);
            assertEquals("buildpali.start", pm.getPermission("my.command.start").orElse(null));
            assertEquals("buildpali.other", pm.getPermission("other.cmd").orElse(null));

            Player allowed = new Player() {
                @Override
                public UUID getUniqueId() { return UUID.randomUUID(); }
                @Override
                public String getName() { return "test"; }
                @Override
                public Vector3f getPosition() { return null; }
                @Override
                public BlockPos3i getBlockPosition() { return null; }
                @Override
                public void sendMessage(String message) { }
                @Override
                public boolean hasPermission(String permission) { return "buildpali.start".equals(permission); }
            };

            assertTrue(pm.requires("my.command.start", 0).test(allowed));
            Player denied = new Player() {
                @Override
                public UUID getUniqueId() { return UUID.randomUUID(); }
                @Override
                public String getName() { return "test2"; }
                @Override
                public Vector3f getPosition() { return null; }
                @Override
                public BlockPos3i getBlockPosition() { return null; }
                @Override
                public void sendMessage(String message) { }
                @Override
                public boolean hasPermission(String permission) { return false; }
            };
            assertFalse(pm.requires("my.command.start", 0).test(denied));

        } catch (IOException e) {
            fail(e);
        }
    }
}

