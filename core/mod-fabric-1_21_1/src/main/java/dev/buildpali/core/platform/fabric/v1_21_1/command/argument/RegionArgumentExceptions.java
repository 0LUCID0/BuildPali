package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;

import java.util.Set;

/**
 * Command exceptions and constants for RegionArgumentType.
 */
public final class RegionArgumentExceptions {

    private RegionArgumentExceptions() {}

    public static final SimpleCommandExceptionType NO_SELECTION =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.no_selection"));

    public static final SimpleCommandExceptionType INCOMPLETE_SELECTION =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.selection_incomplete"));

    public static final DynamicCommandExceptionType UNKNOWN_SELECTOR =
        new DynamicCommandExceptionType(selector -> BuildPaliCoreFabricMod.msg("arg.unknown_region_selector", "selector", String.valueOf(selector)));

    public static final DynamicCommandExceptionType INVALID_ARGUMENT =
        new DynamicCommandExceptionType(arg -> BuildPaliCoreFabricMod.msg("arg.invalid_argument", "arg", String.valueOf(arg)));

    public static final SimpleCommandExceptionType NO_BLOCK_IN_RANGE =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.no_block_in_range"));

    public static final SimpleCommandExceptionType INVALID_COORDS =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.invalid_coords_region"));

    public static final DynamicCommandExceptionType SELECTOR_REQUIRES_PLAYER =
        new DynamicCommandExceptionType(selector -> BuildPaliCoreFabricMod.msg("arg.selector_requires_player_region", "selector", String.valueOf(selector)));

    public static final Set<String> VALID_SELECTORS = Set.of(
        "selection", "sel", "s",  // Current selection
        "here", "me", "h",        // Player-centered
        "chunk", "c",             // Current chunk
        "look", "l"               // Raytrace target
    );
}
