package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * 1st-person builder tool modes, flight speed multiplier, and hotbar preset swapper state.
 */
public final class FirstPersonToolMode {

    public enum Mode {
        NONE("gui.builder.mode.none"),
        SCULPT("gui.builder.mode.sculpt"),
        GRAB("gui.builder.mode.grab"),
        MOVE("gui.builder.mode.move"),
        CLONE("gui.builder.mode.clone"),
        STACK("gui.builder.mode.stack"),
        EXTRUDE("gui.builder.mode.extrude"),
        ERASE("gui.builder.mode.erase");

        public final String translationKey;

        Mode(String translationKey) {
            this.translationKey = translationKey;
        }
    }

    public static final float MIN_FLIGHT_SPEED = 0.5f;
    public static final float MAX_FLIGHT_SPEED = 5.0f;
    public static final float FLIGHT_SPEED_STEP = 0.5f;

    private static Mode activeMode = Mode.NONE;
    private static float flightSpeedMultiplier = 1.0f;
    private static int lastSyncedSpeedPct = 100;
    private static float lastObservedFlySpeed = -1f;
    private static int hotbarPresetIndex = -1;

    private FirstPersonToolMode() {}

    public static Mode getActive() {
        return activeMode;
    }

    public static boolean isActionClickMode() {
        return activeMode != Mode.NONE && activeMode != Mode.SCULPT;
    }

    public static void setActive(Mode mode) {
        Mode next = mode == null ? Mode.NONE : mode;
        if (activeMode == next) return;
        Mode previous = activeMode;
        activeMode = next;

        // Sync SculptModeHandler when entering or leaving SCULPT mode
        if (previous == Mode.SCULPT && next != Mode.SCULPT && SculptModeHandler.isActive()) {
            SculptModeHandler.toggle();
        } else if (next == Mode.SCULPT && !SculptModeHandler.isActive()) {
            SculptModeHandler.toggle();
        }
    }

    public static Mode cycle(int delta) {
        Mode[] values = Mode.values();
        int idx = activeMode.ordinal();
        int nextIdx = Math.floorMod(idx + delta, values.length);
        setActive(values[nextIdx]);
        return activeMode;
    }

    public static float getFlightSpeedMultiplier() {
        return flightSpeedMultiplier;
    }

    public static void setFlightSpeedMultiplier(float multiplier) {
        applySpeedMultiplier(multiplier, true);
    }

    /** Called by EditorCameraManager so camera scroll speed also syncs 1st-person and server player speed. */
    public static void syncSpeedFromCamera(float cameraSpeed) {
        applySpeedMultiplier(cameraSpeed, false);
    }

    private static void applySpeedMultiplier(float multiplier, boolean syncCamera) {
        float clamped = Math.max(MIN_FLIGHT_SPEED, Math.min(MAX_FLIGHT_SPEED, multiplier));
        flightSpeedMultiplier = Math.round(clamped * 10f) / 10f;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        EditorState.get().flightSpeed = flightSpeedMultiplier;
        if (syncCamera) {
            EditorCameraManager.setFlightSpeed(flightSpeedMultiplier);
        }
        if (client.player != null) {
            float targetFly = 0.05f * flightSpeedMultiplier;
            client.player.getAbilities().setFlySpeed(targetFly);
            client.player.getAbilities().setWalkSpeed(0.1f * flightSpeedMultiplier);
            lastObservedFlySpeed = targetFly;
            int pct = Math.round(flightSpeedMultiplier * 100f);
            if (pct != lastSyncedSpeedPct) {
                lastSyncedSpeedPct = pct;
                GuiEditorPackets.capSpeed(flightSpeedMultiplier);
            }
        }
    }

    /**
     * Reverse-syncs speed from vanilla PlayerAbilities.flySpeed when changed externally
     * (e.g. by another mod, server plugin, /bp speed, or gamemode switch) without echoing back.
     */
    public static void syncFromPlayerAbilities(MinecraftClient client) {
        if (client == null || client.player == null) {
            return;
        }
        float flySpeed = client.player.getAbilities().getFlySpeed();
        if (lastObservedFlySpeed >= 0f && Math.abs(flySpeed - lastObservedFlySpeed) <= 0.001f) {
            return;
        }
        lastObservedFlySpeed = flySpeed;
        float clamped = Math.max(MIN_FLIGHT_SPEED, Math.min(MAX_FLIGHT_SPEED, flySpeed / 0.05f));
        flightSpeedMultiplier = Math.round(clamped * 10f) / 10f;
        lastSyncedSpeedPct = Math.round(flightSpeedMultiplier * 100f);
        EditorState.get().flightSpeed = flightSpeedMultiplier;
        EditorCameraManager.setFlightSpeed(flightSpeedMultiplier);
    }

    /** Resets connection-scoped observation state on server disconnect. */
    public static void resetConnectionState() {
        activeMode = Mode.NONE;
        lastObservedFlySpeed = -1f;
        lastSyncedSpeedPct = 100;
    }

