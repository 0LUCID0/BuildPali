package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * Handles region edit, fill, mask, and block mutation commands.
 */
public final class EditCommandHelper {

    private EditCommandHelper() {}

    public static void sendFillCommand(String block) {
        CommandContextHelper.sendCommand(String.format("edit set %s", CommandContextHelper.sanitizeCommandToken(block)));
        EditorState.get().pushJob("Fill: " + block);
        EditorState.get().showToast("§fFill: §b" + block, false);
    }

    public static void sendReplaceCommand(String from, String to) {
        CommandContextHelper.sendCommand(String.format("edit replace %s %s",
            CommandContextHelper.sanitizeCommandToken(from), CommandContextHelper.sanitizeCommandToken(to)));
    }

    public static void sendOverlayCommand(String block) {
        CommandContextHelper.sendCommand(String.format("edit overlay %s", CommandContextHelper.sanitizeCommandToken(block)));
    }

    public static void sendNaturalizeCommand() {
        CommandContextHelper.sendCommand("edit naturalize");
    }

    public static void sendHollowCommand(int thickness) {
        CommandContextHelper.sendCommand(String.format("edit hollow %d", thickness));
    }

    public static void sendWallsCommand(String block) {
        CommandContextHelper.sendCommand(String.format("edit walls %s", CommandContextHelper.sanitizeCommandToken(block)));
    }

    public static void sendFacesCommand(String block) {
        CommandContextHelper.sendCommand(String.format("edit faces %s", CommandContextHelper.sanitizeCommandToken(block)));
    }

    public static void sendStackCommand(int count, String direction) {
        CommandContextHelper.sendCommand(String.format("edit stack %d %s", count, direction));
    }

    public static void sendMoveCommand(int amount, String direction) {
        CommandContextHelper.sendCommand(String.format("edit move %d %s", amount, direction));
    }

    public static void sendSmoothCommand(int iterations) {
        CommandContextHelper.sendCommand(String.format("edit smooth %d", iterations));
    }

    public static void sendDeformCommand(String expr) {
        CommandContextHelper.sendCommand(String.format("edit deform %s", expr));
    }

    public static void sendSetCommand(String pattern) {
        CommandContextHelper.sendCommand(String.format("edit set %s", pattern));
    }

    public static void sendMaskCommand(String expr) {
        CommandContextHelper.sendCommand(String.format("edit mask %s", expr.isEmpty() ? "none" : expr));
    }

    public static void sendMaskClearCommand() {
        CommandContextHelper.sendCommand("edit unmask");
    }

    public static void sendGlobalMaskCommand(String expr) {
        CommandContextHelper.sendCommand(String.format("edit gmask %s", expr.isEmpty() ? "none" : expr));
    }

    public static void sendPatternSetCommand(String pattern) {
        CommandContextHelper.sendCommand(String.format("edit set %s", pattern));
    }

    public static void sendRegionCountCommand(String block) {
        CommandContextHelper.sendCommand(String.format("edit count %s", CommandContextHelper.sanitizeCommandToken(block)));
    }

    public static void sendRegionDistrCommand() {
        CommandContextHelper.sendCommand("edit distr");
    }

    public static void sendRegionDistrDetailedCommand() {
        CommandContextHelper.sendCommand("edit distr -d");
    }

    public static void sendNbtViewerCommand() {
        CommandContextHelper.sendCommand("edit nbt");
    }

    public static void sendQuickStateFlipCommand(String property) {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target != null) {
            CommandContextHelper.sendCommand(String.format("edit flip_state %s %d %d %d", property, target.getX(), target.getY(), target.getZ()));
            EditorState.get().showToast(Text.translatable("gui.toast.edit.flip_state", property).getString(), false);
        } else {
            EditorState.get().showToast(Text.translatable("gui.toast.edit.no_target_block").getString(), true);
        }
    }

    public static void sendSignTextUpdateCommand(String l1, String l2, String l3, String l4) {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target != null) {
            String fullText = String.format("%s|%s|%s|%s", l1, l2, l3, l4);
            CommandContextHelper.sendCommand(String.format("edit sign \"%s\" %d %d %d", fullText, target.getX(), target.getY(), target.getZ()));
            EditorState.get().showToast(Text.translatable("gui.toast.edit.sign_synced").getString(), false);
        } else {
            EditorState.get().showToast(Text.translatable("gui.toast.edit.no_target_sign").getString(), true);
        }
    }
}
