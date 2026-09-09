package dev.buildpali.io.platform.fabric.v1_21_1;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import java.nio.file.Files;
import java.util.Map.Entry;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.clipboard.impl.SimpleClipboardBounds;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.io.logic.schematic.LegacySchematicFormat;
import dev.buildpali.io.logic.schematic.LitematicFormat;
import dev.buildpali.io.logic.schematic.SchematicFormat;
import dev.buildpali.io.logic.schematic.SchematicManager;
import dev.buildpali.io.logic.schematic.StructureFormat;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import dev.buildpali.api.platform.PermissionUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
            ClipboardMetadata metadata) {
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
                    // ── /bp schem verify ──────────────────────────────────────
                    // Overrides the stub registered by the core module.
                    .then(CommandManager.literal("verify")
                        .then(CommandManager.literal("start")
                            .then(CommandManager.argument("file", StringArgumentType.word())
                                .executes(ctx -> executeVerifyStart(ctx,
                                    StringArgumentType.getString(ctx, "file"), null))
                                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                            .executes(ctx -> executeVerifyStart(ctx,
                                                StringArgumentType.getString(ctx, "file"),
                                                new BlockPos(
                                                    IntegerArgumentType.getInteger(ctx, "x"),
                                                    IntegerArgumentType.getInteger(ctx, "y"),
                                                    IntegerArgumentType.getInteger(ctx, "z")))))))))
                        .then(CommandManager.literal("stop")
                            .executes(SchematicCommands::executeVerifyStop))
                        .then(CommandManager.literal("status")
                            .executes(SchematicCommands::executeVerifyStatus)))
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
                source.sendFeedback(() -> Text.translatable("schem.save.clipboard_empty"), false);
                return 0;
            }

            // Convert to Clipboard interface and save
            Clipboard clipboard = createClipboardFromData(clipboardData, origin);
            SchematicFormat.save(clipboard, schematicsDir.resolve(name + ".schem"));

            int blockCount = clipboardData.size();
            source.sendFeedback(() -> Text.translatable("schem.save.success", name, blockCount), false);
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.translatable("schem.save.failed", e.getMessage()), false);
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
                source.sendFeedback(() -> Text.translatable("schem.load.empty_or_missing", name), false);
                return 0;
            }

            // Convert to Core clipboard format and set
            Map<BlockPos3i, String> blockData = new LinkedHashMap<>();
            clipboard.streamBlocks().forEach(entry -> blockData.put(entry.position(), entry.block().getId()));

            setClipboardToCore(playerId, blockData, clipboard.getOrigin());

            int blockCount = blockData.size();
            source.sendFeedback(() -> Text.translatable("schem.load.success", name, blockCount), false);
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.translatable("schem.load.failed", e.getMessage()), false);
            return 0;
        }
    }

    private static int executeList(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();

        try {
            List<SchematicManager.SchematicInfo> schematics = getManager().list();

            if (schematics.isEmpty()) {
                source.sendFeedback(() -> Text.translatable("schem.list.empty"), false);
                return 1;
            }

            source.sendFeedback(() -> Text.translatable("schem.list.header", schematics.size()), false);

            for (SchematicManager.SchematicInfo info : schematics) {
                source.sendFeedback(() -> Text.translatable("schem.list.entry", info.getName(), info.getFormattedSize()), false);
            }
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.translatable("schem.list.failed", e.getMessage()), false);
            return 0;
        }
    }

    private static int executeDelete(CommandContext<ServerCommandSource> context) {
        String name = StringArgumentType.getString(context, "name");
        ServerCommandSource source = context.getSource();

        try {
            boolean deleted = getManager().delete(name);

            if (deleted) {
                source.sendFeedback(() -> Text.translatable("schem.delete.success", name), false);
                return 1;
            } else {
                source.sendFeedback(() -> Text.translatable("schem.delete.not_found", name), false);
                return 0;
            }

        } catch (Exception e) {
            source.sendFeedback(() -> Text.translatable("schem.delete.failed", e.getMessage()), false);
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
        private final ClipboardMetadata metadata;

        SimpleMutableClipboard(ClipboardMetadata metadata) {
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
        public ClipboardBounds getBounds() {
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
        public Stream<ClipboardBlockEntry> streamBlocks() {
            return blocks.entrySet().stream().map(e ->
                new ClipboardBlockEntry(e.getKey(), e.getValue())
            );
        }

        @Override
        public ClipboardMetadata getMetadata() {
            return metadata;
        }
    }

    // =========================================================================
    // Verify command executors (실제 구현)
    // core 모듈의 stub이 이 메서드들로 오버라이드됨
    // =========================================================================

    private static final int MAX_VERIFY_BLOCKS = 50_000;

    private static int executeVerifyStart(CommandContext<ServerCommandSource> ctx,
                                          String fileName,
                                          BlockPos anchorOverride) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() ->
                Text.translatable("schem.verify.player_only"), false);
            return 0;
        }

        // Resolve anchor
        BlockPos anchor = anchorOverride;
        if (anchor == null) {
            try {
                // Try to get pos1 from core via reflection
                Class<?> coreClass = Class.forName(
                    "dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
                Object sel = coreClass
                    .getMethod("getPlayerSelection", String.class)
                    .invoke(null, player.getUuidAsString());
                if (sel != null) {
                    Object p1 = sel.getClass().getMethod("getPos1").invoke(sel);
                    if (p1 != null) {
                        int x = (int) p1.getClass().getMethod("getX").invoke(p1);
                        int y = (int) p1.getClass().getMethod("getY").invoke(p1);
                        int z = (int) p1.getClass().getMethod("getZ").invoke(p1);
                        anchor = new BlockPos(x, y, z);
                    }
                }
            } catch (Exception ignored) {}
            if (anchor == null) anchor = player.getBlockPos();
        }

        // Load schematic
        Path dir = FabricLoader.getInstance().getConfigDir()
            .resolve("buildpali").resolve("schematics");

        Path file = tryFind(dir, fileName);
        if (file == null) {
            player.sendMessage(Text.translatable("schem.verify.file_not_found", fileName), false);
            return 0;
        }

        Map<BlockPos3i, String> blocks = null;
        try {
            String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
            if (name.endsWith(".nbt")) {
                blocks = toStringMap(StructureFormat.load(file).blocks);
            } else if (name.endsWith(".litematic")) {
                blocks = toStringMap(LitematicFormat.load(file).blocks);
            } else if (name.endsWith(".schematic")) {
                blocks = toStringMap(LegacySchematicFormat.load(file).blocks);
            }
        } catch (Exception e) {
            player.sendMessage(Text.translatable("schem.verify.load_failed", e.getMessage()), false);
            return 0;
        }

        if (blocks == null || blocks.isEmpty()) {
            player.sendMessage(Text.translatable("schem.verify.empty"), false);
            return 0;
        }

        // Convert to MC BlockPos + raw state ID map
        ServerWorld world = player.getServerWorld();
        Map<BlockPos, Integer> rawMap = new LinkedHashMap<>();
        Map<String, Integer> rawIdCache = new HashMap<>();

        for (Entry<BlockPos3i, String> e : blocks.entrySet()) {
            if (rawMap.size() >= MAX_VERIFY_BLOCKS) break;
            BlockPos3i rel = e.getKey();
            try {
                String rawBlockStr = e.getValue();
                Integer cachedRawId = rawIdCache.get(rawBlockStr);
                if (cachedRawId == null) {
                    String id = rawBlockStr.contains(":") ? rawBlockStr : "minecraft:" + rawBlockStr;
                    net.minecraft.block.Block block = Registries.BLOCK
                        .getOrEmpty(Identifier.of(id)).orElse(null);
                    if (block == null) {
                        rawIdCache.put(rawBlockStr, -1);
                        continue;
                    }
                    cachedRawId = net.minecraft.block.Block.STATE_IDS.getRawId(block.getDefaultState());
                    rawIdCache.put(rawBlockStr, cachedRawId);
                } else if (cachedRawId == -1) {
                    continue;
                }

                rawMap.put(new BlockPos(rel.getX(), rel.getY(), rel.getZ()), cachedRawId);
            } catch (Exception ex) { /* skip */ }
        }

        // Send to client via core's network handler
        try {
            Class<?> netClass = Class.forName(
                "dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler");
            netClass.getMethod("markPlayerAsMod", UUID.class)
                .invoke(null, player.getUuid());
            netClass.getMethod("sendVerificationMap",
                ServerPlayerEntity.class,
                BlockPos.class,
                Map.class)
                .invoke(null, player, anchor, rawMap);
        } catch (Exception e) {
            player.sendMessage(Text.translatable("schem.verify.packet_failed"), false);
            return 0;
        }

        final int total = rawMap.size();
        final BlockPos finalAnchor = anchor;
        player.sendMessage(Text.translatable("schem.verify.started",
            file.getFileName().toString(),
            total,
            finalAnchor.getX(), finalAnchor.getY(), finalAnchor.getZ()), false);
        return 1;
    }

    private static int executeVerifyStop(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        try {
            Class<?> netClass = Class.forName(
                "dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler");
            netClass.getMethod("clearVerification",
                ServerPlayerEntity.class)
                .invoke(null, player);
        } catch (Exception ignored) {}
        player.sendMessage(Text.translatable("schem.verify.stopped"), false);
        return 1;
    }

    private static int executeVerifyStatus(CommandContext<ServerCommandSource> ctx) {
        ctx.getSource().sendFeedback(() -> Text.translatable("schem.verify.status"), false);
        return 1;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private static Path tryFind(Path dir, String name) {
        for (String ext : new String[]{"", ".schem", ".nbt", ".litematic", ".schematic"}) {
            Path p = dir.resolve(name + ext);
            if (Files.exists(p)) return p;
        }
        return null;
    }

    private static Map<BlockPos3i, String> toStringMap(
            Map<BlockPos3i, String> input) {
        return input;
    }
}
