package dev.buildpali.core.platform.fabric.v1_21_1.event;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.command.parser.BlockArgumentParser;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaGeneration;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.LightType;

import java.util.*;
import java.util.function.Predicate;

/**
 * Execution handlers for individual item tools (tree, deltree, info, cycler, super-pickaxe, repl, flood, build, stack).
 */
final class ToolActionExecutors {

    private static final Direction[] ALL_DIRECTIONS = Direction.values();
    private static final int MAX_TREE_BLOCKS = 1000;
    private static final int MAX_PICKAXE_BLOCKS = 256;
    private static final int MAX_FLOOD_BLOCKS = 100_000;

    private ToolActionExecutors() {}

    static void write(ServerPlayerEntity player, Map<BlockPos, BlockState> states) {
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

    static void writePattern(ServerPlayerEntity player, ServerWorld world, Collection<BlockPos> positions, Pattern pattern) {
        if (positions.isEmpty()) return;
        PatternContext ctx = patternContext(player.getUuidAsString());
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

    static Pattern parsePattern(ServerPlayerEntity player, String spec) {
        try {
            return PatternParser.parse(spec, ShapeBlockResolver::resolveBlock);
        } catch (Exception e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.bad_pattern", "pattern", String.valueOf(spec)), false);
            return null;
        }
    }

    /** The context a tool click's pattern sees: the player's pinned /bp tool seed, else a fresh one. */
    private static PatternContext patternContext(String playerId) {
        long seed = SessionEditRunner.seedFor(playerId);
        return new PatternContext() {
            @Override public WorldAccess getWorld() { return null; }
            @Override public Region getRegion() { return null; }
            @Override public Player getPlayer() { return null; }
            @Override public long getSeed() { return seed; }
            @Override public Map<String, Object> getParameters() { return Collections.emptyMap(); }
        };
    }

    static ActionResult executeTree(ServerPlayerEntity player, ServerWorld world, BlockPos pos, String type) {
        String wood = type == null || type.isBlank() ? "oak" : type.trim().toLowerCase(Locale.ROOT);

        Identifier logId = null;
        try {
            String logCandidate = wood.endsWith("_log") || wood.endsWith("_stem") || wood.endsWith("_wood") ? wood : wood + "_log";
            logId = BlockArgumentParser.parse(logCandidate);
        } catch (IllegalArgumentException e1) {
            try {
                logId = BlockArgumentParser.parse(wood);
            } catch (IllegalArgumentException ignored) {}
        }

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

        for (int y = 0; y < height; y++) {
            out.put(pos.up(y), log);
        }

        int leafStart = height - 3;
        for (int dy = leafStart; dy <= height + 1; dy++) {
            int radius = (dy == height + 1) ? 1 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx == 0 && dz == 0 && dy < height) continue;
                    if (Math.abs(dx) == radius && Math.abs(dz) == radius) continue;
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

    static ActionResult executeDelTree(ServerPlayerEntity player, ServerWorld world, BlockPos startPos) {
        BlockState startState = world.getBlockState(startPos);

        if (!startState.isIn(BlockTags.LOGS) && !startState.isIn(BlockTags.LEAVES)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.deltree.not_tree"), false);
            return ActionResult.SUCCESS;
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

    static ActionResult executeInfo(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        String blockId = Registries.BLOCK.getId(state.getBlock()).toString();

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.header"), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.id", "id", blockId), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.position",
            "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ())), false);

        if (!state.getProperties().isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.properties"), false);
            for (Property<?> property : state.getProperties()) {
                Object value = state.get(property);
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.property",
                    "name", property.getName(), "value", String.valueOf(value)), false);
            }
        }

        int blockLight = world.getLightLevel(LightType.BLOCK, pos);
        int skyLight = world.getLightLevel(LightType.SKY, pos);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.info.light",
            "block", String.valueOf(blockLight), "sky", String.valueOf(skyLight)), false);

        return ActionResult.SUCCESS;
    }

    static ActionResult executeCycler(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        Collection<Property<?>> properties = state.getProperties();

        if (properties.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.cycler.no_properties"), false);
            return ActionResult.SUCCESS;
        }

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

    static ActionResult executeSuperPickaxe(ServerPlayerEntity player, ServerWorld world, BlockPos startPos, String arg) {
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
                long rSq = BlockSampling.reachSquared(r);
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

    static ActionResult executeRepl(ServerPlayerEntity player, ServerWorld world, BlockPos pos, String spec) {
        Pattern pattern = parsePattern(player, spec);
        if (pattern == null) return ActionResult.SUCCESS;
        writePattern(player, world, List.of(pos), pattern);
        return ActionResult.SUCCESS;
    }

    static ActionResult pickReplacement(ServerPlayerEntity player, ServerWorld world, BlockPos pos, ToolEventHandler.ToolBinding binding) {
        String picked = FabricBlockStates.toStateString(world.getBlockState(pos));
        binding.rightArg = picked;
        binding.leftArg = picked;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.repl.picked", "block", picked), false);
        return ActionResult.SUCCESS;
    }

    static ActionResult executeFlood(ServerPlayerEntity player, ServerWorld world, BlockPos start, String arg) {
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
        long rSq = BlockSampling.reachSquared(r);
        List<BlockPos> fill = connected(world, start, MAX_FLOOD_BLOCKS,
                s -> s.getBlock() == target, p -> p.getSquaredDistance(start) <= rSq);
        writePattern(player, world, fill, pattern);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.flood.filled", "count", String.valueOf(fill.size())), false);
        return ActionResult.SUCCESS;
    }

    static ActionResult executeBuild(ServerPlayerEntity player, BlockPos clicked, BlockPos target, String spec) {
        Pattern pattern = parsePattern(player, spec);
        if (pattern == null) return ActionResult.SUCCESS;
        writePattern(player, (ServerWorld) player.getWorld(), List.of(target), pattern);
        return ActionResult.SUCCESS;
    }

    static ActionResult executeStack(ServerPlayerEntity player, ServerWorld world, BlockPos clicked, Direction dir, String arg) {
        String[] parts = arg == null || arg.isBlank() ? new String[0] : arg.trim().split("\\s+", 2);
        int range = 10;
        if (parts.length > 0) {
            try { range = Math.clamp(Integer.parseInt(parts[0]), 1, EditLimits.workloadRadius()); } catch (NumberFormatException ignored) {}
        }
        String maskExpr = parts.length > 1 ? parts[1] : "!existing()";
        Mask mask;
        try {
            mask = MaskParser.parse(maskExpr);
        } catch (RuntimeException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)), false);
            return ActionResult.SUCCESS;
        }
        final int max = range;
        final BlockPos from = clicked.toImmutable();
        SessionEditRunner.apply(player, session -> {
            BlockState state = world.getBlockState(from);
            if (state.isAir()) return;
            var bound = MaskBinding.bind(mask,
                new FabricWorldAccess(world, false), null, null, null,
                player.getUuidAsString(), session.seed());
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

    static ActionResult executeCommand(ServerPlayerEntity player, String command) {
        if (command == null || command.isBlank()) return ActionResult.PASS;
        String cmd = command.startsWith("/") ? command : "/" + command;
        player.getServer().getCommandManager().executeWithPrefix(player.getCommandSource(), cmd);
        return ActionResult.SUCCESS;
    }

    static List<BlockPos> connected(ServerWorld world, BlockPos start, int max,
                                    Predicate<BlockState> matches) {
        return connected(world, start, max, matches, p -> true);
    }

    static List<BlockPos> connected(ServerWorld world, BlockPos start, int max,
                                    Predicate<BlockState> matches,
                                    Predicate<BlockPos> within) {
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
