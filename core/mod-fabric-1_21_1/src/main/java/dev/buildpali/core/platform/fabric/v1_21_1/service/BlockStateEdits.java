package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.concurrent.CompletableFuture;

/**
 * The block panel's single-block edits: turn one state property of the aimed block, or
 * rewrite a sign's front text. Both go through an edit session, so they land in the
 * player's history and undo puts the block (and its block-entity data) back.
 *
 * <p>Each reads the block when its job runs, in the player's work queue — not when the
 * packet arrives. Two flips sent together both read the untouched block otherwise, and
 * the second wrote the first one away.</p>
 */
public final class BlockStateEdits {

    /** Longest sign line kept; a sign shows about 15 characters, the rest is clipped. */
    static final int MAX_SIGN_LINE = 90;

    private BlockStateEdits() {}

    /**
     * Turns {@code property} of the block at {@code pos}: facing turns clockwise (or to the
     * next value when it points up or down), anything else goes to its next value — half
     * flips top/bottom. A door's or tall plant's half is refused: flipping one half of a
     * two-block pair leaves two tops or two bottoms.
     */
    public static void flip(ServerPlayerEntity player, BlockPos pos, String property) {
        if (property == null || property.isBlank()) return;
        SessionEditRunner.inOrder(player, () -> {
            ServerWorld world = player.getServerWorld();
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return null;
            BlockState state = world.getBlockState(pos);
            Property<?> prop = state.getBlock().getStateManager().getProperty(property);
            if (prop == null || prop == Properties.DOUBLE_BLOCK_HALF) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.edit.state_flip.none",
                    "property", property, "block", Registries.BLOCK.getId(state.getBlock()).toString()), true);
                return null;
            }
            BlockState next;
            if (prop instanceof DirectionProperty dir) {
                Direction d = state.get(dir);
                Direction turned = d.getAxis().isHorizontal() ? d.rotateYClockwise() : d;
                next = turned != d && dir.getValues().contains(turned) ? state.with(dir, turned) : state.cycle(dir);
            } else {
                next = state.cycle(prop);
            }
            BlockEntity be = world.getBlockEntity(pos);
            return write(player, pos, next, be == null ? null : be.createNbtWithId(world.getRegistryManager()));
        });
    }

    /** Sets the front text of the sign at {@code pos} to {@code lines} (newline-separated, up to four). */
    public static void signText(ServerPlayerEntity player, BlockPos pos, String lines) {
        String[] given = (lines == null ? "" : lines).split("\n", -1);
        SessionEditRunner.inOrder(player, () -> {
            ServerWorld world = player.getServerWorld();
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return null;
            BlockEntity be = world.getBlockEntity(pos);
            if (!(be instanceof SignBlockEntity sign)) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.edit.sign.none"), true);
                return null;
            }
            SignText text = sign.getFrontText();
            for (int i = 0; i < 4; i++) {
                String line = i < given.length ? given[i] : "";
                if (line.length() > MAX_SIGN_LINE) line = line.substring(0, MAX_SIGN_LINE);
                text = text.withMessage(i, Text.literal(line));
            }
            NbtCompound nbt = be.createNbtWithId(world.getRegistryManager());
            SignText.CODEC.encodeStart(world.getRegistryManager().getOps(NbtOps.INSTANCE), text)
                .result().ifPresent(el -> nbt.put("front_text", el));
            return write(player, pos, world.getBlockState(pos), nbt);
        });
    }

    private static CompletableFuture<?> write(ServerPlayerEntity player, BlockPos pos, BlockState state, NbtCompound nbt) {
        PlatformBlock block = new PlatformBlock(Registries.BLOCK.getId(state.getBlock()).toString(),
            FabricBlockStates.propertiesOf(state), nbt);
        AsyncEditSession session = SessionEditRunner.newSession(player);
        session.setBlock(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()), block);
        return session.commit();
    }
}
