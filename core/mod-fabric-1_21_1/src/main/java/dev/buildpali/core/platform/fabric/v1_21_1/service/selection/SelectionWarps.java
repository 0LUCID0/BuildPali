package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.mask.MaskBinding;

/**
 * Whole-selection edits from Axiom's windows that read the world as they go: Palette
 * Replace (several from→to at once), Distort Selection (a noise warp) and Shatter. Each runs as the
 * player's next job, through one session — one undo.
 */
public final class SelectionWarps {

    /** Most blocks either may look at (the selection's box). */
    public static final long MAX_VOLUME = 2_000_000L;

    private SelectionWarps() {}

    private record Mapping(Mask from, Pattern to) {}

    /**
     * Palette Replace: {@code mapping} is "from>to; from>to; ..." — each block takes the first
     * mapping whose mask ("stone", "#solid", "oak_log,birch_log") matches it; "^type" keeps
     * its states.
     */
    public static void paletteReplace(ServerPlayerEntity player, String mapping) {
        List<Mapping> maps = new ArrayList<>();
        for (String pair : (mapping == null ? "" : mapping).split("[;\\n]")) {   // masks and patterns keep their commas
            int gt = pair.indexOf('>');
            if (gt <= 0 || gt == pair.length() - 1) continue;
            String from = pair.substring(0, gt).trim(), to = pair.substring(gt + 1).trim();
            try {
                Mask mask = MaskParser.parse(from);
                // ^spruce_stairs keeps the state: the session hands the pattern the current block
                maps.add(new Mapping(mask, PatternParser.parse(to, ShapeBlockResolver::resolveBlock)));
            } catch (RuntimeException e) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.palette_replace.bad_pair", "pair", pair, "error", e), false);
                return;
            }
        }
        if (maps.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.palette_replace.usage"), false);
            return;
        }
        final boolean[] bound = {false};
        run(player, (session, world, sel, pos) -> {
            if (!bound[0]) {   // masks like >stone or #surface read the world
                for (Mapping m : maps) {
                    MaskBinding.bind(m.from(), world, sel.getMin(), sel.getMax(), sel.getMin(),
                        player.getUuidAsString());
                }
                bound[0] = true;
            }
            Block cur = world.getBlock(pos);
            String id = cur == null ? "minecraft:air" : cur.getId();
            for (Mapping m : maps) {
                if (!m.from().test(pos, id)) continue;
                session.setBlockWithPattern(pos, m.to(), cur);
                return;
            }
        });
    }

    /**
     * Palette Replace's count: every block in the selection (its shape, not just its box) by id, air left out, sent back
     * as "id count" lines, commonest first (a registry_ids reply of kind "palette_count"). A job in the player's queue,
     * so it counts after the edits before it; read only.
     */
    public static void paletteCount(ServerPlayerEntity player) {
        SessionEditRunner.inOrder(player, () -> {
            var sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.no_selection")), false);
                return null;
            }
            BlockPos3i min = sel.getMin(), max = sel.getMax();
            long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
            if (volume > MAX_VOLUME) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.too_big", "volume", volume, "max", MAX_VOLUME), false);
                return null;
            }
            FabricWorldAccess world = new FabricWorldAccess(player.getServerWorld());
            java.util.Map<String, Integer> counts = new java.util.HashMap<>();
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos3i pos = BlockPos3i.of(x, y, z);
                        if (!sel.containsPos(pos)) continue;
                        Block b = world.getBlock(pos);
                        String id = b == null ? "minecraft:air" : b.getId();
                        if (id.endsWith(":air") || id.endsWith(":cave_air") || id.endsWith(":void_air")) continue;
                        counts.merge(id, 1, Integer::sum);
                    }
                }
            }
            java.util.List<java.util.Map.Entry<String, Integer>> sorted = new java.util.ArrayList<>(counts.entrySet());
            sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
            java.util.List<String> lines = new java.util.ArrayList<>();
            for (var e : sorted) lines.add(e.getKey() + " " + e.getValue());
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads.RegistryIdsPayload("palette_count", lines));
            return null;
        });
    }

    /**
     * Distort Selection: each selected block takes the block {@code strength} blocks or less
     * away along a smooth 3D noise ({@code scale} = its wavelength), so straight edges wobble.
     * Only the selection is written; contents (chests...) are not carried along.
     */
    public static void distort(ServerPlayerEntity player, int strength, int scale) {
        int s = Math.max(1, Math.min(8, strength));
        double sc = Math.max(2, Math.min(64, scale));
        long seed = ThreadLocalRandom.current().nextLong();
        run(player, (session, world, sel, pos) -> {
            int dx = (int) Math.round(s * WorldEditCommandsHelper.sampleNoise3D(pos.getX() / sc, pos.getY() / sc, pos.getZ() / sc, seed));
            int dy = (int) Math.round(s * WorldEditCommandsHelper.sampleNoise3D(pos.getX() / sc, pos.getY() / sc, pos.getZ() / sc, seed + 7919));
            int dz = (int) Math.round(s * WorldEditCommandsHelper.sampleNoise3D(pos.getX() / sc, pos.getY() / sc, pos.getZ() / sc, seed + 104729));
            if (dx == 0 && dy == 0 && dz == 0) return;
            Block src = world.getBlock(BlockPos3i.of(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz));
            Block cur = world.getBlock(pos);
            if (src == null || cur == null) return;
            if (src.getId().equals(cur.getId()) && src.getProperties().equals(cur.getProperties())) return;
            session.setBlock(pos, new FabricBlockImpl(src.getId(), src.getProperties()));
        });
    }

    /**
     * Shatter (Axiom's): the selection breaks into {@code pieces} random fragments with air
     * cracks between them — a block whose two nearest fragment centres are about equally near
     * (within {@code crack} blocks of the boundary) is on a crack. Air stays air.
     */
    public static void shatter(ServerPlayerEntity player, int pieces, int crack) {
        int n = Math.max(2, Math.min(64, pieces));
        double gap = Math.max(0.5, Math.min(4, crack));
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double[][] seeds = new double[n][];
        final boolean[] placed = {false};
        final FabricBlockImpl air = new FabricBlockImpl("minecraft:air");
        run(player, (session, world, sel, pos) -> {
            if (!placed[0]) {   // centres inside the selection's box, chosen on the first block
                BlockPos3i lo = sel.getMin(), hi = sel.getMax();
                for (int i = 0; i < n; i++) {
                    seeds[i] = new double[]{lo.getX() + rnd.nextDouble() * (hi.getX() - lo.getX() + 1),
                        lo.getY() + rnd.nextDouble() * (hi.getY() - lo.getY() + 1),
                        lo.getZ() + rnd.nextDouble() * (hi.getZ() - lo.getZ() + 1)};
                }
                placed[0] = true;
            }
            Block cur = world.getBlock(pos);
            if (cur == null || cur.getId().endsWith(":air")) return;
            double px = pos.getX() + 0.5, py = pos.getY() + 0.5, pz = pos.getZ() + 0.5;
            double s1 = Double.MAX_VALUE, s2 = Double.MAX_VALUE;   // squared distances to the two nearest centres
            int i1 = -1, i2 = -1;
            for (int i = 0; i < seeds.length; i++) {
                double[] c = seeds[i];
                double d = (px - c[0]) * (px - c[0]) + (py - c[1]) * (py - c[1]) + (pz - c[2]) * (pz - c[2]);
                if (d < s1) { s2 = s1; i2 = i1; s1 = d; i1 = i; } else if (d < s2) { s2 = d; i2 = i; }
            }
            if (i2 < 0) return;
            // distance to the plane halfway between the two nearest centres (their boundary):
            // (d2^2 - d1^2) / (2 |c2 - c1|). (d2 - d1)/2 overstated it off their line: 60% cracks
            double[] a = seeds[i1], b = seeds[i2];
            double sep = Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
            if (sep > 0 && (s2 - s1) / (2 * sep) < gap / 2) session.setBlock(pos, air);
        });
    }

    private interface PerBlock {
        void accept(AsyncEditSession session, FabricWorldAccess world, SelectionService sel, BlockPos3i pos);
    }

    /** Visits every selected block as the player's next job; reads see the world before any write. */
    private static void run(ServerPlayerEntity player, PerBlock each) {
        SessionEditRunner.inOrder(player, () -> {
            var sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.no_selection")), false);
                return null;
            }
            BlockPos3i min = sel.getMin(), max = sel.getMax();
            long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
            if (volume > MAX_VOLUME) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.too_big", "volume", volume, "max", MAX_VOLUME), false);
                return null;
            }
            FabricWorldAccess world = new FabricWorldAccess(player.getServerWorld());
            AsyncEditSession session = SessionEditRunner.newSession(player);
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos3i pos = BlockPos3i.of(x, y, z);
                        if (sel.containsPos(pos)) each.accept(session, world, sel, pos);
                    }
                }
            }
            return session.commit();
        });
    }
}
