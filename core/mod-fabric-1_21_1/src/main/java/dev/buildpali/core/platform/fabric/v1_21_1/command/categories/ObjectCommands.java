package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.object.VoxelInstanceSegmenter;
import dev.buildpali.core.logic.object.VoxelObjectModifier;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.util.RaycastHelper;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/**
 * World Objectification commands (/bp object scan, select, target, move, rotate, flip, clone, delete, replace, recipe, info).
 */
public final class ObjectCommands {
    private ObjectCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> obj = CommandManager.literal("object")
            .executes(ctx -> {
                ctx.getSource().sendMessage(Text.literal("§6[BuildPali Object] §e사용법: /bp object <scan|list|select|target|move|rotate|flip|clone|delete|replace|recipe|info>"));
                return 1;
            });

        // /bp object scan [radius]
        obj.then(CommandManager.literal("scan")
            .executes(ctx -> executeScan(ctx, 15))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(5, 50))
                .executes(ctx -> executeScan(ctx, IntegerArgumentType.getInteger(ctx, "radius")))));

        // /bp object list
        obj.then(CommandManager.literal("list")
            .executes(ObjectCommands::executeList));

        // /bp object select <id>
        obj.then(CommandManager.literal("select")
            .then(CommandManager.argument("id", StringArgumentType.string())
                .executes(ctx -> executeSelect(ctx, StringArgumentType.getString(ctx, "id")))));

        // /bp object target
        obj.then(CommandManager.literal("target")
            .executes(ObjectCommands::executeTarget));

        // /bp object next
        obj.then(CommandManager.literal("next")
            .executes(ObjectCommands::executeNext));

        // /bp object prev
        obj.then(CommandManager.literal("prev")
            .executes(ObjectCommands::executePrev));

        // /bp object deselect
        obj.then(CommandManager.literal("deselect")
            .executes(ObjectCommands::executeDeselect));

        // /bp object info
        obj.then(CommandManager.literal("info")
            .executes(ObjectCommands::executeInfo));

        // /bp object move <dx> <dy> <dz> [-copy]
        obj.then(CommandManager.literal("move")
            .then(CommandManager.argument("dx", IntegerArgumentType.integer(-256, 256))
                .then(CommandManager.argument("dy", IntegerArgumentType.integer(-256, 256))
                    .then(CommandManager.argument("dz", IntegerArgumentType.integer(-256, 256))
                        .executes(ctx -> executeMove(ctx,
                                IntegerArgumentType.getInteger(ctx, "dx"),
                                IntegerArgumentType.getInteger(ctx, "dy"),
                                IntegerArgumentType.getInteger(ctx, "dz"), false))
                        .then(CommandManager.literal("-copy")
                            .executes(ctx -> executeMove(ctx,
                                    IntegerArgumentType.getInteger(ctx, "dx"),
                                    IntegerArgumentType.getInteger(ctx, "dy"),
                                    IntegerArgumentType.getInteger(ctx, "dz"), true)))))));

        // /bp object rotate <deg>
        obj.then(CommandManager.literal("rotate")
            .then(CommandManager.argument("degrees", IntegerArgumentType.integer(-360, 360))
                .executes(ctx -> executeRotate(ctx, IntegerArgumentType.getInteger(ctx, "degrees")))));

        // /bp object flip <axis>
        obj.then(CommandManager.literal("flip")
            .then(CommandManager.argument("axis", StringArgumentType.word())
                .executes(ctx -> executeFlip(ctx, StringArgumentType.getString(ctx, "axis")))));

        // /bp object clone [dx] [dy] [dz]
        obj.then(CommandManager.literal("clone")
            .executes(ctx -> executeMove(ctx, 0, 0, 0, true))
            .then(CommandManager.argument("dx", IntegerArgumentType.integer(-256, 256))
                .then(CommandManager.argument("dy", IntegerArgumentType.integer(-256, 256))
                    .then(CommandManager.argument("dz", IntegerArgumentType.integer(-256, 256))
                        .executes(ctx -> executeMove(ctx,
                                IntegerArgumentType.getInteger(ctx, "dx"),
                                IntegerArgumentType.getInteger(ctx, "dy"),
                                IntegerArgumentType.getInteger(ctx, "dz"), true))))));

        // /bp object delete
        obj.then(CommandManager.literal("delete")
            .executes(ObjectCommands::executeDelete));

        // /bp object replace <from> <to>
        obj.then(CommandManager.literal("replace")
            .then(CommandManager.argument("from", StringArgumentType.word())
                .then(CommandManager.argument("to", StringArgumentType.word())
                    .executes(ctx -> executeReplace(ctx,
                            StringArgumentType.getString(ctx, "from"),
                            StringArgumentType.getString(ctx, "to"))))));

        // /bp object recipe repeat <count>
        obj.then(CommandManager.literal("recipe")
            .then(CommandManager.literal("repeat")
                .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                    .executes(ctx -> executeRecipeRepeat(ctx, IntegerArgumentType.getInteger(ctx, "count"))))));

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
                        Block bpBlock = SimpleBlock.of(id);
                        BlockPos3i bpPos = new BlockPos3i(p.getX(), p.getY(), p.getZ());
                        blocks.put(bpPos, new ClipboardBlockEntry(bpPos, bpBlock, null));
                    }
                }
            }
        }

        List<VoxelObject> objects = VoxelInstanceSegmenter.segment(blocks, 8);
        VoxelObjectSessionManager.getInstance().registerObjects(player.getUuidAsString(), objects);
        double ms = (System.nanoTime() - t0) / 1_000_000.0;

        source.sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[스캔 완료] §f%,d개 블록 분석 -> §e%d개 독립 객체§f 식별 (%.2f ms)", blocks.size(), objects.size(), ms)));

        int limit = Math.min(5, objects.size());
        for (int i = 0; i < limit; i++) {
            VoxelObject o = objects.get(i);
            source.sendMessage(Text.literal(String.format(Locale.ROOT,
                    "§7  #%d [obj-%d]: §e%s §7(%,d blocks, 중심: %s, 타입: %s)",
                    i + 1, i + 1, o.name(), o.blockCount(), o.pivot(), o.objectType().displayName())));
        }

        if (!objects.isEmpty()) {
            source.sendMessage(Text.literal("§a✔ obj-1 이 자동으로 활성 선택되었습니다. (편집: /bp object move|rotate|flip)"));
        }

        return objects.size();
    }

    private static int executeList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        Map<String, VoxelObject> objects = VoxelObjectSessionManager.getInstance().getObjects(player.getUuidAsString());
        if (objects.isEmpty()) {
            ctx.getSource().sendMessage(Text.literal("§c등록된 객체가 없습니다. 먼저 /bp object scan 을 실행하세요."));
            return 0;
        }

        String selectedId = VoxelObjectSessionManager.getInstance().getSelectedObjectId(player.getUuidAsString());
        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT, "§6[객체 목록] §f총 %d개의 객체가 인식되어 있습니다:", objects.size())));

        for (Map.Entry<String, VoxelObject> entry : objects.entrySet()) {
            String key = entry.getKey();
            VoxelObject obj = entry.getValue();
            boolean isSel = key.equals(selectedId);
            ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                    "%s %s: §e%s §7(%,d blocks, 타입: %s, 중심: %s)",
                    isSel ? "§a▶" : "§7 ", key, obj.name(), obj.blockCount(), obj.objectType().displayName(), obj.pivot())));
        }

        return objects.size();
    }

    private static int executeSelect(CommandContext<ServerCommandSource> ctx, String id) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().selectObject(player.getUuidAsString(), id);
        if (obj == null) {
            ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT, "§c객체 '%s' 를 찾을 수 없습니다. /bp object list 를 확인하세요.", id)));
            return 0;
        }

        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[객체 선택] §e%s §7(타입: %s, %,d blocks, 크기: %s ~ %s)",
                obj.name(), obj.objectType().displayName(), obj.blockCount(), obj.minBound(), obj.maxBound())));
        return 1;
    }

    private static int executeTarget(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        BlockHitResult hit = RaycastHelper.raycastBlockOnly(player, 128.0, false);
        if (hit == null) {
            ctx.getSource().sendMessage(Text.literal("§c바라보고 있는 블록을 찾을 수 없습니다."));
            return 0;
        }

        BlockPos targetPos = hit.getBlockPos();
        Map.Entry<String, VoxelObject> found = VoxelObjectSessionManager.getInstance().findObjectAt(player.getUuidAsString(), targetPos);
        if (found == null) {
            ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                    "§e좌표 %s 의 블록이 기존 객체에 속하지 않습니다. /bp object scan 으로 새로 스캔하세요.", targetPos.toShortString())));
            return 0;
        }

        VoxelObjectSessionManager.getInstance().selectObject(player.getUuidAsString(), found.getKey());
        VoxelObject obj = found.getValue();
        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[타겟 선택 성공] §e%s [%s] §7(타입: %s, %,d blocks)",
                found.getKey(), obj.name(), obj.objectType().displayName(), obj.blockCount())));
        return 1;
    }

    private static int executeNext(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Map.Entry<String, VoxelObject> next = VoxelObjectSessionManager.getInstance().selectNext(player.getUuidAsString());
        if (next == null) {
            ctx.getSource().sendMessage(Text.literal("§c등록된 객체가 없습니다. /bp object scan 을 실행하세요."));
            return 0;
        }
        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[다음 객체 선택] §e%s [%s] §7(타입: %s, %,d blocks)",
                next.getKey(), next.getValue().name(), next.getValue().objectType().displayName(), next.getValue().blockCount())));
        return 1;
    }

    private static int executePrev(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Map.Entry<String, VoxelObject> prev = VoxelObjectSessionManager.getInstance().selectPrev(player.getUuidAsString());
        if (prev == null) {
            ctx.getSource().sendMessage(Text.literal("§c등록된 객체가 없습니다. /bp object scan 을 실행하세요."));
            return 0;
        }
        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[이전 객체 선택] §e%s [%s] §7(타입: %s, %,d blocks)",
                prev.getKey(), prev.getValue().name(), prev.getValue().objectType().displayName(), prev.getValue().blockCount())));
        return 1;
    }

    private static int executeDeselect(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObjectSessionManager.getInstance().deselect(player.getUuidAsString());
        ctx.getSource().sendMessage(Text.literal("§a객체 선택이 해제되었습니다."));
        return 1;
    }

    private static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            ctx.getSource().sendMessage(Text.literal("§c선택된 객체가 없습니다. /bp object select <id> 또는 /bp object target 을 실행하세요."));
            return 0;
        }

        String selId = VoxelObjectSessionManager.getInstance().getSelectedObjectId(player.getUuidAsString());
        BlockPos3i min = obj.minBound();
        BlockPos3i max = obj.maxBound();
        int w = max.getX() - min.getX() + 1;
        int h = max.getY() - min.getY() + 1;
        int d = max.getZ() - min.getZ() + 1;

        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§6[객체 정보: %s] §e%s\n§7  타입: §f%s\n§7  블록 수: §f%,d blocks\n§7  바운딩 박스: §f%dx%dx%d (%s ~ %s)\n§7  중심(Pivot): §f%s",
                selId, obj.name(), obj.objectType().displayName(), obj.blockCount(), w, h, d, min, max, obj.pivot())));

        if (obj.recipe() != null) {
            ctx.getSource().sendMessage(Text.literal("§b  절차적 레시피: §f" + obj.recipe().toSummaryString()));
        }

        return 1;
    }

    private static int executeMove(CommandContext<ServerCommandSource> ctx, int dx, int dy, int dz, boolean isCopy) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            ctx.getSource().sendMessage(Text.literal("§c선택된 객체가 없습니다."));
            return 0;
        }

        ServerWorld world = ctx.getSource().getWorld();
        VoxelObject transformed = VoxelObjectModifier.translate(obj, dx, dy, dz);
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, isCopy);

        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[%s 완료] §f오프셋 (%+d, %+d, %+d) -> %,d개 블록 배치 완료 (새 중심: %s)",
                isCopy ? "객체 복제" : "객체 이동", dx, dy, dz, placed, transformed.pivot())));
        return placed;
    }

    private static int executeRotate(CommandContext<ServerCommandSource> ctx, int deg) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            ctx.getSource().sendMessage(Text.literal("§c선택된 객체가 없습니다."));
            return 0;
        }

        ClipboardTransform.Rotation rot = ClipboardTransform.Rotation.fromDegrees(deg);
        VoxelObject transformed = VoxelObjectModifier.rotate(obj, rot);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[객체 회전 완료] §f%d° 회전 (Y축 기준) -> %,d개 블록 갱신 완료", rot.getDegrees(), placed)));
        return placed;
    }

    private static int executeFlip(CommandContext<ServerCommandSource> ctx, String axisStr) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            ctx.getSource().sendMessage(Text.literal("§c선택된 객체가 없습니다."));
            return 0;
        }

        ClipboardTransform.FlipAxis axis;
        if (axisStr.equalsIgnoreCase("x")) axis = ClipboardTransform.FlipAxis.X;
        else if (axisStr.equalsIgnoreCase("y")) axis = ClipboardTransform.FlipAxis.Y;
        else axis = ClipboardTransform.FlipAxis.Z;

        VoxelObject transformed = VoxelObjectModifier.flip(obj, axis);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[객체 반전 완료] §f%s축 대칭 반전 -> %,d개 블록 갱신 완료", axis.name(), placed)));
        return placed;
    }

    private static int executeDelete(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            ctx.getSource().sendMessage(Text.literal("§c선택된 객체가 없습니다."));
            return 0;
        }

        ServerWorld world = ctx.getSource().getWorld();
        int cleared = VoxelObjectSessionManager.getInstance().deleteObject(player, world, obj);

        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§c[객체 삭제 완료] §f%,d개 블록이 월드에서 제거되었습니다.", cleared)));
        return cleared;
    }

    private static int executeReplace(CommandContext<ServerCommandSource> ctx, String from, String to) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            ctx.getSource().sendMessage(Text.literal("§c선택된 객체가 없습니다."));
            return 0;
        }

        if (!from.contains(":")) from = "minecraft:" + from;
        if (!to.contains(":")) to = "minecraft:" + to;

        VoxelObject transformed = VoxelObjectModifier.replaceMaterial(obj, from, to);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[객체 재질 교체 완료] §f%s -> %s (%,d개 블록 갱신)", from, to, placed)));
        return placed;
    }

    private static int executeRecipeRepeat(CommandContext<ServerCommandSource> ctx, int repeatCount) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        VoxelObject obj = VoxelObjectSessionManager.getInstance().getSelectedObject(player.getUuidAsString());
        if (obj == null) {
            ctx.getSource().sendMessage(Text.literal("§c선택된 객체가 없습니다."));
            return 0;
        }

        VoxelObject transformed = VoxelObjectModifier.extendShapeGrammar(obj, repeatCount);
        ServerWorld world = ctx.getSource().getWorld();
        int placed = VoxelObjectSessionManager.getInstance().applyModification(player, world, obj, transformed, false);

        ctx.getSource().sendMessage(Text.literal(String.format(Locale.ROOT,
                "§a[절차적 레시피 확장 완료] §f반복 횟수 %d회 적용 -> 총 %,d개 블록 배치 완료", repeatCount, placed)));
        return placed;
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
}
