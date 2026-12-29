package dev.buildpali.core.platform.fabric.v1_21_1.event;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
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
import dev.buildpali.core.platform.fabric.v1_21_1.service.WandItems;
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
import java.util.Locale;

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
        COMMAND,        // 명령 실행 (arg: command line)
        SEL_WAND,       // 선택 완드 동작(좌 pos1 / 우 pos2)
        NAV_WAND        // 내비게이션 완드 동작(좌 jumpto / 우 thru)
        // 기본 설정 완드/나침반은 WandItems에서 관리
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
    public static final int MAX_STACK = 256;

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
     * Binds with the tool's usual click (the left click for most tools)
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

    /** Immutable snapshot of an item's left- and right-click tool binding for undo/redo. */
    public record BindingSnapshot(ToolType leftClick, String leftArg, ToolType rightClick, String rightArg) {}

    /** Returns an immutable snapshot of {@code playerId}'s tool binding on {@code itemId}, or null when unbound. */
    public static BindingSnapshot snapshot(String playerId, String itemId) {
        ToolBinding binding = getToolBinding(playerId, itemId);
        if (binding == null || binding.isEmpty()) return null;
        return new BindingSnapshot(binding.leftClick, binding.leftArg, binding.rightClick, binding.rightArg);
    }

    /** Restores a tool binding snapshot, or unbinds the item completely when {@code snapshot} is null. */
    public static void restore(String playerId, String itemId, BindingSnapshot snapshot) {
        if (snapshot == null || (snapshot.leftClick() == ToolType.NONE && snapshot.rightClick() == ToolType.NONE)) {
            unbindTool(playerId, itemId, ClickType.BOTH);
            return;
        }
        ToolBinding binding = playerTools
            .computeIfAbsent(playerId, k -> new ConcurrentHashMap<>())
            .computeIfAbsent(itemId, k -> new ToolBinding());
        binding.leftClick = snapshot.leftClick();
        binding.leftArg = snapshot.leftArg() == null ? "" : snapshot.leftArg();
        binding.rightClick = snapshot.rightClick();
        binding.rightArg = snapshot.rightArg() == null ? "" : snapshot.rightArg();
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

        if (!PermissionService.mayUse(serverPlayer, "buildpali.brush")) return ActionResult.PASS;   // survival, or no permission: the plain item
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;

        ItemStack heldItem = serverPlayer.getStackInHand(hand);
        if (heldItem.isEmpty()) return ActionResult.PASS;
        if (WandItems.isSelWand(serverPlayer, heldItem) && WandEventHandler.wandActive(serverPlayer)) {
            return ActionResult.PASS;
        }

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

        if (!PermissionService.mayUse(serverPlayer, "buildpali.brush")) return ActionResult.PASS;   // survival, or no permission: the plain item
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;

        ItemStack heldItem = serverPlayer.getStackInHand(hand);
        if (heldItem.isEmpty()) return ActionResult.PASS;
        if (WandItems.isSelWand(serverPlayer, heldItem) && WandEventHandler.wandActive(serverPlayer)) {
            return ActionResult.PASS;
        }

        // Skip wand
        if (WandItems.isSelWand(serverPlayer, heldItem) && WandEventHandler.wandActive(serverPlayer)) {
            return ActionResult.PASS;
        }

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
            "tool " + toolType.name().toLowerCase(Locale.ROOT) + (arg == null || arg.isBlank() ? "" : " " + arg), pos);
        switch (toolType) {
            case TREE:
                return ToolActionExecutors.executeTree(player, world, isLeftClick ? pos : pos.up(), arg);
            case DELTREE:
                return ToolActionExecutors.executeDelTree(player, world, pos);
            case INFO:
                return ToolActionExecutors.executeInfo(player, world, pos);
            case CYCLER:
                return ToolActionExecutors.executeCycler(player, world, pos);
            case SUPER_PICKAXE:
                return ToolActionExecutors.executeSuperPickaxe(player, world, pos, arg);
            case REPL:
                return isLeftClick ? ToolActionExecutors.pickReplacement(player, world, pos, binding) : ToolActionExecutors.executeRepl(player, world, pos, arg);
            case FLOOD:
                return ToolActionExecutors.executeFlood(player, world, pos, arg);
            case BUILD:
                return ToolActionExecutors.executeBuild(player, pos, isLeftClick ? pos : pos.offset(face), arg);
            case STACK:
                return ToolActionExecutors.executeStack(player, world, pos, isLeftClick ? face.getOpposite() : face, arg);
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
                return ToolActionExecutors.executeCommand(player, arg);
            default:
                return ActionResult.PASS;
        }
    }
}
