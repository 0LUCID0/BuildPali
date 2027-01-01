package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Number arguments that mean one thing in every command: a height checked against the world
 * the command runs in, and semantic radius bounds (brush, search, workload, stroke) checked
 * against the server's configured {@link EditLimits}.
 *
 * <p>The command tree is built at server start and knows no world, so a height's bound here is the tallest world a
 * dimension type can declare; the world's own height (a datapack or mod may change it per dimension) is checked when
 * the command runs.
 */
public final class NumberArguments {

    private NumberArguments() {}

    /** The tallest world a dimension type can declare (Minecraft's own limit for {@code height}). */
    public static final int MAX_WORLD_HEIGHT = 4064;
    /** Hard tree ceiling for brush size; runtime checks clamp/reject against the player's limit ({@link EditLimits#of}). */
    public static final int MAX_BRUSH_RADIUS = 128;
    /** Hard tree ceiling for search distance; runtime checks reject above the player's limit ({@link EditLimits#of}). */
    public static final int MAX_SEARCH_RADIUS = 512;
    /** Hard tree ceiling for workload-bounded tools; runtime checks reject above the player's limit ({@link EditLimits#of}). */
    public static final int MAX_WORKLOAD_RADIUS = 512;
    /** Maximum radius for stroke/item brushes that permit 0 (point-only mode). */
    public static final int MAX_STROKE_RADIUS = 16;

    private static final Dynamic2CommandExceptionType TOO_TALL = new Dynamic2CommandExceptionType(
        (asked, world) -> BuildPaliCoreFabricMod.msg("arg.number.height_over_world",
            "height", String.valueOf(asked), "max", String.valueOf(world)));

    private static final Dynamic2CommandExceptionType RADIUS_OVER_LIMIT = new Dynamic2CommandExceptionType(
        (asked, max) -> BuildPaliCoreFabricMod.msg("arg.number.radius_over_limit",
            "radius", String.valueOf(asked), "max", String.valueOf(max)));

    /** A height in blocks, from 1; the world's limit is checked by {@link #height(CommandContext, String)}. */
    public static IntegerArgumentType height() {
        return IntegerArgumentType.integer(1, MAX_WORLD_HEIGHT);
    }

    /** The height argument {@code name}, refused when it is taller than the world the command runs in. */
    public static int height(CommandContext<ServerCommandSource> ctx, String name) throws CommandSyntaxException {
        int h = IntegerArgumentType.getInteger(ctx, name);
        int world = ctx.getSource().getWorld().getHeight();
        if (h > world) throw TOO_TALL.create(h, world);
        return h;
    }

    /** An integer brush radius (1..{@value #MAX_BRUSH_RADIUS}); runtime checked against the player's limit ({@link EditLimits#of}). */
    public static IntegerArgumentType brushRadius() {
        return IntegerArgumentType.integer(1, MAX_BRUSH_RADIUS);
    }

    /** Reads an integer brush radius and refuses values above the player's limit ({@link EditLimits#of}). */
    public static int brushRadius(CommandContext<ServerCommandSource> ctx, String name) throws CommandSyntaxException {
        int r = IntegerArgumentType.getInteger(ctx, name);
        int max = EditLimits.of(ctx.getSource()).maxBrushRadius();
        if (r > max) throw RADIUS_OVER_LIMIT.create(r, max);
        return r;
    }

    /** An integer brush radius allowing 0 (0..{@value #MAX_BRUSH_RADIUS}); runtime checked against the player's limit ({@link EditLimits#of}). */
    public static IntegerArgumentType brushRadiusZeroable() {
        return IntegerArgumentType.integer(0, MAX_BRUSH_RADIUS);
    }

    /** Reads a 0-allowed brush radius and refuses values above the player's limit ({@link EditLimits#of}). */
    public static int brushRadiusZeroable(CommandContext<ServerCommandSource> ctx, String name) throws CommandSyntaxException {
        int r = IntegerArgumentType.getInteger(ctx, name);
        int max = EditLimits.of(ctx.getSource()).maxBrushRadius();
        if (r > max) throw RADIUS_OVER_LIMIT.create(r, max);
        return r;
    }

