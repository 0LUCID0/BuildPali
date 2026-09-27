package dev.buildpali.gui.integration;

import net.minecraft.util.math.BlockPos;

/**
 * Bridge layer for shape generation, selection, clipboard, brush, and terrain procedural commands.
 */
public class CreationCommandBridge extends EditCommandBridge {

    protected CreationCommandBridge() {}

    // ═══════════════ SHAPE COMMANDS ═══════════════

    public static void sendShapeCommand(String shapeType, String material, double radius, double height) {
        ShapeCommandHelper.sendShapeCommand(shapeType, material, radius, height);
    }

    public static void placeShapeAtPos(String shapeType, String material,
                                       double radius, double height,
                                       int x, int y, int z) {
        ShapeCommandHelper.placeShapeAtPos(shapeType, material, radius, height, x, y, z);
    }

    public static String buildShapeCommandString(String shapeType, String material, double radius, double height) {
        return ShapeCommandHelper.buildShapeCommandString(shapeType, material, radius, height);
    }

    public static void sendHollowShapeCommand(String shapeType, String material, double radius, int thickness) {
        ShapeCommandHelper.sendHollowShapeCommand(shapeType, material, radius, thickness);
    }

    // ═══════════════ SELECTION COMMANDS ═══════════════

    public static void sendWandCommand() {
        SelectionCommandHelper.sendWandCommand();
    }

    public static void sendExpandCommand(int amount) {
        SelectionCommandHelper.sendExpandCommand(amount);
    }

    public static void sendContractCommand(int amount) {
        SelectionCommandHelper.sendContractCommand(amount);
    }

    public static void sendClearSelectionCommand() {
        SelectionCommandHelper.sendClearSelectionCommand();
    }

    public static void sendSelHPos1Command() {
        SelectionCommandHelper.sendSelHPos1Command();
    }

    public static void sendSelHPos2Command() {
        SelectionCommandHelper.sendSelHPos2Command();
    }

    public static void sendRegionSizeCommand() {
        SelectionCommandHelper.sendRegionSizeCommand();
    }

    public static void sendRegionCenterCommand() {
        SelectionCommandHelper.sendRegionCenterCommand();
    }

    public static void sendRegionPos1Command() {
        SelectionCommandHelper.sendRegionPos1Command();
    }

    public static void sendRegionPos2Command() {
        SelectionCommandHelper.sendRegionPos2Command();
    }

    public static void sendSelModeCommand(String mode) {
        SelectionCommandHelper.sendSelModeCommand(mode);
    }

    public static void sendSelUnionCommand() {
        SelectionCommandHelper.sendSelUnionCommand();
    }

    public static void sendSelIntersectCommand() {
        SelectionCommandHelper.sendSelIntersectCommand();
    }

    public static void sendSelSubtractCommand() {
        SelectionCommandHelper.sendSelSubtractCommand();
    }

    public static void sendSelChunkExpandCommand() {
        SelectionCommandHelper.sendSelChunkExpandCommand();
    }

    public static void sendSelExpandVertCommand() {
        SelectionCommandHelper.sendSelExpandVertCommand();
    }

    public static void sendSelInsetCommand(int amount) {
        SelectionCommandHelper.sendSelInsetCommand(amount);
    }

    public static void sendSelOutsetCommand(int amount) {
        SelectionCommandHelper.sendSelOutsetCommand(amount);
    }

    public static void sendSelShiftCommand(int amount, String direction) {
        SelectionCommandHelper.sendSelShiftCommand(amount, direction);
    }

    public static void sendSelTrimCommand(String mask) {
        SelectionCommandHelper.sendSelTrimCommand(mask);
    }

    public static void sendSelResizeCommand(boolean grow, String direction) {
        CommandContextHelper.sendCommand("sel " + (grow ? "expand" : "contract") + " 1 " + direction);
    }

    // ═══════════════ CLIPBOARD & HISTORY ═══════════════

    public static void sendCopyCommand() {
        ClipboardCommandHelper.sendCopyCommand();
    }

    public static void sendCutCommand() {
        ClipboardCommandHelper.sendCutCommand();
    }

    public static void sendCopyCommandWithTracking() {
        ClipboardCommandHelper.sendCopyCommandWithTracking();
    }

    public static void sendPasteCommand() {
        ClipboardCommandHelper.sendPasteCommand();
    }

    public static void sendRotateCommand(int degrees) {
        ClipboardCommandHelper.sendRotateCommand(degrees);
    }

    public static void sendFlipCommand(String axis) {
        ClipboardCommandHelper.sendFlipCommand(axis);
    }

