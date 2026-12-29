package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.blockentity.BlockEntityWriteScope;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.HeldResult;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobFootprint;
import dev.buildpali.core.platform.fabric.v1_21_1.command.NestedCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaChanges;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /bp run <command>}: a command of the game or another mod, in the player's edit order, with the player's own
 * permissions for it and one undo step for the blocks and entities it changes.
 */
public final class VanillaRun {

    private VanillaRun() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> bp) {
        bp.then(CommandManager.literal("run")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.edit", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "run"))
            .then(CommandManager.argument("command", StringArgumentType.greedyString())
                .suggests(VanillaRun::suggest)
                .executes(VanillaRun::run)));
    }

    private static int run(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        String typed = StringArgumentType.getString(ctx, "command").trim();
        String line = typed.startsWith("/") ? typed.substring(1) : typed;
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.run.player"));
            return 0;
        }
        if (line.equals("bp") || line.startsWith("bp ")) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.run.bp"));
            return 0;
        }
        String id = player.getUuidAsString();
        // an AI's edits are checked one by one; a command of the game's would pass all of those checks
        if (BlockEntityWriteScope.actorFor(id, BlockEntityActor.PLAYER) == BlockEntityActor.AI) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.run.ai"));
            return 0;
        }
        // after the player's earlier edits: the command must see them, and the undo steps must be in the order typed
        HeldResult held = HeldResult.startOf(source);
        return PlayerWorkQueue.getOrCreate(id).runInTurn(source.getServer(), JobFootprint.UNKNOWN, "run " + line, () -> {
            int result = 0;
            try {
                result = runNow(source, player, line);
            } finally {
                if (held != null) held.ended(result > 0, result);
            }
            return result;
        });
    }

    private static int runNow(ServerCommandSource source, ServerPlayerEntity player, String line) {
        VanillaChanges changes = VanillaChanges.begin(source.getWorld());
        if (changes == null) return NestedCommands.run(source, line);   // inside another /bp run, which notes this too
        int result;
        VanillaChanges.Summary summary;
        try (changes) {
            result = NestedCommands.run(source, line);
            summary = changes.record(player, "/" + line);
        }
        if (summary.blocks() + summary.entities() > 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.run.recorded",
                "blocks", String.valueOf(summary.blocks()), "entities", String.valueOf(summary.entities())), false);
        } else if (result > 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.run.nothing"), false);
        }
        if (summary.entitiesSkipped()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.run.too_many_entities",
                "max", String.valueOf(VanillaChanges.MAX_ENTITIES)), false);
        }
        if (summary.otherWorld()) source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.run.other_world"), false);
        return result;
    }

    /** The completions the command has on its own, moved to where it stands in this line. */
    private static CompletableFuture<Suggestions> suggest(CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        String typed = builder.getRemaining();
        int slash = typed.startsWith("/") ? 1 : 0;
        String line = typed.substring(slash);
        int offset = builder.getStart() + slash;
        var dispatcher = ctx.getSource().getServer().getCommandManager().getDispatcher();
        return dispatcher.getCompletionSuggestions(dispatcher.parse(new StringReader(line), ctx.getSource()))
            .thenApply(found -> {
                List<Suggestion> moved = found.getList().stream()
                    .filter(s -> !(s.getRange().getStart() == 0 && s.getText().equals("bp")))
                    .map(s -> new Suggestion(moved(s.getRange(), offset), s.getText(), s.getTooltip())).toList();
                return new Suggestions(moved(found.getRange(), offset), moved);
            });
    }

    private static StringRange moved(StringRange range, int by) {
        return new StringRange(range.getStart() + by, range.getEnd() + by);
    }
}
