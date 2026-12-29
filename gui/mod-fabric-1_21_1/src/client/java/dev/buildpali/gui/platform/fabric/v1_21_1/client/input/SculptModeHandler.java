package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import java.util.Locale;

/**
 * Client-side Sculpt Mode handler.
 *
 * <p>Sculpt mode lets the player paint blocks onto the world in real-time
 * by holding the left or right mouse button while looking at a surface —
 * exactly like Axiom's sculpt tool.</p>
 *
 * <h3>Behaviour</h3>
 * <ul>
 *   <li>Left mouse held  → place sphere of the selected material at crosshair</li>
 *   <li>Right mouse held → remove sphere (fill with air) at crosshair</li>
 *   <li>Operates at the block the player is looking at (max 8 blocks range)</li>
 *   <li>Rate-limited to once per {@value TICK_INTERVAL} ticks to avoid server spam</li>
 *   <li>Skips if target position unchanged (no redundant commands)</li>
 * </ul>
 *
 * <h3>Integration</h3>
 * Call {@link #onClientTick(MinecraftClient)} from the ClientTickEvents handler.
 * Enable/disable via {@link #setActive(boolean)}.
 *
 * @author BuildPali
 * @since 0.8.0
 */
public final class SculptModeHandler {

    private SculptModeHandler() {}

    // ── Configuration ────────────────────────────────────────────────────────

    /** Send placement commands at most once every N client ticks (~50ms per tick). */
    private static final int TICK_INTERVAL = 5;  // ~250ms
    /** Maximum raytrace distance in blocks for sculpt. */
    private static final float MAX_RANGE = 10.0f;

    /** When true, uses smooth mesh-deform commands instead of hard sphere. */
    private static boolean useMeshDeform = true;

    // ── State ────────────────────────────────────────────────────────────────

    private static boolean active        = false;
    private static int     tickCooldown  = 0;
    private static BlockPos lastTarget   = null;  // avoid re-sending same position

    // ── Public API ───────────────────────────────────────────────────────────

    public static boolean isActive() { return active; }

    public static void setActive(boolean on) {
        active = on;
        lastTarget = null;
        if (on) {
            EditorState.get().brushActive = true;
            EditorState.get().activeTool  = "sculpt";
        } else {
            EditorState.get().brushActive = false;
            if ("sculpt".equals(EditorState.get().activeTool))
                EditorState.get().activeTool = "";
        }
    }

    public static void toggle() {
        setActive(!active);
        EditorState.get().showToast(active ? Text.translatable("gui.sculpt.mode_on").getString() : Text.translatable("gui.sculpt.mode_off").getString(), false);
    }

    // ── Tick Handler ─────────────────────────────────────────────────────────

    /**
     * Called every client tick. Checks if sculpt should fire a placement command.
     */
    private static boolean wasHoldingClick = false;

    /** Sculpt edits sent so far (the editor test harness undoes that many). */
    private static int fired;

    public static int firedCount() {
        return fired;
    }

    public static void onClientTick(MinecraftClient mc) {
        if (!active || ClientPermissionStore.modeLocked()) return;
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen != null) return; // GUI open — no sculpting

        if (tickCooldown > 0) { tickCooldown--; return; }

        boolean leftHeld  = mc.options.attackKey.isPressed();
        boolean rightHeld = mc.options.useKey.isPressed();
        if (!leftHeld && !rightHeld) {
            if (wasHoldingClick) {
                wasHoldingClick = false;
                if (mc.player != null) {
                    mc.player.playSound(SoundEvents.BLOCK_STONE_HIT, 0.4f, 1.4f);
                }
            }
            lastTarget = null;
            return;
        }

        wasHoldingClick = true;

        // Raytrace to find target block
        BlockPos target = raytrace(mc.player, MAX_RANGE);
        if (target == null) return;

        lastTarget   = target;
        tickCooldown = TICK_INTERVAL;

        // Get sculpt parameters from EditorState + brushMaterial stored in system property
        EditorState f  = EditorState.get();
        int    radius  = Math.max(1, f.brushRadius);
        // Material is stored in WorldEditorPanelState; read via thread-local field if set,
        // otherwise fall back to "stone"
        String material = getSculptMaterial();
        boolean remove  = rightHeld;

