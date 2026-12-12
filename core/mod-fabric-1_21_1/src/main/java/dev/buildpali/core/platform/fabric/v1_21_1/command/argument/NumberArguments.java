package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Number arguments that mean one thing in every command (docs/ROADMAP.md item 3): a height checked against the world
 * the command runs in, and density as one percentage.
 *
 * <p>The command tree is built at server start and knows no world, so a height's bound here is the tallest world a
 * dimension type can declare; the world's own height (a datapack or mod may change it per dimension) is checked when
 * the command runs.
 */
public final class NumberArguments {

    private NumberArguments() {}

    /** The tallest world a dimension type can declare (Minecraft's own limit for {@code height}). */
    public static final int MAX_WORLD_HEIGHT = 4064;

    private static final Dynamic2CommandExceptionType TOO_TALL = new Dynamic2CommandExceptionType(
        (asked, world) -> BuildPaliCoreFabricMod.msg("arg.number.height_over_world",
            "height", String.valueOf(asked), "max", String.valueOf(world)));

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

    /** A density as a percentage, 0 to 100 (decimals allowed: {@code 0.5} is half a percent). */
    public static DoubleArgumentType density() {
        return DoubleArgumentType.doubleArg(0, 100);
    }

    /** The density argument {@code name} as a percentage. */
    public static double density(CommandContext<ServerCommandSource> ctx, String name) {
        return DoubleArgumentType.getDouble(ctx, name);
    }
}
