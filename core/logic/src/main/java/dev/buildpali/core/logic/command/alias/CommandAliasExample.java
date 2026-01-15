package dev.buildpali.core.logic.command.alias;

import dev.buildpali.core.logic.command.worldedit.WorldEditCommands;
import java.util.Map;

/**
 * Examples demonstrating command alias usage.
 */
public class CommandAliasExample {

    /**
     * Example 1: Basic alias registration and usage.
     */
    public static void exampleBasicAlias() {
        CommandAliasRegistry registry = new CommandAliasRegistry();
        String playerId = "player-123";

        // Register simple aliases
        registry.registerAlias(playerId, "stone10", "sphere stone 10");
        registry.registerAlias(playerId, "tower", "cylinder stone_bricks 8 30");
        registry.registerAlias(playerId, "bigpyramid", "pyramid sandstone 50");

        // Use aliases
        String cmd1 = registry.resolveAlias("stone10");
        System.out.println(cmd1); // Output: "sphere stone 10"

        String cmd2 = registry.resolveAlias("tower");
        System.out.println(cmd2); // Output: "cylinder stone_bricks 8 30"

        String cmd3 = registry.resolveAlias("bigpyramid");
        System.out.println(cmd3); // Output: "pyramid sandstone 50"
    }

    /**
     * Example 2: Parameterized aliases.
     */
    public static void exampleParameterizedAlias() {
        CommandAliasRegistry registry = new CommandAliasRegistry();
        String playerId = "player-456";

        // Register aliases with parameters
        registry.registerAlias(playerId, "myshape", "sphere {block} {radius}");
        registry.registerAlias(playerId, "mytower", "cylinder {block} {radius} {height}");

        // Use with parameters
        String cmd1 = registry.resolveAlias("myshape", "stone", "10");
        System.out.println(cmd1); // Output: "sphere stone 10"

        String cmd2 = registry.resolveAlias("myshape", "glass", "15");
        System.out.println(cmd2); // Output: "sphere glass 15"

        String cmd3 = registry.resolveAlias("mytower", "oak_planks", "5", "20");
        System.out.println(cmd3); // Output: "cylinder oak_planks 5 20"
    }

    /**
     * Example 3: Integration with WorldEditCommands.
     */
    public static void exampleIntegration(
            WorldEditCommands commands,
            CommandAliasRegistry aliasRegistry,
            String playerId) {

        // Setup aliases
        aliasRegistry.registerAlias(playerId, "stone10", "sphere stone 10");
        aliasRegistry.registerAlias(playerId, "glasswall", "hcylinder glass 15 25");

        // Try to resolve as alias first
        String input = "stone10";
        String resolvedCommand = aliasRegistry.resolveAlias(input);

        if (resolvedCommand != null) {
            // It's an alias, execute the resolved command
            commands.execute("/bp " + resolvedCommand)
                .thenAccept(result -> {
                    System.out.println("Alias '" + input + "' executed: " + result.getMessage());
                });
        } else {
            // Not an alias, execute directly
            commands.execute("/bp " + input)
                .thenAccept(result -> {
                    System.out.println("Command executed: " + result.getMessage());
                });
        }
    }

    /**
     * Example 4: Alias management.
     */
    public static void exampleAliasManagement() {
        CommandAliasRegistry registry = new CommandAliasRegistry();
        String playerId = "player-789";

        // Register multiple aliases
        registry.registerAlias(playerId, "stone10", "sphere stone 10");
        registry.registerAlias(playerId, "tower", "cylinder stone_bricks 8 30");
        registry.registerAlias(playerId, "pyramid", "pyramid sandstone 30");

        // List all aliases for player
        Map<String, String> playerAliases = registry.getAliasesForOwner(playerId);
        System.out.println("Player aliases:");
        playerAliases.forEach((name, command) -> {
            System.out.println("  " + name + " → " + command);
        });

        // Get detailed info
        CommandAliasRegistry.AliasInfo info = registry.getAliasInfo("stone10");
        if (info != null) {
            System.out.println("Alias info: " + info);
        }

        // Remove specific alias
        boolean removed = registry.removeAlias(playerId, "tower");
        System.out.println("Removed 'tower': " + removed);

        // Clear all player aliases
        int cleared = registry.clearAliases(playerId);
        System.out.println("Cleared " + cleared + " aliases");
    }

