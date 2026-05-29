package dev.buildpali.gui.integration;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;

/**
 * Bridge between GUI and Core command system.
 * Converts GUI actions to BuildPali commands and sends them to the server.
 */
public class CommandBuilder {

    private static final String COMMAND_PREFIX = "/bp ";

    /**
     * Send a BuildPali shape command.
     * Example: /bp shape sphere stone 10
     */
    public static void sendShapeCommand(String shapeType, String material, double radius, double height) {
        if (height == 0) {
            sendCommand(String.format("shape %s %s %.1f", shapeType.toLowerCase(), material, radius));
        } else {
            sendCommand(String.format("shape %s %s %.1f %.1f",
                    shapeType.toLowerCase(), material, radius, height));
        }
    }

    /**
     * Send a wand tool activation command.
     */
    public static void sendWandCommand() {
        sendCommand("sel wand");
    }

    /**
     * Send a selection expand command.
     */
    public static void sendExpandCommand(int amount) {
        sendCommand(String.format("sel expand %d", amount));
    }

    /**
     * Send a selection contract command.
     */
    public static void sendContractCommand(int amount) {
        sendCommand(String.format("sel contract %d", amount));
    }

    /**
     * Send a selection clear command.
     */
    public static void sendClearSelectionCommand() {
        sendCommand("sel clear");
    }

    /**
     * Send a copy command.
     */
    public static void sendCopyCommand() {
        sendCommand("clip copy");
    }

    /**
     * Send a paste command.
     */
    public static void sendPasteCommand() {
        sendCommand("clip paste");
    }

    /**
     * Send a rotate command.
     */
    public static void sendRotateCommand(int degrees) {
        sendCommand(String.format("clip rotate %d", degrees));
    }

    /**
     * Send a flip command.
     */
    public static void sendFlipCommand(String axis) {
        sendCommand(String.format("clip flip %s", axis));
    }

    /**
     * Send an undo command.
     */
    public static void sendUndoCommand() {
        sendCommand("history undo");
    }

    /**
     * Send a redo command.
     */
    public static void sendRedoCommand() {
        sendCommand("history redo");
    }

    /**
     * Send an AI agent command.
     */
    public static void sendAiCommand(String style, String prompt) {
        String escapedPrompt = prompt.replace("\"", "\\\"");
        sendCommand(String.format("ai agent \"%s\" \"style=%s\"", escapedPrompt, style));
    }

    /**
     * Send a terrain brush command.
     */
    public static void sendTerrainBrushCommand(String type, int radius, double intensity) {
        sendCommand(String.format("terrain brush %s %d %.2f", type.toLowerCase(), radius, intensity));
    }

    /**
     * Send a terrain apply command.
     */
    public static void sendTerrainApplyCommand() {
        sendCommand("terrain apply");
    }

    /**
     * Send a terrain generate command.
     */
    public static void sendTerrainGenerateCommand(String type, int radius) {
        sendCommand(String.format("terrain generate %s %d", type.toLowerCase(), radius));
    }

    /**
     * Send a schematic save command.
     */
    public static void sendSchematicSaveCommand(String name) {
        sendCommand(String.format("schem save %s", sanitizeCommandToken(name)));
    }

    /**
     * Send a schematic load command.
     */
    public static void sendSchematicLoadCommand(String name) {
        sendCommand(String.format("schem load %s", sanitizeCommandToken(name)));
    }

    /**
     * Send a schematic list command.
     */
    public static void sendSchematicListCommand() {
        sendCommand("schem list");
    }

    /**
     * Send a schematic delete command.
     */
    public static void sendSchematicDeleteCommand(String name) {
        sendCommand(String.format("schem delete %s", sanitizeCommandToken(name)));
    }

    /**
     * Send a raw BuildPali command.
     */
    public static void sendCommand(String command) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            System.err.println("Cannot send command: no player connected");
            return;
        }

        ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
        if (networkHandler == null) {
            System.err.println("Cannot send command: not connected to server");
            return;
        }

        String fullCommand = COMMAND_PREFIX + command;
        networkHandler.sendChatMessage(fullCommand);
    }

    /**
     * Get the full command string that would be sent.
     * Useful for debugging and UI feedback.
     */
    public static String buildShapeCommandString(String shapeType, String material, double radius, double height) {
        if (height == 0) {
            return String.format("%sshape %s %s %.1f",
                    COMMAND_PREFIX, shapeType.toLowerCase(), material, radius);
        } else {
            return String.format("%sshape %s %s %.1f %.1f",
                    COMMAND_PREFIX, shapeType.toLowerCase(), material, radius, height);
        }
    }

    private static String sanitizeCommandToken(String input) {
        return input == null ? "" : input.trim().replaceAll("[^a-zA-Z0-9_\\-.]", "_");
    }
}

