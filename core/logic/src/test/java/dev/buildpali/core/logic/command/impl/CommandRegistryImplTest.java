package dev.buildpali.core.logic.command.impl;

import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.model.CommandMeta;
import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.core.logic.command.alias.CommandAliasServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for CommandRegistryImpl.
 */
class CommandRegistryImplTest {

    private CommandRegistryImpl registry;
    private CommandMeta testMeta;
    private CommandHandler testHandler;
    private CommandSpec testSpec;

    @BeforeEach
    void setUp() {
        // Create a mock CommandAliasStore (in-memory for testing)
        dev.buildpali.api.command.alias.CommandAliasStore mockStore = new dev.buildpali.api.command.alias.CommandAliasStore() {
            @Override
            public java.util.Map<String, dev.buildpali.api.command.alias.CommandAliasDefinition> loadAliases(String profileId) {
                return Collections.emptyMap();
            }

            @Override
            public void saveAliases(String profileId, java.util.Map<String, dev.buildpali.api.command.alias.CommandAliasDefinition> aliases) {
                // no-op
            }
        };

        registry = new CommandRegistryImpl(new CommandAliasServiceImpl(mockStore));

        // Create test command metadata using constructor
        testMeta = new CommandMeta("test", Collections.emptyList(), "Test command", "", "");

        // Create test command spec using constructor
        testSpec = new CommandSpec(testMeta, Collections.emptyList(), Collections.emptyList());

        // Create test handler matching CommandHandler API
        testHandler = new CommandHandler() {
            @Override
            public int execute(dev.buildpali.api.command.model.CommandContext context) {
                // Mock implementation: success
                return 1;
            }

            @Override
            public CompletableFuture<Integer> executeAsync(dev.buildpali.api.command.model.CommandContext context) {
                return CompletableFuture.completedFuture(1);
            }

            @Override
            public WorkloadHint getWorkloadHint() {
                return WorkloadHint.LIGHT;
            }
        };
    }

    @Test
    void testRegisterAndGetSpec() {
        // Register command
        registry.register(testSpec, testHandler);

        // Verify retrieval via public API getCommand
        CommandSpec retrieved = registry.getCommand("test");
        assertNotNull(retrieved, "Spec should be registered");
        assertEquals("test", retrieved.getMeta().getName());
    }

    @Test
    void testGetNonExistentSpec() {
        CommandSpec retrieved = registry.getCommand("nonexistent");
        assertNull(retrieved, "Non-existent spec should return null");
    }

    @Test
    void testUnregister() {
        registry.register(testSpec, testHandler);
        registry.unregister("test");

        CommandSpec retrieved = registry.getCommand("test");
        assertNull(retrieved, "Unregistered spec should return null");
    }

    @Test
    void testGetAllSpecs() {
        registry.register(testSpec, testHandler);

        java.util.Collection<CommandSpec> allSpecs = registry.getAllSpecs();
        assertTrue(allSpecs.size() >= 1, "Should have at least one spec");
    }
}