    /** A decimal brush radius (1..{@value #MAX_BRUSH_RADIUS}); runtime checked against the player's limit ({@link EditLimits#of}). */
    public static DoubleArgumentType brushRadiusDouble() {
        return DoubleArgumentType.doubleArg(1, MAX_BRUSH_RADIUS);
    }

    /** Reads a decimal brush radius and refuses values above the player's limit ({@link EditLimits#of}). */
    public static double brushRadiusDouble(CommandContext<ServerCommandSource> ctx, String name) throws CommandSyntaxException {
        double r = DoubleArgumentType.getDouble(ctx, name);
        int max = EditLimits.of(ctx.getSource()).maxBrushRadius();
        if (r > max) throw RADIUS_OVER_LIMIT.create(r == Math.rint(r) ? String.valueOf((long) r) : String.valueOf(r), max);
        return r;
    }

    /** A stroke/item radius that permits 0 for single-block/point mode (0..{@value #MAX_STROKE_RADIUS}). */
    public static IntegerArgumentType strokeRadius() {
        return IntegerArgumentType.integer(0, MAX_STROKE_RADIUS);
    }

    /** A search radius around a point (1..{@value #MAX_SEARCH_RADIUS}); runtime checked against the player's limit ({@link EditLimits#of}). */
    public static IntegerArgumentType searchRadius() {
        return IntegerArgumentType.integer(1, MAX_SEARCH_RADIUS);
    }

    /** A search radius that permits 0 for exact-block matches (0..{@value #MAX_SEARCH_RADIUS}). */
    public static IntegerArgumentType searchRadiusZeroable() {
        return IntegerArgumentType.integer(0, MAX_SEARCH_RADIUS);
    }

    /** Reads a search radius and refuses values above the player's limit ({@link EditLimits#of}). */
    public static int searchRadius(CommandContext<ServerCommandSource> ctx, String name) throws CommandSyntaxException {
        return readSearchRadius(ctx, name);
    }

    /** Reads a 0-allowed search radius and refuses values above the player's limit ({@link EditLimits#of}). */
    public static int searchRadiusZeroable(CommandContext<ServerCommandSource> ctx, String name) throws CommandSyntaxException {
        return readSearchRadius(ctx, name);
    }

    private static int readSearchRadius(CommandContext<ServerCommandSource> ctx, String name) throws CommandSyntaxException {
        int r = IntegerArgumentType.getInteger(ctx, name);
        int max = EditLimits.of(ctx.getSource()).maxSearchRadius();
        if (r > max) throw RADIUS_OVER_LIMIT.create(r, max);
        return r;
    }

    /** A workload-bounded radius (1..{@value #MAX_WORKLOAD_RADIUS}); runtime checked against the player's limit ({@link EditLimits#of}). */
    public static IntegerArgumentType workloadRadius() {
        return IntegerArgumentType.integer(1, MAX_WORKLOAD_RADIUS);
    }

    /** Reads a workload radius and refuses values above the player's limit ({@link EditLimits#of}). */
    public static int workloadRadius(CommandContext<ServerCommandSource> ctx, String name) throws CommandSyntaxException {
        int r = IntegerArgumentType.getInteger(ctx, name);
        int max = EditLimits.of(ctx.getSource()).maxWorkloadRadius();
        if (r > max) throw RADIUS_OVER_LIMIT.create(r, max);
        return r;
    }

    /** A density as a percentage, 0 to 100 (decimals allowed: {@code 0.5} is half a percent). */
    public static DoubleArgumentType density() {
        return DoubleArgumentType.doubleArg(0, 100);
    }

    /** The density argument {@code name} as a percentage. */
    public static double density(CommandContext<ServerCommandSource> ctx, String name) {
        return DoubleArgumentType.getDouble(ctx, name);
    }
}
