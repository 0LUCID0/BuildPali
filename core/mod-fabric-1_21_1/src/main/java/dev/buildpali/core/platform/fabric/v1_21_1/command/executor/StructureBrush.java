package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaGeneration;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * FastAsyncWorldEdit's structure brush: each dab places a vanilla structure (an igloo, a
 * ruined portal, a village ...) as it would start in the clicked block's chunk, through the
 * brush's session and mask — undone like any dab.
 */
public final class StructureBrush implements BrushTool {

    private final String structureId;
    private int size;
    private Block material = new FabricBlockImpl("minecraft:air");

    public StructureBrush(int radius, String structureId) {
        this.size = Math.clamp(radius, 1, dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.MAX_BRUSH_RADIUS);
        this.structureId = structureId == null || structureId.isBlank() ? "minecraft:igloo" : structureId.trim();
    }

    @Override
    public String getBrushId() {
        return "structure";
    }

    @Override
    public String getDisplayName() {
        return "Structure (" + structureId + ")";
    }

    @Override
    public void apply(BrushContext context) {
        if (!(context instanceof SessionBrushContext ctx)) return;
        var world = ctx.mcWorld();
        Identifier id = Identifier.tryParse(structureId.contains(":") ? structureId : "minecraft:" + structureId);
        var structure = id == null ? null : VanillaGeneration.structure(world, id);
        if (structure == null) {
            ctx.sendKey("msg.brush.structure.unknown", "id", structureId);
            return;
        }
        var t = ctx.getTargetPos();
        VanillaGeneration.StructureRun run = VanillaGeneration.generateStructure(world, id, structure, new BlockPos(t.getX(), t.getY(), t.getZ()));
        if (run.failure() != null) {
            ctx.sendKey(run.failure().equals("too_big") ? "msg.brush.structure.too_big" : "msg.brush.structure.no_fit", "id", structureId, "chunks", run.chunks());
            return;
        }
        VanillaGeneration.writeChanges(run.overlay(), world, ctx::setBlock, run.shift());
    }

    @Override
    public int getEstimatedBlockCount() {
        return 4096;
    }

    @Override
    public int getSize() {
        return size;
    }

    @Override
    public void setSize(int size) {
        this.size = Math.max(1, size);
    }

    @Override
    public Block getMaterial() {
        return material;
    }

    @Override
    public void setMaterial(Block block) {
        if (block != null) material = block;
    }

    @Override
    public BrushTool copy() {
        StructureBrush b = new StructureBrush(size, structureId);
        b.setMask(getMask());
        return b;
    }
}
