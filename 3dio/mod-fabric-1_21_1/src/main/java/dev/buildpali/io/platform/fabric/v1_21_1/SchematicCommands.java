package dev.buildpali.io.platform.fabric.v1_21_1;
import java.nio.file.Files;
import java.util.Map.Entry;
import java.util.UUID;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardFormats;
import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.FlagDictionary;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.logic.command.syntax.PosOption;
import java.io.InputStream;
import dev.buildpali.api.world.BlockPos3i;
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
import net.minecraft.block.Block;

/**
 * Schematic 관련 명령어 구현.
 *
 * <h2>명령어 목록</h2>
 * <ul>
 *   <li>/bp schematic verify start|stop|status - 스케매틱과 월드 비교</li>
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
                .then(CommandManager.literal("schematic")
                    .requires(source -> PermissionUtil.hasPermission(source, "buildpali.schematic", 2))
                    // save/load/list/delete live in core (shared with the GUI blueprint
                    // browser). Registering them here too made Brigadier keep whichever mod
                    // registered last — and these versions read ClipboardManager, a store the
                    // clipboard engine no longer writes, so "save" always found it empty.
                    // ── /bp schematic verify ──────────────────────────────────────
                    // Only this module registers verify: core has no stand-in for it.
                    .then(CommandManager.literal("verify")
                        .then(CommandManager.literal("start")
                            .then(CommandManager.argument("file", StringArgumentType.word())
                                .executes(ctx -> executeVerifyStart(ctx,
                                    StringArgumentType.getString(ctx, "file"), null))
                                .then(CommandManager.argument("opts", StringArgumentType.greedyString())
                                    .suggests((ctx, builder) -> {
                                        builder.suggest("at=");
                                        builder.suggest("at=pos1");
                                        builder.suggest("at=pos2");
                                        ServerPlayerEntity p = ctx.getSource() == null ? null : ctx.getSource().getPlayer();
                                        if (p != null) {
                                            builder.suggest("at=" + p.getBlockX() + "," + p.getBlockY() + "," + p.getBlockZ());
                                        }
                                        return builder.buildFuture();
                                    })
                                    .executes(ctx -> executeVerifyStartWithOpts(ctx,
                                        StringArgumentType.getString(ctx, "file"),
                                        StringArgumentType.getString(ctx, "opts"))))))
                        .then(CommandManager.literal("stop")
                            .executes(SchematicCommands::executeVerifyStop))
                        .then(CommandManager.literal("status")
                            .executes(SchematicCommands::executeVerifyStatus)))
                )
        );
    }

    // =========================================================================
    // Verify command executors (실제 구현)
    // =========================================================================

    private static final int MAX_VERIFY_BLOCKS = 50_000;

    private static int executeVerifyStartWithOpts(CommandContext<ServerCommandSource> ctx,
                                                  String fileName,
                                                  String rawOpts) {
        try {
            CommandOptions options = CommandOptions.parse(
                rawOpts, Map.of("at", CommandOptions.Kind.VALUE), new FlagDictionary(), null);
            String rawAt = options.value("at", null);
            BlockPos anchor = null;
            if (rawAt != null) {
                int[] pos = PosOption.parse(rawAt, ctx.getSource().getPlayer() == null ? null : ctx.getSource().getPlayer().getUuidAsString());
                anchor = new BlockPos(pos[0], pos[1], pos[2]);
            }
            return executeVerifyStart(ctx, fileName, anchor);
        } catch (OptionException e) {
            ctx.getSource().sendError(optionErrorText(e));
            return 0;
        }
    }

    private static Text optionErrorText(OptionException e) {
        try {
            Class<?> coreClass = Class.forName(
                "dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object text = coreClass.getMethod("msg", String.class, Object[].class)
                .invoke(null, "msg.option." + e.key(), new Object[]{"word", e.word()});
            if (text instanceof Text t) return t;
        } catch (Exception ignored) {
            // Fall back to 3dio's own translation when core mod class isn't reachable.
        }
        return Text.translatable("schem.verify.bad_option", e.word());
    }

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

        Map<BlockPos3i, String> blocks = new LinkedHashMap<>();
        try {
            ClipboardIO io = ClipboardFormats.forFile(file.getFileName().toString());
            if (io == null) throw new IOException("no format reads " + file.getFileName());
            Clipboard cb;
            try (InputStream in = Files.newInputStream(file)) {
                cb = io.read(in).getClipboard();
            }
            if (cb.getBlockCount() > 0) {
                BlockPos3i min = cb.getBounds().getMin();
                cb.streamBlocks().forEach(e -> {
                    if (!e.block().getId().endsWith(":air")) {
                        blocks.put(new BlockPos3i(e.position().getX() - min.getX(), e.position().getY() - min.getY(),
                            e.position().getZ() - min.getZ()), e.block().getId());
                    }
                });
            }
        } catch (Exception e) {
            player.sendMessage(Text.translatable("schem.verify.load_failed", e.getMessage()), false);
            return 0;
        }

        if (blocks.isEmpty()) {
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
                    Block block = Registries.BLOCK
                        .getOrEmpty(Identifier.of(id)).orElse(null);
                    if (block == null) {
                        rawIdCache.put(rawBlockStr, -1);
                        continue;
                    }
                    cachedRawId = Block.STATE_IDS.getRawId(block.getDefaultState());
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
        Path exact = dir.resolve(name);
        if (Files.isRegularFile(exact) && ClipboardFormats.forFile(name) != null) return exact;
        for (String ext : ClipboardFormats.extensions()) {
            Path p = dir.resolve(name + "." + ext);
            if (Files.exists(p)) return p;
        }
        return null;
    }


}
