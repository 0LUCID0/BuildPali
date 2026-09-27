package dev.buildpali.gui.integration;

/**
 * Bridge layer for region and block edit operations.
 */
public class EditCommandBridge extends SystemCommandHelper {

    protected EditCommandBridge() {}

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
}
