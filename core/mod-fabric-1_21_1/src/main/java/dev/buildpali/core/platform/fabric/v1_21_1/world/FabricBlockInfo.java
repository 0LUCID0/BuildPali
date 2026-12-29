package dev.buildpali.core.platform.fabric.v1_21_1.world;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.block.entity.BlockEntityType;
import dev.buildpali.core.logic.blockentity.BlockEntityPolicy;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.command.syntax.ClosestName;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.data.family.BlockFamilies;
import net.minecraft.data.family.BlockFamily;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.InfestedBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.RedstoneOreBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EmptyBlockView;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Set;
import net.minecraft.block.BulbBlock;
import net.minecraft.block.CrafterBlock;
import net.minecraft.block.CraftingTableBlock;
import net.minecraft.block.DispenserBlock;
import net.minecraft.block.LoomBlock;
import net.minecraft.block.NoteBlock;
import net.minecraft.block.ObserverBlock;
import net.minecraft.block.PistonBlock;
import net.minecraft.block.RedstoneBlock;
import net.minecraft.block.RedstoneLampBlock;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.TargetBlock;
import net.minecraft.block.TntBlock;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.math.Direction;

/**
 * The game's answers for mask and pattern syntax: registered blocks and block tags
 * (##wool), tag contents, which blocks stop movement (#solid), every state of a block
 * (*oak_log) and registered biomes ($plains, which needs the running server).
 */
public final class FabricBlockInfo implements PlatformBlockInfo {

    private static volatile MinecraftServer server;

    /** Set when the server starts (biomes are per-server); null when it stops. */
    public static void setServer(MinecraftServer s) {
        server = s;
    }

    private static Identifier id(String s) {
        return s == null ? null : Identifier.tryParse(PlatformBlockInfo.namespaced(s));
    }

    private static Block block(String blockId) {
        Identifier id = id(blockId);
        return id != null && Registries.BLOCK.containsId(id) ? Registries.BLOCK.get(id) : null;
    }

    private static TagKey<Block> tag(String tagId) {
        Identifier id = id(tagId);
        return id == null ? null : TagKey.of(RegistryKeys.BLOCK, id);
    }

    private static BlockFamily family(String baseId) {
        Block base = block(baseId);
        if (base == null) base = block(baseId + "_planks");
        Block key = base;
        return BlockFamilies.getFamilies().filter(f -> f.getBaseBlock() == key).findFirst().orElse(null);
    }

    @Override
    public String materialVariant(String blockId, String fromBase, String toBase) {
        BlockFamily from = family(fromBase);
        BlockFamily to = family(toBase);
        if (from == null || to == null) return null;
        Block source = block(blockId);
        if (source == from.getBaseBlock()) return Registries.BLOCK.getId(to.getBaseBlock()).toString();
        for (var entry : from.getVariants().entrySet()) {
            if (entry.getValue() != source) continue;
            Block target = to.getVariant(entry.getKey());
            if (target != null) return Registries.BLOCK.getId(target).toString();
        }
        return null;
    }

    public static List<String> formNames() {
        List<String> forms = new ArrayList<>();
        forms.add("full");
        for (BlockFamily.Variant variant : BlockFamily.Variant.values()) {
            String name = formName(variant);
            if (!forms.contains(name)) forms.add(name);
        }
        return forms;
    }

    private static String formName(BlockFamily.Variant variant) {
        return variant.name().toLowerCase(java.util.Locale.ROOT).replace("custom_", "");
    }

    private static Block form(BlockFamily family, String name) {
        if (name.equals("full")) return family.getBaseBlock();
        for (var entry : family.getVariants().entrySet()) {
            if (formName(entry.getKey()).equals(name)) return entry.getValue();
        }
        return null;
    }

    @Override
    public String formVariant(String blockId, String fromForm, String toForm) {
        Block source = block(blockId);
        if (source == null) return null;
        return BlockFamilies.getFamilies().filter(f -> form(f, fromForm) == source)
            .map(f -> form(f, toForm)).filter(java.util.Objects::nonNull)
            .map(target -> Registries.BLOCK.getId(target).toString()).findFirst().orElse(null);
    }

