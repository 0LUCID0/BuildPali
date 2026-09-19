package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * High-level bridge and facade between GUI and Core command system.
 * Delegating specialized command logic to domain-specific helpers.
 */
public class CommandBuilder {

    public static BlockPos getCrosshairTarget() {
        return CommandContextHelper.getCrosshairTarget();
    }

    public static void sendCommand(String command) {
        CommandContextHelper.sendCommand(command);
    }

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

    // ═══════════════ CLIPBOARD & HISTORY ═══════════════

    public static void sendCopyCommand() {
        GuiEditorPackets.op("copy");
    }

    public static void sendCutCommand() {
        GuiEditorPackets.op("cut");
    }

    /** Whose edits of the last {@code minutes} changed blocks within {@code radius} of {@code at} (FAWE's //history find). */
    public static void sendHistoryFindCommand(int radius, int minutes, BlockPos at) {
        sendCommand("history find " + Math.max(0, radius) + " " + Math.max(1, minutes)
            + (at == null ? "" : " " + at.getX() + " " + at.getY() + " " + at.getZ()));
    }

    /**
     * Your own edits of the last {@code minutes}, put back as they were ({@code rerun} false) or as
     * they left the blocks ({@code rerun} true: what a rollback took back): within {@code radius}
     * of {@code at} (0: that block alone), or in the selection when {@code at} is null.
     */
    public static void sendHistoryRestoreCommand(boolean rerun, int minutes, int radius, BlockPos at) {
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        if (player == null) return;
        String who = player.getGameProfile().getName();
        sendCommand("history " + (rerun ? "rerun " : "rollback ") + who + " " + Math.max(1, minutes)
            + (at == null ? " sel" : " " + Math.max(0, radius) + " " + at.getX() + " " + at.getY() + " " + at.getZ()));
    }

    /**
     * One of /bp gen recipe's structures (pillar, arch, spiral, wall) in {@code material}, standing
     * on {@code at}; an arch or a wall faces the way the player looks. {@code b} is a spiral's height.
     */
    public static void sendRecipeCommand(String kind, int a, int b, String material, BlockPos at) {
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        String facing = player == null ? "north" : player.getHorizontalFacing().asString();
        String block = material == null || material.isBlank() ? "stone" : CommandContextHelper.patternToken(material);
        BlockPos base = at.up();
        sendCommand("gen recipe " + kind + " " + a + ("spiral".equals(kind) ? " " + b : "") + " " + block
            + " " + base.getX() + " " + base.getY() + " " + base.getZ()
            + ("arch".equals(kind) || "wall".equals(kind) ? " " + facing : ""));
    }

    /** The selection one block bigger ({@code grow}) or smaller toward {@code direction}. */
    public static void sendSelResizeCommand(boolean grow, String direction) {
        sendCommand("sel " + (grow ? "expand" : "contract") + " 1 " + direction);
    }

    public static void sendCopyCommandWithTracking() {
        GuiEditorPackets.op("copy");
        EditorState f = EditorState.get();
        if (f.selectionPos1 != null && f.selectionPos2 != null) {
            int w = Math.abs(f.selectionPos2.getX() - f.selectionPos1.getX()) + 1;
            int h = Math.abs(f.selectionPos2.getY() - f.selectionPos1.getY()) + 1;
            int d = Math.abs(f.selectionPos2.getZ() - f.selectionPos1.getZ()) + 1;
            f.setClipboard(w, h, d);
            f.showToast(Text.translatable("gui.toast.clip_copy_dim", w, h, d).getString(), false);
        } else {
            f.showToast(Text.translatable("gui.toast.clip_copy").getString(), false);
        }
    }

    public static void sendPasteCommand() {
        // Paste where the preview shows it (the face under the cursor); only with no
        // preview anchor fall back to the player's position, as /bp clip paste does.
        BlockPos anchor = EditorState.get().clipboardPreviewActive
            ? GhostBlockRenderer.pasteAnchor()
            : null;
        if (anchor != null) {
            GuiEditorPackets.pasteAt(anchor);
        } else {
            GuiEditorPackets.op("paste");
        }
        EditorState.get().showToast(Text.translatable("gui.toast.clip_paste").getString(), false);
    }

    public static void sendRotateCommand(int degrees) {
        GuiEditorPackets.op("rotate", degrees);
        EditorState.get().showToast(Text.translatable("gui.toast.rotate", degrees).getString(), false);
    }

