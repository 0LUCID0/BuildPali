package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import dev.buildpali.core.logic.command.syntax.CommandVariables;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.logic.command.syntax.PosOption;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelCommandExecutor;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.command.argument.PosArgument;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/**
 * The one way to name a block position in a command (docs/ROADMAP.md item 3): {@code me} where the player stands,
 * {@code aim} the block the player looks at, {@code pos1}/{@code pos2} the selection corners, or coordinates as
 * Minecraft writes them ({@code x y z}, {@code ~ ~1 ~}, {@code ^ ^ ^2}), all resolved when the command runs.
 */
public final class PointArgumentType implements ArgumentType<PointArgumentType.Point> {

    /** The words a point can be, besides coordinates. */
    public static final List<String> WORDS = List.of("me", "aim", "pos1", "pos2");
    /** How far {@code aim} looks for a block. */
    public static final double AIM_RANGE = 256;

    private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(
        word -> BuildPaliCoreFabricMod.msg("arg.point.unknown", "word", String.valueOf(word)));
    private static final Collection<String> EXAMPLES = Arrays.asList("me", "aim", "pos1", "10 64 -3", "~ ~1 ~");

    /** A parsed point: one of {@link #WORDS}, or Minecraft coordinates. */
    public static final class Point {
        final String word;
        final PosArgument coords;

        Point(String word, PosArgument coords) {
            this.word = word;
            this.coords = coords;
        }
    }

    private PointArgumentType() {
    }

    public static PointArgumentType point() {
        return new PointArgumentType();
    }

    /** The point {@code me} stands for, for a command that was given none. */
    public static Point me() {
        return new Point("me", null);
    }

    /** The point {@code aim} stands for: the block the player looks at. */
    public static Point aim() {
        return new Point("aim", null);
    }

    @Override
    public Point parse(StringReader reader) throws CommandSyntaxException {
        if (reader.canRead() && Character.isLetter(reader.peek())) {
            int start = reader.getCursor();
            String word = reader.readUnquotedString().toLowerCase(Locale.ROOT);
            if (WORDS.contains(word)) return new Point(word, null);
            reader.setCursor(start);
            throw UNKNOWN.createWithContext(reader, word);
        }
        int place = CommandVariables.takesPlace(reader.getRemaining());
        // one word of its own is a point's name; before another number it is a coordinate, read as one
        if (place > 0 && !reader.getRemaining().substring(place).matches("\\s+[-+~^$.0-9].*")) {
            reader.setCursor(reader.getCursor() + place);
            return me();
        }
        return new Point(null, BlockPosArgumentType.blockPos().parse(reader));
    }

    /** The block position of argument {@code name}, or null after telling the source why there is none. */
    public static BlockPos get(CommandContext<ServerCommandSource> ctx, String name) {
        return resolve(ctx.getSource(), ctx.getArgument(name, Point.class));
    }

    /** The block position {@code point} names for {@code source}, or null after telling it why there is none. */
    public static BlockPos resolve(ServerCommandSource source, Point point) {
        if (point.coords != null) return point.coords.toAbsoluteBlockPos(source);
        if ("me".equals(point.word)) return BlockPos.ofFloored(source.getPosition());
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("arg.point.needs_player", "word", point.word));
            return null;
        }
        if ("aim".equals(point.word)) {
            BlockHitResult hit = SelCommandExecutor.raytraceBlock(player, AIM_RANGE);
            if (hit == null || hit.getType() == HitResult.Type.MISS) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.no.block"));
                return null;
            }
            return hit.getBlockPos();
        }
        try {
            BlockPos3i p = PosOption.parsePos(point.word, player.getUuidAsString());
            return new BlockPos(p.getX(), p.getY(), p.getZ());
        } catch (OptionException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option." + e.key(), "word", e.word()));
            return null;
        }
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String w : WORDS) if (w.startsWith(typed)) builder.suggest(w, pointTooltip(w));
        if (!(context.getSource() instanceof net.minecraft.command.CommandSource)
                || (!typed.isEmpty() && Character.isLetter(typed.charAt(0)))) {
            return builder.buildFuture();
        }
        return BlockPosArgumentType.blockPos().listSuggestions(context, builder);
    }

    private static Text pointTooltip(String word) {
        return switch (word) {
            case "me" -> Text.literal("point: player pos");
            case "aim" -> Text.literal("point: looked-at block");
            case "pos1" -> Text.literal("point: selection corner 1");
            case "pos2" -> Text.literal("point: selection corner 2");
            default -> Text.literal("point");
        };
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}
