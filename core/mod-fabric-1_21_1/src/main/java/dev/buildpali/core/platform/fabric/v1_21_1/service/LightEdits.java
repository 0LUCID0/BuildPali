package dev.buildpali.core.platform.fabric.v1_21_1.service;

import java.io.IOException;
import java.io.DataOutputStream;
import java.io.DataInputStream;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.KeptSteps;
import dev.buildpali.core.logic.history.PlatformChangeSet;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket;
import net.minecraft.util.math.ChunkPos;
import java.util.BitSet;
import java.util.concurrent.TimeUnit;

/**
 * FastAsyncWorldEdit's //setblocklight, //setskylight and //removelighting: the stored light level
 * of each block in a box, set outright. Each light section it touches is copied, changed and handed
 * back to the light engine the way chunk light data arrives (enqueueSectionData), which puts it in
 * place on the engine's next pass and sends it to the players watching. The old levels are kept,
 * so undo puts them back — which FAWE doesn't do.
 *
 * <p>The game works light out for itself: a level set here holds until something nearby changes and
 * the engine rechecks that spot ({@code /bp world relight} works all of it out again). A section
 * with no light data yet (untouched empty sky) can't take a level and is skipped. Server thread only.</p>
 */
public final class LightEdits {

    /** Its steps' name in the history files. */
    public static final String KIND = "light";

    private LightEdits() {}

    /** A step read back from its file. */
    public static PlatformChangeSet read(String id, String description, String sourceId, long time, DataInputStream in) throws IOException {
        ServerWorld world = KeptSteps.world(in.readUTF());
        LightType type = in.readBoolean() ? LightType.SKY : LightType.BLOCK;
        List<Cell> cells = new ArrayList<>();
        for (int i = in.readInt(); i > 0; i--) cells.add(new Cell(in.readLong(), in.readByte(), in.readByte()));
        return new LightChangeSet(id, time, world, sourceId, type, cells);
    }

    /** One block's level before and after. */
    private record Cell(long pos, byte before, byte after) {}

    /** What {@link #set} did: the change (null if nothing changed) and how many blocks had no light data. */
    public record Result(ChangeSet change, int changed, int skipped) {}

    /** Every block of [min, max] (clamped to the world's height) to {@code level} of {@code type} light. */
    public static Result set(ServerWorld world, String sourceId, BlockPos3i min, BlockPos3i max, LightType type, int level) {
        var view = world.getChunkManager().getLightingProvider().get(type);
        int lo = Math.max(world.getBottomY(), Math.min(min.getY(), max.getY()));
        int hi = Math.min(world.getTopY() - 1, Math.max(min.getY(), max.getY()));
        Map<Long, ChunkNibbleArray> sections = new LinkedHashMap<>();
        List<Cell> cells = new ArrayList<>();
        int skipped = 0;
        for (int x = Math.min(min.getX(), max.getX()); x <= Math.max(min.getX(), max.getX()); x++) {
            for (int z = Math.min(min.getZ(), max.getZ()); z <= Math.max(min.getZ(), max.getZ()); z++) {
                for (int y = lo; y <= hi; y++) {
                    long key = ChunkSectionPos.asLong(x >> 4, y >> 4, z >> 4);
                    ChunkNibbleArray arr = sections.computeIfAbsent(key, k -> {
                        ChunkNibbleArray now = view.getLightSection(ChunkSectionPos.from(k));
                        return now == null ? null : now.copy();
                    });
                    if (arr == null) {
                        skipped++;
                        continue;
                    }
                    int old = arr.get(x & 15, y & 15, z & 15);
                    if (old == level) continue;
                    arr.set(x & 15, y & 15, z & 15, level);
                    cells.add(new Cell(BlockPos.asLong(x, y, z), (byte) old, (byte) level));
                }
            }
        }
        if (cells.isEmpty()) return new Result(null, 0, skipped);
        hand(world, type, sections);
        return new Result(new LightChangeSet(world, sourceId, type, cells), cells.size(), skipped);
    }

    /** Hands the changed sections to the light engine, and tells the players watching once it has them. */
    private static void hand(ServerWorld world, LightType type, Map<Long, ChunkNibbleArray> sections) {
        // a Starlight engine (ScalableLux, Moonrise) keeps its own arrays and drops section data handed to it:
        // written there, at once, and sent
        if (StarlightLightWriter.write(world, type, sections)) {
            send(world, type, sections);
            return;
        }
        var provider = world.getChunkManager().getLightingProvider();
        for (Map.Entry<Long, ChunkNibbleArray> e : sections.entrySet()) {
            if (e.getValue() != null) provider.enqueueSectionData(type, ChunkSectionPos.from(e.getKey()), e.getValue());
        }
        resyncWhenPlaced(world, type, sections, 40);
    }

