package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;

/**
 * Clipboard commands with full argument support.
 * Structure: /bp clip <subcommand> ...
 *
 * Subcommands:
 * - copy, cut: Copy/cut selection to clipboard
 * - paste: Paste clipboard
 * - rotate, flip: Transform clipboard
 * - clear: Clear clipboard
 * - info: Show clipboard info
 * - history: Clipboard history management (list, undo, redo, slot)
 * - schematic: Save/load clipboard (alias for /bp schem)
 */
public final class ClipCommands {
    private ClipCommands() {}

    private static final String[] DIRECTIONS = {"north", "south", "east", "west", "up", "down", "me"};

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> clip = CommandManager.literal("clip")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.clip", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "clip"));

        // ========== BASIC CLIPBOARD OPERATIONS ==========

        // /bp clip copy [-e] [-b]
        clip.then(CommandManager.literal("copy")
            .executes(ClipCommands::executeCopy)
            .then(CommandManager.literal("-e")
                .executes(ctx -> executeCopyWithOptions(ctx, true, false)))
            .then(CommandManager.literal("-b")
                .executes(ctx -> executeCopyWithOptions(ctx, false, true)))
            .then(CommandManager.literal("-eb")
                .executes(ctx -> executeCopyWithOptions(ctx, true, true))));

        // /bp clip cut [-e] [-b]
        clip.then(CommandManager.literal("cut")
            .executes(ClipCommands::executeCut)
            .then(CommandManager.literal("-e")
                .executes(ctx -> executeCutWithOptions(ctx, true, false)))
            .then(CommandManager.literal("-b")
                .executes(ctx -> executeCutWithOptions(ctx, false, true))));

        // /bp clip paste [-a] [-o] [-s] [-n] [-e] [-b]
        clip.then(CommandManager.literal("paste")
            .executes(ctx -> executePaste(ctx, false, false, false))
            .then(CommandManager.literal("-a")
                .executes(ctx -> executePaste(ctx, true, false, false))
                .then(CommandManager.literal("-o")
                    .executes(ctx -> executePaste(ctx, true, true, false))
                    .then(CommandManager.literal("-s")
                        .executes(ctx -> executePaste(ctx, true, true, true)))))
            .then(CommandManager.literal("-o")
                .executes(ctx -> executePaste(ctx, false, true, false))
                .then(CommandManager.literal("-a")
                    .executes(ctx -> executePaste(ctx, true, true, false))))
            .then(CommandManager.literal("-s")
                .executes(ctx -> executePaste(ctx, false, false, true)))
            .then(CommandManager.literal("-n")
                .executes(ClipCommands::executePasteNoUndo)));

        // ========== CLIPBOARD TRANSFORMATION ==========

