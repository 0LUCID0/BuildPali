package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.schem;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler.inTurn;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectArchiveCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.network.BlueprintInstallPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectArchiveService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;

import java.io.FileNotFoundException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;

/**
 * Handles schematic file I/O operations (save, load, paste, info, list, delete, move, export, share code),
 * including unified {@code .bpobj} object archive operations.
 *
 * <p>Parts:
 * <ul>
 *   <li>command registration and name suggestions (schematics + {@code .bpobj} archives)</li>
 *   <li>unified load/paste/info/list/delete routing across schematics and object archives</li>
 *   <li>save, export, and blueprint code encoding</li>
 * </ul>
 */
public final class SchemIOCommandHandler {

    private SchemIOCommandHandler() {}

    private static SchematicManagerState.SchematicManagerAdapter manager() {
        return SchematicManagerState.getSchematicManager();
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> schem) {
        var saveFromOpts = OptionsArgument.declare("from", CommandOptions.Kind.VALUE);
        schem.then(CommandManager.literal("save")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "save"))
            .then(OptionsArgument.attach(
                CommandManager.argument("name", PatternArgumentType.pattern())
                    .suggests(SchemIOCommandHandler::suggestFolders),
                saveFromOpts, java.util.Map.of("from", new String[]{"clipboard", "object"}), (ctx, o) -> {
                    String name = StringArgumentType.getString(ctx, "name");
                    String from = OptionsArgument.choice(ctx, o, "from", "clipboard", "clipboard", "object");
                    if (from == null) return 0;
                    return "object".equals(from)
                        ? ObjectArchiveCommandHandler.executeSave(ctx, name)
                        : inTurn(ctx, c -> executeSave(ctx, name));
                })));

        schem.then(CommandManager.literal("load")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "load"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestNames)
                .executes(ctx -> executeLoadOrObject(ctx, StringArgumentType.getString(ctx, "name")))));

        var pasteOpts = OptionsArgument.declare("hidden", CommandOptions.Kind.BOOLEAN);
        pasteOpts.putAll(BasicClipboardActionHandler.PASTE_OPTIONS);
        schem.then(CommandManager.literal("paste")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "paste"))
            .then(OptionsArgument.attach(
                CommandManager.argument("name", PatternArgumentType.pattern())
                    .suggests(SchemIOCommandHandler::suggestNames),
                pasteOpts, (ctx, o) -> executePasteOrObject(ctx,
                    StringArgumentType.getString(ctx, "name"), o))));

        schem.then(CommandManager.literal("info")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "info"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestNames)
                .executes(ctx -> inTurn(ctx, c -> executeInfo(ctx, StringArgumentType.getString(ctx, "name"))))));

        schem.then(CommandManager.literal("list")
            .executes(ctx -> inTurn(ctx, SchemIOCommandHandler::executeList)));

        schem.then(CommandManager.literal("code")
            .executes(ctx -> inTurn(ctx, c -> executeCode(ctx, "blueprint")))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> inTurn(ctx, c -> executeCode(ctx, StringArgumentType.getString(ctx, "name"))))));

        schem.then(CommandManager.literal("delete")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "delete"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestNames)
                .executes(ctx -> inTurn(ctx, c -> executeDelete(ctx, StringArgumentType.getString(ctx, "name"))))));

        schem.then(CommandManager.literal("move")
            .then(CommandManager.argument("name", StringArgumentType.string())
                .suggests(SchemIOCommandHandler::suggestNames)
                .then(CommandManager.argument("folder", StringArgumentType.greedyString())
                    .executes(ctx -> inTurn(ctx, c -> {
                        String name = StringArgumentType.getString(ctx, "name");
                        try {
                            String moved = manager().move(name, StringArgumentType.getString(ctx, "folder"));
                            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.moved", "name", name, "to", moved), false);
                            return 1;
                        } catch (Exception e) {
                            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.schem.move_failed", "detail", e)));
                            return 0;
                        }
                    })))));

        schem.then(CommandManager.literal("export")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "export"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestFolders)
                .executes(ctx -> inTurn(ctx, c -> executeExport(ctx, StringArgumentType.getString(ctx, "name"), false)))
                .then(OptionsArgument.slot(OptionsArgument.declare("overwrite", CommandOptions.Kind.BOOLEAN),
                    (ctx, o) -> inTurn(ctx, c -> executeExport(ctx, StringArgumentType.getString(ctx, "name"), o.flag("overwrite")))))));
    }

    public static CompletableFuture<Suggestions> suggestNames(
            CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        String prefix = builder.getRemaining();
        try {
            for (SchematicManagerState.SchematicInfo info : manager().list()) {
                if (info.getName() != null && info.getName().startsWith(prefix)) {
                    builder.suggest(info.getName());
                }
            }
        } catch (Exception ignored) { }
        try {
            for (String name : VoxelObjectArchiveService.getInstance().listArchives()) {
                if (name.startsWith(prefix)) builder.suggest(name);
            }
        } catch (Exception ignored) { }
        return builder.buildFuture();
    }

    private static boolean hasArchive(String name) {
        try {
            VoxelObjectArchiveService svc = VoxelObjectArchiveService.getInstance();
            return svc.listArchives().contains(svc.sanitizeName(name));
        } catch (Exception ignored) {
            return false;
        }
    }

    private static int executeLoadOrObject(CommandContext<ServerCommandSource> ctx, String name) {
        if (hasArchive(name) && !hasSchematic(name)) return ObjectArchiveCommandHandler.executeLoad(ctx, name);
        return inTurn(ctx, c -> load(ctx, name) == null ? 0 : 1);
    }

    private static int executePasteOrObject(CommandContext<ServerCommandSource> ctx, String name, CommandOptions options) {
        boolean hidden = options.flag("hidden");
        if (hidden || (hasArchive(name) && !hasSchematic(name))) {
            for (String word : BasicClipboardActionHandler.PASTE_OPTIONS.keySet()) {
                if (!options.has(word)) continue;
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.schem.object_no_option", "word", word));
                return 0;
            }
            return ObjectArchiveCommandHandler.executePaste(ctx, name, hidden);
        }
        return executePaste(ctx, name, options);
    }

    private static boolean hasSchematic(String name) {
        try {
            Clipboard c = manager().load(name);
            return c != null && c.getBlockCount() > 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static int executeInfo(CommandContext<ServerCommandSource> ctx, String name) {
        if (hasArchive(name)) {
            return ObjectArchiveCommandHandler.executeSummary(ctx, name);
        }
        ServerCommandSource source = ctx.getSource();
        try {
            Clipboard loaded = manager().load(name);
            if (loaded == null || loaded.getBlockCount() == 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.not_found", "name", name));
                return 0;
            }
            var bounds = loaded.getBounds();
            int w = bounds == null ? 0 : bounds.getMax().getX() - bounds.getMin().getX() + 1;
            int h = bounds == null ? 0 : bounds.getMax().getY() - bounds.getMin().getY() + 1;
            int d = bounds == null ? 0 : bounds.getMax().getZ() - bounds.getMin().getZ() + 1;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.info",
                "name", name,
                "w", String.valueOf(w),
                "h", String.valueOf(h),
                "d", String.valueOf(d),
                "blocks", String.valueOf(loaded.getBlockCount())), false);
            return 1;
        } catch (FileNotFoundException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.not_found", "name", name));
            return 0;
        } catch (Exception e) {
            source.sendError(Text.literal(String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static CompletableFuture<Suggestions> suggestFolders(
            CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        try {
            Set<String> folders = new TreeSet<>();
            for (SchematicManagerState.SchematicInfo info : manager().list()) {
                String n = info.getName();
                for (int k = n == null ? -1 : n.indexOf('/'); k > 0; k = n.indexOf('/', k + 1)) {
                    folders.add(n.substring(0, k + 1));
                }
            }
            for (String f : folders) {
                if (f.startsWith(builder.getRemaining())) builder.suggest(f);
            }
        } catch (Exception ignored) { }
        return builder.buildFuture();
    }

    public static int executeSave(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            Clipboard clipboard =
                BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (clipboard == null || clipboard.getBlockCount() == 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            manager().save(clipboard, name);
            int blocks = clipboard.getBlockCount();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.saved", "name", name, "blocks", blocks), false);
            return 1;
        } catch (Exception e) {
            source.sendError(Text.literal(String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeCode(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            var clipboard = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (clipboard == null || clipboard.getBlockCount() == 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            String code = SchematicManagerState.encodeCode(clipboard, name);
            int max = BlueprintInstallPayload.MAX_CODE;
            if (code.length() > max) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.code.too_big",
                    "size", String.valueOf(code.length()), "max", String.valueOf(max)));
                return 0;
            }
            String shown = SchematicManagerState.codeName(name);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.code.ready",
                    "name", shown, "size", String.valueOf(code.length()))
                .styled(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, code))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        BuildPaliCoreFabricMod.msg("msg.schem.code.hover")))), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /** Makes the file {@code name} the player's clipboard and says so; null (said too) when it can't be read. */
    private static Clipboard load(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        try {
            Clipboard clipboard = manager().load(name);
            if (clipboard == null || clipboard.getBlockCount() == 0) throw new FileNotFoundException(name);
            ServerPlayerEntity player = source.getPlayerOrThrow();
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), clipboard);
            ShapeBiomeGhostHelper.sendClipboardGhostMapFromClipboard(player, clipboard);
            int blocks = clipboard.getBlockCount();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.loaded", "name", name, "blocks", blocks), false);
            int entities = ClipboardEngine.entitiesOf(clipboard).size();
            if (entities > 0) source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.loaded_entities", "count", entities), false);
            return clipboard;
        } catch (FileNotFoundException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.not_found", "name", name));
        } catch (Exception e) {
            source.sendError(Text.literal(String.valueOf(e.getMessage())));
        }
        return null;
    }

    /** Loads {@code name} and pastes it as {@code /bp clipboard paste} would. */
    private static int executePaste(CommandContext<ServerCommandSource> ctx, String name, CommandOptions options) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        Clipboard[] loaded = {null};
        int read = inTurn(ctx, c -> (loaded[0] = load(ctx, name)) == null ? 0 : 1);
        return read == 0 ? 0 : BasicClipboardActionHandler.paste(ctx, () -> loaded[0], options);
    }

    public static int executeExport(CommandContext<ServerCommandSource> ctx, String name, boolean overwrite) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            Clipboard clipboard =
                BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (clipboard == null || clipboard.getBlockCount() == 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            Path file = manager().exportForWorldEdit(clipboard, name, overwrite);
            String fileName = file.getFileName().toString();
            String base = fileName.substring(0, fileName.length() - ".schem".length());
            int blocks = clipboard.getBlockCount();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.exported", "name", base, "blocks", blocks), false);
            return 1;
        } catch (FileAlreadyExistsException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.export_exists", "name", e.getFile()));
            return 0;
        } catch (Exception e) {
            source.sendError(Text.literal(String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        List<SchematicManagerState.SchematicInfo> all = manager().list();
        List<String> objects = List.of();
        try {
            objects = VoxelObjectArchiveService.getInstance().listArchives();
        } catch (Exception ignored) { }
        int total = all.size() + objects.size();
        if (total == 0) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.list.empty"), false);
            return 0;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.list.header",
            "page", 1, "total", 1, "count", total), false);
        for (SchematicManagerState.SchematicInfo info : all) {
            String line = "§7- §f" + info.getName()
                + (info.getFormattedSize() == null ? "" : " §8(" + info.getFormattedSize() + ")");
            source.sendFeedback(() -> Text.literal(line), false);
        }
        for (String name : objects) {
            String line = "§7- §f" + name + ".bpobj §8(object)";
            source.sendFeedback(() -> Text.literal(line), false);
        }
        return total;
    }

    public static int executeDelete(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        try {
            if (manager().delete(name)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.deleted", "name", name), false);
                return 1;
            }
            if (hasArchive(name)) {
                return ObjectArchiveCommandHandler.executeDelete(ctx, name);
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.not_found", "name", name));
            return 0;
        } catch (Exception e) {
            source.sendError(Text.literal(String.valueOf(e.getMessage())));
            return 0;
        }
    }
}
