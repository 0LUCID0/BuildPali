package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.core.logic.command.alias.AliasParameterParser;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes;

/**
 * Manages runtime dynamic root slash commands (/name and //name) on the Brigadier dispatcher.
 * Commands registered here require zero server reloads and sync dynamically across all clients.
 */
public final class DynamicRootCommandManager {
    private static final Logger LOGGER = Logger.getLogger(DynamicRootCommandManager.class.getName());

    public record RootCommandEntry(String name, String targetCommand, String creatorId, boolean isMacro) {}

    private static final Map<String, RootCommandEntry> REGISTERED_ROOTS = new ConcurrentHashMap<>();
    private static final java.util.regex.Pattern WHITESPACE_PATTERN = java.util.regex.Pattern.compile("\\s+");

    private DynamicRootCommandManager() {}

    /**
     * Registers a root-level slash command dynamically.
     * If name is "mywall", both "/mywall" and "//mywall" will be registered.
     */
    public static boolean registerRoot(
            CommandDispatcher<ServerCommandSource> dispatcher,
            MinecraftServer server,
            String name,
            String targetCommand,
            String creatorId,
            boolean isMacro) {

        if (dispatcher == null || name == null || name.trim().isEmpty()) {
            return false;
        }

        String cleanName = name.startsWith("/") ? name.substring(1) : name;
        cleanName = cleanName.toLowerCase(Locale.ROOT).trim();

        if (CommandUtils.isReservedCommandName(cleanName)) {
            return false;
        }

        // Check collision with existing non-dynamic command
        CommandNode<ServerCommandSource> existing = dispatcher.getRoot().getChild(cleanName);
        if (existing != null && !REGISTERED_ROOTS.containsKey(cleanName)) {
            LOGGER.warning("Cannot register root command '" + cleanName + "': already taken by server or vanilla.");
            return false;
        }

        RootCommandEntry entry = new RootCommandEntry(cleanName, targetCommand, creatorId, isMacro);
        REGISTERED_ROOTS.put(cleanName, entry);

        // Register "/name", and "//name" (stored as literal "/name") only where it is ours to take
        registerLiteralNode(dispatcher, cleanName, entry);
        if (mayRegisterDoubleSlash(dispatcher, cleanName)) {
            registerLiteralNode(dispatcher, "/" + cleanName, entry);
            DOUBLE_SLASH_ROOTS.add(cleanName);
        }

        if (server != null) {
            CommandUtils.syncCommandTreeAll(server);
        }
        return true;
    }

    /**
     * Unregisters a dynamically registered root slash command.
     */
    public static boolean unregisterRoot(
            CommandDispatcher<ServerCommandSource> dispatcher,
            MinecraftServer server,
            String name) {

        if (dispatcher == null || name == null) {
            return false;
        }

        String cleanName = name.startsWith("/") ? name.substring(1) : name;
        cleanName = cleanName.toLowerCase(Locale.ROOT).trim();

        if (!REGISTERED_ROOTS.containsKey(cleanName)) {
            return false;
        }

        REGISTERED_ROOTS.remove(cleanName);
        removeLiteralNode(dispatcher, cleanName);
        if (DOUBLE_SLASH_ROOTS.remove(cleanName)) {
            // only our own: "//name" may belong to WorldEdit, and removing it would delete theirs
            removeLiteralNode(dispatcher, "/" + cleanName);
        }

        if (server != null) {
            CommandUtils.syncCommandTreeAll(server);
        }
        return true;
    }

    public static boolean mountAlias(MinecraftServer server, String name, String command, String ownerId) {
        if (server == null) return false;
        return registerRoot(server.getCommandManager().getDispatcher(), server, name, command, ownerId, false);
    }

    public static boolean unmountAlias(MinecraftServer server, String name) {
        if (server == null) return false;
        return unregisterRoot(server.getCommandManager().getDispatcher(), server, name);
    }

    public static boolean isRootRegistered(String name) {
        if (name == null) return false;
        String clean = name.startsWith("/") ? name.substring(1) : name;
        return REGISTERED_ROOTS.containsKey(clean.toLowerCase(Locale.ROOT));
    }

    public static Map<String, RootCommandEntry> getRegisteredRoots() {
        return Collections.unmodifiableMap(REGISTERED_ROOTS);
    }

    /** Names whose "//name" literal we registered, and so may re-register or remove. */
    private static final Set<String> DOUBLE_SLASH_ROOTS = ConcurrentHashMap.newKeySet();

