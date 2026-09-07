package dev.buildpali.gui.platform.fabric.v1_21_1.client.hud;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.VerificationStore;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tracks schematic verification progress in real time.
 *
 * @author BuildPali
 * @since 0.9.0
 */
public final class SchematicProgressTracker {

    private SchematicProgressTracker() {}

    private static final int RECHECK_TICKS = 20;
    private static final int MAX_RANGE_SQ  = 128 * 128;

    public static final class Progress {
        public final int total, correct, wrong, missing;
        public final List<String[]> topMissing;

        public Progress(int total, int correct, int wrong, int missing,
                        List<String[]> topMissing) {
            this.total = total; this.correct = correct;
            this.wrong = wrong; this.missing = missing;
            this.topMissing = Collections.unmodifiableList(topMissing);
        }

        public float completionPercent() {
            return total == 0 ? 100f : correct * 100f / total;
        }
        public boolean isComplete()  { return wrong == 0 && missing == 0; }
        public static final Progress EMPTY =
            new Progress(0, 0, 0, 0, Collections.emptyList());
    }

    private static final AtomicReference<Progress> CACHE =
        new AtomicReference<>(Progress.EMPTY);
    private static int recheckCountdown = 0;

    public static Progress getProgress() { return CACHE.get(); }
    public static void invalidate()      { recheckCountdown = 0; }

    public static void onClientTick() {
        if (!VerificationStore.isActive()) {
            CACHE.set(Progress.EMPTY);
            return;
        }
        if (--recheckCountdown > 0) return;
        recheckCountdown = RECHECK_TICKS;

        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world  = mc != null ? mc.world : null;
        if (world == null || mc.player == null) return;
        rescan(world, mc.player.getBlockPos());
    }

    private static void rescan(ClientWorld world, BlockPos playerPos) {
        BlockPos anchor                    = VerificationStore.getAnchor();
        Map<BlockPos, Integer> expectedMap = VerificationStore.getBlocks();
        if (anchor == null || expectedMap.isEmpty()) { CACHE.set(Progress.EMPTY); return; }

        int total = 0, correct = 0, wrong = 0, missing = 0;
        Map<String, Integer> missingByMat = new LinkedHashMap<>();

        for (Map.Entry<BlockPos, Integer> entry : expectedMap.entrySet()) {
            BlockPos worldPos = anchor.add(entry.getKey());
            long dx = worldPos.getX() - playerPos.getX();
            long dy = worldPos.getY() - playerPos.getY();
            long dz = worldPos.getZ() - playerPos.getZ();
            if (dx*dx + dy*dy + dz*dz > MAX_RANGE_SQ) continue;

            Block expected = Block.STATE_IDS.get(entry.getValue()) != null
                ? Block.STATE_IDS.get(entry.getValue()).getBlock() : Blocks.AIR;
            if (expected == Blocks.AIR) continue;
            total++;

            VerificationStore.MatchResult result =
                VerificationStore.compare(entry.getValue(), world.getBlockState(worldPos));

            switch (result) {
                case CORRECT -> correct++;
                case MISSING -> { missing++; tally(missingByMat, expected); }
                case WRONG   -> { wrong++;   tally(missingByMat, expected); }
            }
        }

        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(missingByMat.entrySet());
        sorted.sort((a, b) -> b.getValue() - a.getValue());

        List<String[]> top = new ArrayList<>();
        for (int i = 0; i < Math.min(8, sorted.size()); i++)
            top.add(new String[]{ sorted.get(i).getKey(), String.valueOf(sorted.get(i).getValue()) });

        CACHE.set(new Progress(total, correct, wrong, missing, top));
    }

    private static void tally(Map<String, Integer> map, Block block) {
        String name = Registries.BLOCK.getId(block).getPath();
        if (name.length() > 18) name = name.substring(0, 16) + "…";
        map.merge(name, 1, Integer::sum);
    }
}
