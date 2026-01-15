package dev.buildpali.io.platform.fabric.v1_21_1;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.clipboard.impl.SimpleClipboardBounds;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.io.logic.schematic.SchematicFormat;
import dev.buildpali.io.logic.schematic.SchematicManager;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import dev.buildpali.api.platform.PermissionUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Schematic 관련 명령어 구현.
 *
 * <h2>명령어 목록</h2>
 * <ul>
 *   <li>/bp schem save [name] - 클립보드를 schematic 파일로 저장</li>
 *   <li>/bp schem load [name] - schematic 파일을 클립보드로 로드</li>
 *   <li>/bp schem list - 사용 가능한 schematic 목록</li>
 *   <li>/bp schem delete [name] - schematic 파일 삭제</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class SchematicCommands {

    private static SchematicManager schematicManager;
    private static Path schematicsDir;

    /**
     * 명령어 등록
     */
    public static void register() {
        // Initialize schematic directory
        schematicsDir = FabricLoader.getInstance().getConfigDir()
            .resolve("buildpali").resolve("schematics");

        CommandRegistrationCallback.EVENT.register(SchematicCommands::registrationCallback);
    }

    // Adapter matching CommandRegistrationCallback signature: (dispatcher, registryAccess, environment)
    private static void registrationCallback(CommandDispatcher<ServerCommandSource> dispatcher, Object registryAccess, Object environment) {
        registerSchematicCommands(dispatcher);
    }

    private static SchematicManager getManager() {
        if (schematicManager == null) {
            schematicManager = new SchematicManager(
                schematicsDir,
                SimpleBlock::of,
                SchematicCommands::createClipboard
            );
        }
        return schematicManager;
    }


    // Clipboard factory for loading schematics
    private static SchematicFormat.MutableClipboard createClipboard(
            dev.buildpali.api.clipboard.ClipboardMetadata metadata) {
        return new SimpleMutableClipboard(metadata);
    }

    private static void registerSchematicCommands(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
            CommandManager.literal("bp")
                .then(CommandManager.literal("schem")
                    .requires(source -> PermissionUtil.hasPermission(source, "buildpali.schem", 2))
                    // /bp schem save <name>
                    .then(CommandManager.literal("save")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                            .executes(SchematicCommands::executeSave)
                        )
                    )
                    // /bp schem load <name>
                    .then(CommandManager.literal("load")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                            .suggests(SCHEMATIC_SUGGESTIONS)
                            .executes(SchematicCommands::executeLoad)
                        )
                    )
                    // /bp schem list
                    .then(CommandManager.literal("list")
                        .executes(SchematicCommands::executeList)
                    )
                    // /bp schem delete <name>
                    .then(CommandManager.literal("delete")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                            .suggests(SCHEMATIC_SUGGESTIONS)
                            .executes(SchematicCommands::executeDelete)
                        )
                    )
                )
        );
    }

    // Autocomplete suggestions for schematic names
    private static final SuggestionProvider<ServerCommandSource> SCHEMATIC_SUGGESTIONS =
        (context, builder) -> {
            try {
                List<SchematicManager.SchematicInfo> schematics = getManager().list();
                for (SchematicManager.SchematicInfo info : schematics) {
                    builder.suggest(info.getName());
                }
            } catch (IOException ignored) {
            }
            return builder.buildFuture();
        };

    private static int executeSave(CommandContext<ServerCommandSource> context) {
        String name = StringArgumentType.getString(context, "name");
        ServerCommandSource source = context.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();

            // Get clipboard from Core mod
            Map<BlockPos3i, String> clipboardData = getClipboardFromCore(playerId);
            BlockPos3i origin = getOriginFromCore(playerId);

            if (clipboardData == null || clipboardData.isEmpty()) {
                source.sendFeedback(() -> Text.literal("§c[BuildPali] Clipboard is empty!"), false);
                return 0;
            }

            // Convert to Clipboard interface and save
            Clipboard clipboard = createClipboardFromData(clipboardData, origin);
            SchematicFormat.save(clipboard, schematicsDir.resolve(name + ".schem"));

            int blockCount = clipboardData.size();
            source.sendFeedback(() -> Text.literal(
                "§a[BuildPali] Saved schematic '" + name + "' (" + blockCount + " blocks)"
            ), false);
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.literal(
                "§c[BuildPali] Failed to save schematic: " + e.getMessage()
            ), false);
            return 0;
        }
    }

    private static int executeLoad(CommandContext<ServerCommandSource> context) {
        String name = StringArgumentType.getString(context, "name");
        ServerCommandSource source = context.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String playerId = player.getUuidAsString();

            // Load schematic
            Clipboard clipboard = getManager().load(name);

            if (clipboard == null || clipboard.getBlockCount() == 0) {
                source.sendFeedback(() -> Text.literal(
                    "§c[BuildPali] Schematic '" + name + "' is empty or not found!"
                ), false);
                return 0;
            }

            // Convert to Core clipboard format and set
            Map<BlockPos3i, String> blockData = new java.util.LinkedHashMap<>();
            clipboard.streamBlocks().forEach(entry -> blockData.put(entry.position(), entry.block().getId()));

            setClipboardToCore(playerId, blockData, clipboard.getOrigin());

            int blockCount = blockData.size();
            source.sendFeedback(() -> Text.literal(
                "§a[BuildPali] Loaded schematic '" + name + "' (" + blockCount + " blocks)"
            ), false);
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.literal(
                "§c[BuildPali] Failed to load schematic: " + e.getMessage()
            ), false);
            return 0;
        }
    }

    private static int executeList(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();

        try {
            List<SchematicManager.SchematicInfo> schematics = getManager().list();

            if (schematics.isEmpty()) {
                source.sendFeedback(() -> Text.literal("§e[BuildPali] No schematics found."), false);
                return 1;
            }

            source.sendFeedback(() -> Text.literal(
                "§e[BuildPali] Schematics (" + schematics.size() + "):"
            ), false);

            for (SchematicManager.SchematicInfo info : schematics) {
                source.sendFeedback(() -> Text.literal(
                    "§7  - §f" + info.getName() + " §7(" + info.getFormattedSize() + ")"
                ), false);
            }
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.literal(
                "§c[BuildPali] Failed to list schematics: " + e.getMessage()
            ), false);
            return 0;
        }
    }

    private static int executeDelete(CommandContext<ServerCommandSource> context) {
        String name = StringArgumentType.getString(context, "name");
        ServerCommandSource source = context.getSource();

        try {
            boolean deleted = getManager().delete(name);

            if (deleted) {
                source.sendFeedback(() -> Text.literal(
                    "§a[BuildPali] Deleted schematic '" + name + "'"
                ), false);
                return 1;
            } else {
                source.sendFeedback(() -> Text.literal(
                    "§c[BuildPali] Schematic '" + name + "' not found!"
                ), false);
                return 0;
            }

        } catch (Exception e) {
            source.sendFeedback(() -> Text.literal(
                "§c[BuildPali] Failed to delete schematic: " + e.getMessage()
            ), false);
            return 0;
        }
    }

    // ========== Core Integration ==========

    /**
     * Get clipboard data from Core mod's ClipboardManager
     */
    private static Map<BlockPos3i, String> getClipboardFromCore(String playerId) {
        try {
            // Use reflection to access Core's ClipboardManager
            Class<?> coreModClass = Class.forName(
                "dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object clipboardManager = coreModClass.getMethod("getClipboardManager").invoke(null);

            if (clipboardManager != null) {
                @SuppressWarnings("unchecked")
                Map<BlockPos3i, String> result = (Map<BlockPos3i, String>)
                    clipboardManager.getClass().getMethod("getClipboard", String.class)
                        .invoke(clipboardManager, playerId);
                return result;
            }
        } catch (Exception e) {
            BuildPali3dioFabricMod.LOGGER.warn("Failed to get clipboard from Core: " + e.getMessage());
        }
        return null;
    }

    /**
     * Get origin from Core mod's ClipboardManager
     */
    private static BlockPos3i getOriginFromCore(String playerId) {
        try {
            Class<?> coreModClass = Class.forName(
                "dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object clipboardManager = coreModClass.getMethod("getClipboardManager").invoke(null);

            if (clipboardManager != null) {
                return (BlockPos3i) clipboardManager.getClass()
                    .getMethod("getOrigin", String.class)
                    .invoke(clipboardManager, playerId);
            }
        } catch (Exception e) {
            BuildPali3dioFabricMod.LOGGER.warn("Failed to get origin from Core: " + e.getMessage());
        }
        return BlockPos3i.ZERO;
    }

    /**
     * Set clipboard data to Core mod's ClipboardManager
     */
    private static void setClipboardToCore(String playerId, Map<BlockPos3i, String> blockData, BlockPos3i origin) {
        try {
            Class<?> coreModClass = Class.forName(
                "dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object clipboardManager = coreModClass.getMethod("getClipboardManager").invoke(null);

            if (clipboardManager != null) {
                clipboardManager.getClass()
                    .getMethod("setClipboard", String.class, Map.class, BlockPos3i.class)
                    .invoke(clipboardManager, playerId, blockData, origin);
            }
        } catch (Exception e) {
            BuildPali3dioFabricMod.LOGGER.warn("Failed to set clipboard to Core: " + e.getMessage());
        }
    }

    /**
     * Create a Clipboard object from block data
     */
    private static Clipboard createClipboardFromData(Map<BlockPos3i, String> blockData, BlockPos3i origin) {
        return SimpleClipboard.fromBlockIds(blockData, origin);
    }

    // ========== Mutable Clipboard for Loading ==========

    private static class SimpleMutableClipboard implements SchematicFormat.MutableClipboard {
        private final Map<BlockPos3i, Block> blocks = new LinkedHashMap<>();
        private BlockPos3i origin = BlockPos3i.ZERO;
        private final dev.buildpali.api.clipboard.ClipboardMetadata metadata;

        SimpleMutableClipboard(dev.buildpali.api.clipboard.ClipboardMetadata metadata) {
            this.metadata = metadata;
        }

        @Override
        public void setOrigin(BlockPos3i origin) {
            this.origin = origin;
        }

        @Override
        public void set(BlockPos3i pos, Block block) {
            blocks.put(pos, block);
        }

        @Override
        public BlockPos3i getOrigin() {
            return origin;
        }

        @Override
        public dev.buildpali.api.clipboard.ClipboardBounds getBounds() {
            return SimpleClipboardBounds.fromPositions(blocks.keySet());
        }

        @Override
        public Clipboard withOrigin(BlockPos3i newOrigin) {
            SimpleMutableClipboard copy = new SimpleMutableClipboard(metadata);
            copy.blocks.putAll(this.blocks);
            copy.origin = newOrigin;
            return copy;
        }

        @Override
        public int getBlockCount() {
            return blocks.size();
        }

        @Override
        public java.util.stream.Stream<dev.buildpali.api.clipboard.ClipboardBlockEntry> streamBlocks() {
            return blocks.entrySet().stream().map(e ->
                new dev.buildpali.api.clipboard.ClipboardBlockEntry(e.getKey(), e.getValue())
            );
        }

        @Override
        public dev.buildpali.api.clipboard.ClipboardMetadata getMetadata() {
            return metadata;
        }
    }
}
