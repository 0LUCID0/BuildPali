package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.Case;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.text.Text;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/** Exercises a full lighting pass on a loaded End chunk from a command source with no player selection. */
final class WorldRelightCase implements CommandOutput {
    private static final ChunkPos CHUNK = new ChunkPos(0, 0);
    private static final ChunkTicketType<ChunkPos> TICKET =
        ChunkTicketType.create("buildpali_test_relight", Comparator.comparingLong(ChunkPos::toLong));
    private volatile String feedback = "";
    private int total;
    private boolean accepted;
    private long deadline;
    /** A glowstone put into the chunk behind the light engine's back: only a relight lights the block above it. */
    private BlockPos lamp;
    private BlockState underLamp;
    private int before = -1;

    Case test() {
        return new Case("world.relight_loaded_scope", 66, () -> {
            MinecraftServer server = MinecraftClient.getInstance().getServer();
            server.submitAndJoin(() -> {
                var world = server.getWorld(World.END);
                world.getChunkManager().addTicket(TICKET, CHUNK, 0, CHUNK);
                world.getChunk(CHUNK.x, CHUNK.z);
            });
        }, () -> {
            MinecraftServer server = MinecraftClient.getInstance().getServer();
            server.submitAndJoin(() -> {
                placeUnlitLamp(server.getWorld(World.END));
                start(server);
            });
            deadline = System.nanoTime() + 90_000_000_000L;
        }, () -> {}, () -> !feedback.isEmpty() || !accepted || System.nanoTime() > deadline, () -> {
            MinecraftServer server = MinecraftClient.getInstance().getServer();
            int[] after = {-1};
            server.submitAndJoin(() -> {
                var world = server.getWorld(World.END);
                if (lamp != null) {
                    after[0] = world.getLightLevel(LightType.BLOCK, lamp.up());
                    setBehindTheEngine(world, lamp, underLamp);
                    world.getChunkManager().getLightingProvider().checkBlock(lamp);
                }
                world.getChunkManager().removeTicket(TICKET, CHUNK, 0, CHUNK);
            });
            if (lamp == null || before > 12 || after[0] != 14) {
                return "FAIL light above the unlit glowstone " + lamp + ": " + before + " before, " + after[0] + " after (want under 13, then 14), last feedback=" + feedback;
            }
            List<Integer> counts = countsIn(feedback);
            if (accepted && counts.size() == 2 && counts.getFirst() > 0 && counts.getFirst() + counts.getLast() == total) {
                return "PASS " + counts.getFirst() + "/" + total + " loaded chunks completed without a selection, and a block the engine had not seen is lit";
            }
            return "FAIL started=" + accepted + ", snapshot=" + total + ", last feedback=" + feedback;
        }, 0);
    }

    private void placeUnlitLamp(ServerWorld world) {
        for (int i = 0; i < 256 && lamp == null; i++) {
            int x = i & 15, z = i >> 4;
            BlockPos air = new BlockPos(x, world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z), z);
            // the ground's top block becomes the lamp, so the air above it is in the same, non-empty section
            if (air.getY() > world.getBottomY() && (air.getY() & 15) > 0
                && world.getLightLevel(LightType.BLOCK, air) < 13) lamp = air.down();
        }
        if (lamp == null) return;
        underLamp = world.getBlockState(lamp);
        setBehindTheEngine(world, lamp, Blocks.GLOWSTONE.getDefaultState());
        before = world.getLightLevel(LightType.BLOCK, lamp.up());
    }

    private static void setBehindTheEngine(ServerWorld world, BlockPos at, BlockState state) {
        var chunk = world.getChunk(at.getX() >> 4, at.getZ() >> 4);
        chunk.getSection(chunk.getSectionIndex(at.getY())).setBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15, state);
    }

    private void start(MinecraftServer server) {
        var world = server.getWorld(World.END);
        var chunks = world.getChunkManager();
        int loaded = chunks.getLoadedChunkCount();
        var source = server.getCommandSource().withWorld(world).withOutput(this);
        try {
            var dispatcher = server.getCommandManager().getDispatcher();
            int started = dispatcher.execute("bp world relight", source);
            List<Integer> counts = countsIn(feedback);
            total = counts.size() == 1 ? counts.getFirst() : 0;
            int repeated = dispatcher.execute("bp world relight", source.withSilent());
            accepted = started == 1 && repeated == 0 && total > 0 && total <= loaded && loaded == chunks.getLoadedChunkCount();
            if (accepted) feedback = "";
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            feedback = e.getMessage();
        }
    }

    private static List<Integer> countsIn(String message) {
        String plain = message.replaceAll("§.", "").replace(",", "");
        return Pattern.compile("[0-9]+").matcher(plain).results().map(m -> Integer.parseInt(m.group())).toList();
    }

    @Override public void sendMessage(Text message) { feedback = message.getString(); }
    @Override public boolean shouldReceiveFeedback() { return true; }
    @Override public boolean shouldTrackOutput() { return true; }
    @Override public boolean shouldBroadcastConsoleToOps() { return false; }
}
