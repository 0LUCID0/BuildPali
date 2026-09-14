package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A pattern that returns the typical surface block for the current biome.
 *
 * <p>Equivalent to FAWE's {@code #biome} pattern.  Because biome information
 * requires world access, the platform layer must call
 * {@link #bind(String, BiomeAccessor)} before running an edit that uses
 * this pattern.</p>
 *
 * <h3>Biome → block mapping</h3>
 * <ul>
 *   <li>desert          → sand</li>
 *   <li>beach           → sand</li>
 *   <li>badlands        → red_sand</li>
 *   <li>snowy_*         → snow_block</li>
 *   <li>mushroom_fields → mycelium</li>
 *   <li>nether_wastes   → netherrack</li>
 *   <li>soul_sand_valley→ soul_sand</li>
 *   <li>warped_forest   → warped_nylium</li>
 *   <li>crimson_forest  → crimson_nylium</li>
 *   <li>basalt_deltas   → basalt</li>
 *   <li>the_end / *     → end_stone</li>
 *   <li>everything else → grass_block</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.6.0
 */
public class BiomePattern implements Pattern {

    // -------------------------------------------------------------------------
    // Static world binding (per player)
    // -------------------------------------------------------------------------

    private static final Map<String, BiomeAccessor> BOUND = new ConcurrentHashMap<>();

    /**
     * Binds a biome accessor for a player.
     *
     * @param playerId player UUID string
     * @param accessor function: BlockPos3i → biome ID string (e.g. "minecraft:desert")
     */
    public static void bind(String playerId, BiomeAccessor accessor) {
        if (accessor == null) BOUND.remove(playerId);
        else BOUND.put(playerId, accessor);
    }

    /** Removes the biome binding for a player. */
    public static void unbind(String playerId) { BOUND.remove(playerId); }

    // -------------------------------------------------------------------------

    @Override
    public String getId() { return "biome"; }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        String playerId = ctx != null && ctx.getPlayer() != null
            ? ctx.getPlayer().getUniqueId().toString() : null;
        BiomeAccessor accessor = playerId != null ? BOUND.get(playerId) : null;

        String biomeId = accessor != null ? accessor.getBiomeAt(pos) : "minecraft:plains";
        String effectiveBiome = biomeId != null ? biomeId : "minecraft:plains";
        String blockId = PlatformBlockInfo.get().resolveBiomeSurface(effectiveBiome);
        if (blockId == null) {
            blockId = biomeToBlock(effectiveBiome);
        }

        final String id = blockId;
        return new Block() {
            @Override public String getId() { return id; }
            @Override public Map<String, String> getProperties() { return Collections.emptyMap(); }
            @Override public Block withProperty(String n, String v) { return this; }
            @Override public String toString() { return id; }
        };
    }

    @Override
    public String toString() { return "#biome"; }

    // -------------------------------------------------------------------------
    // Biome → block mapping
    // -------------------------------------------------------------------------

    private static String biomeToBlock(String biomeId) {
        // strip namespace
        String b = biomeId.contains(":") ? biomeId.substring(biomeId.indexOf(':') + 1) : biomeId;

        if (b.contains("desert") || b.contains("beach"))    return "minecraft:sand";
        if (b.contains("badlands"))                          return "minecraft:red_sand";
        if (b.contains("snowy") || b.contains("ice"))        return "minecraft:snow_block";
        if (b.contains("mushroom"))                          return "minecraft:mycelium";
        if (b.contains("nether_wastes"))                     return "minecraft:netherrack";
        if (b.contains("soul_sand"))                         return "minecraft:soul_sand";
        if (b.contains("warped"))                            return "minecraft:warped_nylium";
        if (b.contains("crimson"))                           return "minecraft:crimson_nylium";
        if (b.contains("basalt"))                            return "minecraft:basalt";
        if (b.contains("end") || b.equals("the_end"))        return "minecraft:end_stone";
        if (b.contains("ocean") || b.contains("river"))      return "minecraft:gravel";
        if (b.contains("swamp") || b.contains("mangrove"))   return "minecraft:mud";
        if (b.contains("savanna"))                           return "minecraft:grass_block";
        if (b.contains("jungle"))                            return "minecraft:grass_block";
        if (b.contains("taiga") || b.contains("spruce"))     return "minecraft:grass_block";
        // Default: grass
        return "minecraft:grass_block";
    }

    // -------------------------------------------------------------------------
    // Functional interface
    // -------------------------------------------------------------------------

    /** Returns the biome ID at a world position (e.g. "minecraft:desert"). */
    @FunctionalInterface
    public interface BiomeAccessor {
        String getBiomeAt(BlockPos3i pos);
    }
}

