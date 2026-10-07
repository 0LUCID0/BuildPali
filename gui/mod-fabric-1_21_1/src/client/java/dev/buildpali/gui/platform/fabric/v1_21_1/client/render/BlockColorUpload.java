package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.SideKinds;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * Sends the server the block colours of the pack this player uses, so their colour patterns and pictures
 * pick from what they see: on joining a world and again after every resource reload. Textures exist only
 * on the client; the server keeps the table for this player alone (and uses the game's default colours
 * for players who send none).
 */
public final class BlockColorUpload {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui");
    /** Ticks after joining (or a reload) before measuring, so the first frames aren't held up. */
    private static final int DELAY_TICKS = 40;

    private static Object connection;
    private static int sentGeneration = -1;
    private static int wait = DELAY_TICKS;
    private static volatile int sentCount;

    private BlockColorUpload() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(BlockColorUpload::tick);
    }

    private static void tick(MinecraftClient mc) {
        Object now = mc.getNetworkHandler();
        if (now != connection) {
            connection = now;
            sentGeneration = -1;
            wait = DELAY_TICKS;
        }
        if (now == null || mc.world == null || mc.getOverlay() != null) return;
        int gen = BlockFaceTable.generation();
        if (gen == sentGeneration) return;
        if (wait-- > 0) return;
        wait = DELAY_TICKS;
        sentGeneration = gen;   // once per pack, sent or not (a server without BuildPali can't take it)
        long t0 = System.nanoTime();
        String table = tableText();
        boolean sent = send(table);
        if (sent) sentCount++;
        LOGGER.debug("Block colours {} ({} chars, {} ms)", sent ? "sent" : "not sent", table.length(),
            (System.nanoTime() - t0) / 1_000_000);
    }

    /** Measures again and sends on the next ticks (after a pack change the reload does this by itself). */
    public static void resend() {
        sentGeneration = -1;
        wait = 0;
    }

    /** How many tables this client has sent since it started. */
    public static int sentCount() {
        return sentCount;
    }

    /**
     * Every block whose default state is an opaque full cube, with its top, side and bottom faces' colours and
     * how its sides relate, in {@link BlockColorTable}'s text form. The side is the one standing for the four
     * ({@link SideKinds}): a furnace's plain side, not its front.
     */
    public static String tableText() {
        Map<String, int[]> faces = new HashMap<>();
        for (Block b : Registries.BLOCK) {
            BlockState st = b.getDefaultState();
            try {
                if (!st.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) continue;
            } catch (RuntimeException e) {
                continue;
            }
            SideKinds.Sides sides = SideKinds.classify(sides(st));
            int top = rgb(st, Direction.UP), side = rgb(st, SIDES[sides.representative]), bottom = rgb(st, Direction.DOWN);
            if (top < 0 && side < 0 && bottom < 0) continue;
            faces.put(Registries.BLOCK.getId(b).toString(), new int[]{top, side, bottom, sides.kind.ordinal()});
        }
        return BlockColorTable.of(faces).format();
    }

    /** The four sides in {@link SideKinds}' order. */
    public static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /** {@code st}'s four side faces, north, east, south, west. */
    public static FaceFeatures[] sides(BlockState st) {
        FaceFeatures[] f = new FaceFeatures[4];
        for (int i = 0; i < 4; i++) f[i] = BlockFaceTable.face(st, SIDES[i]);
        return f;
    }

    private static int rgb(BlockState st, Direction d) {
        FaceFeatures f = BlockFaceTable.face(st, d);
        return f == null ? -1 : f.rgb;
    }

    /** Hands a table's text to core's sender (by reflection: gui and core are compiled apart). */
    public static boolean send(String table) {
        try {
            Class<?> c = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.client.BlockColorsPacketSender");
            return Boolean.TRUE.equals(c.getMethod("send", String.class).invoke(null, table));
        } catch (Throwable t) {
            return false;
        }
    }
}