    /**
     * "//" is WorldEdit's namespace. With WorldEdit installed, registering "//name" merges
     * our node into WorldEdit's and Brigadier keeps whichever registered last — it varies
     * by launch — so the we_compat preset (pos1 -> bp sel pos1, ...) intermittently took
     * over WorldEdit's own //pos1, //set, //copy. Also skip literals another mod owns.
     */
    private static boolean mayRegisterDoubleSlash(CommandDispatcher<ServerCommandSource> dispatcher, String cleanName) {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("worldedit")) return false;
        return dispatcher.getRoot().getChild("/" + cleanName) == null || DOUBLE_SLASH_ROOTS.contains(cleanName);
    }

    private static void registerLiteralNode(
            CommandDispatcher<ServerCommandSource> dispatcher,
            String literalName,
            RootCommandEntry entry) {

        LiteralArgumentBuilder<ServerCommandSource> builder = CommandManager.literal(literalName)
            .executes(ctx -> executeRoot(ctx, entry, null))
            .then(CommandManager.argument("args", StringArgumentType.greedyString())
                .suggests((ctx, suggestionsBuilder) -> suggestRootArgs(dispatcher, ctx, entry, suggestionsBuilder))
                .executes(ctx -> executeRoot(ctx, entry, StringArgumentType.getString(ctx, "args"))));

        dispatcher.register(builder);
    }

    @SuppressWarnings("unchecked")
    private static void removeLiteralNode(CommandDispatcher<ServerCommandSource> dispatcher, String literalName) {
        try {
            CommandNode<ServerCommandSource> root = dispatcher.getRoot();
            Field childrenField = CommandNode.class.getDeclaredField("children");
            childrenField.setAccessible(true);
            Map<String, CommandNode<ServerCommandSource>> children =
                (Map<String, CommandNode<ServerCommandSource>>) childrenField.get(root);
            children.remove(literalName);

            Field literalsField = CommandNode.class.getDeclaredField("literals");
            literalsField.setAccessible(true);
            Map<String, LiteralCommandNode<ServerCommandSource>> literals =
                (Map<String, LiteralCommandNode<ServerCommandSource>>) literalsField.get(root);
            literals.remove(literalName);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to remove root literal '" + literalName + "' via reflection: " + e.getMessage());
        }
    }

    private static int executeRoot(CommandContext<ServerCommandSource> ctx, RootCommandEntry entry, String extraArgs) {
        ServerCommandSource source = ctx.getSource();
        if (!CommandRecursionGuard.checkAndPush()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.recursion_limit",
                "max", String.valueOf(CommandRecursionGuard.MAX_DEPTH)), false);
            return 0;
        }

        try {
            String fullCommand = entry.targetCommand();
            if (fullCommand.contains("{")) {
                String[] args = (extraArgs != null && !extraArgs.trim().isEmpty())
                    ? WHITESPACE_PATTERN.split(extraArgs.trim())
                    : new String[0];
                fullCommand = AliasParameterParser.substituteParameters(fullCommand, args);
            } else if (extraArgs != null && !extraArgs.trim().isEmpty()) {
                fullCommand = fullCommand + " " + extraArgs.trim();
            }

            // Normalise command prefix
            String exec = fullCommand.startsWith("/") ? fullCommand.substring(1) : fullCommand;
            if (!exec.startsWith("bp ")) {
                exec = "bp " + exec;
            }

            var server = source.getServer();
            if (server != null) {
                return BrushRecipes.dispatch(source, exec);
            }
            return 0;
        } catch (Exception e) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()), false);
            return 0;
        } finally {
            CommandRecursionGuard.pop();
        }
    }

    private static CompletableFuture<Suggestions> suggestRootArgs(
            CommandDispatcher<ServerCommandSource> dispatcher,
            CommandContext<ServerCommandSource> ctx,
            RootCommandEntry entry,
            SuggestionsBuilder builder) {

        String remaining = builder.getRemaining();
        String target = entry.targetCommand();
        String fullInput = (target.startsWith("/") ? target.substring(1) : target) + " " + remaining;
        if (!fullInput.startsWith("bp ")) {
            fullInput = "bp " + fullInput;
        }

        try {
            var parseResults = dispatcher.parse(fullInput, ctx.getSource());
            return dispatcher.getCompletionSuggestions(parseResults).thenApply(sug -> {
                for (var s : sug.getList()) {
                    builder.suggest(s.getText());
                }
                return builder.build();
            });
        } catch (Exception ignored) {
            return builder.buildFuture();
        }
    }
}