    /**
     * Example 5: Alias commands (for in-game use).
     */
    public static void exampleAliasCommands(
            CommandAliasRegistry registry,
            String playerId,
            String commandInput) {

        // Parse alias commands: /bp alias <action> [args...]
        if (commandInput.startsWith("/bp alias add ")) {
            // /bp alias add <name> <command>
            String[] parts = commandInput.substring(14).split(" ", 2);
            if (parts.length == 2) {
                String aliasName = parts[0];
                String commandPhrase = parts[1];

                boolean success = registry.registerAlias(playerId, aliasName, commandPhrase);
                if (success) {
                    System.out.println("✅ Alias '" + aliasName + "' registered");
                } else {
                    System.out.println("❌ Alias '" + aliasName + "' already exists");
                }
            }
        }
        else if (commandInput.equals("/bp alias list")) {
            // List player's aliases
            Map<String, String> aliases = registry.getAliasesForOwner(playerId);
            if (aliases.isEmpty()) {
                System.out.println("No aliases registered");
            } else {
                System.out.println("Your aliases:");
                aliases.forEach((name, command) -> {
                    System.out.println("  /" + name + " → /bp " + command);
                });
            }
        }
        else if (commandInput.startsWith("/bp alias remove ")) {
            // /bp alias remove <name>
            String aliasName = commandInput.substring(17).trim();
            boolean removed = registry.removeAlias(playerId, aliasName);
            if (removed) {
                System.out.println("✅ Alias '" + aliasName + "' removed");
            } else {
                System.out.println("❌ Alias '" + aliasName + "' not found or not owned by you");
            }
        }
        else if (commandInput.equals("/bp alias clear")) {
            // Clear all aliases
            int cleared = registry.clearAliases(playerId);
            System.out.println("✅ Cleared " + cleared + " alias(es)");
        }
    }

    /**
     * Example 6: Smart command executor with alias support.
     */
    public static void executeWithAliasSupport(
            String input,
            WorldEditCommands commands,
            CommandAliasRegistry aliasRegistry,
            String playerId) {

        // Remove /bp prefix if present
        if (input.startsWith("/bp ")) {
            input = input.substring(4);
        }

        // Check if it's an alias command
        if (input.startsWith("alias ")) {
            exampleAliasCommands(aliasRegistry, playerId, "/bp " + input);
            return;
        }

        // Split input into command and args
        String[] parts = input.split("\\s+");
        String firstWord = parts[0];

        // Try to resolve as alias
        String[] aliasArgs = new String[parts.length - 1];
        System.arraycopy(parts, 1, aliasArgs, 0, aliasArgs.length);

        String resolvedCommand = aliasRegistry.resolveAlias(firstWord, aliasArgs);

        if (resolvedCommand != null) {
            // It's an alias, execute resolved command
            System.out.println("Executing alias '" + firstWord + "': " + resolvedCommand);
            commands.execute("/bp " + resolvedCommand)
                .thenAccept(result -> {
                    System.out.println("Result: " + result.getMessage());
                });
        } else {
            // Not an alias, execute as regular command
            commands.execute("/bp " + input)
                .thenAccept(result -> {
                    System.out.println("Result: " + result.getMessage());
                });
        }
    }

    /**
     * Example 7: Preset aliases for common operations.
     */
    public static void setupPresetAliases(CommandAliasRegistry registry, String playerId) {
        // Preset common shapes
        registry.registerAlias(playerId, "smallsphere", "sphere stone 5");
        registry.registerAlias(playerId, "medsphere", "sphere stone 10");
        registry.registerAlias(playerId, "bigsphere", "sphere stone 20");

        // Preset towers
        registry.registerAlias(playerId, "watchtower", "cylinder stone_bricks 5 25");
        registry.registerAlias(playerId, "tower", "cylinder stone_bricks 8 30");
        registry.registerAlias(playerId, "fortress", "hcylinder stone_bricks 15 40");

        // Preset structures
        registry.registerAlias(playerId, "smallpyramid", "pyramid sandstone 15");
        registry.registerAlias(playerId, "pyramid", "pyramid sandstone 30");
        registry.registerAlias(playerId, "greatpyramid", "pyramid sandstone 50");

        // Glass structures
        registry.registerAlias(playerId, "glassdome", "hsphere glass 20");
        registry.registerAlias(playerId, "glassroom", "hcylinder glass 10 5");

        System.out.println("✅ Preset aliases installed!");
    }
}

