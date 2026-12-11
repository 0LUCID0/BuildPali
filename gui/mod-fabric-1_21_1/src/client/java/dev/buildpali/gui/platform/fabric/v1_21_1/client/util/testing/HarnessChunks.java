package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Generates and holds the chunks of every queued case region before the first case, so a slow machine's world
 * generation does not happen inside a case (on a CI runner a region still generating read as void_air and its edits
 * landed nowhere the client could see).
 */
public final class HarnessChunks {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-test");

    /** Not saved with the world (a forced chunk would be): the hold ends with the run. */
    private static final ChunkTicketType<ChunkPos> TICKET =
        ChunkTicketType.create("buildpali_harness", Comparator.comparingLong(ChunkPos::toLong));

    /** Chunks around each region also held: some cases reach past their box (two sites, a 32-block fill). */
    public static final int MARGIN = 1;
    /** How long the whole wait may take before the cases start anyway. */
    public static final long BUDGET_MS = 300_000;
    /** More chunks than this are not held (a run spread over the whole grid would hold too much of the world). */
    public static final int MAX_CHUNKS = 2000;

    private static List<ChunkPos> wanted = List.of();
    private static long started, lastLog;

    private HarnessChunks() {}

    /** Areas off the case grid a case also uses, by case name: {min, max} corners, worked out when the run starts. */
    private static final Map<String, Supplier<BlockPos[]>> ALSO = new HashMap<>();

    /** A case that builds outside its own region names the area here (from its {@code add}), so it is held too. */
    public static void alsoHold(String caseName, Supplier<BlockPos[]> corners) {
        ALSO.put(caseName, corners);
    }

    /** Holds every chunk the cases' regions span (plus {@link #MARGIN}) on the server; starts the clock. */
    public static void request(MinecraftServer server, List<EditorInteractionTestHarness.Case> cases) {
        Set<ChunkPos> set = new LinkedHashSet<>();
        Set<Integer> regions = new LinkedHashSet<>();
        int r = EditorInteractionTestHarness.REGION;
        for (var c : cases) {
            if (regions.add(c.region())) {
                BlockPos min = EditorInteractionTestHarness.regionMin(c.region());
                addArea(set, min, min.add(r - 1, 0, r - 1));
            }
            var also = ALSO.get(c.name());
            if (also != null) {
                BlockPos[] box = also.get();
                addArea(set, box[0], box[1]);
            }
        }
        started = lastLog = System.currentTimeMillis();
        if (server == null || set.isEmpty() || set.size() > MAX_CHUNKS) {
            if (set.size() > MAX_CHUNKS) LOGGER.info("[EditorTest] {} region chunks: too many to hold, generating as cases go", set.size());
            wanted = List.of();
            return;
        }
        wanted = new ArrayList<>(set);
        List<ChunkPos> hold = wanted;
        server.execute(() -> {
            var chunks = server.getOverworld().getChunkManager();
            for (ChunkPos p : hold) chunks.addTicket(TICKET, p, 0, p);
        });
        LOGGER.info("[EditorTest] holding {} chunks of {} case regions", wanted.size(), regions.size());
    }

    private static void addArea(Set<ChunkPos> set, BlockPos min, BlockPos max) {
        for (int cx = (min.getX() >> 4) - MARGIN; cx <= (max.getX() >> 4) + MARGIN; cx++)
            for (int cz = (min.getZ() >> 4) - MARGIN; cz <= (max.getZ() >> 4) + MARGIN; cz++)
                set.add(new ChunkPos(cx, cz));
    }

    /** True once every held chunk is fully generated on the server, or the budget is spent. Polled; cheap. */
    public static boolean ready() {
        if (wanted.isEmpty()) return true;
        List<ChunkPos> check = wanted;
        int loaded = HarnessWorld.onServer(sv -> {
            var chunks = sv.getOverworld().getChunkManager();
            int n = 0;
            // generated to the end: isChunkLoaded is true as soon as the ticket raises the level, before generation
            // (a CI run was told 386 chunks were ready after 0.7 s, then the server fell 72 s behind making them)
            for (ChunkPos p : check) if (chunks.getWorldChunk(p.x, p.z) != null) n++;
            return n;
        }, -1);
        long now = System.currentTimeMillis();
        if (loaded == check.size()) {
            LOGGER.info("[EditorTest] {} case-region chunks ready after {} ms", loaded, now - started);
            wanted = List.of();
            return true;
        }
        if (now - started > BUDGET_MS) {
            LOGGER.warn("[EditorTest] only {} of {} case-region chunks after {} s: starting anyway", loaded, check.size(), BUDGET_MS / 1000);
            wanted = List.of();
            return true;
        }
        if (now - lastLog > 10_000) {
            LOGGER.info("[EditorTest] case-region chunks: {} of {} loaded", loaded, check.size());
            lastLog = now;
        }
        return false;
    }
}