    public static void sendUndoCommand() {
        ClipboardCommandHelper.sendUndoCommand();
    }

    public static void sendRedoCommand() {
        ClipboardCommandHelper.sendRedoCommand();
    }

    public static void sendHistoryFindCommand(int radius, int minutes, BlockPos at) {
        ClipboardCommandHelper.sendHistoryFindCommand(radius, minutes, at);
    }

    public static void sendHistoryRestoreCommand(boolean rerun, int minutes, int radius, BlockPos at) {
        ClipboardCommandHelper.sendHistoryRestoreCommand(rerun, minutes, radius, at);
    }

    public static void sendSnapshotCommand(String name) {
        ClipboardCommandHelper.sendSnapshotCommand(name);
    }

    public static void sendRestoreCommand(String name) {
        ClipboardCommandHelper.sendRestoreCommand(name);
    }

    // ═══════════════ BRUSH COMMANDS ═══════════════

    public static void sendTerrainBrushCommand(String type, int radius, double intensity) {
        BrushCommandHelper.sendTerrainBrushCommand(type, radius, intensity);
    }

    public static void sendTerrainApplyCommand() {
        BrushCommandHelper.sendTerrainApplyCommand();
    }

    public static void sendTerrainGenerateCommand(String type, int radius) {
        BrushCommandHelper.sendTerrainGenerateCommand(type, radius);
    }

    public static void sendBrushCommand(String type, int radius, String block) {
        BrushCommandHelper.sendBrushCommand(type, radius, block);
    }

    public static void sendGravityBrushCommand(int radius) {
        BrushCommandHelper.sendGravityBrushCommand(radius);
    }

    public static void sendGravityBrushCommand(String material, int radius) {
        BrushCommandHelper.sendGravityBrushCommand(material, radius);
    }

    public static void sendFlattenBrushCommand(int radius, double height) {
        BrushCommandHelper.sendFlattenBrushCommand(radius, height);
    }

    public static void sendBrushApplyCommand() {
        BrushCommandHelper.sendBrushApplyCommand();
    }

    public static void sendBrushClearCommand() {
        BrushCommandHelper.sendBrushClearCommand();
    }

    // ═══════════════ GENERATE COMMANDS ═══════════════

    public static void sendRecipeCommand(String kind, int a, int b, String material, BlockPos at) {
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        String facing = player == null ? "north" : player.getHorizontalFacing().asString();
        String block = material == null || material.isBlank() ? "stone" : CommandContextHelper.patternToken(material);
        BlockPos base = at.up();
        CommandContextHelper.sendCommand("gen recipe " + kind + " " + a + ("spiral".equals(kind) ? " " + b : "") + " " + block
            + " " + base.getX() + " " + base.getY() + " " + base.getZ()
            + ("arch".equals(kind) || "wall".equals(kind) ? " " + facing : ""));
    }

    public static void sendGenTreeCommand(String type) {
        GenCommandHelper.sendGenTreeCommand(type);
    }

    public static void sendGenTreeCommand(String type, long salt) {
        GenCommandHelper.sendGenTreeCommand(type, salt);
    }

    public static void sendGenOreCommand(String block, int size, int count) {
        GenCommandHelper.sendGenOreCommand(block, size, count);
    }

    public static void sendGenNoiseCommand(String type, double scale) {
        GenCommandHelper.sendGenNoiseCommand(type, scale);
    }

    public static void sendGenHeightmapCommand(String expr) {
        GenCommandHelper.sendGenHeightmapCommand(expr);
    }

    public static void sendGenVoronoiCommand(double scale) {
        GenCommandHelper.sendGenVoronoiCommand(scale);
    }

    public static void sendGenCavesCommand(double density) {
        GenCommandHelper.sendGenCavesCommand(density);
    }

    public static void sendBiomeSetCommand(String biome) {
        GenCommandHelper.sendBiomeSetCommand(biome);
    }

    public static void sendBiomeFillCommand(String biome) {
        GenCommandHelper.sendBiomeFillCommand(biome);
    }

    public static void sendBiomeListCommand() {
        GenCommandHelper.sendBiomeListCommand();
    }

    public static void sendGenMazeCommand(String wallBlock, int roomSize, int wallThickness, String algorithm) {
        GenCommandHelper.sendGenMazeCommand(wallBlock, roomSize, wallThickness, algorithm);
    }

    public static void sendGenHeightmapFileCommand(String file, String pattern, int maxHeight) {
        GenCommandHelper.sendGenHeightmapFileCommand(file, pattern, maxHeight);
    }

    public static void sendGenLayersCommand(String layers) {
        GenCommandHelper.sendGenLayersCommand(layers);
    }
}
