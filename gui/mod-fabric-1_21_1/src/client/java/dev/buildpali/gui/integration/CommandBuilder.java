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
        return input == null ? "" : input.trim().replaceAll("[^a-zA-Z0-9_\\-.:/%]", "_");
    }

    // ═══════════════ OPERATIONS 패널 ═══════════════

    /** /bp edit set <block> */
    public static void sendFillCommand(String block) {
        sendCommand(String.format("edit set %s", sanitizeCommandToken(block)));
    }

    /** /bp edit replace <from> <to> */
    public static void sendReplaceCommand(String from, String to) {
        sendCommand(String.format("edit replace %s %s",
            sanitizeCommandToken(from), sanitizeCommandToken(to)));
    }

    /** /bp edit overlay <block> */
    public static void sendOverlayCommand(String block) {
        sendCommand(String.format("edit overlay %s", sanitizeCommandToken(block)));
    }

    /** /bp edit naturalize */
    public static void sendNaturalizeCommand() {
        sendCommand("edit naturalize");
    }

    /** /bp edit hollow [thickness] */
    public static void sendHollowCommand(int thickness) {
        sendCommand(String.format("edit hollow %d", thickness));
    }

    /** /bp edit walls <block> */
    public static void sendWallsCommand(String block) {
        sendCommand(String.format("edit walls %s", sanitizeCommandToken(block)));
    }

    /** /bp edit faces <block> */
    public static void sendFacesCommand(String block) {
        sendCommand(String.format("edit faces %s", sanitizeCommandToken(block)));
    }

    /** /bp edit stack <count> <direction> */
    public static void sendStackCommand(int count, String direction) {
        sendCommand(String.format("edit stack %d %s", count, direction));
    }

    /** /bp edit move <amount> <direction> */
    public static void sendMoveCommand(int amount, String direction) {
        sendCommand(String.format("edit move %d %s", amount, direction));
    }

    /** /bp edit smooth [iterations] */
    public static void sendSmoothCommand(int iterations) {
        sendCommand(String.format("edit smooth %d", iterations));
    }

    /** /bp edit deform <expression> */
    public static void sendDeformCommand(String expr) {
        sendCommand(String.format("edit deform %s", expr));
    }

    /** /bp edit set <pattern> */
    public static void sendSetCommand(String pattern) {
        sendCommand(String.format("edit set %s", pattern));
    }

    // ═══════════════ BRUSH 패널 ═══════════════
    // 서버: /bp brush sphere <block> <radius>  (block이 먼저!)
    // 서버: /bp brush cyl <block> <radius> <height>
    // 서버: /bp brush smooth <radius>

    /** /bp brush <type> <block> <radius> */
    public static void sendBrushCommand(String type, int radius, String block) {
        switch (type) {
            case "sphere":
                sendCommand(String.format("brush sphere %s %d",
                    sanitizeCommandToken(block), radius));
                break;
            case "cyl":
            case "cylinder":
                sendCommand(String.format("brush cyl %s %d %d",
                    sanitizeCommandToken(block), radius, radius));
                break;
            case "smooth":
                sendCommand(String.format("brush smooth %d", radius));
                break;
            case "erode":
                sendCommand(String.format("brush erosion %d", radius));
                break;
            case "gravity":
                sendCommand(String.format("brush gravity %d", radius));
                break;
            case "flatten":
                sendCommand(String.format("brush lower %d", radius));
                break;
            case "heightmap":
                // 높이맵 브러시: smooth로 대체
                sendCommand(String.format("brush smooth %d", radius));
                break;
            case "snow":
                sendCommand(String.format("brush snow %d", radius));
                break;
            default:
                sendCommand(String.format("brush sphere %s %d",
                    sanitizeCommandToken(block), radius));
                break;
        }
    }

    /** /bp brush gravity <radius> */
    public static void sendGravityBrushCommand(int radius) {
        sendCommand(String.format("brush gravity %d", radius));
    }

    /** /bp brush flatten <radius> */
    public static void sendFlattenBrushCommand(int radius, double height) {
        sendCommand(String.format("brush flatten %d", radius));
    }

    /** /bp brush apply — 현재 위치에 브러시 적용 */
    public static void sendBrushApplyCommand() {
        sendCommand("brush apply");
    }

    /** /bp brush none — 브러시 해제 */
    public static void sendBrushClearCommand() {
        sendCommand("brush none");
    }

    // ═══════════════ GENERATE 패널 ═══════════════

    /** /bp gen tree <type> */
    public static void sendGenTreeCommand(String type) {
        sendCommand(String.format("gen tree %s", type));
    }

    /** /bp gen ore <block> <size> <count> */
    public static void sendGenOreCommand(String block, int size, int count) {
        sendCommand(String.format("gen ore %s %d %d", sanitizeCommandToken(block), size, count));
    }

    /** /bp gen noise <type> <scale> */
    public static void sendGenNoiseCommand(String type, double scale) {
        sendCommand(String.format("gen noise %s %.2f", type, scale));
    }

    /** /bp gen generate <pattern> <expression> */
    public static void sendGenHeightmapCommand(String expr) {
        // 서버: /bp gen generate <pattern> <expression>
        sendCommand(String.format("gen generate stone \"%s\"", expr));
    }

    /** /bp gen voronoi <scale> */
    public static void sendGenVoronoiCommand(double scale) {
        sendCommand(String.format("gen noise voronoi %.2f", scale));
    }

    /** /bp gen caves <density> */
    public static void sendGenCavesCommand(double density) {
        sendCommand(String.format("gen caves %.2f", density));
    }

    // ═══════════════ MASK 패널 ═══════════════

    /** /bp edit mask <expression> */
    public static void sendMaskCommand(String expr) {
        sendCommand(String.format("edit mask %s", expr.isEmpty() ? "none" : expr));
    }

    /** /bp edit unmask */
    public static void sendMaskClearCommand() {
        sendCommand("edit unmask");
    }

    /** /bp edit gmask <expression> */
    public static void sendGlobalMaskCommand(String expr) {
        sendCommand(String.format("edit gmask %s", expr.isEmpty() ? "none" : expr));
    }

    // ═══════════════ PATTERN 패널 ═══════════════

    /** /bp edit set <pattern> */
    public static void sendPatternSetCommand(String pattern) {
        sendCommand(String.format("edit set %s", pattern));
    }

    // ═══════════════ BIOME 패널 ═══════════════

    /** /bp gen generatebiome <biome> (현재 위치 기준) */
    public static void sendBiomeSetCommand(String biome) {
        sendCommand(String.format("gen generatebiome %s", sanitizeCommandToken(biome)));
    }

    /** /bp gen biome fill <biome> (선택 영역 채우기) */
    public static void sendBiomeFillCommand(String biome) {
        sendCommand(String.format("gen biome fill %s", sanitizeCommandToken(biome)));
    }

    /** /bp gen generatebiome list */
    public static void sendBiomeListCommand() {
        sendCommand("gen generatebiome list");
    }

    // ═══════════════ REGION INFO 패널 ═══════════════

    /** /bp edit count <block> */
    public static void sendRegionCountCommand(String block) {
        sendCommand(String.format("edit count %s", sanitizeCommandToken(block)));
    }

    /** /bp edit distr */
    public static void sendRegionDistrCommand() {
        sendCommand("edit distr");
    }

    /** /bp sel info (영역 크기 정보) */
    public static void sendRegionSizeCommand() {
        sendCommand("sel info");
    }

    /** /bp sel info (중심 좌표 포함) */
    public static void sendRegionCenterCommand() {
        sendCommand("sel info");
    }

    /** /bp sel pos1 (현재 위치를 Pos1으로) */
    public static void sendRegionPos1Command() {
        sendCommand("sel pos1");
    }

    /** /bp sel pos2 (현재 위치를 Pos2로) */
    public static void sendRegionPos2Command() {
        sendCommand("sel pos2");
    }
}
