package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;

import dev.buildpali.core.platform.fabric.v1_21_1.command.parser.BlockArgumentParser;
import net.minecraft.util.Identifier;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Clentaminator (Axiom's): sprays terrain dressing into a ball around the clicked block.
 * <ul>
 *   <li>{@code terrain} — the ground's top becomes grass, dirt, stone, sand, gravel, or a fertile
 *       ocean floor (sand, gravel, clay and dirt mixed);</li>
 *   <li>{@code decorations} — grass (some of it tall, if allowed) and flowers on grass and dirt;</li>
 *   <li>{@code crops} — wet farmland with a crop on it, young or fully grown;</li>
 *   <li>{@code clear} — plants, flowers and crops taken away.</li>
 * </ul>
 * Only natural ground changes (dirt, grass, sand, gravel, stone, clay…), so a build caught in
 * the spray keeps its blocks. Density is the share of spots touched. Through a session: undoes.
 */
public final class Clentaminator {

    public static final Set<String> MODES = Set.of("terrain", "decorations", "crops", "clear");
    private static final Set<String> GROUNDS = Set.of("grass_block", "dirt", "stone", "sand", "gravel", "ocean_floor");
    private static final Block[] FLOWERS = {
        Blocks.DANDELION, Blocks.POPPY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.ALLIUM};

    private Clentaminator() {}

    private static Block getFlower(Random rnd) {
        var entryList = Registries.BLOCK.getEntryList(BlockTags.SMALL_FLOWERS);
        if (entryList.isPresent() && entryList.get().size() > 0) {
            var list = entryList.get();
            return list.get(rnd.nextInt(list.size())).value();
        }
        return FLOWERS[rnd.nextInt(FLOWERS.length)];
    }

    /**
     * @param mode    terrain, decorations, crops or clear
     * @param option  terrain: the ground; decorations: "tall" to allow tall grass;
     *                crops: the crop ("wheat", "carrots", "potatoes", "beetroots"), ":grown" for full-grown
     * @param density percent of spots touched (1–100)
     */
    public static void apply(ServerPlayerEntity player, String mode, String option, int radius, int density, BlockPos center) {
        apply(player, mode, option, radius, density, center, null);
    }

    /** As {@link #apply(ServerPlayerEntity, String, String, int, int, BlockPos)}, restricted by {@code maskExpr} and global mask. */
    public static void apply(ServerPlayerEntity player, String mode, String option, int radius, int density,
                             BlockPos center, String maskExpr) {
        String m = mode == null ? "" : mode.trim().toLowerCase(Locale.ROOT);
        if (!MODES.contains(m) || center == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clent.unknown_mode", "mode", m), false);
            return;
        }
        String opt = option == null ? "" : option.trim().toLowerCase(Locale.ROOT);
        Block crop = "crops".equals(m) ? cropOf(opt) : null;
        if ("crops".equals(m) && crop == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.clent.unknown_crop", "crop", opt), false);
            return;
        }
        String ground = (opt.isEmpty() || opt.contains("tall") || opt.contains(":grown")) ? "grass_block" : opt;
        boolean tall = opt.contains("tall");
        boolean grown = opt.endsWith(":grown");
        int r = Math.max(1, Math.min(EditLimits.of(player).maxBrushRadius(), radius));
        int chance = Math.max(1, Math.min(100, density));
        String playerId = player.getUuidAsString();
        long seed = SessionEditRunner.seedFor(playerId);
        BlockPos3i centreBp = BlockPos3i.of(center.getX(), center.getY(), center.getZ());
        WorldAccess preCheckAccess = new FabricWorldAccess(player.getServerWorld());
        final Mask mask;
        try {
            mask = UtilEditEngine.resolvePlayerMask(player, preCheckAccess, centreBp, maskExpr, seed);
        } catch (Exception e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)), false);
            return;
        }
        SessionEditRunner.inOrder(player, () -> {
            ServerWorld world = player.getServerWorld();
            Map<BlockPos, BlockState> out = new LinkedHashMap<>();   // one write per spot
            Random rnd = new Random(center.asLong() * 31 + System.nanoTime());
            BlockPos.Mutable bp = new BlockPos.Mutable();
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    for (int dy = r; dy >= -r; dy--) {
                        if (dx * dx + dy * dy + dz * dz > BlockSampling.reachSquared(r)) continue;
                        bp.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                        BlockState st = world.getBlockState(bp);
                        switch (m) {
                            case "terrain" -> {
                                if (!isGround(st) || !isOpen(world.getBlockState(bp.up())) || rnd.nextInt(100) >= chance) break;
                                BlockState to = groundState(ground, rnd);
                                if (to.getBlock() != st.getBlock()) put(out, bp, to);
                                BlockState above = world.getBlockState(bp.up());
                                if (isPlant(above) && !to.isIn(BlockTags.DIRT)) clearPlant(out, world, bp.up(), above);
                            }
                            case "decorations" -> {
                                if (!st.isIn(BlockTags.DIRT) || !world.getBlockState(bp.up()).isAir() || rnd.nextInt(100) >= chance) break;
                                int roll = rnd.nextInt(100);
                                BlockPos up = bp.up();
                                if (roll < 12) {
                                    put(out, up, getFlower(rnd).getDefaultState());
                                } else if (tall && roll < 32 && world.getBlockState(up.up()).isAir()) {
                                    put(out, up, Blocks.TALL_GRASS.getDefaultState().with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
                                    put(out, up.up(), Blocks.TALL_GRASS.getDefaultState().with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                                } else {
                                    put(out, up, Blocks.SHORT_GRASS.getDefaultState());
                                }
                            }
                            case "crops" -> {
                                BlockState above = world.getBlockState(bp.up());
                                if (!isGround(st) || !(above.isAir() || isPlant(above)) || rnd.nextInt(100) >= chance) break;
                                if (above.contains(Properties.DOUBLE_BLOCK_HALF)) clearPlant(out, world, bp.up(), above);
                                put(out, bp, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE));
                                CropBlock cb = (CropBlock) crop;
                                put(out, bp.up(), cb.withAge(grown ? cb.getMaxAge() : rnd.nextInt(cb.getMaxAge() + 1)));
                            }
                            default -> {   // clear
                                if (isPlant(st) && rnd.nextInt(100) < chance) clearPlant(out, world, bp, st);
                            }
                        }
                    }
                }
            }
            if (out.isEmpty()) return null;   // nothing to dress: no empty undo step
            AsyncEditSession session = SessionEditRunner.newSession(player, seed);
            if (mask != null) {
                WorldAccess access = FabricWorldAccess.forPlayer(world, playerId);
                WorldAccess reads = session.preEditView(access);
                var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                boolean hasSel = sel != null && sel.isComplete();
                MaskBinding.bind(mask, reads, hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null,
                    centreBp, playerId, seed);
                session.declareReads(ReadDistance.of(mask));
                out.forEach((pos, state) -> {
                    BlockPos3i bp3 = BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ());
                    dev.buildpali.api.world.Block cur = reads.getBlock(bp3);
                    String curId = cur == null || cur.getId() == null ? "minecraft:air" : cur.getId();
                    if (mask.test(bp3, curId)) {
                        session.setBlock(bp3, new PlatformBlock(Registries.BLOCK.getId(state.getBlock()).toString(),
                            FabricBlockStates.propertiesOf(state), null));
                    }
                });
            } else {
                out.forEach((pos, state) -> session.setBlock(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()),
                    new PlatformBlock(Registries.BLOCK.getId(state.getBlock()).toString(), FabricBlockStates.propertiesOf(state), null)));
            }
            return session.commit();
        });
    }

    /** Natural ground: what the spray may re-skin or plant on. */
    static boolean isGround(BlockState st) {
        return st.isIn(BlockTags.DIRT) || st.isIn(BlockTags.SAND) || st.isIn(BlockTags.BASE_STONE_OVERWORLD)
            || st.isIn(BlockTags.BASE_STONE_NETHER) || st.isIn(BlockTags.NYLIUM) || st.isIn(BlockTags.TERRACOTTA)
            || st.isOf(Blocks.GRAVEL) || st.isOf(Blocks.CLAY) || st.isOf(Blocks.FARMLAND) || st.isOf(Blocks.DIRT_PATH)
            || st.isOf(Blocks.MUD) || st.isOf(Blocks.SOUL_SAND) || st.isOf(Blocks.SOUL_SOIL);
    }

    /** Plants, flowers, crops and saplings — not water plants (they hold water). */
    static boolean isPlant(BlockState st) {
        if (st.isAir() || !st.getFluidState().isEmpty()) return false;
        return st.getBlock() instanceof PlantBlock || st.isIn(BlockTags.FLOWERS) || st.isIn(BlockTags.CROPS)
            || st.isIn(BlockTags.SAPLINGS);
    }

    /** Whether the block above leaves the ground a surface: air, a plant, water or snow. */
    private static boolean isOpen(BlockState above) {
        return above.isAir() || isPlant(above) || above.isOf(Blocks.WATER) || above.isOf(Blocks.SEAGRASS)
            || above.isOf(Blocks.TALL_SEAGRASS) || above.isOf(Blocks.KELP) || above.isOf(Blocks.KELP_PLANT) || above.isOf(Blocks.SNOW);
    }

    private static BlockState groundState(String ground, Random rnd) {
        return switch (ground) {
            case "dirt" -> Blocks.DIRT.getDefaultState();
            case "stone" -> Blocks.STONE.getDefaultState();
            case "sand" -> Blocks.SAND.getDefaultState();
            case "gravel" -> Blocks.GRAVEL.getDefaultState();
            case "ocean_floor" -> {
                int roll = rnd.nextInt(100);
                yield (roll < 50 ? Blocks.SAND : roll < 75 ? Blocks.GRAVEL : roll < 90 ? Blocks.CLAY : Blocks.DIRT).getDefaultState();
            }
            default -> {
                try {
                    Identifier id = BlockArgumentParser.parse(ground);
                    yield Registries.BLOCK.get(id).getDefaultState();
                } catch (Exception e) {
                    yield Blocks.GRASS_BLOCK.getDefaultState();
                }
            }
        };
    }

    private static Block cropOf(String opt) {
        String id = opt.endsWith(":grown") ? opt.substring(0, opt.length() - ":grown".length()) : opt;
        if (id.isEmpty()) id = "wheat";
        Block b = switch (id) {
            case "wheat" -> Blocks.WHEAT;
            case "carrots", "carrot" -> Blocks.CARROTS;
            case "potatoes", "potato" -> Blocks.POTATOES;
            case "beetroots", "beetroot" -> Blocks.BEETROOTS;
            default -> null;
        };
        if (b == null) {
            try {
                Identifier parsedId = BlockArgumentParser.parse(id);
                Block candidate = Registries.BLOCK.get(parsedId);
                if (candidate instanceof CropBlock) {
                    b = candidate;
                }
            } catch (Exception ignored) {}
        }
        return b instanceof CropBlock ? b : null;
    }

    /** Takes a plant away — both halves of a tall one. */
    private static void clearPlant(Map<BlockPos, BlockState> out, ServerWorld world, BlockPos pos, BlockState st) {
        put(out, pos, Blocks.AIR.getDefaultState());
        if (st.contains(Properties.DOUBLE_BLOCK_HALF)) {
            BlockPos other = st.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.up() : pos.down();
            if (world.getBlockState(other).isOf(st.getBlock())) put(out, other, Blocks.AIR.getDefaultState());
        }
    }

    private static void put(Map<BlockPos, BlockState> out, BlockPos pos, BlockState state) {
        out.put(pos.toImmutable(), state);
    }
}
