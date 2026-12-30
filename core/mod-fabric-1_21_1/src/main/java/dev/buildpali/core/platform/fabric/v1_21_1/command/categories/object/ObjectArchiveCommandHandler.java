package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.core.logic.object.VoxelObjectArchive;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveSummary;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ObjectSummary;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectArchiveService;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectArchiveService.PasteResult;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectArchiveService.SaveResult;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.io.FileNotFoundException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.formatCount;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.say;

/**
 * Handles {@code /bp object archive save|load|paste|info|list|delete} subcommands
 * backed by {@link VoxelObjectArchiveService}.
 */
public final class ObjectArchiveCommandHandler {

    private ObjectArchiveCommandHandler() {}

    public static CompletableFuture<Suggestions> suggestNames(
        CommandContext<ServerCommandSource> ctx,
        SuggestionsBuilder builder
    ) {
        try {
            String prefix = builder.getRemaining().toLowerCase(Locale.ROOT);
            for (String name : VoxelObjectArchiveService.getInstance().listArchives()) {
                if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    builder.suggest(name);
                }
            }
        } catch (Exception ignored) {}
        return builder.buildFuture();
    }

    public static int executeSave(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            say(source, "error.player_only");
            return 0;
        }

        List<VoxelObject> objects = VoxelObjectSessionManager.getInstance().getObjectList(player.getUuidAsString());
        if (objects.isEmpty()) {
            say(source, "msg.object.none");
            return 0;
        }

        try {
            VoxelObjectArchiveService service = VoxelObjectArchiveService.getInstance();
            SaveResult res = service.saveSessionObjects(name, objects, true, player.getUuidAsString());
            service.saveSessionEntities(player, objects, res.path());
            service.requestClientTexturedThumbnail(player, res.name(), objects);
            say(source, "msg.object.archive_saved",
                "name", res.name(),
                "objects", res.objectCount(),
                "assets", res.uniqueAssetCount(),
                "kb", formatKB(res.byteSize()));
            return res.objectCount();
        } catch (IllegalArgumentException e) {
            say(source, "msg.object.archive_invalid_name", "name", name);
            return 0;
        } catch (Exception e) {
            say(source, "msg.object.archive_error", "detail", e.getMessage());
            return 0;
        }
    }

    public static int executeLoad(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            say(source, "error.player_only");
            return 0;
        }

        try {
            VoxelObjectArchive archive = VoxelObjectArchiveService.getInstance().loadIntoSession(
                name,
                VoxelObjectSessionManager.getInstance(),
                player.getUuidAsString()
            );
            say(source, "msg.object.archive_loaded",
                "name", archive.header().sceneName(),
                "objects", archive.objects().size(),
                "assets", archive.uniqueAssetCount());
            return archive.objects().size();
        } catch (FileNotFoundException e) {
            say(source, "msg.object.archive_not_found", "name", name);
            return 0;
        } catch (IllegalArgumentException e) {
            say(source, "msg.object.archive_invalid_name", "name", name);
            return 0;
        } catch (Exception e) {
            say(source, "msg.object.archive_error", "detail", e.getMessage());
            return 0;
        }
    }

    public static int executePaste(CommandContext<ServerCommandSource> ctx, String name, boolean includeHidden) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            say(source, "error.player_only");
            return 0;
        }

        try {
            PasteResult res = VoxelObjectArchiveService.getInstance().pasteArchive(player, name, includeHidden);
            say(source, "msg.object.archive_pasted",
                "name", res.name(),
                "objects", res.batchCount(),
                "blocks", formatCount(res.blockCount()));
            return res.blockCount();
        } catch (FileNotFoundException e) {
            say(source, "msg.object.archive_not_found", "name", name);
            return 0;
        } catch (IllegalArgumentException e) {
            say(source, "msg.object.archive_invalid_name", "name", name);
            return 0;
        } catch (Exception e) {
            say(source, "msg.object.archive_error", "detail", e.getMessage());
            return 0;
        }
    }

    public static int executeSummary(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        try {
            ArchiveSummary summary = VoxelObjectArchiveService.getInstance().readSummary(name);
            long totalBlocks = 0;
            for (ObjectSummary obj : summary.objects()) {
                totalBlocks += obj.blockCount();
            }
            say(source, "msg.object.archive_info",
                "name", summary.header().sceneName(),
                "objects", summary.objects().size(),
                "assets", summary.assetCount(),
                "blocks", formatCount(totalBlocks),
                "thumb", summary.thumbnail() != null ? "yes" : "no");
            return summary.objects().size();
        } catch (FileNotFoundException e) {
            say(source, "msg.object.archive_not_found", "name", name);
            return 0;
        } catch (IllegalArgumentException e) {
            say(source, "msg.object.archive_invalid_name", "name", name);
            return 0;
        } catch (Exception e) {
            say(source, "msg.object.archive_error", "detail", e.getMessage());
            return 0;
        }
    }

    public static int executeList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            List<String> names = VoxelObjectArchiveService.getInstance().listArchives();
            if (names.isEmpty()) {
                say(source, "msg.object.archives_empty");
                return 0;
            }
            say(source, "msg.object.archives_list",
                "count", names.size(),
                "names", String.join(", ", names));
            return names.size();
        } catch (Exception e) {
            say(source, "msg.object.archive_error", "detail", e.getMessage());
            return 0;
        }
    }

    public static int executeDelete(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        try {
            boolean deleted = VoxelObjectArchiveService.getInstance().deleteArchive(name);
            if (!deleted) {
                say(source, "msg.object.archive_not_found", "name", name);
                return 0;
            }
            say(source, "msg.object.archive_deleted", "name", name);
            return 1;
        } catch (IllegalArgumentException e) {
            say(source, "msg.object.archive_invalid_name", "name", name);
            return 0;
        } catch (Exception e) {
            say(source, "msg.object.archive_error", "detail", e.getMessage());
            return 0;
        }
    }

    private static String formatKB(long bytes) {
        return String.format(Locale.ROOT, "%.2f", bytes / 1024.0);
    }
}