        // Send command to server
        fireSculptCommand(mc, target, radius, material, remove);
        if (mc.player != null) {
            mc.player.playSound(
                remove ? SoundEvents.BLOCK_GRAVEL_BREAK : SoundEvents.BLOCK_STONE_PLACE,
                0.25f, 1.2f);
        }
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private static BlockPos raytrace(ClientPlayerEntity player, float maxRange) {
        try {
            HitResult hit = player.raycast(maxRange, 0f, false);
            if (hit instanceof BlockHitResult bhr
                    && bhr.getType() != HitResult.Type.MISS) {
                return bhr.getBlockPos();
            }
        } catch (Exception ignored) {}
        return null;
    }

    // ── Brush Modes ─────────────────────────────────────────────────────────

    public static final String[] BRUSH_MODES = {
        "raise", "lower", "smooth", "spike", "flatten", "inflate", "pinch", "carve", "slope_paint", "rock"
    };
    private static int currentBrushModeIndex = 0; // default: raise
    private static float sculptStrength = 3.0f; // default strength: 3.0

    private static String brushShape   = "sphere";
    private static String brushMask    = "";
    private static String brushFalloff = "cosine";

    public static String getBrushShape() { return brushShape; }
    public static void setBrushShape(String shape) {
        brushShape = (shape != null && !shape.isBlank()) ? shape.toLowerCase(Locale.ROOT) : "sphere";
    }

    public static String getBrushMask() { return brushMask; }
    public static void setBrushMask(String mask) {
        brushMask = mask != null ? mask.trim() : "";
    }

    public static String getBrushFalloff() { return brushFalloff; }
    public static void setBrushFalloff(String falloff) {
        brushFalloff = (falloff != null && !falloff.isBlank()) ? falloff.toLowerCase(Locale.ROOT) : "cosine";
    }

    public static float getStrength() {
        return sculptStrength;
    }

    public static void setStrength(float strength) {
        sculptStrength = Math.clamp(strength, 0.5f, 20.0f);
    }

    /**
     * Handles in-game mouse scroll for dynamic brush radius/strength adjustment using
     * {@link ViewportBindings} chords (default: Ctrl+Wheel radius, Shift+Wheel strength).
     *
     * @return true if the scroll event was consumed
     */
    public static boolean handleMouseScroll(double vertical) {
        if (!active) return false;
        EditorState state = EditorState.get();
        int chord = ViewportBindings.chord(3, Screen.hasShiftDown(), Screen.hasControlDown(), Screen.hasAltDown());
        boolean radiusWheel = ViewportBindings.get(state.mouseScheme, state.viewportBindings, ViewportBindings.Action.BRUSH_RADIUS) == chord;
        boolean strengthWheel = ViewportBindings.get(state.mouseScheme, state.viewportBindings, ViewportBindings.Action.BRUSH_STRENGTH) == chord;
        MinecraftClient mc = MinecraftClient.getInstance();

        if (radiusWheel) {
            int delta = (vertical > 0) ? 1 : -1;
            int newRadius = Math.clamp(state.brushRadius + delta, 1, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.brushRadius());
            state.brushRadius = newRadius;
            if (mc.player != null) {
                String str = String.format(Locale.ROOT, "%.1f", sculptStrength);
                mc.player.sendMessage(
                    GuiText.tr("gui.sculpt.hud_status", newRadius, str),
                    true
                );
            }
            return true;
        } else if (strengthWheel) {
            float delta = (vertical > 0) ? 0.5f : -0.5f;
            sculptStrength = Math.clamp(sculptStrength + delta, 0.5f, 20.0f);
            String str = String.format(Locale.ROOT, "%.1f", sculptStrength);
            if (mc.player != null) {
                mc.player.sendMessage(
                    GuiText.tr("gui.sculpt.hud_status", state.brushRadius, str),
                    true
                );
            }
            return true;
        }
        return false;
    }

    public static String getBrushMode() {
        return BRUSH_MODES[currentBrushModeIndex];
    }

    public static void setBrushMode(String mode) {
        if (mode == null) return;
        String m = mode.toLowerCase(Locale.ROOT);
        for (int i = 0; i < BRUSH_MODES.length; i++) {
            if (BRUSH_MODES[i].equals(m)) {
                currentBrushModeIndex = i;
                return;
            }
        }
    }

    public static void cycleBrushMode() {
        currentBrushModeIndex = (currentBrushModeIndex + 1) % BRUSH_MODES.length;
        String mode = getBrushMode();
        String label = Text.translatable("gui.terrain.mesh." + mode).getString();
        EditorState.get().showToast(
            Text.translatable("gui.sculpt.brush_switched", label).getString(), false);
    }

