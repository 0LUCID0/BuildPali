package dev.buildpali.core.platform.fabric.v1_21_1.event;
import net.minecraft.block.Block;
import net.minecraft.world.LightType;


import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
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
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles special tool interactions.
 * Tools are bound to items per-player and trigger on click.
 * Each item can have separate left-click and right-click tool bindings.
 */
public class ToolEventHandler {

    /**
     * Tool types
     */
    public enum ToolType {
        NONE,
        TREE,           // 나무 즉시 생성
        DELTREE,        // 나무 즉시 제거
        INFO,           // 블록 정보 표시
        CYCLER,         // 블록 상태 순환
        SUPER_PICKAXE   // 연결된 같은 블록 모두 제거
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

        public boolean isEmpty() {
            return leftClick == ToolType.NONE && rightClick == ToolType.NONE;
        }
    }

    // Player tool bindings: playerId -> (itemId -> ToolBinding)
    private static final Map<String, Map<String, ToolBinding>> playerTools = new ConcurrentHashMap<>();
    private static final Map<String, Long> toolCooldowns = new ConcurrentHashMap<>();
    private static final long COOLDOWN_MS = 350L;
    private static final Direction[] ALL_DIRECTIONS = Direction.values();
    private static final int MAX_TREE_BLOCKS = 500;

    public static void register() {
        AttackBlockCallback.EVENT.register(ToolEventHandler::onAttackBlock);
        UseBlockCallback.EVENT.register(ToolEventHandler::onUseBlock);
    }