    @Override
    public boolean blockExists(String blockId) {
        return block(blockId) != null;
    }

    @Override
    public boolean tagExists(String tagId) {
        TagKey<Block> t = tag(tagId);
        return t != null && Registries.BLOCK.getEntryList(t).isPresent();
    }

    @Override
    public boolean inTag(String blockId, String tagId) {
        Block b = block(blockId);
        TagKey<Block> t = tag(tagId);
        return b != null && t != null && b.getDefaultState().isIn(t);
    }

    @Override
    public List<String> tagBlocks(String tagId) {
        TagKey<Block> t = tag(tagId);
        List<String> out = new ArrayList<>();
        if (t == null) return out;
        Registries.BLOCK.getEntryList(t).ifPresent(list ->
            list.forEach(e -> out.add(Registries.BLOCK.getId(e.value()).toString())));
        return out;
    }

    @Override
    public boolean isSolid(String blockId) {
        Block b = block(blockId);
        return b != null && b.getDefaultState().blocksMovement();
    }

    @Override
    public boolean isFullCube(String blockId) {
        Block b = block(blockId);
        return b != null && Block.isShapeFullCube(b.getDefaultState().getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN));
    }

    @Override
    public double collisionHeight(String blockId) {
        Block b = block(blockId);
        if (b == null) return 0;
        var shape = b.getDefaultState().getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
        return shape.isEmpty() ? 0 : shape.getMax(Direction.Axis.Y);
    }

    @Override
    public List<Map<String, String>> allStates(String blockId) {
        Block b = block(blockId);
        List<Map<String, String>> out = new ArrayList<>();
        if (b == null) return out;
        for (BlockState st : b.getStateManager().getStates()) {
            out.add(FabricBlockStates.propertiesOf(st));
        }
        return out;
    }

    /** Blocks that are full and solid but not ones to build with by colour. */
    private static final Set<String> NOT_FOR_BUILDING = Set.of(
        "minecraft:bedrock", "minecraft:reinforced_deepslate", "minecraft:budding_amethyst", "minecraft:tnt",
        "minecraft:barrier", "minecraft:structure_void", "minecraft:command_block", "minecraft:spawner");

    private static volatile Map<String, Integer> building;

    /**
     * Blocks that do something (redstone parts, workstations, TNT...): not ones to build a colour with. The same list
     * as the editor's candidate flag, and any block that gives a redstone signal or a comparator reading.
     */
    static boolean isDevice(Block b) {
        try {
            BlockState st = b.getDefaultState();
            if (st.emitsRedstonePower() || st.hasComparatorOutput()) return true;   // another mod's redstone parts too
        } catch (RuntimeException e) {
            // a block that needs a world to answer: judged by its class alone
        }
        return b instanceof NoteBlock || b instanceof ObserverBlock
            || b instanceof DispenserBlock || b instanceof PistonBlock
            || b instanceof BulbBlock || b instanceof CraftingTableBlock
            || b instanceof LoomBlock || b instanceof TntBlock
            || b instanceof TargetBlock || b instanceof RespawnAnchorBlock
            || b instanceof RedstoneLampBlock || b instanceof RedstoneBlock
            || b instanceof CrafterBlock;
    }

    /**
     * The block's top face colour in the game's default resources; for a block the table lacks (another
     * mod's), its map colour; -1 for none (air, glass: the see-through ones).
     */
    @Override
    public int colorOf(String blockId) {
        Block b = block(blockId);
        if (b == null) return -1;
        int c = BlockColorTable.vanilla().top(Registries.BLOCK.getId(b).toString());
        if (c >= 0) return c;
        MapColor mc = b.getDefaultMapColor();
        return mc == null || mc == MapColor.CLEAR ? -1 : mc.color;
    }

    /**
     * Opaque full cubes with a map colour that stay put and hold nothing (no falling blocks, ores,
     * infested stone or block entities), by {@link #colorOf} — what FAWE's colour patterns pick from.
     */
    @Override
    public Map<String, Integer> buildingColors() {
        Map<String, Integer> known = building;
        if (known != null) return known;
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Block b : Registries.BLOCK) {
            BlockState st = b.getDefaultState();
            String id = Registries.BLOCK.getId(b).toString();
            if (NOT_FOR_BUILDING.contains(id) || st.hasBlockEntity()
                    || b instanceof FallingBlock || b instanceof ExperienceDroppingBlock
                    || b instanceof RedstoneOreBlock || b instanceof InfestedBlock || isDevice(b)) {
                continue;
            }
            try {
                if (!st.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) continue;
            } catch (RuntimeException e) {
                continue;   // a block that needs a real world to answer isn't a plain building block
            }
            int c = colorOf(id);
            if (c < 0) continue;
            out.put(id, c);
        }
        building = Collections.unmodifiableMap(out);
        return building;
    }

    @Override
    public Map<String, Integer> mapColors() {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String id : buildingColors().keySet()) {
            MapColor mc = block(id).getDefaultMapColor();
            if (mc != MapColor.CLEAR) out.put(id, mc.color);
        }
        return out;
    }

    @Override
    public boolean biomeExists(String biomeId) {
        MinecraftServer s = server;
        Identifier id = id(biomeId);
        if (id == null) return false;
        if (s == null) return true;   // no server yet: can't tell, don't refuse
        return s.getRegistryManager().get(RegistryKeys.BIOME).containsId(id);
    }

    @Override
    public String resolveBiomeSurface(String biomeId) {
        MinecraftServer s = server;
        Identifier id = id(biomeId);
        if (id == null || s == null) return null;
        var reg = s.getRegistryManager().get(RegistryKeys.BIOME);
        var entryOpt = reg.getEntry(id);
        if (entryOpt.isPresent()) {
            var entry = entryOpt.get();
            if (entry.isIn(BiomeTags.IS_NETHER)) {
                String path = id.getPath();
                if (path.contains("soul")) return "minecraft:soul_sand";
                if (path.contains("warped")) return "minecraft:warped_nylium";
                if (path.contains("crimson")) return "minecraft:crimson_nylium";
                if (path.contains("basalt")) return "minecraft:basalt";
                return "minecraft:netherrack";
            }
            if (entry.isIn(BiomeTags.IS_END)) {
                return "minecraft:end_stone";
            }
            if (entry.isIn(BiomeTags.IS_OCEAN) || entry.isIn(BiomeTags.IS_RIVER)) {
                return "minecraft:gravel";
            }
            if (entry.isIn(BiomeTags.IS_BEACH)) {
                return "minecraft:sand";
            }
        }
        return null;
    }

    @Override
    public void requireDataFits(dev.buildpali.api.world.Block block) {
        NbtCompound data = FabricBlockStates.blockEntityNbt(block);
        if (data == null) return;
        String type = blockEntityType(block(block.getId()));
        if (type == null) {
            throw new InputException("msg.parse.pattern.nbt_no_data",
                block.getId() + " is a block without data", "block", block.getId());
        }
        Set<String> known = BlockEntityPolicy.knownKeys(type);
        if (known.isEmpty()) return;   // a type the policy does not list: its keys are not known here
        for (String key : data.getKeys()) {
            if (known.contains(key)) continue;
            String near = ClosestName.of(key, known);
            throw new InputException(near == null ? "msg.parse.pattern.nbt_key" : "msg.parse.pattern.nbt_key_near",
                block.getId() + " has no data named " + key + (near == null ? "" : ": did you mean " + near + "?"),
                "block", block.getId(), "key", key, "near", String.valueOf(near));
        }
    }

    private static String blockEntityType(Block block) {
        if (block == null) return null;
        for (BlockEntityType<?> type : Registries.BLOCK_ENTITY_TYPE) {
            if (type.supports(block.getDefaultState())) return String.valueOf(BlockEntityType.getId(type));
        }
        return null;
    }
}
