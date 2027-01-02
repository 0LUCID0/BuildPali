package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.core.logic.util.InputDepth;
import dev.buildpali.api.materials.MappingException;
import dev.buildpali.api.materials.UnknownMappingPolicy;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.materials.LegacyIdMetaMapper;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.parser.BlockArgumentParser;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.state.property.Property;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Resolves block names and legacy ID:meta notations into Fabric Block implementations.
 */
public final class ShapeBlockResolver {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");
    private static final Pattern NUMERIC_LEGACY_PATTERN = Pattern.compile("^\\d+(?::\\d+)?$");

    private static Boolean registryAvailableCache = null;

    private static boolean isRegistryAvailable() {
        if (registryAvailableCache != null) {
            return registryAvailableCache;
        }
        try {
            boolean available = Registries.BLOCK != null && !Registries.BLOCK.getIds().isEmpty();
            registryAvailableCache = available;
            return available;
        } catch (Throwable t) {
            registryAvailableCache = false;
            return false;
        }
    }

    private ShapeBlockResolver() {}

    /**
     * Adds "name=value,..." to {@code base}, checked against the block's real state
     * definition so a typo is an error (as in WorldEdit), not a silently ignored key.
     */
    private static Block withState(Block base, String body) {
        if (!isRegistryAvailable()) {
            Map<String, String> props = new HashMap<>(base.getProperties());
            for (String kv : body.split(",")) {
                String entry = kv.trim();
                if (entry.isEmpty()) continue;
                int eq = entry.indexOf('=');
                if (eq > 0) {
                    props.put(entry.substring(0, eq).trim().toLowerCase(Locale.ROOT),
                              entry.substring(eq + 1).trim().toLowerCase(Locale.ROOT));
                }
            }
            return new FabricBlockImpl(base.getId(), props);
        }
        net.minecraft.block.Block mc = Registries.BLOCK.get(Identifier.of(base.getId()));
        Map<String, String> props = new HashMap<>(base.getProperties());
        for (String kv : body.split(",")) {
            String entry = kv.trim();
            if (entry.isEmpty()) continue;
            int eq = entry.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException("Bad block state '" + entry + "' (expected name=value)");
            }
            String name = entry.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String value = entry.substring(eq + 1).trim().toLowerCase(Locale.ROOT);
            Property<?> prop = mc.getStateManager().getProperty(name);
            if (prop == null) {
                throw new IllegalArgumentException(base.getId() + " has no property '" + name + "'");
            }
            if (prop.parse(value).isEmpty()) {
                throw new IllegalArgumentException("'" + value + "' is not a valid " + name + " for " + base.getId()
                    + " (allowed: " + prop.getValues().stream().map(v -> nameOf(prop, v)).toList() + ")");
            }
            props.put(name, value);
        }
        return new FabricBlockImpl(base.getId(), props);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String nameOf(Property prop, Object value) {
        return prop.name((Comparable) value);
    }

    public static Identifier tryParseIdentifier(String blockName) {
        if (!isRegistryAvailable()) {
            String s = blockName.contains(":") ? blockName : "minecraft:" + blockName;
            return Identifier.tryParse(s);
        }
        try {
            return BlockArgumentParser.parse(blockName);
        } catch (Throwable e) {
            return null;
        }
    }

    public static Block resolveBlock(String blockName) {
        if (blockName == null || blockName.trim().isEmpty()) {
            throw new IllegalArgumentException("Block name cannot be null or empty");
        }

        String spec = blockName.trim();
        NbtCompound beData = null;

        // Extract SNBT {...} if present (e.g. chest{Items:[...]} or oak_sign[facing=east]{Text1:"..."})
        int braceStart = spec.indexOf('{');
        if (braceStart >= 0 && spec.endsWith("}")) {
            String snbt = spec.substring(braceStart);
            spec = spec.substring(0, braceStart).trim();
            try {
                beData = StringNbtReader.parse(InputDepth.checkNbt(snbt));
            } catch (Exception e) {
                throw new IllegalArgumentException("Invalid block NBT: " + e.getMessage());
            }
        }

        // Extract user block state [...] if present (e.g. oak_stairs[facing=east] or 1[snowy=true])
        String userStateBody = null;
        int open = spec.indexOf('[');
        if (open > 0 && spec.endsWith("]")) {
            userStateBody = spec.substring(open + 1, spec.length() - 1);
            spec = spec.substring(0, open).trim();
        }

        // Check if spec is numeric legacy (e.g. "1" or "35:14")
        if (NUMERIC_LEGACY_PATTERN.matcher(spec).matches()) {
            UnknownMappingPolicy policy = UnknownMappingPolicy.WARN_AND_FALLBACK;
            String fallback = "minecraft:air";
            try {
                Supplier<BuildPaliConfig> cfgSup = CommandServices.getConfigSupplier();
                if (cfgSup != null) {
                    BuildPaliConfig cfg = cfgSup.get();
                    if (cfg != null) {
                        policy = cfg.getUnknownMappingPolicy();
                        fallback = cfg.getUnknownMappingFallback();
                    }
                }
            } catch (Throwable ignored) {}

            var mapper = LegacyIdMetaMapper.createFromConfig(policy, fallback);
            try {
                String mapped = mapper.mapLegacyToCanonical(spec);
                if (mapped != null) {
                    LOGGER.debug("Resolved legacy ID: " + spec + " -> " + mapped);
                    spec = mapped;
                } else {
                    throw new IllegalArgumentException("Cannot map legacy block ID: " + spec);
                }
            } catch (MappingException me) {
                throw new IllegalArgumentException("Failed to map legacy block ID: " + spec + " (" + me.getMessage() + ")");
            }
        }

        // Extract any block state [...] that came from legacy mapping (e.g. grass_block[snowy=false])
        String legacyStateBody = null;
        open = spec.indexOf('[');
        if (open > 0 && spec.endsWith("]")) {
            legacyStateBody = spec.substring(open + 1, spec.length() - 1);
            spec = spec.substring(0, open).trim();
        }

        // Resolve base block
        Block resolved = null;
        if (isRegistryAvailable()) {
            Identifier id = tryParseIdentifier(spec);
            if (id != null && Registries.BLOCK.containsId(id)) {
                resolved = new FabricBlockImpl(id.toString());
            } else if (!spec.contains(":")) {
                Identifier mcId = Identifier.tryParse("minecraft", spec);   // null for what no name can be: @stone
                if (mcId != null && Registries.BLOCK.containsId(mcId)) {
                    resolved = new FabricBlockImpl(mcId.toString());
                }
            }
        } else {
            Identifier id = tryParseIdentifier(spec);
            if (id != null) {
                resolved = new FabricBlockImpl(id.toString());
            }
        }

        if (resolved == null) {
            throw new IllegalArgumentException("Unknown block type: " + spec + ". " +
                "Use format 'blockname' (will use minecraft:blockname) or 'namespace:blockname'");
        }

        // Apply state properties if present (legacy defaults first, then user overrides)
        if (legacyStateBody != null) {
            resolved = withState(resolved, legacyStateBody);
        }
        if (userStateBody != null) {
            resolved = withState(resolved, userStateBody);
        }

        // Attach BlockEntity NBT if present
        if (beData != null) {
            return new PlatformBlock(resolved.getId(), resolved.getProperties(), beData);
        }

        return resolved;
    }
}