    /**
     * Bind a tool to an item for a player
     * @param clickType LEFT, RIGHT, or BOTH
     */
    public static void bindTool(String playerId, String itemId, ToolType toolType, ClickType clickType) {
        ToolBinding binding = playerTools
            .computeIfAbsent(playerId, k -> new ConcurrentHashMap<>())
            .computeIfAbsent(itemId, k -> new ToolBinding());

        switch (clickType) {
            case LEFT:
                binding.leftClick = toolType;
                break;
            case RIGHT:
                binding.rightClick = toolType;
                break;
            case BOTH:
                binding.leftClick = toolType;
                binding.rightClick = toolType;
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
    private static ClickType getDefaultClickType(ToolType toolType) {
        switch (toolType) {
            case TREE:
            case CYCLER:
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
                break;
            case RIGHT:
                binding.rightClick = ToolType.NONE;
                break;
            case BOTH:
                binding.leftClick = ToolType.NONE;
                binding.rightClick = ToolType.NONE;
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
        if (tools == null) return null;
        return tools.get(itemId);
    }

    /**
     * Get all tool bindings for a player
     */
    public static Map<String, ToolBinding> getPlayerBindings(String playerId) {
        return playerTools.getOrDefault(playerId, Collections.emptyMap());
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

        if (isOnCooldown(playerId, itemId, "L")) return ActionResult.PASS;
        markCooldown(playerId, itemId, "L");
                return executeToolAction(serverPlayer, (ServerWorld) world, pos, toolType, true);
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

        if (isOnCooldown(playerId, itemId, "R")) return ActionResult.PASS;
        markCooldown(playerId, itemId, "R");
                BlockPos pos = hitResult.getBlockPos();
        return executeToolAction(serverPlayer, (ServerWorld) world, pos, toolType, false);
    }

    /**
     * Execute tool action based on type
     * @param isLeftClick true for left click, false for right click
     */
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

    private static ActionResult executeToolAction(ServerPlayerEntity player, ServerWorld world, BlockPos pos, ToolType toolType, boolean isLeftClick) {

        switch (toolType) {
            case TREE:
                return executeTree(player, world, isLeftClick ? pos : pos.up());
            case DELTREE:
                return executeDelTree(player, world, pos);
            case INFO:
                return executeInfo(player, world, pos);
            case CYCLER:
                return executeCycler(player, world, pos);
            case SUPER_PICKAXE:
                return executeSuperPickaxe(player, world, pos);
            default:
                return ActionResult.PASS;
        }
    }

    // ========== Tool Implementations ==========

    /**
     * Tree tool: 나무 즉시 생성
     */
    private static ActionResult executeTree(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        // Simple oak tree generation
        BlockState log = Blocks.OAK_LOG.getDefaultState();
        BlockState leaves = Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);

        int height = 5 + world.random.nextInt(3);

        // Trunk
        for (int y = 0; y < height; y++) {
            world.setBlockState(pos.up(y), log, 3);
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
                        world.setBlockState(leafPos, leaves, 3);
                    }
                }
            }
        }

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
            return ActionResult.PASS;
        }

        // BFS to find connected tree blocks
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> toRemove = new ArrayList<>();

        queue.add(startPos);
        visited.add(startPos);

        int maxBlocks = 1000;

        while (!queue.isEmpty() && toRemove.size() < maxBlocks) {
            BlockPos current = queue.poll();
            BlockState state = world.getBlockState(current);

            if (state.isIn(BlockTags.LOGS) || state.isIn(BlockTags.LEAVES)) {
                toRemove.add(current);

                // Check neighbors
                for (Direction dir : ALL_DIRECTIONS) {
                    BlockPos neighbor = current.offset(dir);
                    if (!visited.contains(neighbor)) {
                        visited.add(neighbor);
                        BlockState neighborState = world.getBlockState(neighbor);
                        if (neighborState.isIn(BlockTags.LOGS) || neighborState.isIn(BlockTags.LEAVES)) {
                            queue.add(neighbor);
                        }
                    }
                }
            }
        }

        // Remove blocks
        for (BlockPos pos : toRemove) {
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
        }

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
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ActionResult executeCycler(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        Collection<Property<?>> properties = state.getProperties();

        if (properties.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.cycler.no_properties"), false);
            return ActionResult.PASS;
        }

        // Cycle the first property
        Property<?> property = properties.iterator().next();
        BlockState newState = cycleProperty(state, property);
        world.setBlockState(pos, newState, 3);

        Object newValue = newState.get(property);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.cycler.cycled",
            "property", property.getName(), "value", String.valueOf(newValue)), false);

        return ActionResult.SUCCESS;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T extends Comparable<T>> BlockState cycleProperty(BlockState state, Property<T> property) {
        Collection<T> values = property.getValues();
        List<T> valueList = new ArrayList<>(values);
        T current = state.get(property);
        int index = valueList.indexOf(current);
        int nextIndex = (index + 1) % valueList.size();
        return state.with(property, valueList.get(nextIndex));
    }

    /**
     * Super Pickaxe: 연결된 같은 블록 모두 제거
     */
    private static ActionResult executeSuperPickaxe(ServerPlayerEntity player, ServerWorld world, BlockPos startPos) {
        BlockState startState = world.getBlockState(startPos);
        if (startState.isAir()) return ActionResult.PASS;

        Block targetBlock = startState.getBlock();

        // BFS flood-fill
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> toRemove = new ArrayList<>();

        queue.add(startPos);
        visited.add(startPos);

        int maxBlocks = 256;

        while (!queue.isEmpty() && toRemove.size() < maxBlocks) {
            BlockPos current = queue.poll();
            BlockState state = world.getBlockState(current);

            if (state.getBlock() == targetBlock) {
                toRemove.add(current);

                // Check orthogonal neighbors
                for (Direction dir : ALL_DIRECTIONS) {
                    BlockPos neighbor = current.offset(dir);
                    if (!visited.contains(neighbor)) {
                        visited.add(neighbor);
                        if (world.getBlockState(neighbor).getBlock() == targetBlock) {
                            queue.add(neighbor);
                        }
                    }
                }
            }
        }

        // Remove blocks
        for (BlockPos pos : toRemove) {
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
        }

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.sp.removed",
            "count", String.valueOf(toRemove.size())), false);
        return ActionResult.SUCCESS;
    }
}

