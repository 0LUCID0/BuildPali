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
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.impl.SimpleClipboardBounds;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.io.logic.schematic.LegacySchematicFormat;
import dev.buildpali.io.logic.schematic.LitematicFormat;
import dev.buildpali.io.logic.schematic.SchematicFormat;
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
import java.util.Locale;
import java.util.Map;

/**
 * Schematic 관련 명령어 구현.
 *
 * <h2>명령어 목록</h2>
 * <ul>
 *   <li>/bp schem verify start|stop|status - 스케매틱과 월드 비교</li>
 * </ul>
 * save/load/list/delete 는 core 가 제공한다 (GUI 블루프린트 브라우저와 같은 저장소).
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class SchematicCommands {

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

    private static void registerSchematicCommands(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
            CommandManager.literal("bp")
                .then(CommandManager.literal("schem")
                    .requires(source -> PermissionUtil.hasPermission(source, "buildpali.schem", 2))
                    // save/load/list/delete live in core (shared with the GUI blueprint
                    // browser). Registering them here too made Brigadier keep whichever mod
                    // registered last — and these versions read ClipboardManager, a store the
                    // clipboard engine no longer writes, so "save" always found it empty.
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
            } else if (name.endsWith(".schem")) {
                // tryFind tries ".schem" first, but there was no branch for it, so a
                // Sponge file (WorldEdit's own format) always verified as "empty".
                blocks = schemBlockIds(file);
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

    /** A Sponge .schem as min-corner-relative block ids — the shape the other formats load into. */
    private static Map<BlockPos3i, String> schemBlockIds(Path file) throws IOException {
        Clipboard cb = SchematicFormat.load(file, SimpleBlock::of, SimpleMutableClipboard::new);
        Map<BlockPos3i, String> out = new LinkedHashMap<>();
        if (cb.getBlockCount() == 0) return out;
        BlockPos3i min = cb.getBounds().getMin();
        cb.streamBlocks().forEach(e -> out.put(new BlockPos3i(
                e.position().getX() - min.getX(),
                e.position().getY() - min.getY(),
                e.position().getZ() - min.getZ()), e.block().getId()));
        return out;
    }
}
