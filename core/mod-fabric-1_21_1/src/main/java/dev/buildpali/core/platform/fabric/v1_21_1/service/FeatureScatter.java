package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.ForestSpacing;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.OverlayStructureWorld;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.feature.ConfiguredFeature;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.server.command.ServerCommandSource;

/**
 * WorldEdit's //forest (the selection), /forestgen (a cube around you) and /pumpkins: a vanilla
 * configured feature — a tree, or the pumpkin patch — tried on the ground of {@code density}
 * of the columns of a region. A column's ground is its highest block, looking past air and
 * plants (a tree takes the plant's place, as in WorldEdit); it must be a block the feature
 * grows on — dirt or grass for trees, nylium for fungi, end stone for chorus, grass for
 * pumpkins. Every try generates into one {@link OverlayStructureWorld}, so the trees see each
 * other, and the result goes through the player's session: one undo takes the forest back.
 */
public final class FeatureScatter {

    public static final int ERR_NO_SELECTION = -1;
    public static final int ERR_UNKNOWN = -2;
    public static final int ERR_TOO_LARGE = -3;
    public static final int ERR_BAD_MASK = -4;

    /** Columns one run covers: it runs on the server thread. */
    public static final long MAX_COLUMNS = 200L * 200L;

    public static final String PUMPKIN_PATCH = "minecraft:patch_pumpkin";

    /** WorldEdit's tree type names → vanilla's configured features. */
    private static final Map<String, String> TREES = new HashMap<>();
    /** WorldEdit's "random": one of these for each tree. */
    private static final String[] RANDOM = {"oak", "fancy_oak", "birch", "spruce", "pine", "acacia", "dark_oak",
        "jungle_tree", "cherry", "swamp_oak"};

    static {
        alias("oak", "tree", "oak", "regular");
        alias("fancy_oak", "bigtree", "big_tree", "big", "fancy", "fancy_oak");
        alias("birch", "birch");
        alias("super_birch_bees_0002", "tallbirch", "tall_birch");
        alias("spruce", "redwood", "spruce", "sprucetree");
        alias("mega_spruce", "tallredwood", "tall_redwood", "tallspruce", "mega_spruce");
        alias("mega_pine", "megaredwood", "mega_redwood", "mega_pine");
        alias("pine", "pine");
        alias("mega_jungle_tree", "jungle", "mega_jungle", "mega_jungle_tree");
        alias("jungle_tree", "smalljungle", "small_jungle", "jungle_tree");
        alias("jungle_tree_no_vine", "shortjungle", "short_jungle");
        alias("jungle_bush", "junglebush", "jungle_bush");
        alias("huge_red_mushroom", "redmushroom", "red_mushroom");
        alias("huge_brown_mushroom", "brownmushroom", "brown_mushroom");
        alias("crimson_fungus", "crimsonfungus", "crimson_fungus");
        alias("warped_fungus", "warpedfungus", "warped_fungus");
        alias("swamp_oak", "swamp", "swamptree", "swamp_oak");
        alias("acacia", "acacia");
        alias("dark_oak", "darkoak", "dark_oak");
        alias("cherry", "cherry");
        alias("mangrove", "mangrove");
        alias("tall_mangrove", "tallmangrove", "tall_mangrove");
        alias("azalea_tree", "azalea", "azalea_tree");
        alias("chorus_plant", "chorusplant", "chorus_plant", "chorus");
    }

    private static void alias(String feature, String... names) {
        for (String n : names) TREES.put(n, "minecraft:" + feature);
    }

    private FeatureScatter() {}

    /** The tree type names WorldEdit knows, for suggestions. */
    public static List<String> treeTypes() {
        return List.of("random", "oak", "bigtree", "birch", "tallbirch", "redwood", "tallredwood", "pine", "jungle",
            "smalljungle", "shortjungle", "junglebush", "swamp", "acacia", "darkoak", "cherry", "mangrove",
            "tallmangrove", "azalea", "redmushroom", "brownmushroom", "crimsonfungus", "warpedfungus", "chorusplant");
    }

    /** Tells the player why {@code result} (a negative {@code ERR_*}) did nothing; returns the command's result. */
    public static int report(ServerCommandSource source, int result, String type) {
        if (result >= 0) return 1;
        if (result == ERR_BAD_MASK) return 0;
        source.sendError(switch (result) {
            case ERR_NO_SELECTION -> BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection");
            case ERR_TOO_LARGE -> BuildPaliCoreFabricMod.msg("msg.gen.forest.too_large", "max", String.valueOf(MAX_COLUMNS));
            default -> BuildPaliCoreFabricMod.msg("msg.gen.forest.unknown", "type", String.valueOf(type));
        });
        return 0;
    }

    /** //forest [type] [density%] over the selection. */
    public static int forest(ServerPlayerEntity player, String type, double densityPercent) {
        return forest(player, type, densityPercent, null);
    }

