package dev.buildpali.core.platform.fabric.v1_21_1.object;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagGroupLoader;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.resource.LifecycledResourceManagerImpl;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.VanillaDataPackProvider;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.FlatChunkGenerator;
import net.minecraft.world.gen.chunk.FlatChunkGeneratorConfig;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Writes the vanilla trees and block tags the object classifier's evaluation scenes are built from.
 *
 * <p>Not a check: it runs only with {@code BUILDPALI_EXPORT_TREES=<folder>} set, and its files are committed under
 * {@code core/logic/src/test/resources/object-scenes}. Run it again when the Minecraft version changes.
 */
@EnabledIfEnvironmentVariable(named = "BUILDPALI_EXPORT_TREES", matches = ".+")
class TreeSceneExporter {

    private static final int VARIANTS = 4;

    private static final String[] FEATURES = {
        "oak", "oak_bees_005", "fancy_oak", "birch", "super_birch_bees", "dark_oak", "spruce", "pine", "mega_spruce",
        "mega_pine", "jungle_tree", "jungle_tree_no_vine", "mega_jungle_tree", "jungle_bush", "acacia", "cherry",
        "azalea_tree", "swamp_oak", "mangrove", "tall_mangrove", "huge_brown_mushroom", "huge_red_mushroom",
        "crimson_fungus", "warped_fungus"
    };

    /** The tags the classifier reads (see {@code BlockRoles} in core's logic). */
    private static final String[] TAGS = {
        "logs", "leaves", "wart_blocks", "dirt", "nylium", "sand", "ice", "snow", "overworld_carver_replaceables",
        "nether_carver_replaceables", "base_stone_overworld", "base_stone_nether", "coal_ores", "iron_ores",
        "copper_ores", "gold_ores", "redstone_ores", "lapis_ores", "diamond_ores", "emerald_ores", "beehives",
        "cave_vines", "flowers", "saplings", "crops", "replaceable", "coral_blocks", "corals", "planks", "fences", "walls",
        "fence_gates", "doors", "stairs", "slabs", "rails", "wool_carpets", "buttons", "pressure_plates", "terracotta"
    };

    @Test
    void export() throws IOException {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        Map<Identifier, List<String>> tags = bindBlockTags();
        Path out = Path.of(System.getenv("BUILDPALI_EXPORT_TREES"));
        Files.createDirectories(out);

        List<String> tagLines = new ArrayList<>();
        for (String t : TAGS) {
            List<String> ids = tags.get(Identifier.ofVanilla(t));
            assertTrue(ids != null && !ids.isEmpty(), "no such tag: " + t);
            tagLines.add("minecraft:" + t + " " + String.join(" ", new TreeSet<>(ids)));
        }
        Files.write(out.resolve("block-tags.txt"), tagLines);

        RegistryWrapper.WrapperLookup lookup = BuiltinRegistries.createWrapperLookup();
        RegistryWrapper.Impl<ConfiguredFeature<?, ?>> features = lookup.getWrapperOrThrow(RegistryKeys.CONFIGURED_FEATURE);
        // a fungus asks the generator how high the world is
        ChunkGenerator generator = new FlatChunkGenerator(FlatChunkGeneratorConfig.getDefaultConfig(
            lookup.getWrapperOrThrow(RegistryKeys.BIOME), lookup.getWrapperOrThrow(RegistryKeys.STRUCTURE_SET),
            lookup.getWrapperOrThrow(RegistryKeys.PLACED_FEATURE)));
        Map<String, Integer> palette = new LinkedHashMap<>();
        List<String> trees = new ArrayList<>();
        for (String name : FEATURES) {
            ConfiguredFeature<?, ?> feature = features
                .getOrThrow(RegistryKey.of(RegistryKeys.CONFIGURED_FEATURE, Identifier.ofVanilla(name))).value();
            int made = 0;
            for (long seed = 1; made < VARIANTS && seed < 200; seed++) {
                Map<BlockPos, BlockState> cells = new TreeMap<>();
                BlockState soil = soilFor(name);
                StructureWorldAccess world = world(cells, soil);
                Random random = Random.create(seed * 7919);
                if (!feature.generate(world, generator, random, new BlockPos(0, 0, 0))) continue;
                StringBuilder line = new StringBuilder("tree ").append(name);
                int n = 0;
                for (Map.Entry<BlockPos, BlockState> e : cells.entrySet()) {
                    BlockPos p = e.getKey();
                    BlockState s = e.getValue();
                    // what it did to the soil is ground; roots that reach into it are the tree's
                    if (s.isAir() || p.getY() < 0 && !s.isOf(Blocks.MANGROVE_ROOTS)) continue;
                    int id = palette.computeIfAbsent(text(s), k -> palette.size());
                    line.append(' ').append(p.getX()).append(',').append(p.getY()).append(',').append(p.getZ())
                        .append(',').append(id);
                    n++;
                }
                if (n < 5) continue;
                trees.add(line.toString());
                made++;
            }
            assertTrue(made == VARIANTS, name + ": only " + made + " grew");
        }
        List<String> lines = new ArrayList<>();
        for (String state : palette.keySet()) lines.add("state " + state);
        lines.addAll(trees);
        Files.write(out.resolve("vanilla-trees.txt"), lines);
        // for a look at the scores without the game; not for the repository
        if (System.getenv("BUILDPALI_EXPORT_BUILDINGS") != null) {
            Files.write(Path.of(System.getenv("BUILDPALI_EXPORT_BUILDINGS")), VanillaBuildings.lines());
        }
        assertFalse(trees.isEmpty());
    }

