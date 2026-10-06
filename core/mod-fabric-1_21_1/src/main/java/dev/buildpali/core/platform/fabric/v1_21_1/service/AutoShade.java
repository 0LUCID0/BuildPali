package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Autoshade (Axiom's): re-skins the selection's surface by how squarely each block faces a
 * light. A block's facing is the sum of its open sides; facing the light it takes the palette's
 * last (lightest) block, facing away the first (darkest), sideways the middle. Blocks with no
 * open side — the inside — keep what they are. Written through a session, so it undoes.
 */
public final class AutoShade {

    /** Most blocks one autoshade may look at (the selection's box). */
    public static final long MAX_VOLUME = 2_000_000L;

    private AutoShade() {}

    /**
     * @param palette  block ids, darkest first ("deepslate,stone,diorite")
     * @param light    where the light comes from: up, down, north, south, east or west
     */
    public static void apply(ServerPlayerEntity player, String palette, String light) {
        List<String> blocks = new ArrayList<>();
        for (String s : (palette == null ? "" : palette).split(",")) {
            String id = s.trim();
            if (id.isEmpty()) continue;
            Identifier parsed = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
            if (parsed == null || !Registries.BLOCK.containsId(parsed)) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.autoshade.unknown_block", "block", id), false);
                return;
            }
            blocks.add(parsed.toString());
        }
        if (blocks.size() < 2) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.autoshade.need_two"), false);
            return;
        }
        Direction dir = Direction.byName(light == null ? "up" : light.trim());
        if (dir == null) dir = Direction.UP;
        final Direction from = dir;
        SessionEditRunner.inOrder(player, () -> {
            var sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.no_selection")), false);
                return null;
            }
            BlockPos3i min = sel.getMin(), max = sel.getMax();
            long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
            if (volume > MAX_VOLUME) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.autoshade.too_big", "volume", volume, "max", MAX_VOLUME), false);
                return null;
            }
            ServerWorld world = player.getServerWorld();
            AsyncEditSession session = SessionEditRunner.newSession(player);
            BlockPos.Mutable bp = new BlockPos.Mutable();
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos3i pos = BlockPos3i.of(x, y, z);
                        if (!sel.containsPos(pos)) continue;
                        bp.set(x, y, z);
                        BlockState st = world.getBlockState(bp);
                        if (st.isAir() || !st.getFluidState().isEmpty()) continue;
                        int nx = 0, ny = 0, nz = 0;
                        for (Direction d : Direction.values()) {
                            if (world.getBlockState(bp.offset(d)).isAir()) {
                                nx += d.getOffsetX(); ny += d.getOffsetY(); nz += d.getOffsetZ();
                            }
                        }
                        if (nx == 0 && ny == 0 && nz == 0) continue;   // inside, or open on two opposite sides
                        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
                        double shade = (nx * from.getOffsetX() + ny * from.getOffsetY() + nz * from.getOffsetZ()) / len;
                        int idx = (int) Math.floor((shade + 1) / 2 * blocks.size());
                        idx = Math.max(0, Math.min(blocks.size() - 1, idx));
                        String id = blocks.get(idx);
                        if (!id.equals(Registries.BLOCK.getId(st.getBlock()).toString())) {
                            session.setBlock(pos, new FabricBlockImpl(id));
                        }
                    }
                }
            }
            return session.commit();
        });
    }
}
