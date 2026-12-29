package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.schem;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler.inTurn;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardPool;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles multi-schematic clipboard pool commands: loadall, unload, clear.
 */
public final class SchemPoolCommandHandler {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");
    public static final int MAX_POOL = 64;

    private SchemPoolCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> schem) {
        // /bp schematic loadall <folder>
        schem.then(CommandManager.literal("loadall")
            .then(CommandManager.argument("folder", StringArgumentType.greedyString())
                .suggests(SchemIOCommandHandler::suggestFolders)
                .executes(ctx -> inTurn(ctx, c -> executeLoadAll(ctx, StringArgumentType.getString(ctx, "folder"))))));

        // /bp schematic unload [name]
        schem.then(CommandManager.literal("unload")
            .executes(ctx -> inTurn(ctx, c -> executeUnload(ctx, null)))
            .then(CommandManager.argument("name", StringArgumentType.greedyString())
                .suggests((ctx, b) -> {
                    var p = ctx.getSource().getPlayer();
                    if (p != null) ClipboardPool.names(p.getUuidAsString()).forEach(b::suggest);
                    return b.buildFuture();
                })
                .executes(ctx -> inTurn(ctx, c -> executeUnload(ctx, StringArgumentType.getString(ctx, "name"))))));

        // /bp schematic clear
        schem.then(CommandManager.literal("clear")
            .executes(ctx -> inTurn(ctx, c -> {
                var p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                ClipboardPool.clear(p.getUuidAsString());
                BuildPaliCoreFabricMod.setPlayerClipboard(p.getUuidAsString(), null);
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.cleared"), false);
                return 1;
            })));
    }

    public static int executeLoadAll(CommandContext<ServerCommandSource> ctx, String folder) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String f = folder.trim().replaceAll("^/+|/+$", "");
            String shown = f.isEmpty() ? "/" : f;
            Map<String, Clipboard> loaded = new LinkedHashMap<>();
            var manager = SchematicManagerState.getSchematicManager();
            for (SchematicManagerState.SchematicInfo info : manager.list()) {
                String n = info.getName();
                if (n == null) continue;
                // the folder's own blueprints, not its subfolders'
                boolean here = f.isEmpty() ? n.indexOf('/') < 0
                    : n.startsWith(f + "/") && n.indexOf('/', f.length() + 1) < 0;
                if (!here) continue;
                if (loaded.size() >= MAX_POOL) break;
                try {
                    var clipboard = manager.load(n);
                    if (clipboard != null && clipboard.getBlockCount() > 0) loaded.put(n, clipboard);
                } catch (Exception failure) {
                    LOG.debug("Schematic {} not loaded into the pool", n, failure);
                }
            }
            if (loaded.isEmpty()) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.loadall.none", "folder", shown));
                return 0;
            }
            ClipboardPool.set(player.getUuidAsString(), loaded);
            int count = loaded.size();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.loadall.done",
                "count", String.valueOf(count), "folder", shown), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeUnload(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        if (name == null) {
            ClipboardPool.clear(id);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.unloaded.all"), false);
            return 1;
        }
        if (!ClipboardPool.unload(id, name.trim())) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.schem.unload.none", "name", name.trim()));
            return 0;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.unloaded", "name", name.trim()), false);
        return 1;
    }
}
