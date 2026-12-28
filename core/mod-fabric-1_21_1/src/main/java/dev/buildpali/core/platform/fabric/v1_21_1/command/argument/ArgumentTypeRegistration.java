package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.minecraft.command.argument.serialize.ConstantArgumentSerializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Registers custom ArgumentTypes with Fabric API.
 * Must be called during mod initialization BEFORE commands are registered.
 */
public final class ArgumentTypeRegistration {
    private static final Logger LOGGER = LoggerFactory.getLogger(ArgumentTypeRegistration.class);
    private static boolean registered = false;

    private ArgumentTypeRegistration() {}

    /**
     * Registers all custom argument types.
     * Safe to call multiple times - will only register once.
     */
    public static void register() {
        if (registered) return;
        registered = true;

        try {

            // Register PatternArgumentType
            ArgumentTypeRegistry.registerArgumentType(
                Identifier.of("buildpali", "pattern"),
                PatternArgumentType.class,
                ConstantArgumentSerializer.of(PatternArgumentType::pattern)
            );
            LOGGER.debug("Registered PatternArgumentType");

            ArgumentTypeRegistry.registerArgumentType(
                Identifier.of("buildpali", "point"),
                PointArgumentType.class,
                ConstantArgumentSerializer.of(PointArgumentType::point)
            );

            ArgumentTypeRegistry.registerArgumentType(
                Identifier.of("buildpali", "mask"),
                MaskArgumentType.class,
                ConstantArgumentSerializer.of(MaskArgumentType::mask)
            );

            // Register BlockIdArgumentType
            ArgumentTypeRegistry.registerArgumentType(
                Identifier.of("buildpali", "block_id"),
                BlockIdArgumentType.class,
                ConstantArgumentSerializer.of(BlockIdArgumentType::blockId)
            );
            LOGGER.debug("Registered BlockIdArgumentType");

            // Register AxisArgumentType
            ArgumentTypeRegistry.registerArgumentType(
                Identifier.of("buildpali", "axis"),
                AxisArgumentType.class,
                ConstantArgumentSerializer.of(AxisArgumentType::axis)
            );
            LOGGER.debug("Registered AxisArgumentType");

            ArgumentTypeRegistry.registerArgumentType(
                Identifier.of("buildpali", "ratio"),
                RatioArgumentType.class,
                ConstantArgumentSerializer.of(RatioArgumentType::ratio)
            );

            // Register ExpressionArgumentType
            ArgumentTypeRegistry.registerArgumentType(
                Identifier.of("buildpali", "expression"),
                ExpressionArgumentType.class,
                ConstantArgumentSerializer.of(ExpressionArgumentType::expression)
            );
            LOGGER.debug("Registered ExpressionArgumentType");

            // Register DirectionArgumentType
            ArgumentTypeRegistry.registerArgumentType(
                Identifier.of("buildpali", "direction"),
                DirectionArgumentType.class,
                ConstantArgumentSerializer.of(DirectionArgumentType::direction)
            );
            LOGGER.debug("Registered DirectionArgumentType");

        } catch (Exception e) {
            LOGGER.error("Failed to register custom argument types", e);
        }
    }
}

