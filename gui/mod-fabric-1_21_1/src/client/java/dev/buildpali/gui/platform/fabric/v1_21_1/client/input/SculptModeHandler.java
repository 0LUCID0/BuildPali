package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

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
        EditorState.get().showToast(active ? net.minecraft.text.Text.translatable("gui.sculpt.mode_on").getString() : net.minecraft.text.Text.translatable("gui.sculpt.mode_off").getString(), false);
    }

    // ── Tick Handler ─────────────────────────────────────────────────────────

    /**
     * Called every client tick. Checks if sculpt should fire a placement command.
     */
    public static void onClientTick(MinecraftClient mc) {
        if (!active) return;
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen != null) return; // GUI open — no sculpting

        if (tickCooldown > 0) { tickCooldown--; return; }

        boolean leftHeld  = mc.options.attackKey.isPressed();
        boolean rightHeld = mc.options.useKey.isPressed();
        if (!leftHeld && !rightHeld) { lastTarget = null; return; }

        // Raytrace to find target block
        BlockPos target = raytrace(mc.player, MAX_RANGE);
        if (target == null) return;

        // Skip if same position as last tick (nothing changed)
        if (target.equals(lastTarget)) return;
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

    private static void fireSculptCommand(MinecraftClient mc,
                                          BlockPos target,
                                          int radius,
                                          String material,
                                          boolean remove) {
        if (useMeshDeform) {
            // ── 메시 변형: 구조화된 C2S 패킷 전송 ─────────────────────────────
            // 책임 분리:
            //   GUI 모듈 (SculptModeHandler): 입력/시각화만 담당 → 파라미터 결정
            //   Core 클라이언트 (SculptPacketSender): 패킷 생성/전송
            //   Core 서버 (BuildPaliCoreFabricMod): 월드 변경 실행
            //
            // Core 모듈과의 컴파일 타임 분리를 위해 리플렉션 사용.
            String op      = remove ? "lower" : "raise";
            String mat     = remove ? "minecraft:air" : sanitize(material);
            String falloff = "cosine";
            try {
                Class<?> senderClass = Class.forName(
                    "dev.buildpali.core.platform.fabric.v1_21_1.client.SculptPacketSender");
                senderClass.getMethod("send",
                    String.class, String.class,
                    net.minecraft.util.math.BlockPos.class,
                    int.class, float.class, String.class)
                    .invoke(null, op, falloff, target, radius, 3.0f, mat);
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
            cmd = String.format("/bp gen deform %s %d 3.0 cosine %s %d %d %d",
                op, radius, material, target.getX(), target.getY(), target.getZ());
        } else {
            cmd = String.format("/bp shape sphere %s %d %d %d %d",
                material, radius, target.getX(), target.getY(), target.getZ());
        }
        net.minecraft.client.network.ClientPlayNetworkHandler net = mc.getNetworkHandler();
        if (net != null) net.sendChatCommand(cmd.substring(1));
    }

    /** Toggles between smooth mesh-deform and hard sphere sculpt. */
    public static void toggleMeshDeform() {
        useMeshDeform = !useMeshDeform;
        EditorState.get().showToast(
            useMeshDeform ? net.minecraft.text.Text.translatable("gui.sculpt.mesh_mode").getString() : net.minecraft.text.Text.translatable("gui.sculpt.sphere_mode").getString(), false);
    }

    public static boolean isUsingMeshDeform() { return useMeshDeform; }

    private static String sanitize(String s) {
        return s == null ? "stone" : s.trim().replace(" ", "_");
    }

    /**
     * Returns the current sculpt material.
     * Reads from the sculpt material field (set via {@link #setSculptMaterial(String)})
     * or falls back to "stone".
     */
    private static volatile String sculptMaterial = "stone";

    public static void setSculptMaterial(String material) {
        sculptMaterial = (material != null && !material.isBlank()) ? material.trim() : "stone";
    }

    public static String getSculptMaterial() {
        return sculptMaterial;
    }
}