    private static void fireSculptCommand(MinecraftClient mc,
                                          BlockPos target,
                                          int radius,
                                          String material,
                                          boolean remove) {
        fired++;
        if (useMeshDeform) {
            // ── 메시 변형: 구조화된 C2S 패킷 전송 ─────────────────────────────
            String mode = getBrushMode();
            String op;
            if (remove) {
                // Complementary mode for right-click
                op = switch (mode) {
                    case "inflate"     -> "carve";
                    case "carve"       -> "inflate";
                    case "raise"       -> "lower";
                    case "lower"       -> "raise";
                    case "spike"       -> "lower";
                    case "pinch"       -> "inflate";
                    case "slope_paint" -> "slope_paint";
                    case "rock"        -> "carve";
                    default            -> mode;
                };
            } else {
                op = mode;
            }

            boolean isRemovalOp = "carve".equals(op) || "lower".equals(op) || "pinch".equals(op);
            String mat     = isRemovalOp ? "minecraft:air" : sanitize(material);
            String falloff = brushFalloff;
            try {
                Class<?> senderClass = Class.forName(
                    "dev.buildpali.core.platform.fabric.v1_21_1.client.SculptPacketSender");
                try {
                    senderClass.getMethod("send",
                        String.class, String.class,
                        BlockPos.class,
                        int.class, float.class, String.class,
                        String.class, String.class)
                        .invoke(null, op, falloff, target, radius, sculptStrength, mat, brushShape, brushMask);
                } catch (NoSuchMethodException nsme) {
                    // Fallback to 6-arg version if 8-arg not available
                    senderClass.getMethod("send",
                        String.class, String.class,
                        BlockPos.class,
                        int.class, float.class, String.class)
                        .invoke(null, op, falloff, target, radius, sculptStrength, mat);
                }
            } catch (Exception e) {
                // Fallback to command string if core module unavailable
                sendCommandFallback(mc, op, radius, mat, target);
            }
        } else {
            // ── 하드 구형: 레거시 명령어 방식 ─────────────────────────────────
            String mat = remove ? "air" : sanitize(material);
            sendCommandFallback(mc, null, radius, mat, target);
        }
    }

    private static void sendCommandFallback(MinecraftClient mc,
                                             String op,
                                             int radius,
                                             String material,
                                             BlockPos target) {
        String cmd;
        if (op != null) {
            String cmdOp = "slope_paint".equals(op) ? "slopepaint" : op;
            cmd = String.format(Locale.ROOT, "/bp near sculpt %s %d 3.0 cosine %s at=%d,%d,%d",
                cmdOp, radius, material, target.getX(), target.getY(), target.getZ());
        } else {
            cmd = String.format("/bp generate sphere %s %d at=%d,%d,%d",
                material, radius, target.getX(), target.getY(), target.getZ());
        }
        if (mc.getNetworkHandler() != null) GuiEditorPackets.bpCommand(cmd.substring(4));
    }

    /** Toggles between smooth mesh-deform and hard sphere sculpt. */
    public static void toggleMeshDeform() {
        useMeshDeform = !useMeshDeform;
        EditorState.get().showToast(
            useMeshDeform ? Text.translatable("gui.sculpt.mesh_mode").getString() : Text.translatable("gui.sculpt.sphere_mode").getString(), false);
    }

    public static boolean isUsingMeshDeform() { return useMeshDeform; }

    private static String sanitize(String s) {
        if (s == null || s.isBlank()) return "stone";
        return s.trim();
    }

    /**
     * Returns the current sculpt material.
     * Reads from EditorState / WorldEditorPanelState if set, or falls back to "stone".
     */
    private static volatile String sculptMaterial = "stone";

    public static void setSculptMaterial(String material) {
        sculptMaterial = (material != null && !material.isBlank()) ? material.trim() : "stone";
        EditorState ed = EditorState.get();
        if (ed != null) {
            ed.meshDeformMaterial = sculptMaterial;
        }
    }

    public static String getSculptMaterial() {
        EditorState ed = EditorState.get();
        if (ed != null && ed.meshDeformMaterial != null && !ed.meshDeformMaterial.isBlank()) {
            return ed.meshDeformMaterial;
        }
        return sculptMaterial;
    }
}




