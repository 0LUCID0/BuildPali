package dev.buildpali.core.platform.fabric.v1_21_1.event;
import net.minecraft.block.Block;
import net.minecraft.world.LightType;


import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.command.parser.BlockArgumentParser;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.region.Region;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaGeneration;
import dev.buildpali.core.platform.fabric.v1_21_1.util.ActionTrace;
import net.minecraft.block.entity.BlockEntity;

/**
 * WorldEdit-style item tools: a tool is bound to an item per player ({@code /bp tool ...})
 * and acts on the block the player clicks. Each item has separate left- and right-click
 * bindings, each with its own argument (a pattern, a command...).
 *
 * <p>Every block a tool changes goes through {@link SessionEditRunner}, so tool edits are
 * batched into history and undone like any other edit.</p>
 */
public class ToolEventHandler {

    /**
     * Tool types
     */
    public enum ToolType {
        NONE,
        TREE,           // 나무 즉시 생성 (arg: tree type, e.g. birch)
        DELTREE,        // 나무 즉시 제거
        INFO,           // 블록 정보 표시
        CYCLER,         // 블록 상태 순환
        SUPER_PICKAXE,  // 연결된 같은 블록 모두 제거
        REPL,           // 우클릭: 패턴으로 교체 / 좌클릭: 클릭한 블록을 패턴으로 집기 (arg: pattern)
        FLOOD,          // 우클릭: 이어진 같은 블록을 패턴으로 채움 (arg: "pattern range")
        BUILD,          // lrbuild: 좌클릭은 그 블록을, 우클릭은 맞닿은 칸을 패턴으로 (arg: pattern)
        STACK,          // WorldEdit 의 stacker: 우클릭은 클릭한 블록을 그 면 쪽으로, 좌클릭은 반대쪽으로 쌓음 (arg: "range mask")
        FEATURE,        // FAWE 의 featureplacer: 우클릭한 면 앞에 바닐라 지형 요소 (arg: feature id)
        STRUCTURE,      // FAWE 의 structureplacer: 우클릭한 곳의 청크에 바닐라 구조물 (arg: structure id)
        COMMAND         // 명령 실행 (arg: command line)
        // Note: Farwand 기능은 Wand(나무도끼)의 Shift+클릭으로 통합됨
    }

    /**
     * Click type for binding
     */
    public enum ClickType {
        LEFT,
        RIGHT,
        BOTH    // 좌클릭/우클릭 모두 같은 도구
    }

    /**
     * Tool binding info (left and right click)
     */
    public static class ToolBinding {
        public ToolType leftClick = ToolType.NONE;
        public ToolType rightClick = ToolType.NONE;
        /** Per-click argument: the pattern, tree type or command the tool uses. */
        public String leftArg = "";
        public String rightArg = "";

        public boolean isEmpty() {
            return leftClick == ToolType.NONE && rightClick == ToolType.NONE;
        }
    }

    // Player tool bindings: playerId -> (itemId -> ToolBinding)
    private static final Map<String, Map<String, ToolBinding>> playerTools = new ConcurrentHashMap<>();
    private static final Map<String, Long> toolCooldowns = new ConcurrentHashMap<>();
    private static final long COOLDOWN_MS = 350L;
    private static final Direction[] ALL_DIRECTIONS = Direction.values();
    private static final int MAX_TREE_BLOCKS = 1000;
    private static final int MAX_PICKAXE_BLOCKS = 256;
    private static final int MAX_FLOOD_BLOCKS = 100_000;
    private static final Random RANDOM = new Random();

    public static void register() {
        AttackBlockCallback.EVENT.register(ToolEventHandler::onAttackBlock);
        UseBlockCallback.EVENT.register(ToolEventHandler::onUseBlock);
    }

    /**
     * Bind a tool to an item for a player
     * @param clickType LEFT, RIGHT, or BOTH
     */
    public static void bindTool(String playerId, String itemId, ToolType toolType, ClickType clickType) {
        bindTool(playerId, itemId, toolType, clickType, "");
    }

