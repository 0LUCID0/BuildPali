package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.object.VoxelInstanceSegmenter;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/**
 * World Objectification commands (/bp object scan, /bp object analyze, /bp object reverse).
 */
public final class ObjectCommands {
    private ObjectCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> obj = CommandManager.literal("object")
            .executes(ctx -> {
                ctx.getSource().sendMessage(Text.literal("§6[BuildPali] §e사용법: /bp object <scan|analyze|reverse>"));
                return 1;
            });

        // /bp object scan [radius]
        obj.then(CommandManager.literal("scan")
            .executes(ctx -> executeScan(ctx, 15))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(5, 50))
                .executes(ctx -> executeScan(ctx, IntegerArgumentType.getInteger(ctx, "radius")))));

        // /bp object analyze
        obj.then(CommandManager.literal("analyze")
            .executes(ObjectCommands::executeAnalyze));

        parent.then(obj);
    }

    private static int executeScan(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendMessage(Text.literal("§c플레이어만 실행할 수 있습니다."));
            return 0;
        }

        ServerWorld world = source.getWorld();
        BlockPos center = player.getBlockPos();
        source.sendMessage(Text.literal(String.format(Locale.ROOT, "§b[Objectification] §f반경 %d 블록 내 월드 객체 스캔 중...", radius)));

        long t0 = System.nanoTime();
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>();

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos p = center.add(x, y, z);
                    BlockState s = world.getBlockState(p);
                    if (!s.isAir()) {
                        String id = Registries.BLOCK.getId(s.getBlock()).toString();
                        Block bpBlock = new SimpleWorldBlock(id);
                        BlockPos3i bpPos = new BlockPos3i(p.getX(), p.getY(), p.getZ());
                        blocks.put(bpPos, new ClipboardBlockEntry(bpPos, bpBlock, null));
                    }
                }
            }
        }

        List<VoxelObject> objects = VoxelInstanceSegmenter.segment(blocks, 8);
        double ms = (System.nanoTime() - t0) / 1_000_000.0;

        source.sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[스캔 완료] §f%,d개 블록 분석 -> §e%d개 독립 객체§f 식별 (%.2f ms)", blocks.size(), objects.size(), ms)));

        int limit = Math.min(5, objects.size());
        for (int i = 0; i < limit; i++) {
            VoxelObject o = objects.get(i);
            source.sendMessage(Text.literal(String.format(Locale.ROOT,
                    "§7  #%d: §e%s §7(%,d blocks, 중심: %s)",
                    i + 1, o.name(), o.blockCount(), o.pivot())));
        }

        return objects.size();
    }

    private static int executeAnalyze(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendMessage(Text.literal("§c플레이어만 실행할 수 있습니다."));
            return 0;
        }

        SelectionService sel = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        BlockPos3i p1 = sel != null ? sel.getPos1() : null;
        BlockPos3i p2 = sel != null ? sel.getPos2() : null;

        if (p1 == null || p2 == null) {
            source.sendMessage(Text.literal("§c선택 영역(pos1, pos2)이 설정되지 않았습니다."));
            return 0;
        }

        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxX = Math.max(p1.getX(), p2.getX());
        int maxY = Math.max(p1.getY(), p2.getY());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        int w = maxX - minX + 1;
        int h = maxY - minY + 1;
        int d = maxZ - minZ + 1;

        source.sendMessage(Text.literal(String.format(Locale.ROOT,
                "§6[객체 분석] §f선택 크기: %dx%dx%d (총 %,d 복셀)", w, h, d, (w * h * d))));

        return 1;
    }

    private static final class SimpleWorldBlock implements Block {
        private final String id;
        SimpleWorldBlock(String id) { this.id = id; }
        @Override public String getId() { return id; }
        @Override public Map<String, String> getProperties() { return Collections.emptyMap(); }
        @Override public Block withProperty(String name, String value) { return this; }
    }
}