    /**
     * The engine sends light itself only to players at the edge of their view (clients light block
     * changes themselves), so a level set outright never reached anyone close by. Once the engine holds
     * the new sections (its pass runs on its own thread), send them to everyone watching.
     */
    private static void resyncWhenPlaced(ServerWorld world, LightType type, Map<Long, ChunkNibbleArray> sections, int tries) {
        Runnable check = () -> world.getServer().execute(() -> {
            var view = world.getChunkManager().getLightingProvider().get(type);
            boolean placed = true;
            for (Map.Entry<Long, ChunkNibbleArray> e : sections.entrySet()) {
                if (e.getValue() != null && view.getLightSection(ChunkSectionPos.from(e.getKey())) != e.getValue()) {
                    placed = false;
                    break;
                }
            }
            if (!placed && tries > 0) resyncWhenPlaced(world, type, sections, tries - 1);
            else send(world, type, sections);
        });
        var scheduler = CommandServices.getSharedScheduler();
        if (scheduler != null) scheduler.schedule(check, 50, TimeUnit.MILLISECONDS);
        else check.run();
    }

    private static void send(ServerWorld world, LightType type, Map<Long, ChunkNibbleArray> sections) {
        var provider = world.getChunkManager().getLightingProvider();
        Map<Long, BitSet> byChunk = new LinkedHashMap<>();
        for (Map.Entry<Long, ChunkNibbleArray> e : sections.entrySet()) {
            if (e.getValue() == null) continue;
            ChunkSectionPos sp = ChunkSectionPos.from(e.getKey());
            byChunk.computeIfAbsent(ChunkPos.toLong(sp.getSectionX(), sp.getSectionZ()), k -> new BitSet())
                .set(sp.getSectionY() - provider.getBottomY());
        }
        for (Map.Entry<Long, BitSet> e : byChunk.entrySet()) {
            var chunk = new ChunkPos(e.getKey());
            var packet = new LightUpdateS2CPacket(chunk, provider,
                type == LightType.SKY ? e.getValue() : null, type == LightType.BLOCK ? e.getValue() : null);
            for (var player : world.getChunkManager().chunkLoadingManager.getPlayersWatchingChunk(chunk, false)) {
                player.networkHandler.sendPacket(packet);
            }
        }
    }

    /** The recorded levels: revert writes each block's old level, apply its new one. */
    private static final class LightChangeSet implements PlatformChangeSet {
        private final String id;

        @Override public String getId() { return id; }

        private final ServerWorld world;
        private final String sourceId;
        private final LightType type;
        private final List<Cell> cells;
        private final long time;

        LightChangeSet(ServerWorld world, String sourceId, LightType type, List<Cell> cells) {
            this(EditIds.next(), System.currentTimeMillis(), world, sourceId, type, cells);
        }

        LightChangeSet(String id, long time, ServerWorld world, String sourceId, LightType type, List<Cell> cells) {
            this.id = id;
            this.time = time;
            this.world = world;
            this.sourceId = sourceId;
            this.type = type;
            this.cells = cells;
        }

        @Override public int size() { return cells.size(); }
        @Override public void apply(WorldAccess ignored) { write(false); }
        @Override public void revert(WorldAccess ignored) { write(true); }
        @Override public long getTimestampMillis() { return time; }
        @Override public String getDescription() { return "Set " + (type == LightType.SKY ? "sky" : "block") + " light"; }
        @Override public String getSourceId() { return sourceId; }

        @Override public String kind() { return KIND; }

        @Override
        public void write(DataOutputStream out) throws IOException {
            out.writeUTF(world.getRegistryKey().getValue().toString());
            out.writeBoolean(type == LightType.SKY);
            out.writeInt(cells.size());
            for (Cell c : cells) {
                out.writeLong(c.pos());
                out.writeByte(c.before());
                out.writeByte(c.after());
            }
        }

        private void write(boolean undo) {
            Runnable run = () -> {
                var view = world.getChunkManager().getLightingProvider().get(type);
                Map<Long, ChunkNibbleArray> sections = new LinkedHashMap<>();
                for (Cell c : cells) {
                    int x = BlockPos.unpackLongX(c.pos()), y = BlockPos.unpackLongY(c.pos()), z = BlockPos.unpackLongZ(c.pos());
                    ChunkNibbleArray arr = sections.computeIfAbsent(ChunkSectionPos.asLong(x >> 4, y >> 4, z >> 4), k -> {
                        ChunkNibbleArray now = view.getLightSection(ChunkSectionPos.from(k));
                        return now == null ? null : now.copy();
                    });
                    if (arr != null) arr.set(x & 15, y & 15, z & 15, undo ? c.before() : c.after());
                }
                hand(world, type, sections);
            };
            var server = world.getServer();
            if (server.isOnThread()) run.run();
            else server.execute(run);
        }
    }
}