    /** Binds a tool with its argument (pattern, tree type, command...). */
    public static void bindTool(String playerId, String itemId, ToolType toolType, ClickType clickType, String arg) {
        ToolBinding binding = playerTools
            .computeIfAbsent(playerId, k -> new ConcurrentHashMap<>())
            .computeIfAbsent(itemId, k -> new ToolBinding());
        String a = arg == null ? "" : arg;

        switch (clickType) {
            case LEFT:
                binding.leftClick = toolType;
                binding.leftArg = a;
                break;
            case RIGHT:
                binding.rightClick = toolType;
                binding.rightArg = a;
                break;
            case BOTH:
                binding.leftClick = toolType;
                binding.rightClick = toolType;
                binding.leftArg = a;
                binding.rightArg = a;
                break;
        }
    }

    /**
     * Legacy method for backward compatibility
     */
    public static void bindTool(String playerId, String itemId, ToolType toolType) {
        // Default: bind based on tool's typical usage
        ClickType clickType = getDefaultClickType(toolType);
        bindTool(playerId, itemId, toolType, clickType);
    }

    /**
     * Get default click type for a tool
     */
    public static ClickType getDefaultClickType(ToolType toolType) {
        switch (toolType) {
            case TREE:
            case CYCLER:
            case FLOOD:
            case COMMAND:
            case FEATURE:
            case STRUCTURE:
                return ClickType.RIGHT;
            case DELTREE:
            case INFO:
            case SUPER_PICKAXE:
                return ClickType.LEFT;
            default:
                return ClickType.BOTH;
        }
    }

    /**
     * Unbind a tool from an item (specific click type)
     */
    public static void unbindTool(String playerId, String itemId, ClickType clickType) {
        Map<String, ToolBinding> tools = playerTools.get(playerId);
        if (tools == null) return;

        ToolBinding binding = tools.get(itemId);
        if (binding == null) return;

        switch (clickType) {
            case LEFT:
                binding.leftClick = ToolType.NONE;
                binding.leftArg = "";
                break;
            case RIGHT:
                binding.rightClick = ToolType.NONE;
                binding.rightArg = "";
                break;
            case BOTH:
                binding.leftClick = ToolType.NONE;
                binding.rightClick = ToolType.NONE;
                binding.leftArg = "";
                binding.rightArg = "";
                break;
        }

        if (binding.isEmpty()) {
            tools.remove(itemId);
        }
    }

    /**
     * Unbind all tools from an item
     */
    public static void unbindTool(String playerId, String itemId) {
        unbindTool(playerId, itemId, ClickType.BOTH);
    }

    /**
     * Get tool binding for player's item
     */
    public static ToolBinding getToolBinding(String playerId, String itemId) {
        Map<String, ToolBinding> tools = playerTools.get(playerId);
        return tools != null ? tools.get(itemId) : null;
    }

    /**
     * Get all tool bindings for a player
     */
    public static Map<String, ToolBinding> getPlayerBindings(String playerId) {
        return playerTools.getOrDefault(playerId, Collections.emptyMap());
    }

    /** Whether the held item's binding for this click reaches past arm's length (lrbuild). */
    public static boolean hasLongRangeTool(ServerPlayerEntity player, boolean left) {
        ItemStack held = player.getMainHandStack();
        if (held.isEmpty()) return false;
        ToolBinding b = getToolBinding(player.getUuidAsString(), Registries.ITEM.getId(held.getItem()).toString());
        return b != null && (left ? b.leftClick : b.rightClick) == ToolType.BUILD;
    }

    /** A click into the air, traced to a far block (LongRangeClickHandler); only long-range tools act. */
    public static void farClick(ServerPlayerEntity player, BlockHitResult hit, boolean left) {
        if (!hasLongRangeTool(player, left)) return;
        ToolBinding b = getToolBinding(player.getUuidAsString(),
                Registries.ITEM.getId(player.getMainHandStack().getItem()).toString());
        executeToolAction(player, (ServerWorld) player.getWorld(), hit.getBlockPos(), hit.getSide(),
                ToolType.BUILD, left, b);
    }

