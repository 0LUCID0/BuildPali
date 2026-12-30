package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project;

import dev.buildpali.gui.common.ai.ProjectObjectRef;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the AI project lifecycle: default project, creating projects, sessions and objects, and a save/reload round trip.
 */
public class AiProjectManagerTest {

    private final Path testDir = Paths.get("config", "buildpali", "ai", "projects");

    @BeforeEach
    public void setup() throws IOException {
        cleanTestDir();
    }

    @AfterEach
    public void tearDown() throws IOException {
        cleanTestDir();
    }

    private void cleanTestDir() throws IOException {
        if (Files.exists(testDir)) {
            Files.walk(testDir)
                    .sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException ignored) {}
                    });
        }
    }

    @Test
    @DisplayName("AiProjectManager manages project and session lifecycle with persistence")
    public void testProjectAndSessionLifecycle() {
        AiProjectManager manager = AiProjectManager.getInstance();
        manager.loadFromDisk();

        // 1. Initial State
        AiProject active = manager.getActiveProject();
        assertNotNull(active, "Active project should not be null");
        assertNotNull(active.getActiveSession(), "Active session should not be null");

        // 2. Create Project
        AiProject projectA = manager.createProject("Medieval Castle");
        assertEquals("Medieval Castle", projectA.getName());
        assertEquals(projectA.getId(), manager.getActiveProject().getId());

        // 3. Create Session in Project
        AiSession session1 = manager.createSession("Outer Walls");
        assertEquals("Outer Walls", session1.getTitle());
        assertEquals(session1.getId(), manager.getActiveSession().getId());
        assertEquals(2, projectA.getSessions().size());

        // 4. Object Registration
        ProjectObjectRef tower = new ProjectObjectRef("obj_tower_1", "Main Tower", "structure", 1520, "12x30x12");
        projectA.addObject(tower);
        assertEquals(1, projectA.getObjects().size());
        assertEquals("Main Tower", projectA.getObjects().get(0).getName());

        // 5. Save & Reload
        manager.saveToDisk();
        manager.loadFromDisk();

        AiProject loadedProj = manager.getActiveProject();
        assertEquals("Medieval Castle", loadedProj.getName());
        assertEquals(1, loadedProj.getObjects().size());
        assertEquals("Main Tower", loadedProj.getObjects().get(0).getName());
        assertEquals(2, loadedProj.getSessions().size());
    }
}
