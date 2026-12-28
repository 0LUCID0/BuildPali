package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MacroManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import java.util.regex.Pattern;

/**
 * Shared context and transport utility for client-side command dispatching.
 */
public final class CommandContextHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger(CommandContextHelper.class);
    public static final String COMMAND_PREFIX = "/bp ";

    private CommandContextHelper() {}

    /**
     * Returns the BlockPos currently targeted in the 3D viewport or crosshair raytrace.
     * Prioritizes the 3D editor viewport cursor so commands never execute relative to
     * the player's physical avatar. Returns null if no block is targeted.
     */
    public static BlockPos getCrosshairTarget() {
        BlockPos vpPos = ViewportRaycastManager.getTargetBlockPos();
        if (vpPos != null) return vpPos;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return null;
        HitResult hit = client.crosshairTarget;
        if (hit instanceof BlockHitResult bhr && bhr.getType() != HitResult.Type.MISS) {
            return bhr.getBlockPos();
        }
        return null;
    }

    /**
     * Formats the crosshair target coordinates as "x y z".
     * Returns an empty string if no block is targeted.
     */
    public static String crosshairCoords() {
        BlockPos pos = getCrosshairTarget();
        if (pos != null) return pos.getX() + " " + pos.getY() + " " + pos.getZ();
        return "";
    }

    /** Formats the crosshair target coordinate option as {@code " at=x,y,z"} or {@code ""}. */
    public static String crosshairAtOption() {
        BlockPos pos = getCrosshairTarget();
        if (pos != null) return " at=" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
        return "";
    }

    private static final Pattern SAFE_TOKEN_PATTERN =
            Pattern.compile("[^a-zA-Z0-9_\\-.:/%>]");

    /**
     * Sanitizes input token to prevent command injection or malformed parameters.
     */
    public static String sanitizeCommandToken(String input) {
        return input == null ? "" : SAFE_TOKEN_PATTERN.matcher(input.trim()).replaceAll("_");
    }

    /**
     * A pattern or mask as one command word: whitespace and control characters go, everything
     * the syntax uses stays ({@code 50%stone,30%dirt}, {@code ^stairs}, {@code #existing},
     * {@code oak_stairs[facing=east]}). {@link #sanitizeCommandToken} is for names and ids only.
     */
    public static String patternToken(String input) {
        return input == null ? "" : input.replaceAll("[\\s\\p{Cntrl}]+", "");
    }

    /**
     * Sends a raw BuildPali command to the connected server.
     */
    public static void sendCommand(String command) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) {
            LOGGER.warn("Cannot send command: no player connected");
            return;
        }

        ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
        if (networkHandler == null) {
            LOGGER.warn("Cannot send command: not connected to server");
            return;
        }

        // as a packet the server runs as the player, not a chat line: the GUI doesn't type in
        // chat (72 call sites did, filling the player's chat history with /bp lines)
        GuiEditorPackets.bpCommand(command);

        MacroManager.onCommandSent(command);
    }

    /** A slider's {@code percent} as commands write a share: 30 is {@code 0.3}. */
    public static String ratio(double percent) {
        return java.math.BigDecimal.valueOf(percent).movePointLeft(2).stripTrailingZeros().toPlainString();
    }
}
