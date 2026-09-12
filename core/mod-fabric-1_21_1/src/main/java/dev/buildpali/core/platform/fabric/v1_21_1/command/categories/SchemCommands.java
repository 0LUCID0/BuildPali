package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;
import net.minecraft.text.Text;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Schematic commands.
 * Actual load/save implementation provided by the 3dio module.
 * materials sub-command is implemented here.
 */
public final class SchemCommands {
    private SchemCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent,
                                CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> schem = CommandManager.literal("schem")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.schem", 2))
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
                return 0;
            });

        // ── /bp schem save|load|list|delete|paste — the GUI blueprint browser's library ──
        // (these were "requires 3DIO" stubs; 3DIO's own versions read a clipboard store the
        // clipboard engine no longer uses, so both halves are served from here now)
        // Names are paths inside the library ("castles/tower"): a word() argument refused '/'.
        schem.then(CommandManager.literal("save")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schem", "save"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemCommands::suggestFolders)
                .executes(ctx -> executeSave(ctx, StringArgumentType.getString(ctx, "name")))));
        schem.then(CommandManager.literal("load")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schem", "load"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemCommands::suggestNames)
                .executes(ctx -> executeLoad(ctx, StringArgumentType.getString(ctx, "name"), false))));
        schem.then(CommandManager.literal("paste")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schem", "paste"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemCommands::suggestNames)
                .executes(ctx -> executeLoad(ctx, StringArgumentType.getString(ctx, "name"), true))));
        schem.then(CommandManager.literal("list")
            .executes(SchemCommands::executeList));
        // /bp schem code [name] — Axiom's Clipboard Installation, the sending half: your clipboard as a share
        //     code (click to copy); in someone's BuildPali editor, the blueprint browser offers to install it
        schem.then(CommandManager.literal("code")
            .executes(ctx -> executeCode(ctx, "blueprint"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> executeCode(ctx, StringArgumentType.getString(ctx, "name")))));
        // /bp schem loadall <folder> — FastAsyncWorldEdit's //schem loadall: every blueprint in the folder
        //     ("/" the top) held at once; each paste and clipboard-brush dab takes one of them at random
        schem.then(CommandManager.literal("loadall")
            .then(CommandManager.argument("folder", StringArgumentType.greedyString())
                .suggests(SchemCommands::suggestFolders)
                .executes(ctx -> executeLoadAll(ctx, StringArgumentType.getString(ctx, "folder")))));
        // /bp schem unload [name] — FastAsyncWorldEdit's //schem unload: one blueprint out of the loadall pool, or the pool
        schem.then(CommandManager.literal("unload")
            .executes(ctx -> executeUnload(ctx, null))
            .then(CommandManager.argument("name", StringArgumentType.greedyString())
                .suggests((ctx, b) -> {
                    var p = ctx.getSource().getPlayer();
                    if (p != null) dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardPool.names(p.getUuidAsString()).forEach(b::suggest);
                    return b.buildFuture();
                })
                .executes(ctx -> executeUnload(ctx, StringArgumentType.getString(ctx, "name")))));
        // /bp schem clear — FastAsyncWorldEdit's //schem clear: the clipboard, and any loadall pool, emptied
        schem.then(CommandManager.literal("clear")
            .executes(ctx -> {
                var p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardPool.clear(p.getUuidAsString());
                BuildPaliCoreFabricMod.setPlayerClipboard(p.getUuidAsString(), null);
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.cleared"), false);
                return 1;
            }));
        schem.then(CommandManager.literal("delete")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schem", "delete"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemCommands::suggestNames)
                .executes(ctx -> executeDelete(ctx, StringArgumentType.getString(ctx, "name")))));
        // /bp schem move <name> <folder> — FastAsyncWorldEdit's //schem move: into another library folder ("/": the top)
        schem.then(CommandManager.literal("move")
            .then(CommandManager.argument("name", StringArgumentType.string())
                .suggests(SchemCommands::suggestNames)
                .then(CommandManager.argument("folder", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        String name = StringArgumentType.getString(ctx, "name");
                        try {
                            String moved = manager().move(name, StringArgumentType.getString(ctx, "folder"));
                            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.moved", "name", name, "to", moved), false);
                            return 1;
                        } catch (Exception e) {
                            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Move failed: " + e.getMessage()));
                            return 0;
                        }
                    }))));
        // /bp schem export <name> [-f] — the clipboard as a Sponge v3 .schem in WorldEdit's
        // folder, so "//schem load <name>" picks it up (refuses to replace a file without -f)
        schem.then(CommandManager.literal("export")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schem", "export"))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemCommands::suggestFolders)
                .executes(ctx -> executeExport(ctx, StringArgumentType.getString(ctx, "name"), false))
                .then(CommandManager.literal("-f")
                    .executes(ctx -> executeExport(ctx, StringArgumentType.getString(ctx, "name"), true)))));
        schem.then(CommandManager.literal("formats")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> Text.literal(
                    "§6.bpschem§7 read/write (BuildPali)  §6.schem§7 read (Sponge v1-v3) + export for WorldEdit (/bp schem export)"), false);
                return 1;
            }));

        // ── /bp schem materials [file] ────────────────────────────────────
        // Lists the block count from the current clipboard (or a named file)
        schem.then(CommandManager.literal("materials")
            .executes(ctx -> executeMaterials(ctx, null))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemCommands::suggestNames)
                .executes(ctx -> executeMaterials(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // Snapshot sub-category
        LiteralArgumentBuilder<ServerCommandSource> snapshot =
            CommandManager.literal("snapshot")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(
                    ctx.getSource(), "schem", "snapshot"));

        snapshot.then(CommandManager.literal("list")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; }));
        snapshot.then(CommandManager.literal("use")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; })));

        schem.then(snapshot);

        schem.then(CommandManager.literal("restore")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; }));

        // ── /bp schem verify ─────────────────────────────────────────────────
        // Stub — actual implementation is provided by the 3dio module.
        // 3dio registers the real commands when it is loaded.
        LiteralArgumentBuilder<ServerCommandSource> verify =
            CommandManager.literal("verify")
                .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; });

        verify.then(CommandManager.literal("start")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; })
            .then(CommandManager.argument("file", StringArgumentType.word())
                .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; })));

        verify.then(CommandManager.literal("stop")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; }));

        verify.then(CommandManager.literal("status")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; }));

        schem.then(verify);
        parent.then(schem);
    }

    // =========================================================================
    // save / load / list / delete — shared with the GUI blueprint browser
    // =========================================================================

    private static SchematicManagerState.SchematicManagerAdapter manager() {
        return SchematicManagerState.getSchematicManager();
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestNames(
            CommandContext<ServerCommandSource> ctx, com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        try {
            for (SchematicManagerState.SchematicInfo info : manager().list()) {
                if (info.getName() != null && info.getName().startsWith(builder.getRemaining())) {
                    builder.suggest(info.getName());
                }
            }
        } catch (Exception ignored) { }
        return builder.buildFuture();
    }

    /** The library's folders ("castles/"), for commands that write a new name. */
    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestFolders(
            CommandContext<ServerCommandSource> ctx, com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        try {
            java.util.Set<String> folders = new java.util.TreeSet<>();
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

    /** WorldEdit's //schem save: writes the clipboard (copy first). */
    private static int executeSave(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            dev.buildpali.api.clipboard.Clipboard clipboard =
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

    /** Loads into the clipboard; with {@code paste}, also pastes at the player like /bp clip paste. */
    private static int executeCode(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            var clipboard = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (clipboard == null || clipboard.getBlockCount() == 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            String code = SchematicManagerState.encodeCode(clipboard, name);
            int max = dev.buildpali.core.platform.fabric.v1_21_1.network.BlueprintInstallPayload.MAX_CODE;
            if (code.length() > max) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.code.too_big",
                    "size", String.valueOf(code.length()), "max", String.valueOf(max)));
                return 0;
            }
            String shown = SchematicManagerState.codeName(name);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.code.ready",
                    "name", shown, "size", String.valueOf(code.length()))
                .styled(s -> s.withClickEvent(new net.minecraft.text.ClickEvent(net.minecraft.text.ClickEvent.Action.COPY_TO_CLIPBOARD, code))
                    .withHoverEvent(new net.minecraft.text.HoverEvent(net.minecraft.text.HoverEvent.Action.SHOW_TEXT,
                        BuildPaliCoreFabricMod.msg("msg.schem.code.hover")))), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    /** Most blueprints one loadall holds. */
    private static final int MAX_POOL = 64;

    private static int executeLoadAll(CommandContext<ServerCommandSource> ctx, String folder) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String f = folder.trim().replaceAll("^/+|/+$", "");
            String shown = f.isEmpty() ? "/" : f;
            Map<String, dev.buildpali.api.clipboard.Clipboard> loaded = new java.util.LinkedHashMap<>();
            for (SchematicManagerState.SchematicInfo info : manager().list()) {
                String n = info.getName();
                if (n == null) continue;
                // the folder's own blueprints, not its subfolders'
                boolean here = f.isEmpty() ? n.indexOf('/') < 0
                    : n.startsWith(f + "/") && n.indexOf('/', f.length() + 1) < 0;
                if (!here) continue;
                if (loaded.size() >= MAX_POOL) break;
                try {
                    var clipboard = manager().load(n);
                    if (clipboard != null && clipboard.getBlockCount() > 0) loaded.put(n, clipboard);
                } catch (Exception ignored) {
                    // one that won't read leaves the rest
                }
            }
            if (loaded.isEmpty()) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.loadall.none", "folder", shown));
                return 0;
            }
            dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardPool.set(player.getUuidAsString(), loaded);
            int count = loaded.size();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.loadall.done",
                "count", String.valueOf(count), "folder", shown), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    private static int executeUnload(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        if (name == null) {
            dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardPool.clear(id);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.unloaded.all"), false);
            return 1;
        }
        if (!dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardPool.unload(id, name.trim())) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.unload.none", "name", name.trim()));
            return 0;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.unloaded", "name", name.trim()), false);
        return 1;
    }

    private static int executeLoad(CommandContext<ServerCommandSource> ctx, String name, boolean paste) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            dev.buildpali.api.clipboard.Clipboard clipboard;
            try {
                clipboard = manager().load(name);
            } catch (java.io.FileNotFoundException e) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.not_found", "name", name));
                return 0;
            }
            if (clipboard == null || clipboard.getBlockCount() == 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.not_found", "name", name));
                return 0;
            }
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), clipboard);
            dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper
                .sendClipboardGhostMapFromClipboard(player, clipboard);
            int blocks = clipboard.getBlockCount();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.loaded", "name", name, "blocks", blocks), false);
            if (paste) {
                BlockPos3i target = BlockPos3i.of((int) Math.floor(player.getX()),
                    (int) Math.floor(player.getY()), (int) Math.floor(player.getZ()));
                return dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardEngine
                    .paste(player, target, false) >= 0 ? 1 : 0;
            }
            return 1;
        } catch (Exception e) {
            source.sendError(Text.literal(String.valueOf(e.getMessage())));
            return 0;
        }
    }

    private static int executeExport(CommandContext<ServerCommandSource> ctx, String name, boolean overwrite) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            dev.buildpali.api.clipboard.Clipboard clipboard =
                BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (clipboard == null || clipboard.getBlockCount() == 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            java.nio.file.Path file = manager().exportForWorldEdit(clipboard, name, overwrite);
            String fileName = file.getFileName().toString();
            String base = fileName.substring(0, fileName.length() - ".schem".length());
            int blocks = clipboard.getBlockCount();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.exported", "name", base, "blocks", blocks), false);
            return 1;
        } catch (java.nio.file.FileAlreadyExistsException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.export_exists", "name", e.getFile()));
            return 0;
        } catch (Exception e) {
            source.sendError(Text.literal(String.valueOf(e.getMessage())));
            return 0;
        }
    }

    private static int executeList(CommandContext<ServerCommandSource> ctx) {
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

    private static int executeDelete(CommandContext<ServerCommandSource> ctx, String name) {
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

    // =========================================================================
    // Materials command
    // =========================================================================

    /**
     * /bp schem materials [file]
     *
     * Without a file name: analyses the current clipboard and shows a sorted
     * block-count list.  With a file name: delegates to the 3dio module (stub).
     */
    private static int executeMaterials(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        if (name != null) {
            // File-based: delegate to 3dio (not yet loaded)
            ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
            return 0;
        }

        // Clipboard-based: read from ClipboardManager
        ClipboardManager cm =
            BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null || cm.isEmpty(player.getUuidAsString())) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.schem.matlist.empty"), false);
            return 0;
        }

        Map<BlockPos3i, String> data =
            cm.getClipboard(player.getUuidAsString());
        if (data == null || data.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.schem.matlist.no_data"), false);
            return 0;
        }

        // Count blocks
        Map<String, Integer> counts = new TreeMap<>();
        for (String id : data.values()) {
            String normalized = id.contains(":") ? id : "minecraft:" + id;
            counts.merge(normalized, 1, Integer::sum);
        }

        // Sort by count descending
        List<Entry<String, Integer>> sorted =
            new ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> b.getValue() - a.getValue());

        int total = data.size();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.schem.matlist.header", "total", total), false);

        int shown = 0;
        for (Entry<String, Integer> e : sorted) {
            if (shown++ >= 30) break; // show top 30
            double pct = e.getValue() * 100.0 / total;
            // Strip namespace for readability
            String shortName = e.getKey().contains(":")
                ? e.getKey().substring(e.getKey().indexOf(':') + 1)
                : e.getKey();
            player.sendMessage(Text.literal(
                "  §e" + shortName + " §7×§b " + e.getValue()
                + " §7(" + String.format("%.1f", pct) + "%)"), false);
        }
        if (sorted.size() > 30) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.schem.matlist.more", "count", sorted.size() - 30), false);
        }
        return 1;
    }
}

