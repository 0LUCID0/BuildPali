package dev.buildpali.core.platform.fabric.v1_21_1.object;

import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.datafixer.Schemas;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.resource.LifecycledResourceManagerImpl;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.VanillaDataPackProvider;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The houses and lamps of the game's villages and outposts as text, read from the installed game when a test runs.
 *
 * <p>They are the game's own files, so they are never written into the repository. A cell is {@code x,y,z,state,own}:
 * {@code own} is 0 for the soil and plants a house brings along, which are not part of it.
 */
final class VanillaBuildings {

    private VanillaBuildings() {}

    /** Lines {@code state <state>} and {@code thing <kind> <name> <cells>}; the registries and tags must be bound. */
    static List<String> lines() throws IOException {
        Map<String, Integer> palette = new LinkedHashMap<>();
        List<String> things = new ArrayList<>();
        try (var resources = new LifecycledResourceManagerImpl(ResourceType.SERVER_DATA,
                List.of(VanillaDataPackProvider.createDefaultPack()))) {
            var files = new TreeMap<>(resources.findResources("structure", id -> kind(id.getPath()) != null));
            for (var file : files.entrySet()) {
                String path = file.getKey().getPath();
                try (var in = file.getValue().getInputStream()) {
                    NbtCompound nbt = NbtIo.readCompressed(in, NbtSizeTracker.ofUnlimitedBytes());
                    nbt = DataFixTypes.STRUCTURE.update(Schemas.getFixer(), nbt, NbtHelper.getDataVersion(nbt, 500));
                    String name = (path.contains("/zombie/") ? "zombie/" : "")
                        + path.substring(path.lastIndexOf('/') + 1, path.length() - ".nbt".length());
                    things.add("thing " + kind(path) + " " + name + cells(nbt, palette));
                }
            }
        }
        List<String> lines = new ArrayList<>();
        for (String s : palette.keySet()) lines.add("state " + s);
        lines.addAll(things);
        return lines;
    }

    /** What the file holds, as the name of the evaluation's kind, or null when it is not one whole thing. */
    private static String kind(String path) {
        if (!path.endsWith(".nbt")) return null;
        if (path.contains("lamp")) return path.contains("zombie") ? null : "DECORATION";
        if (path.matches("structure/village/[a-z]+/(zombie/)?houses/.*")) {
            return path.matches(".*(farm|pen|accessory|meeting|stable).*") ? null : "BUILDING";
        }
        if (path.matches("structure/pillager_outpost/(watchtower|feature_tent[12])\\.nbt") || path.endsWith("igloo/top.nbt")) return "BUILDING";
        return path.matches("structure/pillager_outpost/feature_(cage[12]|targets|logs)\\.nbt") ? "DECORATION" : null;
    }

    private static String cells(NbtCompound nbt, Map<String, Integer> palette) {
        NbtList states = nbt.contains("palettes", NbtElement.LIST_TYPE) ? nbt.getList("palettes", NbtElement.LIST_TYPE).getList(0)
            : nbt.getList("palette", NbtElement.COMPOUND_TYPE);
        StringBuilder line = new StringBuilder();
        NbtList blocks = nbt.getList("blocks", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < blocks.size(); i++) {
            NbtCompound b = blocks.getCompound(i);
            BlockState s = NbtHelper.toBlockState(Registries.BLOCK.getReadOnlyWrapper(), states.getCompound(b.getInt("state")));
            if (s.isOf(Blocks.JIGSAW)) s = parse(b.getCompound("nbt").getString("final_state"));
            if (s.isOf(Blocks.STRUCTURE_VOID) || s.isOf(Blocks.STRUCTURE_BLOCK)) continue;
            NbtList p = b.getList("pos", NbtElement.INT_TYPE);
            String text = TreeSceneExporter.text(s);
            line.append(' ').append(p.getInt(0)).append(',').append(p.getInt(1)).append(',').append(p.getInt(2)).append(',')
                .append(palette.computeIfAbsent(text, k -> palette.size())).append(',').append(isLand(s, p.getInt(1)) ? 0 : 1);
        }
        return line.toString();
    }

    private static BlockState parse(String state) {
        try {
            return BlockArgumentParser.block(Registries.BLOCK.getReadOnlyWrapper(), state, false).blockState();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return Blocks.AIR.getDefaultState();
        }
    }

    private static boolean isLand(BlockState s, int y) {
        Block b = s.getBlock();
        if (b == Blocks.SNOW) return y <= 1;   // on the ground; higher up it lies on the house
        return s.isAir() || s.isIn(BlockTags.DIRT) || s.isIn(BlockTags.SAND) || s.isIn(BlockTags.FLOWERS) || s.isIn(BlockTags.CROPS)
            || s.isReplaceable() || b == Blocks.DIRT_PATH || b == Blocks.FARMLAND || b == Blocks.GRAVEL
            || y == 0 && (s.isIn(BlockTags.BASE_STONE_OVERWORLD) || b == Blocks.SNOW_BLOCK);
    }

    static void bootstrap() {
        SharedConstants.createGameVersion();
        net.minecraft.Bootstrap.initialize();
    }
}
