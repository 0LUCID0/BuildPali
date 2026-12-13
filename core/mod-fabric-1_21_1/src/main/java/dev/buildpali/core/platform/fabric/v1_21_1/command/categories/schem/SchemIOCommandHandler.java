package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.schem;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.network.BlueprintInstallPayload;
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
 * Handles schematic file I/O operations (save, load, paste, list, delete, move, export, share code).
 */
public final class SchemIOCommandHandler {

    private SchemIOCommandHandler() {}

    private static SchematicManagerState.SchematicManagerAdapter manager() {
        return SchematicManagerState.getSchematicManager();
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> schem) {
        schem.then(CommandManager.literal("save")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "save"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestFolders)
                .executes(ctx -> executeSave(ctx, StringArgumentType.getString(ctx, "name")))));

        schem.then(CommandManager.literal("load")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "load"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestNames)
                .executes(ctx -> executeLoad(ctx, StringArgumentType.getString(ctx, "name"), false))));

        schem.then(CommandManager.literal("paste")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "paste"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestNames)
                .executes(ctx -> executeLoad(ctx, StringArgumentType.getString(ctx, "name"), true))));

        schem.then(CommandManager.literal("list")
            .executes(SchemIOCommandHandler::executeList));

        schem.then(CommandManager.literal("code")
            .executes(ctx -> executeCode(ctx, "blueprint"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> executeCode(ctx, StringArgumentType.getString(ctx, "name")))));

        schem.then(CommandManager.literal("delete")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "delete"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestNames)
                .executes(ctx -> executeDelete(ctx, StringArgumentType.getString(ctx, "name")))));

        schem.then(CommandManager.literal("move")
            .then(CommandManager.argument("name", StringArgumentType.string())
                .suggests(SchemIOCommandHandler::suggestNames)
                .then(CommandManager.argument("folder", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        String name = StringArgumentType.getString(ctx, "name");
                        try {
                            String moved = manager().move(name, StringArgumentType.getString(ctx, "folder"));
                            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.moved", "name", name, "to", moved), false);
                            return 1;
                        } catch (Exception e) {
                            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.schem.move_failed", "detail", e)));
                            return 0;
                        }
                    }))));

        schem.then(CommandManager.literal("export")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schematic", "export"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestFolders)
                .executes(ctx -> executeExport(ctx, StringArgumentType.getString(ctx, "name"), false))
                .then(OptionsArgument.slot(OptionsArgument.declare("overwrite", CommandOptions.Kind.BOOLEAN),
                    (ctx, o) -> executeExport(ctx, StringArgumentType.getString(ctx, "name"), o.flag("overwrite"))))));
    }

    public static CompletableFuture<Suggestions> suggestNames(
            CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        try {
            for (SchematicManagerState.SchematicInfo info : manager().list()) {
                if (info.getName() != null && info.getName().startsWith(builder.getRemaining())) {
                    builder.suggest(info.getName());
                }
            }
        } catch (Exception ignored) { }
        return builder.buildFuture();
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

    public static int executeLoad(CommandContext<ServerCommandSource> ctx, String name, boolean paste) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            Clipboard clipboard;
            try {
                clipboard = manager().load(name);
            } catch (FileNotFoundException e) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.not_found", "name", name));
                return 0;
            }
            if (clipboard == null || clipboard.getBlockCount() == 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.not_found", "name", name));
                return 0;
            }
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), clipboard);
            ShapeBiomeGhostHelper.sendClipboardGhostMapFromClipboard(player, clipboard);
            int blocks = clipboard.getBlockCount();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.loaded", "name", name, "blocks", blocks), false);
            if (paste) {
                BlockPos3i target = BlockPos3i.of((int) Math.floor(player.getX()),
                    (int) Math.floor(player.getY()), (int) Math.floor(player.getZ()));
                return ClipboardEngine.paste(player, target, false) >= 0 ? 1 : 0;
            }
            return 1;
        } catch (Exception e) {
            source.sendError(Text.literal(String.valueOf(e.getMessage())));
            return 0;
        }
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
        if (all.isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.list.empty"), false);
            return 0;
        }
        int count = all.size();
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.list.header",
            "page", 1, "total", 1, "count", count), false);
        for (SchematicManagerState.SchematicInfo info : all) {
            String line = "§7- §f" + info.getName()
                + (info.getFormattedSize() == null ? "" : " §8(" + info.getFormattedSize() + ")");
            source.sendFeedback(() -> Text.literal(line), false);
        }
        return count;
    }

    public static int executeDelete(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        try {
            if (manager().delete(name)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.deleted", "name", name), false);
                return 1;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.not_found", "name", name));
            return 0;
        } catch (Exception e) {
            source.sendError(Text.literal(String.valueOf(e.getMessage())));
            return 0;
        }
    }
}
