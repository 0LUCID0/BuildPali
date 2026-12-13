package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.text.Text;

/**
 * Helper for System, Schematic, Object, and Navigation commands.
 */
public final class SystemCommandHelper {

    private SystemCommandHelper() {}

    // ═══════════════ SCHEMATICS ═══════════════

    public static void sendSchematicSaveCommand(String name) {
        CommandContextHelper.sendCommand(String.format("schematic save %s", CommandContextHelper.sanitizeCommandToken(name)));
    }

    public static void sendSchematicLoadCommand(String name) {
        CommandContextHelper.sendCommand(String.format("schematic load %s", CommandContextHelper.sanitizeCommandToken(name)));
    }

    public static void sendSchematicListCommand() {
        CommandContextHelper.sendCommand("schematic list");
    }

    public static void sendSchematicDeleteCommand(String name) {
        CommandContextHelper.sendCommand(String.format("schematic delete %s", CommandContextHelper.sanitizeCommandToken(name)));
    }

    public static void sendVerifyStartCommand(String fileName) {
        if (fileName == null || fileName.isBlank()) return;
        CommandContextHelper.sendCommand("schematic verify start " + CommandContextHelper.sanitizeCommandToken(fileName));
        EditorState.get().verifyActive = true;
        EditorState.get().verifyFileName = fileName;
        EditorState.get().showToast(Text.translatable("gui.toast.verify_start", fileName).getString(), false);
    }

    public static void sendVerifyStopCommand() {
        CommandContextHelper.sendCommand("schematic verify stop");
        EditorState.get().verifyActive = false;
        EditorState.get().verifyFileName = "";
        EditorState.get().showToast(Text.translatable("gui.toast.verify_stop").getString(), false);
    }

    // ═══════════════ OBJECT COMMANDS ═══════════════

    public static void sendObjectScanCommand(int radius) {
        CommandContextHelper.sendCommand("object scan " + radius);
    }

    public static void sendObjectTargetCommand() {
        CommandContextHelper.sendCommand("object target");
    }

    public static void sendObjectNextCommand() {
        CommandContextHelper.sendCommand("object next");
    }

    public static void sendObjectPrevCommand() {
        CommandContextHelper.sendCommand("object prev");
    }

    public static void sendObjectSelectCommand(String id) {
        CommandContextHelper.sendCommand("object select " + id);
    }

    public static void sendObjectDeselectCommand() {
        CommandContextHelper.sendCommand("object deselect");
    }

    public static void sendObjectInfoCommand() {
        CommandContextHelper.sendCommand("object info");
    }

    public static void sendObjectMoveCommand(int dx, int dy, int dz, boolean isCopy) {
        CommandContextHelper.sendCommand("object move " + dx + " " + dy + " " + dz + (isCopy ? " -c" : ""));
    }

    public static void sendObjectRotateCommand(int deg) {
        CommandContextHelper.sendCommand("object rotate " + deg);
    }

    public static void sendObjectFlipCommand(String axis) {
        CommandContextHelper.sendCommand("object flip " + axis);
    }

    public static void sendObjectCloneCommand() {
        CommandContextHelper.sendCommand("object clone");
    }

    public static void sendObjectDeleteCommand() {
        CommandContextHelper.sendCommand("object delete");
    }

    public static void sendObjectReplaceCommand(String from, String to) {
        CommandContextHelper.sendCommand("object replace " + from + " " + to);
    }

    public static void sendObjectRecipeRepeatCommand(int count) {
        CommandContextHelper.sendCommand("object recipe repeat " + count);
    }

    // ═══════════════ NAVIGATION & TELEPORT ═══════════════

    public static void sendJumpToCommand() {
        CommandContextHelper.sendCommand("navigate jumpto");
        EditorState.get().showToast(Text.translatable("gui.toast.nav_jumpto").getString(), false);
    }

    public static void sendThruCommand() {
        CommandContextHelper.sendCommand("navigate through");
        EditorState.get().showToast(Text.translatable("gui.toast.nav_thru").getString(), false);
    }

    public static void sendUnstuckCommand() {
        CommandContextHelper.sendCommand("navigate unstuck");
        EditorState.get().showToast(Text.translatable("gui.toast.nav_unstuck").getString(), false);
    }

    public static void sendUpCommand(int height) {
        CommandContextHelper.sendCommand("navigate up " + Math.max(1, height));
        EditorState.get().showToast(GuiText.tr("gui.toast.nav_up", Math.max(1, height)).getString(), false);
    }

    public static void sendCeilCommand() {
        CommandContextHelper.sendCommand("navigate ceil");
        EditorState.get().showToast(Text.translatable("gui.toast.nav_ceil").getString(), false);
    }

    // ═══════════════ JOB CONTROL & SYSTEM ═══════════════

    public static void sendJobsListCommand() {
        CommandContextHelper.sendCommand("system job list");
    }

    public static void sendJobCancelCommand(String id) {
        if (id != null && !id.isBlank()) {
            CommandContextHelper.sendCommand("system job cancel " + CommandContextHelper.sanitizeCommandToken(id));
        }
    }

    public static void sendJobPauseCommand(String id) {
        if (id != null && !id.isBlank()) {
            CommandContextHelper.sendCommand("system job pause " + CommandContextHelper.sanitizeCommandToken(id));
        }
    }

    public static void sendJobResumeCommand(String id) {
        if (id != null && !id.isBlank()) {
            CommandContextHelper.sendCommand("system job resume " + CommandContextHelper.sanitizeCommandToken(id));
        }
    }

    public static void sendJobAllCommand(String action) {
        if (action != null && action.matches("pause|resume|cancel|stop")) {
            CommandContextHelper.sendCommand("system job " + action + " all");
        }
    }

    public static void sendBridgeConnectCommand(String url) {
        String u = url == null || url.isBlank() ? "ws://localhost:3000" : url.trim().split("\\s+")[0];
        CommandContextHelper.sendCommand("system bridge connect " + u);
        EditorState.get().showToast(Text.translatable("gui.toast.bridge.connecting", u).getString(), false);
    }

    public static void sendBridgeDisconnectCommand() {
        CommandContextHelper.sendCommand("system bridge disconnect");
        EditorState.get().showToast(Text.translatable("gui.toast.bridge.disconnected").getString(), false);
    }

    public static void sendSysPerfCommand() {
        CommandContextHelper.sendCommand("system info");
    }

    public static void sendSysThreadsCommand() {
        CommandContextHelper.sendCommand("system threads");
    }

    public static void sendSysReloadCommand() {
        CommandContextHelper.sendCommand("system reload");
        EditorState.get().showToast(Text.translatable("gui.toast.sys_reload").getString(), false);
    }

    // ═══════════════ ALIAS & ARGS ═══════════════

    public static void sendAliasSetCommand(String aliasName, String commandString) {
        if (aliasName != null && !aliasName.isBlank() && commandString != null && !commandString.isBlank()) {
            CommandContextHelper.sendCommand("system alias add " + CommandContextHelper.sanitizeCommandToken(aliasName) + " " + commandString);
        }
    }

    public static void sendAliasListCommand() {
        CommandContextHelper.sendCommand("system alias list");
    }

    public static void sendAliasDeleteCommand(String aliasName) {
        if (aliasName != null && !aliasName.isBlank()) {
            CommandContextHelper.sendCommand("system alias delete " + CommandContextHelper.sanitizeCommandToken(aliasName));
        }
    }
}