    /** //forest [type] [density%] over {@code boxOverride} (or the player's selection when null). */
    public static int forest(ServerPlayerEntity player, String type, double densityPercent, BlockPos3i[] boxOverride) {
        BlockPos3i min, max;
        Columns columns;
        if (boxOverride != null && boxOverride.length == 2) {
            min = BlockPos3i.of(
                Math.min(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.min(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.min(boxOverride[0].getZ(), boxOverride[1].getZ()));
            max = BlockPos3i.of(
                Math.max(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.max(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.max(boxOverride[0].getZ(), boxOverride[1].getZ()));
            int width = max.getX() - min.getX() + 1, depth = max.getZ() - min.getZ() + 1;
            if ((long) width * depth > MAX_COLUMNS) return ERR_TOO_LARGE;
            columns = (x, z) -> true;
        } else {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
            min = sel.getMin();
            max = sel.getMax();
            int width = max.getX() - min.getX() + 1, depth = max.getZ() - min.getZ() + 1;
            if ((long) width * depth > MAX_COLUMNS) return ERR_TOO_LARGE;
            // the selection as issued: the job may start after the player has moved it on
            int midY = (min.getY() + max.getY()) / 2;
            boolean[] inside = new boolean[width * depth];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < depth; z++) {
                    inside[x * depth + z] = sel.containsPos(BlockPos3i.of(min.getX() + x, midY, min.getZ() + z));
                }
            }
            columns = (x, z) -> inside[(x - min.getX()) * depth + (z - min.getZ())];
        }
        return scatter(player, type, densityPercent / 100.0,
            min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ(),
            columns, "forest", null, null, null);
    }

    /** /forestgen [size] [type] [density%]: a cube of ±size around where you place. */
    public static int forestGen(ServerPlayerEntity player, int size, String type, double densityPercent) {
        return forestGen(player, size, type, densityPercent, null, null, null);
    }

    /** /bp near forest around {@code center} (or placement/player when null). */
    public static int forestGen(ServerPlayerEntity player, int size, String type, double densityPercent, BlockPos3i center) {
        return forestGen(player, size, type, densityPercent, center, null, null);
    }

    /** /bp near forest around {@code center}, filtered by {@code maskExpr} and global mask. */
    public static int forestGen(ServerPlayerEntity player, int size, String type, double densityPercent,
                                BlockPos3i center, String maskExpr) {
        return forestGen(player, size, type, densityPercent, center, maskExpr, null);
    }

    /** /bp near forest around {@code center}, with optional {@code spacing} ({@code auto} or block count). */
    public static int forestGen(ServerPlayerEntity player, int size, String type, double densityPercent,
                                BlockPos3i center, String maskExpr, String spacingExpr) {
        BlockPos3i c = center != null ? center : Placement.resolve(player);
        return scatter(player, type, densityPercent / 100.0,
            c.getX() - size, c.getY() - size, c.getZ() - size, c.getX() + size, c.getY() + size, c.getZ() + size,
            (x, z) -> true, "forest", c, maskExpr, spacingExpr);
    }

    /** /pumpkins [size] [density%]: WorldEdit's box, ±size across, 5 below to 10 above you. */
    public static int pumpkins(ServerPlayerEntity player, int size, double densityPercent) {
        return pumpkins(player, size, densityPercent, null, null);
    }

    /** /bp near pumpkins around {@code center} (or placement/player when null). */
    public static int pumpkins(ServerPlayerEntity player, int size, double densityPercent, BlockPos3i center) {
        return pumpkins(player, size, densityPercent, center, null);
    }

    /** /bp near pumpkins around {@code center}, filtered by {@code maskExpr} and global mask. */
    public static int pumpkins(ServerPlayerEntity player, int size, double densityPercent,
                               BlockPos3i center, String maskExpr) {
        BlockPos3i c = center != null ? center : Placement.resolve(player);
        return scatter(player, PUMPKIN_PATCH, densityPercent / 100.0,
            c.getX() - size, c.getY() - 5, c.getZ() - size, c.getX() + size, c.getY() + 10, c.getZ() + size,
            (x, z) -> true, "pumpkins", c, maskExpr, null);
    }

    interface Columns {
        boolean contains(int x, int z);
    }

    private static int scatter(ServerPlayerEntity player, String type, double density,
                               int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                               Columns columns, String what, BlockPos3i maskCenter, String maskExpr, String spacingExpr) {
        ServerWorld world = player.getServerWorld();
        List<ConfiguredFeature<?, ?>> features = new ArrayList<>();
        String name = type == null || type.isBlank() ? "tree" : type.trim().toLowerCase(Locale.ROOT);
        for (String id : name.equals("random") ? List.of(RANDOM) : List.of(TREES.getOrDefault(name, name))) {
            Identifier ident = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
            ConfiguredFeature<?, ?> f = ident == null ? null : VanillaGeneration.feature(world, ident);
            if (f != null && !VanillaGeneration.writesChunksDirectly(f)) features.add(f);
        }
        if (features.isEmpty()) return ERR_UNKNOWN;
        long columnCount = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
        if (columnCount > MAX_COLUMNS) return ERR_TOO_LARGE;
        String playerId = player.getUuidAsString();
        long seed = SessionEditRunner.seedFor(playerId);
        BlockPos3i centre = maskCenter != null ? maskCenter
            : BlockPos3i.of((minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2);
        final FabricWorldAccess access = new FabricWorldAccess(world);
        final Mask mask;
        try {
            mask = UtilEditEngine.resolvePlayerMask(player, access, centre, maskExpr, seed);
        } catch (Exception e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)), false);
            return ERR_BAD_MASK;
        }
        int bottom = Math.max(minY, world.getBottomY()), top = Math.min(maxY, world.getTopY() - 2);
        ForestSpacing.Spec spacing = ForestSpacing.Spec.parse(spacingExpr);
        Predicate<BlockState> ground = groundFor(name.equals("random") ? "oak" : TREES.getOrDefault(name, name));
        SessionEditRunner.apply(player, session -> {
            OverlayStructureWorld overlay = new OverlayStructureWorld(world);
            Random random = world.getRandom();
            var generator = world.getChunkManager().getChunkGenerator();
            BlockPos.Mutable at = new BlockPos.Mutable();
            List<ForestSpacing.PlacedTree> placedTrees = new ArrayList<>();
            int grown = 0;
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (random.nextDouble() >= density || !columns.contains(x, z)) continue;
                    if (!ForestSpacing.allows(spacing, x, z, 3, placedTrees)) continue;
                    BlockPos spot = groundAbove(overlay, at, x, z, bottom, top, ground);
                    if (spot == null) continue;
                    // a plant where the tree stands gives way to it, and comes back if nothing grew
                    BlockState plant = overlay.getBlockState(spot);
                    if (!plant.isAir()) overlay.setBlockState(spot, Blocks.AIR.getDefaultState(), 0);
                    boolean placed;
                    try {
                        placed = features.get(random.nextInt(features.size())).generate(overlay, generator, random, spot);
                    } catch (RuntimeException e) {
                        placed = false;   // one spot that fails leaves the others
                    }
                    if (placed) {
                        grown++;
                        placedTrees.add(new ForestSpacing.PlacedTree(x, z, 3));
                    } else if (!plant.isAir()) overlay.setBlockState(spot, plant, 0);
                }
            }
            if (mask != null) {
                var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                boolean hasSel = sel != null && sel.isComplete();
                MaskBinding.bind(mask, access, hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null,
                    centre, playerId, seed);
                session.declareReads(ReadDistance.of(mask));
            }
            int written = VanillaGeneration.writeChanges(overlay, world, mask == null
                ? session::setBlock
                : (pos, block) -> {
                    Block cur = access.getBlock(pos);
                    String curId = cur == null || cur.getId() == null ? "minecraft:air" : cur.getId();
                    if (mask.test(pos, curId)) session.setBlock(pos, block);
                });
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen." + what + ".done",
                "trees", String.valueOf(grown), "count", String.valueOf(written)), false);
        });
        return 1;
    }

    /**
     * Just above the column's ground: down from {@code top}, past air and plants, the first block
     * that is anything else must be ground — leaves, water or stone there mean no spot.
     */
    private static BlockPos groundAbove(OverlayStructureWorld overlay, BlockPos.Mutable at, int x, int z,
                                        int bottom, int top, Predicate<BlockState> ground) {
        for (int y = top; y >= bottom; y--) {
            BlockState s = overlay.getBlockState(at.set(x, y, z));
            if (s.isAir()) continue;
            if (!s.getFluidState().isEmpty()) return null;
            if (s.isReplaceable()) continue;
            return ground.test(s) ? at.up().toImmutable() : null;
        }
        return null;
    }

    /** Where a feature can stand: fungi on nylium, chorus on end stone, pumpkins on grass, trees on dirt. */
    static Predicate<BlockState> groundFor(String featureId) {
        String f = featureId.toLowerCase(Locale.ROOT);
        if (f.contains("fungus") || f.contains("nylium")) return s -> s.isIn(BlockTags.NYLIUM) || s.isIn(BlockTags.DIRT);
        if (f.contains("chorus")) return s -> s.isOf(Blocks.END_STONE);
        if (f.contains("pumpkin") || f.contains("melon")) return s -> s.isOf(Blocks.GRASS_BLOCK) || s.isIn(BlockTags.DIRT);
        if (f.contains("cactus") || f.contains("dead_bush")) return s -> s.isIn(BlockTags.SAND);
        if (f.contains("mushroom")) return s -> s.isIn(BlockTags.DIRT) || s.isOf(Blocks.MYCELIUM) || s.isOf(Blocks.PODZOL);
        return s -> s.isIn(BlockTags.DIRT) || s.isIn(BlockTags.SAND) || s.isIn(BlockTags.TERRACOTTA);
    }
}