    private static BlockState soilFor(String feature) {
        return switch (feature) {
            case "crimson_fungus" -> Blocks.CRIMSON_NYLIUM.getDefaultState();
            case "warped_fungus" -> Blocks.WARPED_NYLIUM.getDefaultState();
            case "mangrove", "tall_mangrove" -> Blocks.MUD.getDefaultState();
            default -> Blocks.GRASS_BLOCK.getDefaultState();
        };
    }

    static String text(BlockState s) {
        StringBuilder b = new StringBuilder(Registries.BLOCK.getId(s.getBlock()).toString());
        if (!s.getEntries().isEmpty()) {
            List<String> props = new ArrayList<>();
            s.getEntries().forEach((p, v) -> props.add(p.getName() + "=" + valueName(p, v)));
            b.append('[').append(String.join(",", props)).append(']');
        }
        return b.toString();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String valueName(Property p, Comparable v) {
        return p.name(v);
    }

    /** Tags are data, not code: without a server they are empty, and no tree finds soil. */
    static Map<Identifier, List<String>> bindBlockTags() {
        Map<Identifier, List<String>> names = new TreeMap<>();
        try (var resources = new LifecycledResourceManagerImpl(ResourceType.SERVER_DATA,
                List.of(VanillaDataPackProvider.createDefaultPack()))) {
            Map<Identifier, Collection<RegistryEntry.Reference<Block>>> loaded =
                new TagGroupLoader<RegistryEntry.Reference<Block>>(Registries.BLOCK::getEntry,
                    RegistryKeys.getTagPath(RegistryKeys.BLOCK)).load(resources);
            Map<TagKey<Block>, List<RegistryEntry<Block>>> bound = new LinkedHashMap<>();
            loaded.forEach((id, entries) -> {
                bound.put(TagKey.of(RegistryKeys.BLOCK, id), new ArrayList<>(entries));
                List<String> ids = new ArrayList<>();
                for (var e : entries) ids.add(e.registryKey().getValue().toString());
                names.put(id, ids);
            });
            Registries.BLOCK.populateTags(bound);
        }
        return names;
    }

    /** An endless flat field of {@code soil} with its top at y = -1; what a feature writes lands in {@code cells}. */
    private static StructureWorldAccess world(Map<BlockPos, BlockState> cells, BlockState soil) {
        InvocationHandler h = (proxy, m, a) -> {
            switch (m.getName()) {
                case "getBlockState": return state(cells, soil, (BlockPos) a[0]);
                case "getFluidState": return state(cells, soil, (BlockPos) a[0]).getFluidState();
                case "testBlockState": return test(a[1], state(cells, soil, (BlockPos) a[0]));
                case "testFluidState": return test(a[1], state(cells, soil, (BlockPos) a[0]).getFluidState());
                case "setBlockState": cells.put(((BlockPos) a[0]).toImmutable(), (BlockState) a[1]); return true;
                case "removeBlock", "breakBlock":
                    cells.put(((BlockPos) a[0]).toImmutable(), Blocks.AIR.getDefaultState()); return true;
                case "getBlockEntity": return m.getReturnType() == java.util.Optional.class ? java.util.Optional.empty() : null;
                case "getBottomY": return -64;
                case "getHeight": return 384;
                case "getTopY": return a == null ? 320 : top(cells, soil, (int) a[1], (int) a[2]);
                case "getTopPosition":
                    BlockPos p = (BlockPos) a[1];
                    return new BlockPos(p.getX(), top(cells, soil, p.getX(), p.getZ()), p.getZ());
                case "scheduleBlockTick", "scheduleFluidTick", "syncWorldEvent", "emitGameEvent", "updateNeighbors", "playSound": return null;
                case "getSeed": return 0L;
                case "getRandom": return Random.create(0);
                case "isClient": return false;
                case "equals": return proxy == a[0];
                case "hashCode": return System.identityHashCode(proxy);
                case "toString": return "field";
                default:
                    if (m.isDefault()) return InvocationHandler.invokeDefault(proxy, m, a);
                    if (m.getReturnType() == void.class) return null;
                    if (m.getReturnType() == boolean.class) return false;
                    if (m.getReturnType() == int.class) return 0;
                    if (m.getName().endsWith("TickScheduler")) return net.minecraft.world.tick.EmptyTickSchedulers.getClientTickScheduler();
                    throw new UnsupportedOperationException(m.toString());
            }
        };
        return (StructureWorldAccess) Proxy.newProxyInstance(TreeSceneExporter.class.getClassLoader(),
            new Class<?>[] {StructureWorldAccess.class}, h);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean test(Object predicate, Object value) {
        return ((Predicate) predicate).test(value);
    }

    private static BlockState state(Map<BlockPos, BlockState> cells, BlockState soil, BlockPos p) {
        BlockState s = cells.get(p);
        if (s != null) return s;
        return p.getY() == -1 ? soil : p.getY() < -1 ? Blocks.DIRT.getDefaultState() : Blocks.AIR.getDefaultState();
    }

    private static int top(Map<BlockPos, BlockState> cells, BlockState soil, int x, int z) {
        for (int y = 60; y >= 0; y--) if (!state(cells, soil, new BlockPos(x, y, z)).isAir()) return y + 1;
        return 0;
    }
}
