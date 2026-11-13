package dev.buildpali.core.platform.fabric.v1_21_1.client;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;


import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client-side packet sender for sculpt/mesh-deform actions.
 *
 * <p>This class lives in the <em>core</em> client module so it can directly
 * reference {@link dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload}
 * and {@link net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking}.</p>
 *
 * <p>The GUI module ({@code SculptModeHandler}) invokes this via reflection to
 * maintain the compile-time isolation between the two modules:</p>
 *
 * <pre>
 * Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.client.SculptPacketSender")
 *     .getMethod("send", String.class, String.class, BlockPos.class, int.class, float.class, String.class)
 *     .invoke(null, op, falloff, center, radius, strength, material);
 * </pre>
 *
 * <h3>Responsibility boundaries</h3>
 * <ul>
 *   <li><strong>GUI module (SculptModeHandler)</strong> — collects inputs,
 *       rate-limits, determines op/params, calls this sender.</li>
 *   <li><strong>Core client (SculptPacketSender)</strong> — builds and sends
 *       the structured C2S packet, hides network API.</li>
 *   <li><strong>Core server (BuildPaliCoreFabricMod)</strong> — receives packet,
 *       validates, executes deformation, modifies world.</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.8.0
 */
public final class SculptPacketSender {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-client");

    private SculptPacketSender() {}

    /**
     * Sends a sculpt action to the server via a structured C2S packet.
     *
     * @param op       operation: "raise", "lower", "smooth", "spike", "flatten"
     * @param falloff  falloff curve: "cosine", "gaussian", "linear", "sharp"
     * @param center   target block position
     * @param radius   brush radius
     * @param strength deformation strength
     * @param material block ID to place
     */
    public static void send(String op, String falloff, BlockPos center,
                            int radius, float strength, String material) {
        send(op, falloff, center, radius, strength, material, "sphere", "");
    }

    /**
     * Sends a sculpt action with specific brush shape and mask filter to the server.
     */
    public static void send(String op, String falloff, BlockPos center,
                            int radius, float strength, String material,
                            String shape, String mask) {
        try {
            ClientPlayNetworking.send(
                new SculptActionPayload(
                    op, falloff, center, radius, strength, material, shape, mask));
        } catch (Exception failure) {
            LOG.debug("Could not send the sculpt action", failure);
        }
    }
}