    public static void adjustFlightSpeed(float delta) {
        setFlightSpeedMultiplier(flightSpeedMultiplier + delta);
    }

    public static int getHotbarPresetIndex() {
        return hotbarPresetIndex;
    }

    /**
     * Cycles through saved PalettePresets and applies up to 9 blocks to the player's creative hotbar.
     *
     * @return the applied preset name, or null if no presets exist
     */
    public static String cycleHotbarPreset(int delta) {
        List<PalettePresetManager.PalettePreset> presets = PalettePresetManager.getAllPresets();
        if (presets.isEmpty()) {
            hotbarPresetIndex = -1;
            return null;
        }
        int nextIdx = hotbarPresetIndex < 0
                ? 0
                : Math.floorMod(hotbarPresetIndex + delta, presets.size());
        return applyHotbarPreset(nextIdx);
    }

    public static String applyHotbarPreset(int index) {
        List<PalettePresetManager.PalettePreset> presets = PalettePresetManager.getAllPresets();
        if (index < 0 || index >= presets.size()) {
            return null;
        }
        hotbarPresetIndex = index;
        PalettePresetManager.PalettePreset preset = presets.get(index);
        applyBlocksToCreativeHotbar(preset.getBlocks());
        return preset.name;
    }

    static void applyBlocksToCreativeHotbar(List<Block> blocks) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || !client.player.isCreative()) {
            return;
        }
        int limit = Math.min(9, blocks.size());
        for (int slot = 0; slot < limit; slot++) {
            Block block = blocks.get(slot);
            if (block == null) continue;
            ItemStack stack = new ItemStack(block.asItem());
            client.player.getInventory().setStack(slot, stack);
            if (client.interactionManager != null) {
                client.interactionManager.clickCreativeStack(stack, 36 + slot);
            }
        }
    }

    /**
     * Executes the currently selected 1st-person selection operation (MOVE, CLONE, STACK, EXTRUDE, ERASE)
     * or starts GRAB when triggered from the context menu or action key.
     */
    public static boolean executeActiveModeAction(MinecraftClient client) {
        if (client == null || client.player == null) return false;
        switch (activeMode) {
            case GRAB -> {
                if (SelectionGrabHandler.isGrabbing()) {
                    SelectionGrabHandler.endGrab();
                } else {
                    double cx = client.getWindow().getWidth() / 2.0;
                    double cy = client.getWindow().getHeight() / 2.0;
                    SelectionGrabHandler.startGrab(cx, cy);
                }
                return true;
            }
            case MOVE -> {
                GuiEditorPackets.bpCommand("edit move 1");
                return true;
            }
            case CLONE -> {
                GuiEditorPackets.bpCommand("edit copy");
                GuiEditorPackets.bpCommand("edit paste");
                return true;
            }
            case STACK -> {
                GuiEditorPackets.bpCommand("edit stack 1");
                return true;
            }
            case EXTRUDE -> {
                GuiEditorPackets.bpCommand("edit extrude 1");
                return true;
            }
            case ERASE -> {
                GuiEditorPackets.bpCommand("edit set air");
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /**
     * Returns compact labels for active capabilities and mirror axes for HUD display.
     */
    public static List<String> getActiveCapabilityTags() {
        EditorState editor = EditorState.get();
        return getActiveCapabilityTags(editor.mirrorX, editor.mirrorY, editor.mirrorZ);
    }

    public static List<String> getActiveCapabilityTags(boolean mirrorX, boolean mirrorY, boolean mirrorZ) {
        List<String> tags = new ArrayList<>();
        if (CapabilityState.noClip) tags.add("NoClip");
        if (CapabilityState.infiniteReach) tags.add("Reach");
        if (CapabilityState.angelPlacement) tags.add("Angel");
        if (CapabilityState.fastPlace) tags.add("Fast");
        if (CapabilityState.bulldozer) tags.add("Bulldoze");
        if (CapabilityState.replaceMode) tags.add("Replace");
        if (CapabilityState.forcePlace) tags.add("Force");
        if (CapabilityState.tinker) tags.add("Tinker");
        if (CapabilityState.noUpdates) tags.add("NoUpd");
        if (CapabilityState.phantom) tags.add("Phantom");

        if (mirrorX || mirrorY || mirrorZ) {
            StringBuilder m = new StringBuilder("Sym:");
            if (mirrorX) m.append('X');
            if (mirrorY) m.append('Y');
            if (mirrorZ) m.append('Z');
            tags.add(m.toString());
        }
        return tags;
    }

    public static Text getActiveModeDisplayText() {
        return Text.translatable(activeMode.translationKey);
    }

    /** Resets static state (intended for unit tests). */
    public static void resetForTests() {
        activeMode = Mode.NONE;
        flightSpeedMultiplier = 1.0f;
        lastSyncedSpeedPct = 100;
        lastObservedFlySpeed = -1f;
        hotbarPresetIndex = -1;
    }
}