    /**
     * Left click handler
     */
    private static ActionResult onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) {
        if (world.isClient() || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;

        ItemStack heldItem = serverPlayer.getStackInHand(hand);
        if (heldItem.isEmpty()) return ActionResult.PASS;

        String playerId = serverPlayer.getUuidAsString();
        String itemId = Registries.ITEM.getId(heldItem.getItem()).toString();

        ToolBinding binding = getToolBinding(playerId, itemId);
        if (binding == null) return ActionResult.PASS;

        ToolType toolType = binding.leftClick;
        if (toolType == ToolType.NONE) return ActionResult.PASS;

        if (isOnCooldown(playerId, itemId, "L")) return ActionResult.SUCCESS;   // still ours: no break
        markCooldown(playerId, itemId, "L");
        return executeToolAction(serverPlayer, (ServerWorld) world, pos, direction, toolType, true, binding);
    }

    /**
     * Right click handler
     */
    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (world.isClient() || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;

        ItemStack heldItem = serverPlayer.getStackInHand(hand);
        if (heldItem.isEmpty()) return ActionResult.PASS;

        // Skip wand
        if (heldItem.isOf(Items.WOODEN_AXE)) return ActionResult.PASS;

        String playerId = serverPlayer.getUuidAsString();
        String itemId = Registries.ITEM.getId(heldItem.getItem()).toString();

        ToolBinding binding = getToolBinding(playerId, itemId);
        if (binding == null) return ActionResult.PASS;

        ToolType toolType = binding.rightClick;
        if (toolType == ToolType.NONE) return ActionResult.PASS;

        if (isOnCooldown(playerId, itemId, "R")) return ActionResult.SUCCESS;
        markCooldown(playerId, itemId, "R");
        return executeToolAction(serverPlayer, (ServerWorld) world, hitResult.getBlockPos(), hitResult.getSide(),
                toolType, false, binding);
    }

    private static boolean isOnCooldown(String playerId, String itemId, String click) {
        String key = playerId + "|" + itemId + "|" + click;
        long now = System.currentTimeMillis();
        Long last = toolCooldowns.get(key);
        return last != null && (now - last) < COOLDOWN_MS;
    }

    private static void markCooldown(String playerId, String itemId, String click) {
        String key = playerId + "|" + itemId + "|" + click;
        toolCooldowns.put(key, System.currentTimeMillis());
    }

    /**
     * Execute tool action based on type
     * @param isLeftClick true for left click, false for right click
     */
    private static ActionResult executeToolAction(ServerPlayerEntity player, ServerWorld world, BlockPos pos,
                                                  Direction face, ToolType toolType, boolean isLeftClick,
                                                  ToolBinding binding) {
        String arg = isLeftClick ? binding.leftArg : binding.rightArg;
        ActionTrace.note(player, isLeftClick,
            "tool " + toolType.name().toLowerCase(java.util.Locale.ROOT) + (arg == null || arg.isBlank() ? "" : " " + arg), pos);
        switch (toolType) {
            case TREE:
                return executeTree(player, world, isLeftClick ? pos : pos.up(), arg);
            case DELTREE:
                return executeDelTree(player, world, pos);
            case INFO:
                return executeInfo(player, world, pos);
            case CYCLER:
                return executeCycler(player, world, pos);
            case SUPER_PICKAXE:
                return executeSuperPickaxe(player, world, pos, arg);
            case REPL:
                return isLeftClick ? pickReplacement(player, world, pos, binding) : executeRepl(player, world, pos, arg);
            case FLOOD:
                return executeFlood(player, world, pos, arg);
            case BUILD:
                return executeBuild(player, pos, isLeftClick ? pos : pos.offset(face), arg);
            case STACK:
                return executeStack(player, world, pos, isLeftClick ? face.getOpposite() : face, arg);
            case FEATURE:
            case STRUCTURE: {
                Identifier id = Identifier.tryParse(arg == null ? "" : (arg.contains(":") ? arg : "minecraft:" + arg));
                if (id == null) return ActionResult.SUCCESS;
                if (toolType == ToolType.FEATURE) {
                    VanillaGeneration.placeFeature(player, id, pos.offset(face));
                } else {
                    VanillaGeneration.placeStructure(player, id, pos.offset(face));
                }
                return ActionResult.SUCCESS;
            }
            case COMMAND:
                return executeCommand(player, arg);
            default:
                return ActionResult.PASS;
        }
    }

    // ========== Writes (undoable) ==========

    /** Queues {@code states} as one history entry. */
    private static void write(ServerPlayerEntity player, Map<BlockPos, BlockState> states) {
        if (states.isEmpty()) return;
        SessionEditRunner.apply(player, session -> {
            for (Map.Entry<BlockPos, BlockState> e : states.entrySet()) {
                BlockPos p = e.getKey();
                BlockState s = e.getValue();
                session.setBlock(BlockPos3i.of(p.getX(), p.getY(), p.getZ()),
                        new SimpleBlock(Registries.BLOCK.getId(s.getBlock()).toString(), FabricBlockStates.propertiesOf(s)));
            }
        });
    }

    /** Queues the pattern's block at each position as one history entry. */
    private static void writePattern(ServerPlayerEntity player, ServerWorld world, Collection<BlockPos> positions, Pattern pattern) {
        if (positions.isEmpty()) return;
        PatternContext ctx = patternContext();
        SessionEditRunner.apply(player, session -> {
            for (BlockPos p : positions) {
                BlockPos3i at = BlockPos3i.of(p.getX(), p.getY(), p.getZ());
                BlockState current = world.getBlockState(p);
                dev.buildpali.api.world.Block now = new SimpleBlock(
                        Registries.BLOCK.getId(current.getBlock()).toString(), FabricBlockStates.propertiesOf(current));
                dev.buildpali.api.world.Block next = pattern.apply(ctx, at, now);
                if (next != null) session.setBlock(at, next);
            }
        });
    }

    private static Pattern parsePattern(ServerPlayerEntity player, String spec) {
        try {
            return PatternParser.parse(spec, ShapeBlockResolver::resolveBlock);
        } catch (Exception e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.bad_pattern", "pattern", String.valueOf(spec)), false);
            return null;
        }
    }

    private static PatternContext patternContext() {
        return new PatternContext() {
            @Override public WorldAccess getWorld() { return null; }
            @Override public Region getRegion() { return null; }
            @Override public Player getPlayer() { return null; }
            @Override public Random getRandom() { return RANDOM; }
            @Override public Map<String, Object> getParameters() { return Collections.emptyMap(); }
        };
    }

    // ========== Tool Implementations ==========

    /**
     * Tree tool: 나무 즉시 생성 — the log/leaves of {@code type} (oak when unknown).
     */
    private static ActionResult executeTree(ServerPlayerEntity player, ServerWorld world, BlockPos pos, String type) {
        String wood = type == null || type.isBlank() ? "oak" : type.trim().toLowerCase(Locale.ROOT);

        // 1. Resolve Log Block (supports vanilla & mod blocks)
        Identifier logId = null;
        try {
            String logCandidate = wood.endsWith("_log") || wood.endsWith("_stem") || wood.endsWith("_wood") ? wood : wood + "_log";
            logId = BlockArgumentParser.parse(logCandidate);
        } catch (IllegalArgumentException e1) {
            try {
                logId = BlockArgumentParser.parse(wood);
            } catch (IllegalArgumentException ignored) {}
        }

        // 2. Resolve Leaves Block (supports vanilla & mod blocks)
        Identifier leavesId = null;
        String leafBase = wood;
        if (leafBase.contains(":")) {
            int colon = leafBase.indexOf(':');
            String ns = leafBase.substring(0, colon);
            String path = leafBase.substring(colon + 1);
            if (path.endsWith("_log")) path = path.substring(0, path.length() - 4);
            else if (path.endsWith("_stem")) path = path.substring(0, path.length() - 5);
            else if (path.endsWith("_wood")) path = path.substring(0, path.length() - 5);
            leafBase = ns + ":" + path;
        } else {
            if (leafBase.endsWith("_log")) leafBase = leafBase.substring(0, leafBase.length() - 4);
            else if (leafBase.endsWith("_stem")) leafBase = leafBase.substring(0, leafBase.length() - 5);
            else if (leafBase.endsWith("_wood")) leafBase = leafBase.substring(0, leafBase.length() - 5);
        }

        try {
            leavesId = BlockArgumentParser.parse(leafBase + "_leaves");
        } catch (IllegalArgumentException e2) {
            try {
                leavesId = BlockArgumentParser.parse(leafBase);
            } catch (IllegalArgumentException ignored) {}
        }

        BlockState log = logId != null && Registries.BLOCK.containsId(logId)
                ? Registries.BLOCK.get(logId).getDefaultState() : Blocks.OAK_LOG.getDefaultState();
        BlockState leaves = leavesId != null && Registries.BLOCK.containsId(leavesId)
                ? Registries.BLOCK.get(leavesId).getDefaultState() : Blocks.OAK_LEAVES.getDefaultState();
        if (leaves.contains(LeavesBlock.PERSISTENT)) leaves = leaves.with(LeavesBlock.PERSISTENT, true);

        int height = 5 + world.random.nextInt(3);
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();

        // Trunk
        for (int y = 0; y < height; y++) {
            out.put(pos.up(y), log);
        }

        // Leaves (simple sphere)
        int leafStart = height - 3;
        for (int dy = leafStart; dy <= height + 1; dy++) {
            int radius = (dy == height + 1) ? 1 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx == 0 && dz == 0 && dy < height) continue; // Skip trunk
                    if (Math.abs(dx) == radius && Math.abs(dz) == radius) continue; // Round corners
                    BlockPos leafPos = pos.add(dx, dy, dz);
                    if (world.getBlockState(leafPos).isAir()) {
                        out.putIfAbsent(leafPos, leaves);
                    }
                }
            }
        }
        write(player, out);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.tree.generated",
            "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ())), false);
        return ActionResult.SUCCESS;
    }

    /**
     * DelTree tool: 나무 즉시 제거 (logs + leaves)
     */
    private static ActionResult executeDelTree(ServerPlayerEntity player, ServerWorld world, BlockPos startPos) {
        BlockState startState = world.getBlockState(startPos);

        // Must click on log or leaves
        if (!startState.isIn(BlockTags.LOGS) && !startState.isIn(BlockTags.LEAVES)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.deltree.not_tree"), false);
            return ActionResult.SUCCESS;   // handled: don't break the block either
        }

        List<BlockPos> toRemove = connected(world, startPos, MAX_TREE_BLOCKS,
                s -> s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.LEAVES));
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (BlockPos pos : toRemove) out.put(pos, Blocks.AIR.getDefaultState());
        write(player, out);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.deltree.removed",
            "count", String.valueOf(toRemove.size())), false);
        return ActionResult.SUCCESS;
    }

    /**
     * Info tool: 블록 정보 표시
     */
    private static ActionResult executeInfo(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        String blockId = Registries.BLOCK.getId(state.getBlock()).toString();

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.header"), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.id", "id", blockId), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.position",
            "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ())), false);

        // Show block properties
        if (!state.getProperties().isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.properties"), false);
            for (Property<?> property : state.getProperties()) {
                Object value = state.get(property);
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.property",
                    "name", property.getName(), "value", String.valueOf(value)), false);
            }
        }

        // Light level
        int blockLight = world.getLightLevel(LightType.BLOCK, pos);
        int skyLight = world.getLightLevel(LightType.SKY, pos);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.light",
            "block", String.valueOf(blockLight), "sky", String.valueOf(skyLight)), false);

        return ActionResult.SUCCESS;
    }

    /**
     * Cycler tool: 블록 상태 순환
     */
    private static ActionResult executeCycler(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        Collection<Property<?>> properties = state.getProperties();

        if (properties.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.cycler.no_properties"), false);
            return ActionResult.SUCCESS;
        }

        // Cycle the first property
        Property<?> property = properties.iterator().next();
        BlockState newState = cycleProperty(state, property);
        write(player, Map.of(pos, newState));

        Object newValue = newState.get(property);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.cycler.cycled",
            "property", property.getName(), "value", String.valueOf(newValue)), false);

        return ActionResult.SUCCESS;
    }

    private static <T extends Comparable<T>> BlockState cycleProperty(BlockState state, Property<T> property) {
        List<T> valueList = new ArrayList<>(property.getValues());
        T current = state.get(property);
        int index = valueList.indexOf(current);
        int nextIndex = (index + 1) % valueList.size();
        return state.with(property, valueList.get(nextIndex));
    }

    /**
     * Super Pickaxe: 연결된 같은 블록 모두 제거
     */
    /**
     * Super pickaxe, WorldEdit's modes (arg): "single" the clicked block; "area r" every block of
     * its kind in the cube r around it; "recursive r" the connected ones within r; "" the
     * connected ones, up to {@link #MAX_PICKAXE_BLOCKS}.
     */
    private static ActionResult executeSuperPickaxe(ServerPlayerEntity player, ServerWorld world, BlockPos startPos, String arg) {
        BlockState startState = world.getBlockState(startPos);
        if (startState.isAir()) return ActionResult.PASS;

        Block targetBlock = startState.getBlock();
        String[] mode = arg == null || arg.isBlank() ? new String[]{""} : arg.trim().split("\\s+");
        int range = 0;
        if (mode.length > 1) {
            try { range = Math.max(0, Integer.parseInt(mode[1])); } catch (NumberFormatException ignored) {}
        }
        final int r = range;
        List<BlockPos> toRemove;
        switch (mode[0]) {
            case "single" -> toRemove = List.of(startPos.toImmutable());
            case "area" -> {
                toRemove = new ArrayList<>();
                for (BlockPos p : BlockPos.iterate(startPos.add(-r, -r, -r), startPos.add(r, r, r))) {
                    if (world.getBlockState(p).isOf(targetBlock)) toRemove.add(p.toImmutable());
                }
            }
            case "recursive" -> {
                long rSq = (long) r * r;
                toRemove = connected(world, startPos, MAX_FLOOD_BLOCKS, s -> s.getBlock() == targetBlock,
                    p -> p.getSquaredDistance(startPos) <= rSq);
            }
            default -> toRemove = connected(world, startPos, MAX_PICKAXE_BLOCKS, s -> s.getBlock() == targetBlock);
        }
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (BlockPos pos : toRemove) out.put(pos, Blocks.AIR.getDefaultState());
        write(player, out);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.sp.removed",
            "count", String.valueOf(toRemove.size())), false);
        return ActionResult.SUCCESS;
    }

    /** Replacer, right click: the clicked block becomes the pattern. */
    private static ActionResult executeRepl(ServerPlayerEntity player, ServerWorld world, BlockPos pos, String spec) {
        Pattern pattern = parsePattern(player, spec);
        if (pattern == null) return ActionResult.SUCCESS;
        writePattern(player, world, List.of(pos), pattern);
        return ActionResult.SUCCESS;
    }

    /** Replacer, left click: the clicked block's exact state becomes the pattern. */
    private static ActionResult pickReplacement(ServerPlayerEntity player, ServerWorld world, BlockPos pos, ToolBinding binding) {
        String picked = FabricBlockStates.toStateString(world.getBlockState(pos));
        binding.rightArg = picked;
        binding.leftArg = picked;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.repl.picked", "block", picked), false);
        return ActionResult.SUCCESS;
    }

    /** Flood fill, right click: the blocks connected to the clicked one, of its kind, within range. */
    private static ActionResult executeFlood(ServerPlayerEntity player, ServerWorld world, BlockPos start, String arg) {
        String[] parts = arg == null ? new String[0] : arg.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) return ActionResult.SUCCESS;
        Pattern pattern = parsePattern(player, parts[0]);
        if (pattern == null) return ActionResult.SUCCESS;
        int range = 5;
        if (parts.length > 1) {
            try { range = Math.max(1, Integer.parseInt(parts[1])); } catch (NumberFormatException ignored) {}
        }
        Block target = world.getBlockState(start).getBlock();
        int r = range;
        long rSq = (long) r * r;
        List<BlockPos> fill = connected(world, start, MAX_FLOOD_BLOCKS,
                s -> s.getBlock() == target, p -> p.getSquaredDistance(start) <= rSq);
        writePattern(player, world, fill, pattern);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.flood.filled", "count", String.valueOf(fill.size())), false);
        return ActionResult.SUCCESS;
    }

    /** Long-range build: left click sets the clicked block, right click the cell in front of the face. */
    private static ActionResult executeBuild(ServerPlayerEntity player, BlockPos clicked, BlockPos target, String spec) {
        Pattern pattern = parsePattern(player, spec);
        if (pattern == null) return ActionResult.SUCCESS;
        writePattern(player, (ServerWorld) player.getWorld(), List.of(target), pattern);
        return ActionResult.SUCCESS;
    }

    /** Longest run one stacker click makes. */
    public static final int MAX_STACK = 256;

    /**
     * WorldEdit's stacker: the clicked block — state and data — repeated along {@code dir}
     * into the cells the mask allows (default !#existing: air), up to the range, stopping at
     * the first cell it doesn't. Reads the world as the player's next job, one history entry.
     */
    private static ActionResult executeStack(ServerPlayerEntity player, ServerWorld world, BlockPos clicked, Direction dir, String arg) {
        String[] parts = arg == null || arg.isBlank() ? new String[0] : arg.trim().split("\\s+", 2);
        int range = 10;
        if (parts.length > 0) {
            try { range = Math.clamp(Integer.parseInt(parts[0]), 1, MAX_STACK); } catch (NumberFormatException ignored) {}
        }
        String maskExpr = parts.length > 1 ? parts[1] : "!#existing";
        Mask mask;
        try {
            mask = MaskParser.parse(maskExpr);
        } catch (RuntimeException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid mask: " + e.getMessage()), false);
            return ActionResult.SUCCESS;
        }
        final int max = range;
        final BlockPos from = clicked.toImmutable();
        SessionEditRunner.apply(player, session -> {
            BlockState state = world.getBlockState(from);
            if (state.isAir()) return;
            var bound = MaskBinding.bind(mask,
                new FabricWorldAccess(world, false), null, null, null,
                player.getUuidAsString());
            BlockEntity be = state.hasBlockEntity() ? world.getBlockEntity(from) : null;
            dev.buildpali.api.world.Block block = new PlatformBlock(
                Registries.BLOCK.getId(state.getBlock()).toString(), FabricBlockStates.propertiesOf(state),
                be != null ? be.createNbtWithId(world.getRegistryManager()) : null);
            BlockPos.Mutable at = from.mutableCopy();
            int stacked = 0;
            for (int i = 0; i < max; i++) {
                at.move(dir);
                if (world.isOutOfHeightLimit(at)) break;
                BlockPos3i p = BlockPos3i.of(at.getX(), at.getY(), at.getZ());
                if (!bound.test(p, Registries.BLOCK.getId(world.getBlockState(at).getBlock()).toString())) break;
                session.setBlock(p, block);
                stacked++;
            }
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.stack.stacked",
                "count", String.valueOf(stacked), "direction", dir.asString()), true);
        });
        return ActionResult.SUCCESS;
    }

    /** Runs the bound command as the player. */
    private static ActionResult executeCommand(ServerPlayerEntity player, String command) {
        if (command == null || command.isBlank()) return ActionResult.PASS;
        String cmd = command.startsWith("/") ? command : "/" + command;
        player.getServer().getCommandManager().executeWithPrefix(player.getCommandSource(), cmd);
        return ActionResult.SUCCESS;
    }

    /** Breadth-first: positions connected to {@code start} (6-way) whose state {@code matches}. */
    private static List<BlockPos> connected(ServerWorld world, BlockPos start, int max,
                                            java.util.function.Predicate<BlockState> matches) {
        return connected(world, start, max, matches, p -> true);
    }

    private static List<BlockPos> connected(ServerWorld world, BlockPos start, int max,
                                            java.util.function.Predicate<BlockState> matches,
                                            java.util.function.Predicate<BlockPos> within) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> out = new ArrayList<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty() && out.size() < max) {
            BlockPos current = queue.poll();
            if (!matches.test(world.getBlockState(current))) continue;
            out.add(current);
            for (Direction dir : ALL_DIRECTIONS) {
                BlockPos neighbor = current.offset(dir);
                if (visited.add(neighbor) && within.test(neighbor) && matches.test(world.getBlockState(neighbor))) {
                    queue.add(neighbor);
                }
            }
        }
        return out;
    }
}
