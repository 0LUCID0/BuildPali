package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VersionPayload;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.command.argument.ScoreHolderArgumentType;
import net.minecraft.command.argument.serialize.ConstantArgumentSerializer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The mod's own argument types, each with the game's type that a client without the mod gets in its place.
 *
 * <p>Such a client cannot read a command tree that names a type it does not know, and leaves the server. The server reads
 * the line with the real type either way, and answers the completions.
 */
public final class ArgumentTypeRegistration {

    private static final Map<Class<?>, Supplier<ArgumentType<?>>> FOR_OTHERS = new HashMap<>();

    private ArgumentTypeRegistration() {}

    /** Registers every type, once; before the commands that use them. */
    public static void register() {
        if (!FOR_OTHERS.isEmpty()) return;
        // the game's only type that takes any word up to the next space: a pattern has %, commas and brackets
        Supplier<ArgumentType<?>> word = ScoreHolderArgumentType::scoreHolder;
        type("pattern", PatternArgumentType.class, PatternArgumentType::pattern, word);
        type("mask", MaskArgumentType.class, MaskArgumentType::mask, word);
        type("block_id", BlockIdArgumentType.class, BlockIdArgumentType::blockId, word);
        type("axis", AxisArgumentType.class, AxisArgumentType::axis, word);
        type("direction", DirectionArgumentType.class, DirectionArgumentType::direction, word);
        type("ratio", RatioArgumentType.class, RatioArgumentType::ratio, word);
        type("expression", ExpressionArgumentType.class, ExpressionArgumentType::expression, word);
        type("point", PointArgumentType.class, PointArgumentType::point, BlockPosArgumentType::blockPos);
    }

    private static <T extends ArgumentType<?>> void type(String name, Class<T> type, Supplier<T> make, Supplier<ArgumentType<?>> forOthers) {
        ArgumentTypeRegistry.registerArgumentType(Identifier.of("buildpali", name), type, ConstantArgumentSerializer.of(make));
        FOR_OTHERS.put(type, forOthers);
    }

    /** {@code argument} as the player behind {@code source} can read it: itself, or the game's type when their client lacks the mod. */
    @SuppressWarnings("unchecked")
    public static ArgumentBuilder<ServerCommandSource, ?> readable(ArgumentBuilder<ServerCommandSource, ?> argument, ServerCommandSource source) {
        if (!(argument instanceof RequiredArgumentBuilder<?, ?> node)) return argument;
        RequiredArgumentBuilder<ServerCommandSource, ?> ours = (RequiredArgumentBuilder<ServerCommandSource, ?>) node;
        Supplier<ArgumentType<?>> other = FOR_OTHERS.get(ours.getType().getClass());
        ServerPlayerEntity player = source.getPlayer();
        if (other == null || player == null || ServerPlayNetworking.canSend(player, VersionPayload.ID)) return argument;
        // a provider the game does not know by name is sent as "ask the server"
        return RequiredArgumentBuilder.<ServerCommandSource, Object>argument(ours.getName(), (ArgumentType<Object>) other.get())
            .suggests((context, typed) -> typed.buildFuture())
            .requires(ours.getRequirement())
            .executes(ours.getCommand())
            .forward(ours.getRedirect(), ours.getRedirectModifier(), ours.isFork());
    }
}
