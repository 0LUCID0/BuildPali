package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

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
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Resolves block names and legacy ID:meta notations into Fabric Block implementations.
 */
public final class ShapeBlockResolver {
    private static final Logger LOGGER = Logger.getLogger(ShapeBlockResolver.class.getName());
    private static final java.util.regex.Pattern NUMERIC_LEGACY_PATTERN = java.util.regex.Pattern.compile("^\\d+:\\d+$");

    private ShapeBlockResolver() {}

    /**
     * Adds "name=value,..." to {@code base}, checked against the block's real state
     * definition so a typo is an error (as in WorldEdit), not a silently ignored key.
     */
    private static Block withState(Block base, String body) {
        net.minecraft.block.Block mc = Registries.BLOCK.get(Identifier.of(base.getId()));
        java.util.Map<String, String> props = new java.util.HashMap<>(base.getProperties());
        for (String kv : body.split(",")) {
            String entry = kv.trim();
            if (entry.isEmpty()) continue;
            int eq = entry.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException("Bad block state '" + entry + "' (expected name=value)");
            }
            String name = entry.substring(0, eq).trim().toLowerCase(java.util.Locale.ROOT);
            String value = entry.substring(eq + 1).trim().toLowerCase(java.util.Locale.ROOT);
            net.minecraft.state.property.Property<?> prop = mc.getStateManager().getProperty(name);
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
    private static String nameOf(net.minecraft.state.property.Property prop, Object value) {
        return prop.name((Comparable) value);
    }

    public static Identifier tryParseIdentifier(String blockName) {
        try {
            return BlockArgumentParser.parse(blockName);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static Block resolveBlock(String blockName) {
        if (blockName == null || blockName.isEmpty()) {
            throw new IllegalArgumentException("Block name cannot be null or empty");
        }

        // Block state, WorldEdit-style: oak_stairs[facing=east,half=bottom]
        int open = blockName.indexOf('[');
        if (open > 0 && blockName.endsWith("]")) {
            Block base = resolveBlock(blockName.substring(0, open));
            return withState(base, blockName.substring(open + 1, blockName.length() - 1));
        }

        Identifier id = tryParseIdentifier(blockName);
        if (id != null) {
            if (Registries.BLOCK.containsId(id)) {
                return new FabricBlockImpl(id.toString());
            } else {
                throw new IllegalArgumentException("Block not found in registry: " + id);
            }
        }

        if (!blockName.contains(":")) {
            try {
                Identifier minecraftId = Identifier.of("minecraft", blockName);
                if (Registries.BLOCK.containsId(minecraftId)) {
                    LOGGER.log(Level.FINE, "Resolved block: " + blockName + " -> " + minecraftId);
                    return new FabricBlockImpl(minecraftId.toString());
                } else {
                    throw new IllegalArgumentException("Block not found: minecraft:" + blockName);
                }
            } catch (IllegalArgumentException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalArgumentException("Invalid block name: " + blockName + " (" + e.getMessage() + ")");
            }
        }

        try {
            if (NUMERIC_LEGACY_PATTERN.matcher(blockName).matches()) {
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
                    String mapped = mapper.mapLegacyToCanonical(blockName);
                    if (mapped != null) {
                        LOGGER.log(Level.FINE, "Resolved legacy ID: " + blockName + " -> " + mapped);
                        return new FabricBlockImpl(mapped);
                    } else {
                        throw new IllegalArgumentException("Cannot map legacy block ID: " + blockName);
                    }
                } catch (MappingException me) {
                    throw new IllegalArgumentException("Failed to map legacy block ID: " + blockName + " (" + me.getMessage() + ")");
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalArgumentException("Error mapping legacy block: " + blockName);
        }

        throw new IllegalArgumentException("Unknown block type: " + blockName + ". " +
            "Use format 'blockname' (will use minecraft:blockname) or 'namespace:blockname'");
    }
}