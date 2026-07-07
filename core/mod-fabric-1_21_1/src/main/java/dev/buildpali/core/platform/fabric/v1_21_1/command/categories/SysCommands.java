package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import java.util.Objects;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandCategoryUtils;

public final class SysCommands {
    private SysCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> sys, CommandDispatcher<ServerCommandSource> dispatcher) {
        Objects.requireNonNull(dispatcher);

        String[] subs = new String[]{"limit", "config", "alias", "info", "help"};
        for (String sub : subs) {
            SuggestionProvider<ServerCommandSource> provider = (ctx, builder) -> {
                try {
                    String rem = builder.getRemaining();
                    String full = "bp sys " + sub + (rem.isEmpty() ? "" : " " + rem);
                    return CommandCategoryUtils.delegateSuggestions(dispatcher, full, ctx.getSource(), full.length());
                } catch (Exception e) {
                    return builder.buildFuture();
                }
            };

            LiteralArgumentBuilder<ServerCommandSource> lit = CommandManager.literal(sub)
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sys", sub))
                .then(CommandManager.argument("args", StringArgumentType.greedyString())
                    .suggests(provider)
                    .executes(ctx -> {
                        String args = StringArgumentType.getString(ctx, "args");
                        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "sys " + sub + (args == null || args.isEmpty() ? "" : " " + args));
                    })
                );
            sys.then(lit);
        }

        // /bp sys gui - Open GUI (placeholder)
        sys.then(CommandManager.literal("gui")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gui.not_available"), false);
                return 1;
            }));

        // /bp sys menu - alias for gui
        sys.then(CommandManager.literal("menu")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gui.not_available"), false);
                return 1;
            }));
    }
}