    public static void sendFlipCommand(String axis) {
        GuiEditorPackets.op("flip", "", 1, axis, "");
        EditorState.get().showToast(Text.translatable("gui.toast.flip", axis.toUpperCase(java.util.Locale.ROOT)).getString(), false);
    }

    public static void sendUndoCommand() {
        GuiEditorPackets.op("undo");
    }

    public static void sendRedoCommand() {
        GuiEditorPackets.op("redo");
    }

    public static void sendSnapshotCommand(String name) {
        String cmd = name == null || name.isBlank()
            ? "history snapshot" : "history snapshot " + CommandContextHelper.sanitizeCommandToken(name);
        sendCommand(cmd);
        EditorState.get().showToast(Text.translatable("gui.toast.snap_save", name == null ? "default" : name).getString(), false);
    }

    public static void sendRestoreCommand(String name) {
        String cmd = name == null || name.isBlank()
            ? "history restore" : "history restore " + CommandContextHelper.sanitizeCommandToken(name);
        sendCommand(cmd);
        EditorState.get().showToast(Text.translatable("gui.toast.snap_restore", name == null ? "latest" : name).getString(), false);
    }

    // ═══════════════ AI COMMANDS ═══════════════

    public static void sendAiCommand(String style, String prompt) {
        String fullPrompt = (style != null && !style.isBlank())
            ? "[" + style + "] " + prompt
            : prompt;
        sendCommand("ai agent " + fullPrompt);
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


    // ═══════════════ EDIT OPERATIONS ═══════════════

    public static void sendFillCommand(String block) {
        EditCommandHelper.sendFillCommand(block);
    }

    public static void sendReplaceCommand(String from, String to) {
        EditCommandHelper.sendReplaceCommand(from, to);
    }

    public static void sendOverlayCommand(String block) {
        EditCommandHelper.sendOverlayCommand(block);
    }

    public static void sendNaturalizeCommand() {
        EditCommandHelper.sendNaturalizeCommand();
    }

    public static void sendHollowCommand(int thickness) {
        EditCommandHelper.sendHollowCommand(thickness);
    }

    public static void sendWallsCommand(String block) {
        EditCommandHelper.sendWallsCommand(block);
    }

    public static void sendFacesCommand(String block) {
        EditCommandHelper.sendFacesCommand(block);
    }

    public static void sendStackCommand(int count, String direction) {
        EditCommandHelper.sendStackCommand(count, direction);
    }

    public static void sendMoveCommand(int amount, String direction) {
        EditCommandHelper.sendMoveCommand(amount, direction);
    }

    public static void sendSmoothCommand(int iterations) {
        EditCommandHelper.sendSmoothCommand(iterations);
    }

    public static void sendDeformCommand(String expr) {
        EditCommandHelper.sendDeformCommand(expr);
    }

    public static void sendSetCommand(String pattern) {
        EditCommandHelper.sendSetCommand(pattern);
    }

    public static void sendMaskCommand(String expr) {
        EditCommandHelper.sendMaskCommand(expr);
    }

    public static void sendMaskClearCommand() {
        EditCommandHelper.sendMaskClearCommand();
    }

    public static void sendGlobalMaskCommand(String expr) {
        EditCommandHelper.sendGlobalMaskCommand(expr);
    }

    public static void sendPatternSetCommand(String pattern) {
        EditCommandHelper.sendPatternSetCommand(pattern);
    }

    public static void sendRegionCountCommand(String block) {
        EditCommandHelper.sendRegionCountCommand(block);
    }

    public static void sendRegionDistrCommand() {
        EditCommandHelper.sendRegionDistrCommand();
    }

    public static void sendRegionDistrDetailedCommand() {
        EditCommandHelper.sendRegionDistrDetailedCommand();
    }

    public static void sendQuickStateFlipCommand(String property) {
        EditCommandHelper.sendQuickStateFlipCommand(property);
    }

    public static void sendSignTextUpdateCommand(String l1, String l2, String l3, String l4) {
        EditCommandHelper.sendSignTextUpdateCommand(l1, l2, l3, l4);
    }

    public static void sendOutlineCommand(String block) {
        EditCommandHelper.sendOutlineCommand(block);
    }

    public static void sendCenterCommand(String block) {
        EditCommandHelper.sendCenterCommand(block);
    }

    public static void sendSwapCommand(String b1, String b2) {
        EditCommandHelper.sendSwapCommand(b1, b2);
    }

    public static void sendRemapCommand(String from, String to) {
        EditCommandHelper.sendRemapCommand(from, to);
    }

    public static void sendFloraCommand(double density) {
        EditCommandHelper.sendFloraCommand(density);
    }

    public static void sendForestCommand(String treeType, double density) {
        EditCommandHelper.sendForestCommand(treeType, density);
    }

    public static void sendGreenCommand() {
        EditCommandHelper.sendGreenCommand();
    }

    public static void sendSnowCommand() {
        EditCommandHelper.sendSnowCommand();
    }

    public static void sendThawCommand() {
        EditCommandHelper.sendThawCommand();
    }

    public static void sendLayCommand(String pattern) {
        EditCommandHelper.sendLayCommand(pattern);
    }

    public static void sendFallCommand() {
        EditCommandHelper.sendFallCommand();
    }

    public static void sendRegenCommand() {
        EditCommandHelper.sendRegenCommand();
    }

    public static void sendFixBlocksCommand() {
        EditCommandHelper.sendFixBlocksCommand();
    }

    public static void sendRelightCommand() {
        EditCommandHelper.sendRelightCommand();
    }

    public static void sendSetLightCommand(String type, int level) {
        EditCommandHelper.sendSetLightCommand(type, level);
    }

    public static void sendRemoveLightingCommand() {
        EditCommandHelper.sendRemoveLightingCommand();
    }

    public static void sendButcherCommand(int radius) {
        EditCommandHelper.sendButcherCommand(radius);
    }

    public static void sendRemoveNearCommand(String block, int radius) {
        EditCommandHelper.sendRemoveNearCommand(block, radius);
    }

    public static void sendReplaceNearCommand(int radius, String from, String to) {
        EditCommandHelper.sendReplaceNearCommand(radius, from, to);
    }

    // ═══════════════ GENERATE COMMANDS ═══════════════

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

    // ═══════════════ UTILITIES & SCHEMATICS ═══════════════

    public static void sendSchematicSaveCommand(String name) {
        sendCommand(String.format("schem save %s", CommandContextHelper.sanitizeCommandToken(name)));
    }

    public static void sendSchematicLoadCommand(String name) {
        sendCommand(String.format("schem load %s", CommandContextHelper.sanitizeCommandToken(name)));
    }

    public static void sendSchematicListCommand() {
        sendCommand("schem list");
    }

    public static void sendSchematicDeleteCommand(String name) {
        sendCommand(String.format("schem delete %s", CommandContextHelper.sanitizeCommandToken(name)));
    }

    public static void sendFastModeCommand(boolean on) {
        sendCommand("util fast " + (on ? "on" : "off"));
        EditorState.get().fastMode = on;
        EditorState.get().showToast(Text.translatable(on ? "gui.toast.fast_on" : "gui.toast.fast_off").getString(), false);
    }

    public static void sendFastModeToggle() {
        sendFastModeCommand(!EditorState.get().fastMode);
    }

    public static void sendLimitCommand(int limit) {
        if (limit <= 0) {
            sendCommand("util limit unlimited");
            EditorState.get().showToast(Text.translatable("gui.toast.limit_unlimited").getString(), false);
        } else {
            sendCommand("util limit " + limit);
            EditorState.get().showToast(Text.translatable("gui.toast.limit", limit).getString(), false);
        }
    }

    public static void sendVerifyStartCommand(String fileName) {
        if (fileName == null || fileName.isBlank()) return;
        sendCommand("schem verify start " + CommandContextHelper.sanitizeCommandToken(fileName));
        EditorState.get().verifyActive = true;
        EditorState.get().verifyFileName = fileName;
        EditorState.get().showToast(Text.translatable("gui.toast.verify_start", fileName).getString(), false);
    }

    public static void sendVerifyStopCommand() {
        sendCommand("schem verify stop");
        EditorState.get().verifyActive = false;
        EditorState.get().verifyFileName = "";
        EditorState.get().showToast(Text.translatable("gui.toast.verify_stop").getString(), false);
    }

    public static void sendSculptToggle() {
        SculptModeHandler.toggle();
    }

    // ═══════════════ OBJECT COMMANDS ═══════════════

    public static void sendObjectScanCommand(int radius) {
        sendCommand("object scan " + radius);
    }

    public static void sendObjectTargetCommand() {
        sendCommand("object target");
    }

    public static void sendObjectNextCommand() {
        sendCommand("object next");
    }

    public static void sendObjectPrevCommand() {
        sendCommand("object prev");
    }

    public static void sendObjectSelectCommand(String id) {
        sendCommand("object select " + id);
    }

    public static void sendObjectDeselectCommand() {
        sendCommand("object deselect");
    }

    public static void sendObjectInfoCommand() {
        sendCommand("object info");
    }

    public static void sendObjectMoveCommand(int dx, int dy, int dz, boolean isCopy) {
        sendCommand("object move " + dx + " " + dy + " " + dz + (isCopy ? " -copy" : ""));
    }

    public static void sendObjectRotateCommand(int deg) {
        sendCommand("object rotate " + deg);
    }

    public static void sendObjectFlipCommand(String axis) {
        sendCommand("object flip " + axis);
    }

    public static void sendObjectCloneCommand() {
        sendCommand("object clone");
    }

    public static void sendObjectDeleteCommand() {
        sendCommand("object delete");
    }

    public static void sendObjectReplaceCommand(String from, String to) {
        sendCommand("object replace " + from + " " + to);
    }

    public static void sendObjectRecipeRepeatCommand(int count) {
        sendCommand("object recipe repeat " + count);
    }

    // ═══════════════ NAVIGATION & TELEPORT ═══════════════

    public static void sendJumpToCommand() {
        sendCommand("nav jumpto");
        EditorState.get().showToast(Text.translatable("gui.toast.nav_jumpto").getString(), false);
    }

    public static void sendThruCommand() {
        sendCommand("nav thru");
        EditorState.get().showToast(Text.translatable("gui.toast.nav_thru").getString(), false);
    }

    public static void sendUnstuckCommand() {
        sendCommand("nav unstuck");
        EditorState.get().showToast(Text.translatable("gui.toast.nav_unstuck").getString(), false);
    }

    public static void sendUpCommand(int height) {
        sendCommand("nav up " + Math.max(1, height));
        EditorState.get().showToast(GuiText.tr("gui.toast.nav_up", Math.max(1, height)).getString(), false);
    }

    public static void sendCeilCommand() {
        sendCommand("nav ceil");
        EditorState.get().showToast(Text.translatable("gui.toast.nav_ceil").getString(), false);
    }

    // ═══════════════ JOB CONTROL & SYSTEM ═══════════════

    public static void sendJobsListCommand() {
        sendCommand("sys job list");
    }

    public static void sendJobCancelCommand(String id) {
        if (id != null && !id.isBlank()) {
            sendCommand("sys job cancel " + CommandContextHelper.sanitizeCommandToken(id));
        }
    }

    public static void sendJobPauseCommand(String id) {
        if (id != null && !id.isBlank()) {
            sendCommand("sys job pause " + CommandContextHelper.sanitizeCommandToken(id));
        }
    }

    public static void sendJobResumeCommand(String id) {
        if (id != null && !id.isBlank()) {
            sendCommand("sys job resume " + CommandContextHelper.sanitizeCommandToken(id));
        }
    }

    /** Pause, resume, cancel or stop every running job ({@code action}: pause|resume|cancel|stop). */
    public static void sendJobAllCommand(String action) {
        if (action != null && action.matches("pause|resume|cancel|stop")) sendCommand("sys job " + action + " all");
    }

    /** Connect the external bridge to {@code url} (its first word; empty: the default local address). */
    public static void sendBridgeConnectCommand(String url) {
        String u = url == null || url.isBlank() ? "ws://localhost:3000" : url.trim().split("\\s+")[0];
        sendCommand("sys bridge connect " + u);
        EditorState.get().showToast(Text.translatable("gui.toast.bridge.connecting", u).getString(), false);
    }

    public static void sendBridgeDisconnectCommand() {
        sendCommand("sys bridge disconnect");
        EditorState.get().showToast(Text.translatable("gui.toast.bridge.disconnected").getString(), false);
    }

    public static void sendSysPerfCommand() {
        sendCommand("sys info");
    }

    public static void sendSysThreadsCommand() {
        sendCommand("sys threads");
    }

    public static void sendSysReloadCommand() {
        sendCommand("sys reload");
        EditorState.get().showToast(Text.translatable("gui.toast.sys_reload").getString(), false);
    }

    // ═══════════════ ALIAS & ARGS ═══════════════

    public static void sendAliasSetCommand(String aliasName, String commandString) {
        if (aliasName != null && !aliasName.isBlank() && commandString != null && !commandString.isBlank()) {
            sendCommand("sys alias add " + CommandContextHelper.sanitizeCommandToken(aliasName) + " " + commandString);
        }
    }

    public static void sendAliasListCommand() {
        sendCommand("sys alias list");
    }

    public static void sendAliasDeleteCommand(String aliasName) {
        if (aliasName != null && !aliasName.isBlank()) {
            sendCommand("sys alias remove " + CommandContextHelper.sanitizeCommandToken(aliasName));
        }
    }
}