        // /bp clip rotate <angle> [axis]
        clip.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "rotate"))
            .then(CommandManager.argument("angle", IntegerArgumentType.integer(-360, 360))
                .suggests((ctx, builder) -> {
                    builder.suggest("90").suggest("180").suggest("270").suggest("-90");
                    return builder.buildFuture();
                })
                .executes(ctx -> executeRotate(ctx, "y"))
                .then(CommandManager.argument("axis", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        builder.suggest("x").suggest("y").suggest("z");
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeRotate(ctx, StringArgumentType.getString(ctx, "axis"))))));

        // /bp clip flip [direction]
        clip.then(CommandManager.literal("flip")
            .executes(ctx -> executeFlip(ctx, "me"))
            .then(CommandManager.argument("direction", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String dir : DIRECTIONS) builder.suggest(dir);
                    return builder.buildFuture();
                })
                .executes(ctx -> executeFlip(ctx, StringArgumentType.getString(ctx, "direction")))));

        // ========== CLIPBOARD INFO/MANAGEMENT ==========

        // /bp clip clear
        clip.then(CommandManager.literal("clear")
            .executes(ClipCommands::executeClear));

        // /bp clip info
        clip.then(CommandManager.literal("info")
            .executes(ClipCommands::executeInfo));

        // ========== CLIPBOARD HISTORY ==========

        // /bp clip history
        clip.then(CommandManager.literal("history")
            .executes(ClipCommands::executeHistoryList)
            // /bp clip history list
            .then(CommandManager.literal("list")
                .executes(ClipCommands::executeHistoryList))
            // /bp clip history undo
            .then(CommandManager.literal("undo")
                .executes(ClipCommands::executeHistoryUndo))
            // /bp clip history redo
            .then(CommandManager.literal("redo")
                .executes(ClipCommands::executeHistoryRedo))
            // /bp clip history slot <index>
            .then(CommandManager.literal("slot")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "history slot"))
                .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 9))
                    .executes(ClipCommands::executeHistorySlot)))
            // /bp clip history clear
            .then(CommandManager.literal("clear")
                .executes(ClipCommands::executeHistoryClear)));

        // ========== CLIPBOARD APPLY ==========

        // /bp clip apply <operation>
        clip.then(CommandManager.literal("apply")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "apply"))
            // /bp clip apply hollow [thickness]
            .then(CommandManager.literal("hollow")
                .executes(ctx -> executeApplyHollow(ctx, 1))
                .then(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10))
                    .executes(ctx -> executeApplyHollow(ctx, IntegerArgumentType.getInteger(ctx, "thickness")))))
            // /bp clip apply center <pattern>
            .then(CommandManager.literal("center")
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(ClipCommands::executeApplyCenter))));

        // ========== NAMED CLIPBOARD SLOTS ==========

        // /bp clip save <name>    — 현재 클립보드를 이름 슬롯에 저장
        clip.then(CommandManager.literal("save")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "save"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> executeSaveSlot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // /bp clip load <name>    — 이름 슬롯을 활성 클립보드로 로드
        clip.then(CommandManager.literal("load")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "load"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, builder) -> suggestSlotNames(ctx, builder))
                .executes(ctx -> executeLoadSlot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // /bp clip slots          — 저장된 슬롯 목록
        clip.then(CommandManager.literal("slots")
            .executes(ClipCommands::executeListSlots));

        // /bp clip delete <name>  — 이름 슬롯 삭제
        clip.then(CommandManager.literal("delete")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "delete"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(ClipCommands::suggestSlotNames)
                .executes(ctx -> executeDeleteSlot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // ========== CLIPBOARD SHARE ==========
        // /bp clip share <player>  — 현재 클립보드를 다른 플레이어에게 복사
        clip.then(CommandManager.literal("share")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "share"))
            .then(CommandManager.argument("target", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    // Suggest online player names
                    net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
                    if (server != null) {
                        for (net.minecraft.server.network.ServerPlayerEntity p :
                                server.getPlayerManager().getPlayerList()) {
                            builder.suggest(p.getName().getString());
                        }
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> executeShare(ctx,
                    StringArgumentType.getString(ctx, "target")))));

        // Register the clip category
        parent.then(clip);
    }

    // ========== Basic Clipboard Operations ==========

    private static int[] getCenterCoords(CommandContext<ServerCommandSource> ctx) {
        try {
            int x = IntegerArgumentType.getInteger(ctx, "x");
            int y = IntegerArgumentType.getInteger(ctx, "y");
            int z = IntegerArgumentType.getInteger(ctx, "z");
            return new int[]{x, y, z};
        } catch (Exception e) {
            return null;
        }
    }

    private static int executeCopy(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "copy");
    }

    private static int executeCopyWithOptions(CommandContext<ServerCommandSource> ctx,
                                              boolean entities, boolean biomes) {
        StringBuilder cmd = new StringBuilder("copy");
        if (entities) cmd.append(" -e");
        if (biomes)   cmd.append(" -b");
        int result = BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
        if (entities) captureEntities(ctx); // also capture entity data
        return result;
    }

    /** Captures entities from the current selection into EntityClipboard. */
    private static void captureEntities(CommandContext<net.minecraft.server.command.ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return;
        String playerId = player.getUuidAsString();

        SelectionService sel =
            BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) return;

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        net.minecraft.util.math.Box box = new net.minecraft.util.math.Box(
            min.getX(), min.getY(), min.getZ(),
            max.getX() + 1, max.getY() + 1, max.getZ() + 1);

        java.util.List<net.minecraft.entity.Entity> entities =
            world.getEntitiesByClass(net.minecraft.entity.Entity.class, box,
                e -> !(e instanceof net.minecraft.entity.player.PlayerEntity));

        java.util.List<dev.buildpali.core.logic.clipboard.EntityClipboard.EntityEntry> entries =
            new java.util.ArrayList<>();

        BlockPos3i origin = new BlockPos3i(
            player.getBlockX(), player.getBlockY(), player.getBlockZ());

        for (net.minecraft.entity.Entity e : entities) {
            String typeId = net.minecraft.registry.Registries.ENTITY_TYPE
                .getId(e.getType()).toString();
            double wx = e.getX(), wy = e.getY(), wz = e.getZ();
            int bx = (int)Math.floor(wx), by = (int)Math.floor(wy), bz = (int)Math.floor(wz);
            BlockPos3i rel = new BlockPos3i(
                bx - origin.getX(), by - origin.getY(), bz - origin.getZ());

            // Capture NBT
            net.minecraft.nbt.NbtCompound nbt = new net.minecraft.nbt.NbtCompound();
            e.writeNbt(nbt);
            java.util.Map<String, Object> nbtMap = nbtToMap(nbt);

            entries.add(new dev.buildpali.core.logic.clipboard.EntityClipboard.EntityEntry(
                typeId, rel, wx - bx, wy - by, wz - bz, nbtMap));
        }

        dev.buildpali.core.logic.clipboard.EntityClipboard.set(playerId, entries);
    }

    /** Converts a Minecraft NbtCompound to a plain Map (shallow). */
    private static java.util.Map<String, Object> nbtToMap(net.minecraft.nbt.NbtCompound nbt) {
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        for (String key : nbt.getKeys()) {
            net.minecraft.nbt.NbtElement el = nbt.get(key);
            if (el != null) map.put(key, el.asString());
        }
        return map;
    }

    private static int executeCut(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cut");
    }

    private static int executeCutWithOptions(CommandContext<ServerCommandSource> ctx, boolean entities, boolean biomes) {
        StringBuilder cmd = new StringBuilder("cut");
        if (entities) cmd.append(" -e");
        if (biomes) cmd.append(" -b");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
    }

    private static int executePaste(CommandContext<ServerCommandSource> ctx,
                                    boolean ignoreAir, boolean atOrigin, boolean selectPasted) {
        StringBuilder cmd = new StringBuilder("paste");
        if (ignoreAir)     cmd.append(" -a");
        if (atOrigin)      cmd.append(" -o");
        if (selectPasted)  cmd.append(" -s");
        int result = BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
        // Also paste any captured entities
        pasteEntities(ctx);
        return result;
    }

    /** Spawns entities stored in EntityClipboard at the current paste position. */
    private static void pasteEntities(CommandContext<net.minecraft.server.command.ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return;
        String playerId = player.getUuidAsString();

        java.util.List<dev.buildpali.core.logic.clipboard.EntityClipboard.EntityEntry> entries =
            dev.buildpali.core.logic.clipboard.EntityClipboard.get(playerId);
        if (entries.isEmpty()) return;

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        BlockPos3i pasteOrigin =
            new BlockPos3i(
                player.getBlockX(), player.getBlockY(), player.getBlockZ());

        for (dev.buildpali.core.logic.clipboard.EntityClipboard.EntityEntry e : entries) {
            try {
                net.minecraft.util.Identifier typeId = net.minecraft.util.Identifier.of(e.typeId);
                net.minecraft.entity.EntityType<?> type =
                    net.minecraft.registry.Registries.ENTITY_TYPE.get(typeId);
                if (type == null) continue;

                double wx = pasteOrigin.getX() + e.relativePos.getX() + e.offsetX;
                double wy = pasteOrigin.getY() + e.relativePos.getY() + e.offsetY;
                double wz = pasteOrigin.getZ() + e.relativePos.getZ() + e.offsetZ;

                net.minecraft.entity.Entity entity = type.create(world);
                if (entity == null) continue;
                entity.setPosition(wx, wy, wz);
                world.spawnEntity(entity);
            } catch (Exception ex) { /* skip unknown entity types */ }
        }
    }

    private static int executePasteNoUndo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "paste -n");
    }

    // ========== Clipboard Transformation ==========

    private static int executeRotate(CommandContext<ServerCommandSource> ctx, String axis) {
        int angle = IntegerArgumentType.getInteger(ctx, "angle");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "rotate " + angle + " " + axis);
    }

    private static int executeFlip(CommandContext<ServerCommandSource> ctx, String direction) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "flip " + direction);
    }

    // ========== Clipboard Info/Management ==========

    private static int executeClear(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearclipboard");
    }

    private static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clipboardinfo");
    }

    // ========== Clipboard History ==========

    private static int executeHistoryList(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory list");
    }

    private static int executeHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory undo");
    }

    private static int executeHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory redo");
    }

    private static int executeHistorySlot(CommandContext<ServerCommandSource> ctx) {
        int slot = IntegerArgumentType.getInteger(ctx, "index");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory slot " + slot);
    }

    private static int executeHistoryClear(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory clear");
    }

    // ========== Clipboard Apply ==========

    private static int executeApplyHollow(CommandContext<ServerCommandSource> ctx, int thickness) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clipapply hollow " + thickness);
    }

    private static int executeApplyCenter(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clipapply center " + pattern);
    }

    // ========== Named Clipboard Slots ==========

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestSlotNames(
            CommandContext<ServerCommandSource> ctx,
            com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) {
            ClipboardManager cm =
                    BuildPaliCoreFabricMod.getClipboardManager();
            if (cm != null) {
                for (String name : cm.listNamedClipboards(player.getUuidAsString())) {
                    builder.suggest(name);
                }
            }
        }
        return builder.buildFuture();
    }

    /**
     * /bp clip save <name>  — copies the active clipboard into a named slot.
     */
    private static int executeSaveSlot(CommandContext<ServerCommandSource> ctx, String name) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm =
                BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.internal"), false);
            return 0;
        }
        if (cm.isEmpty(player.getUuidAsString())) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.clipboard_empty"), false);
            return 0;
        }
        int count = cm.saveNamedClipboard(player.getUuidAsString(), name);
        if (count < 0) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.clipboard_empty"), false);
            return 0;
        }
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r클립보드 슬롯 §e'" + name + "'§r에 §b" + count + "§r개 블록 저장 완료."), false);
        return 1;
    }

    /**
     * /bp clip load <name>  — loads a named slot into the active clipboard.
     */
    private static int executeLoadSlot(CommandContext<ServerCommandSource> ctx, String name) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm =
                BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.internal"), false);
            return 0;
        }
        int count = cm.loadNamedClipboard(player.getUuidAsString(), name);
        if (count < 0) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r슬롯 §e'" + name + "'§r이 존재하지 않습니다. §7/bp clip slots§r 으로 목록을 확인하세요."), false);
            return 0;
        }
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r슬롯 §e'" + name + "'§r에서 §b" + count + "§r개 블록 로드 완료."), false);
        return 1;
    }

    /**
     * /bp clip slots  — lists all named slots for the player.
     */
    private static int executeListSlots(CommandContext<ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm =
                BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.internal"), false);
            return 0;
        }
        java.util.List<String> slots = cm.listNamedClipboards(player.getUuidAsString());
        if (slots.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§e[BuildPali] §r저장된 클립보드 슬롯이 없습니다. §7/bp clip save <이름>§r 으로 저장하세요."), false);
            return 1;
        }
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r클립보드 슬롯 목록 (" + slots.size() + "개):"), false);
        for (String slot : slots) {
            int size = cm.getNamedClipboardSize(player.getUuidAsString(), slot);
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §e" + slot + " §7— §b" + size + "§7 블록"), false);
        }
        return 1;
    }

    /**
     * /bp clip delete <name>  — removes a named slot.
     */
    private static int executeDeleteSlot(CommandContext<ServerCommandSource> ctx, String name) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm =
                BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.internal"), false);
            return 0;
        }
        boolean removed = cm.deleteNamedClipboard(player.getUuidAsString(), name);
        if (!removed) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r슬롯 §e'" + name + "'§r이 존재하지 않습니다."), false);
            return 0;
        }
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r슬롯 §e'" + name + "'§r 삭제 완료."), false);
        return 1;
    }

    // ========== Clipboard Share ==========

    /**
     * /bp clip share &lt;target&gt;
     * Copies the sender's active clipboard into the target player's clipboard.
     */
    private static int executeShare(CommandContext<ServerCommandSource> ctx, String targetName) {
        net.minecraft.server.network.ServerPlayerEntity sender = ctx.getSource().getPlayer();
        if (sender == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm =
            BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null || cm.isEmpty(sender.getUuidAsString())) {
            sender.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r공유할 클립보드가 비어있습니다."), false);
            return 0;
        }
        net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
        if (server == null) return 0;
        net.minecraft.server.network.ServerPlayerEntity target =
            server.getPlayerManager().getPlayer(targetName);
        if (target == null) {
            sender.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r플레이어 §e'" + targetName + "'§r 를 찾을 수 없습니다."), false);
            return 0;
        }
        if (target.getUuidAsString().equals(sender.getUuidAsString())) {
            sender.sendMessage(net.minecraft.text.Text.literal(
                "§e[BuildPali] §r자기 자신에게는 공유할 수 없습니다."), false);
            return 0;
        }
        java.util.Map<BlockPos3i, String> data =
            cm.getClipboard(sender.getUuidAsString());
        BlockPos3i origin = cm.getOrigin(sender.getUuidAsString());
        if (data == null || origin == null) {
            sender.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r클립보드 읽기 실패."), false);
            return 0;
        }
        int count = cm.setClipboard(target.getUuidAsString(), data, origin);
        if (count < 0) {
            sender.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r클립보드 크기가 대상 플레이어 한도를 초과합니다."), false);
            return 0;
        }
        String senderName = sender.getName().getString();
        sender.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r§e" + targetName + "§r 에게 클립보드 공유 완료 (§b" + count + "§r 블록)."), false);
        target.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r§e" + senderName + "§r 이(가) 클립보드를 공유했습니다 (§b"
            + count + "§r 블록). §7/bp clip paste§r 로 붙여넣기."), false);
        return 1;
    }
}


