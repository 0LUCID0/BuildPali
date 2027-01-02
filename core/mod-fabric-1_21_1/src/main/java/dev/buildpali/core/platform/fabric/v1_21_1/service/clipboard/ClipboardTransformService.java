package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.core.logic.clipboard.ClipboardHistory;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.api.region.Region;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Geometric transformations and shape operations on clipboards and world selections
 * (rotate, flip, scale, extrude, hollow, center).
 *
 * <p>Parts:
 * <ul>
 *   <li>the held copy: {@link #rotate}, {@link #flip}, {@link #scale} and {@link #transform}</li>
 *   <li>the selection in the world: {@link #transformSelectionInPlace} and {@link #extrude}</li>
 *   <li>what the copy is made of: {@link #applyHollow} and {@link #applyCenter}</li>
 * </ul>
 */
public final class ClipboardTransformService {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-clipboard");
    public static final int MAX_SCALED_BLOCKS = 2_000_000;

    private ClipboardTransformService() {}

    public static int rotate(ServerPlayerEntity player, int degrees) {
        return recorded(player, transform(player, degrees, null));
    }

    public static int rotate(ServerPlayerEntity player, int degrees, String axis) {
        return recorded(player, transform(player, degrees, null, ClipboardTransform.RotationAxis.parse(axis)));
    }

    public static int flip(ServerPlayerEntity player, String axis) {
        return recorded(player, transform(player, 0, axis == null ? "x" : axis));
    }

    public static int scale(ServerPlayerEntity player, double factor) {
        if (player == null) return ClipboardEngine.ERR_NO_SELECTION;
        Clipboard current = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        if (current == null || current.getBlockCount() == 0) return ClipboardEngine.ERR_NO_SELECTION;
        double f = Math.max(0.25, Math.min(4.0, factor));
        BlockPos3i min = current.getBounds().getMin(), max = current.getBounds().getMax();
        int w = max.getX() - min.getX() + 1, h = max.getY() - min.getY() + 1, l = max.getZ() - min.getZ() + 1;
        int nw = Math.max(1, (int) Math.round(w * f)), nh = Math.max(1, (int) Math.round(h * f)), nl = Math.max(1, (int) Math.round(l * f));
        if ((long) nw * nh * nl > MAX_SCALED_BLOCKS) return ClipboardEngine.ERR_NO_SELECTION;
        Map<BlockPos3i, Block> src = new HashMap<>();
        current.streamBlocks().forEach(e -> src.put(BlockPos3i.of(e.position().getX() - min.getX(),
            e.position().getY() - min.getY(), e.position().getZ() - min.getZ()), e.block()));
        Set<BlockPos3i> dataGiven = new HashSet<>();
        ClipboardImpl out = new ClipboardImpl(new ClipboardMetadataImpl());
        int n = 0;
        for (int y = 0; y < nh; y++) {
            for (int z = 0; z < nl; z++) {
                for (int x = 0; x < nw; x++) {
                    BlockPos3i from = BlockPos3i.of(Math.min(w - 1, (int) (x / f)), Math.min(h - 1, (int) (y / f)), Math.min(l - 1, (int) (z / f)));
                    Block b = src.get(from);
                    if (b == null) continue;
                    NbtCompound nbt = FabricBlockStates.blockEntityNbt(b);
                    if (nbt != null && !dataGiven.add(from)) {
                        b = new FabricBlockImpl(b.getId(), b.getProperties());
                    }
                    out.set(BlockPos3i.of(x, y, z), b, null);
                    n++;
                }
            }
        }
        out.setEntities(EntityCopies.scaled(EntityCopies.from(min, ClipboardEngine.entitiesOf(current)), f));
        var biomes = ClipboardBiomes.of(current);
        if (biomes != null) {
            out.setBiomes(p -> biomes.apply(BlockPos3i.of(min.getX() + Math.min(w - 1, (int) (p.getX() / f)),
                min.getY() + Math.min(h - 1, (int) (p.getY() / f)), min.getZ() + Math.min(l - 1, (int) (p.getZ() / f)))));
        }
        BlockPos3i stood = current.getCopyPoint();
        if (stood != null) {
            out.setCopyPoint(BlockPos3i.of((int) Math.floor((stood.getX() - min.getX()) * f),
                (int) Math.floor((stood.getY() - min.getY()) * f), (int) Math.floor((stood.getZ() - min.getZ()) * f)));
        }
        Clipboard updated = current.getOrigin() != null ? out.withOrigin(current.getOrigin()) : out;
        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), updated);
        return recorded(player, n);
    }

    public static int recorded(ServerPlayerEntity player, int result) {
        if (result >= 0 && player != null) {
            Clipboard cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (cb != null) ClipboardHistory.push(player.getUuidAsString(), cb);
        }
        return result;
    }

    public static int transform(ServerPlayerEntity player, int degrees, String flipAxis) {
        return transform(player, degrees, flipAxis, ClipboardTransform.RotationAxis.Y);
    }

    /** The clipboard rotated by {@code degrees} about {@code rotAxis}, or flipped across {@code flipAxis} (not null). */
    public static int transform(ServerPlayerEntity player, int degrees, String flipAxis, ClipboardTransform.RotationAxis rotAxis) {
        return transform(player, (double) degrees, flipAxis, rotAxis);
    }

    /**
     * {@link #transform(ServerPlayerEntity, int, String, ClipboardTransform.RotationAxis)} by any angle: whole quarter
     * turns exactly, any other angle by three shears ({@link ClipboardTransform#rotateFree}: each source cell moves to
     * exactly one cell, a block entity's contents with it, so none is doubled or lost).
     */
    public static int transform(ServerPlayerEntity player, double degrees, String flipAxis, ClipboardTransform.RotationAxis rotAxis) {
        if (player == null) return ClipboardEngine.ERR_NO_SELECTION;
        Clipboard current = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        if (current == null || current.getBlockCount() == 0) return ClipboardEngine.ERR_NO_SELECTION;

        try {
            var source = new ClipboardTransformAdapters.ApiClipboardData(current);
            ClipboardTransform.ClipboardData result;
            ClipboardTransform.FlipAxis axis = flipAxis != null ? parseFlipAxis(flipAxis) : null;
            boolean free = axis == null && !ClipboardTransform.isQuarterTurn(degrees);
            ClipboardTransform.Rotation rotation = ClipboardTransform.Rotation.fromDegrees((int) Math.rint(degrees));
            if (axis != null) {
                result = ClipboardTransform.flip(source, axis, MinecraftStateTransformer.INSTANCE);
            } else if (free) {
                result = ClipboardTransform.rotateFree(source, rotAxis, degrees, MinecraftStateTransformer.INSTANCE);
            } else {
                result = ClipboardTransform.rotate(source, rotAxis, rotation, MinecraftStateTransformer.INSTANCE);
            }

            BlockPos3i min = current.getBounds().getMin();
            int w = source.getWidth(), h = source.getHeight(), l = source.getLength();
            Map<BlockPos3i, NbtCompound> dataAt = new HashMap<>();
            Map<BlockPos3i, NbtCompound> dataFrom = new HashMap<>();   // free turns: by source cell, looked up per turned cell
            current.streamBlocks().forEach(e -> {
                NbtCompound nbt = FabricBlockStates.blockEntityNbt(e.block());
                if (nbt == null) return;
                int x = e.position().getX() - min.getX();
                int y = e.position().getY() - min.getY();
                int z = e.position().getZ() - min.getZ();
                if (free) {
                    dataFrom.put(BlockPos3i.of(x, y, z), nbt);
                    return;
                }
                int[] d = axis != null
                    ? ClipboardTransform.flippedPosition(x, y, z, w, h, l, axis)
                    : ClipboardTransform.rotatedPosition(x, y, z, w, h, l, rotAxis, rotation);
                dataAt.put(BlockPos3i.of(d[0], d[1], d[2]), nbt);
            });

            ClipboardImpl out = new ClipboardImpl(new ClipboardMetadataImpl());
            for (int y = 0; y < result.getHeight(); y++) {
                for (int z = 0; z < result.getLength(); z++) {
                    for (int x = 0; x < result.getWidth(); x++) {
                        String state = result.getBlock(x, y, z);
                        if (state == null) continue;
                        ClipboardTransformAdapters.ParsedState parsed =
                            ClipboardTransformAdapters.parseBlockState(state);
                        BlockPos3i pos = BlockPos3i.of(x, y, z);
                        NbtCompound nbt = dataAt.get(pos);
                        if (free && !dataFrom.isEmpty()) {
                            int[] src = ClipboardTransform.freeSource(x, y, z, new int[]{w, h, l},
                                new int[]{result.getWidth(), result.getHeight(), result.getLength()}, rotAxis, degrees);
                            if (src != null) nbt = dataFrom.get(BlockPos3i.of(src[0], src[1], src[2]));
                        }
                        Block b = nbt != null
                            ? new PlatformBlock(parsed.id, parsed.properties, nbt)
                            : new FabricBlockImpl(parsed.id, parsed.properties);
                        out.set(pos, b, null);
                    }
                }
            }
            Clipboard updated = finishTransform(player, current, out, min, w, h, l,
                new int[]{result.getWidth(), result.getHeight(), result.getLength()}, axis, rotAxis, degrees, free);
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), updated);
            return updated.getBlockCount();
        } catch (Exception e) {
            LOGGER.warn("clipboard transform failed", e);
            return ClipboardEngine.ERR_NO_SELECTION;
        }
    }

    /** A stamp visits only copied cells. Turning a sparse mask must not turn its holes into air writes. */
    static Clipboard transformed(ServerPlayerEntity player, Clipboard current, ClipboardTransform.Rotation rotation,
                                 ClipboardTransform.FlipAxis flip) {
        BlockPos3i min = current.getBounds().getMin(), max = current.getBounds().getMax();
        int w = max.getX() - min.getX() + 1, h = max.getY() - min.getY() + 1, l = max.getZ() - min.getZ() + 1;
        var axis = ClipboardTransform.RotationAxis.Y;
        int[] size = ClipboardTransform.rotatedSize(w, h, l, axis, rotation);
        ClipboardImpl out = new ClipboardImpl(new ClipboardMetadataImpl());
        current.streamBlocks().forEach(e -> {
            var p = e.position();
            int x = p.getX() - min.getX(), y = p.getY() - min.getY(), z = p.getZ() - min.getZ();
            int[] dest = flip == null ? ClipboardTransform.rotatedPosition(x, y, z, w, h, l, axis, rotation)
                : ClipboardTransform.flippedPosition(x, y, z, w, h, l, flip);
            String state = ClipboardTransformAdapters.toBlockState(e.block());
            String next = flip == null ? MinecraftStateTransformer.INSTANCE.rotate(state, rotation)
                : MinecraftStateTransformer.INSTANCE.flip(state, flip);
            out.set(BlockPos3i.of(dest[0], dest[1], dest[2]), ClipboardTransformAdapters.withState(e.block(), next), e.entityData());
        });
        return finishTransform(player, current, out, min, w, h, l, size, flip, axis, rotation.getDegrees(), false);
    }

    private static Clipboard finishTransform(ServerPlayerEntity player, Clipboard current, ClipboardImpl out, BlockPos3i min,
                                             int w, int h, int l, int[] dimensions, ClipboardTransform.FlipAxis axis,
                                             ClipboardTransform.RotationAxis rotAxis, double degrees, boolean free) {
        var rotation = ClipboardTransform.Rotation.fromDegrees((int) Math.rint(degrees));
        List<ClipboardEntity> entities = EntityCopies.from(min, ClipboardEngine.entitiesOf(current));
        ServerWorld world = player.getServerWorld();
        out.setEntities(axis != null
            ? EntityCopies.flipped(world, entities, new int[]{w, h, l}, axis)
            : EntityCopies.turned(world, entities, new int[]{w, h, l},
                dimensions, rotAxis, degrees));
        var biomes = ClipboardBiomes.of(current);
        if (biomes != null) {
            var back = ClipboardTransform.Rotation.fromDegrees(360 - rotation.getDegrees());
            int[] size = {w, h, l}, turned = dimensions;
            out.setBiomes(p -> {
                int x = p.getX(), y = p.getY(), z = p.getZ();
                int[] src = axis != null ? ClipboardTransform.flippedPosition(x, y, z, w, h, l, axis)
                    : free ? ClipboardTransform.freeSource(x, y, z, size, turned, rotAxis, degrees)
                    : ClipboardTransform.rotatedPosition(x, y, z, turned[0], turned[1], turned[2], rotAxis, back);
                return src == null ? null : biomes.apply(BlockPos3i.of(min.getX() + src[0], min.getY() + src[1], min.getZ() + src[2]));
            });
        }
        out.setCopyPoint(turnedPoint(current.getCopyPoint(), min, new int[]{w, h, l},
            dimensions, axis, rotAxis, degrees));
        return current.getOrigin() != null ? out.withOrigin(current.getOrigin()) : out;
    }

    public static int rotateSelectionInPlace(ServerPlayerEntity player, int degrees) {
        return transformSelectionInPlace(player, degrees, null, ClipboardTransform.RotationAxis.Y);
    }

    /** The selection turned in place by {@code degrees} (any angle) about {@code axis}, about its own centre. */
    public static int rotateSelectionInPlace(ServerPlayerEntity player, double degrees, ClipboardTransform.RotationAxis axis) {
        return transformSelectionInPlace(player, degrees, null, axis, null);
    }

    /** Turned in place over {@code boxOverride} when non-null (without moving the player's selection). */
    public static int rotateSelectionInPlace(ServerPlayerEntity player, double degrees, ClipboardTransform.RotationAxis axis,
                                             BlockPos3i[] boxOverride) {
        return transformSelectionInPlace(player, degrees, null, axis, boxOverride);
    }

    public static int flipSelectionInPlace(ServerPlayerEntity player, String axis) {
        return transformSelectionInPlace(player, 0, axis == null ? "x" : axis, ClipboardTransform.RotationAxis.Y, null);
    }

    /** Mirrored in place over {@code boxOverride} when non-null (without moving the player's selection). */
    public static int flipSelectionInPlace(ServerPlayerEntity player, String axis, BlockPos3i[] boxOverride) {
        return transformSelectionInPlace(player, 0, axis == null ? "x" : axis, ClipboardTransform.RotationAxis.Y, boxOverride);
    }

    public static int transformSelectionInPlace(ServerPlayerEntity player, int degrees, String flipAxis) {
        return transformSelectionInPlace(player, degrees, flipAxis, ClipboardTransform.RotationAxis.Y, null);
    }

    public static int transformSelectionInPlace(ServerPlayerEntity player, double degrees, String flipAxis,
                                                ClipboardTransform.RotationAxis rotAxis) {
        return transformSelectionInPlace(player, degrees, flipAxis, rotAxis, null);
    }

    /** Where the cell {@code p} goes as the box at {@code min} is flipped across {@code flip}, or without one turned; null stays null. */
    private static BlockPos3i turnedPoint(BlockPos3i p, BlockPos3i min, int[] size, int[] turnedSize,
                                          ClipboardTransform.FlipAxis flip, ClipboardTransform.RotationAxis axis, double degrees) {
        if (p == null) return null;
        int x = p.getX() - min.getX(), y = p.getY() - min.getY(), z = p.getZ() - min.getZ();
        if (flip != null) {
            int[] f = ClipboardTransform.flippedPosition(x, y, z, size[0], size[1], size[2], flip);
            return BlockPos3i.of(f[0], f[1], f[2]);
        }
        double[] middle = ClipboardTransform.turnedPoint(new double[]{x + 0.5, y + 0.5, z + 0.5}, size, turnedSize, axis, degrees);
        return BlockPos3i.of((int) Math.floor(middle[0]), (int) Math.floor(middle[1]), (int) Math.floor(middle[2]));
    }

    /**
     * The selection (or {@code boxOverride} when non-null) rotated (about {@code rotAxis}) or flipped in the world,
     * about its own centre: the new box is the turned size, centred where the old one was (floor).
     * When using the player's selection, the selection follows it; when overridden via {@code box=}, it stays put.
     */
    public static int transformSelectionInPlace(ServerPlayerEntity player, double degrees, String flipAxis,
                                                ClipboardTransform.RotationAxis rotAxis, BlockPos3i[] boxOverride) {
        if (player == null) return ClipboardEngine.ERR_NO_SELECTION;
        String id = player.getUuidAsString();
        boolean hasBox = boxOverride != null && boxOverride.length == 2;
        BlockPos3i min, max;
        Region shape = null;
        if (hasBox) {
            BlockPos3i[] norm = ClipboardEngine.normalizeBox(boxOverride);
            min = norm[0];
            max = norm[1];
        } else {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
            if (sel == null || !sel.isComplete()) return ClipboardEngine.ERR_NO_SELECTION;
            min = sel.getMin();
            max = sel.getMax();
            shape = sel.getActiveRegion();
        }
        if (ClipboardEngine.volumeOf(min, max) > ClipboardEngine.maxVolume()) return ClipboardEngine.ERR_TOO_LARGE;

        // the turned box's size (from the selection's, not from its farthest block: a selection with air at its edges
        // came out a different box than the gizmo's preview showed)
        int srcW = max.getX() - min.getX() + 1, srcH = max.getY() - min.getY() + 1, srcL = max.getZ() - min.getZ() + 1;
        int[] size = flipAxis != null ? new int[]{srcW, srcH, srcL}
            : ClipboardTransform.freeRotatedSize(srcW, srcH, srcL, rotAxis, degrees);
        int[] ext = {size[0] - 1, size[1] - 1, size[2] - 1};
        BlockPos3i newMin = BlockPos3i.of(
                min.getX() + Math.floorDiv(srcW - size[0], 2),
                min.getY() + Math.floorDiv(srcH - size[1], 2),
                min.getZ() + Math.floorDiv(srcL - size[2], 2));

        // Read inside the player's job, after the edits issued before this one have written: read at issue, a turn
        // right after a set took the blocks from before the set and wrote air over them.
        final BlockPos3i readMin = min, readMax = max;
        final Region readShape = shape;
        int count = SessionEditRunner.applyReading(player, session -> {
            Clipboard captured = ClipboardEngine.captureRegion(player, readMin, readMax, readShape);
            if (captured == null || captured.getBlockCount() == 0) return 0;
            String opDesc = flipAxis != null ? "Flip in place" : "Rotate in place";
            List<ClipboardEntity> taken = EntityCopies.take(player, readMin, readMax, readShape, opDesc,
                dev.buildpali.core.logic.clipboard.EntityFilter.ALL);
            if (!taken.isEmpty() && captured instanceof ClipboardImpl ci) {
                ci.setEntities(taken);
            }
            Clipboard previous = BuildPaliCoreFabricMod.getPlayerClipboard(id);
            Clipboard transformed;
            try {
                BuildPaliCoreFabricMod.setPlayerClipboard(id, captured);
                int t = transform(player, degrees, flipAxis, rotAxis);
                if (t < 0) {
                    if (!taken.isEmpty()) EntityCopies.place(player, taken, List.of(readMin), opDesc);
                    return t;
                }
                transformed = BuildPaliCoreFabricMod.getPlayerClipboard(id);
            } finally {
                BuildPaliCoreFabricMod.setPlayerClipboard(id, previous);
            }
            if (transformed == null) {
                if (!taken.isEmpty()) EntityCopies.place(player, taken, List.of(readMin), opDesc);
                return ClipboardEngine.ERR_NO_SELECTION;
            }
            Map<BlockPos3i, Block> finalState = new LinkedHashMap<>();
            Block air = new FabricBlockImpl("minecraft:air");
            for (int x = readMin.getX(); x <= readMax.getX(); x++)
                for (int y = readMin.getY(); y <= readMax.getY(); y++)
                    for (int z = readMin.getZ(); z <= readMax.getZ(); z++)
                        finalState.put(BlockPos3i.of(x, y, z), air);
            transformed.streamBlocks().forEach(e -> {
                BlockPos3i rel = e.position();
                // the turned blocks only: the selection's air, turned, came out past the old box (a tall box laid
                // down) and cleared what stood there
                if (rel == null || e.block() == null || ClipboardEngine.isAir(e.block())) return;
                finalState.put(BlockPos3i.of(newMin.getX() + rel.getX(),
                                             newMin.getY() + rel.getY(),
                                             newMin.getZ() + rel.getZ()), e.block());
            });
            finalState.forEach(session::setBlock);
            List<ClipboardEntity> movedEntities = ClipboardEngine.entitiesOf(transformed);
            if (!movedEntities.isEmpty()) {
                EntityCopies.place(player, movedEntities, List.of(newMin), opDesc);
            }
            return finalState.size();
        });

        if (!hasBox) {
            BuildPaliCoreFabricMod.setPlayerPos1(id, newMin);
            BuildPaliCoreFabricMod.setPlayerPos2(id, BlockPos3i.of(
                    newMin.getX() + ext[0], newMin.getY() + ext[1], newMin.getZ() + ext[2]));
        }
        return count;
    }

    public static int extrude(ServerPlayerEntity player, String direction, int amount) {
        return extrude(player, direction, amount, null);
    }

    public static int extrude(ServerPlayerEntity player, String direction, int amount, BlockPos3i[] boxOverride) {
        if (player == null || amount == 0) return ClipboardEngine.ERR_NO_SELECTION;
        String id = player.getUuidAsString();
        boolean hasBox = boxOverride != null && boxOverride.length == 2;
        BlockPos3i min, max;
        if (hasBox) {
            BlockPos3i[] norm = ClipboardEngine.normalizeBox(boxOverride);
            min = norm[0];
            max = norm[1];
        } else {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
            if (sel == null || !sel.isComplete()) return ClipboardEngine.ERR_NO_SELECTION;
            min = sel.getMin();
            max = sel.getMax();
        }
        int[] d = directionVector(direction);
        if (d == null) return ClipboardEngine.ERR_NO_SELECTION;
        int axis = d[0] != 0 ? 0 : d[1] != 0 ? 1 : 2;
        int sign = d[0] + d[1] + d[2];
        int[] lo = {min.getX(), min.getY(), min.getZ()};
        int[] hi = {max.getX(), max.getY(), max.getZ()};
        int faceCoord = sign > 0 ? hi[axis] : lo[axis];
        int span = hi[axis] - lo[axis] + 1;

        ServerWorld world = (ServerWorld) player.getWorld();
        // the new box, from the old one alone (the selection follows it as the command is issued)
        int[] newLo = lo.clone(), newHi = hi.clone();
        if (amount > 0) {
            if (sign > 0) newHi[axis] += amount; else newLo[axis] -= amount;
        } else if (Math.min(-amount, span) < span) {
            int layers = -amount;
            if (sign > 0) newHi[axis] -= layers; else newLo[axis] += layers;
        }
        // the face is read as the player's next job, after the edits issued before this one have written
        int count = SessionEditRunner.applyReading(player, session -> {
            WorldAccess access = new FabricWorldAccess(world);
            Map<BlockPos3i, Block> finalState = new LinkedHashMap<>();
            if (amount > 0) {
                for (int a = lo[(axis + 1) % 3]; a <= hi[(axis + 1) % 3]; a++) {
                    for (int b = lo[(axis + 2) % 3]; b <= hi[(axis + 2) % 3]; b++) {
                        int[] c = new int[3];
                        c[axis] = faceCoord; c[(axis + 1) % 3] = a; c[(axis + 2) % 3] = b;
                        Block block = access.getBlock(BlockPos3i.of(c[0], c[1], c[2]));
                        if (block == null || ClipboardEngine.isAir(block)) continue;
                        for (int i = 1; i <= amount; i++) {
                            finalState.put(BlockPos3i.of(c[0] + d[0] * i, c[1] + d[1] * i, c[2] + d[2] * i), block);
                        }
                    }
                }
            } else {
                int layers = Math.min(-amount, span);
                Block air = new FabricBlockImpl("minecraft:air");
                for (int i = 0; i < layers; i++) {
                    int layer = faceCoord - sign * i;
                    for (int a = lo[(axis + 1) % 3]; a <= hi[(axis + 1) % 3]; a++) {
                        for (int b = lo[(axis + 2) % 3]; b <= hi[(axis + 2) % 3]; b++) {
                            int[] c = new int[3];
                            c[axis] = layer; c[(axis + 1) % 3] = a; c[(axis + 2) % 3] = b;
                            finalState.put(BlockPos3i.of(c[0], c[1], c[2]), air);
                        }
                    }
                }
            }
            finalState.forEach(session::setBlock);
            return finalState.size();
        });
        if (!hasBox) {
            BuildPaliCoreFabricMod.setPlayerPos1(id, BlockPos3i.of(newLo[0], newLo[1], newLo[2]));
            BuildPaliCoreFabricMod.setPlayerPos2(id, BlockPos3i.of(newHi[0], newHi[1], newHi[2]));
        }
        return count;
    }

    /** The unit step of a direction word ({@link dev.buildpali.core.logic.type.Direction#block}); null when it is not one of the six. */
    public static int[] directionVector(String dir) {
        dev.buildpali.core.logic.type.Direction d = dev.buildpali.core.logic.type.Direction.block(dir);
        return d == null ? null : d.times(1);
    }

    public static int applyHollow(ServerPlayerEntity player, int thickness) {
        Clipboard cb = held(player);
        if (cb == null) return ClipboardEngine.ERR_NO_SELECTION;
        int t = Math.max(1, thickness);

        int[] ext = extents(cb);
        int w = ext[0] + 1, h = ext[1] + 1, l = ext[2] + 1;
        int pw = w + 2, ph = h + 2, pl = l + 2;
        boolean[] solid = new boolean[pw * ph * pl];
        Map<BlockPos3i, Block> blocks = new HashMap<>();
        cb.streamBlocks().forEach(e -> {
            BlockPos3i p = e.position();
            if (p == null || e.block() == null) return;
            blocks.put(p, e.block());
            if (!ClipboardEngine.isAir(e.block())) solid[idx(p.getX() + 1, p.getY() + 1, p.getZ() + 1, pw, ph)] = true;
        });

        int[] depth = new int[pw * ph * pl];
        Arrays.fill(depth, -1);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        depth[idx(0, 0, 0, pw, ph)] = 0;
        q.add(new int[]{0, 0, 0});
        int[][] dirs = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        List<int[]> outside = new ArrayList<>();
        while (!q.isEmpty()) {
            int[] c = q.poll();
            outside.add(c);
            for (int[] d : dirs) {
                int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2];
                if (x < 0 || y < 0 || z < 0 || x >= pw || y >= ph || z >= pl) continue;
                int i = idx(x, y, z, pw, ph);
                if (depth[i] != -1 || solid[i]) continue;
                depth[i] = 0;
                q.add(new int[]{x, y, z});
            }
        }

        q.addAll(outside);
        while (!q.isEmpty()) {
            int[] c = q.poll();
            int dc = depth[idx(c[0], c[1], c[2], pw, ph)];
            if (dc >= t) continue;
            for (int[] d : dirs) {
                int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2];
                if (x < 0 || y < 0 || z < 0 || x >= pw || y >= ph || z >= pl) continue;
                int i = idx(x, y, z, pw, ph);
                if (depth[i] != -1 || !solid[i]) continue;
                depth[i] = dc + 1;
                q.add(new int[]{x, y, z});
            }
        }

        ClipboardImpl out = new ClipboardImpl(new ClipboardMetadataImpl());
        Block air = new FabricBlockImpl("minecraft:air");
        int cleared = 0;
        for (Map.Entry<BlockPos3i, Block> e : blocks.entrySet()) {
            BlockPos3i p = e.getKey();
            int i = idx(p.getX() + 1, p.getY() + 1, p.getZ() + 1, pw, ph);
            if (solid[i] && depth[i] == -1) {
                out.set(p, air, null);
                cleared++;
            } else {
                out.set(p, e.getValue(), null);
            }
        }
        out.carryOver(cb);
        replaceHeld(player, out);
        return cleared;
    }

    public static int applyCenter(ServerPlayerEntity player, String patternExpr) {
        Clipboard cb = held(player);
        if (cb == null) return ClipboardEngine.ERR_NO_SELECTION;
        Pattern pattern;
        try {
            pattern = PatternParser.parsePerCell(patternExpr, ShapeBlockResolver::resolveBlock);
        } catch (Exception e) {
            return ClipboardEngine.ERR_NO_SELECTION;
        }

        int[] ext = extents(cb);
        int[] xs = centres(ext[0] + 1), ys = centres(ext[1] + 1), zs = centres(ext[2] + 1);
        Set<BlockPos3i> centre = new HashSet<>();
        for (int x : xs) for (int y : ys) for (int z : zs) centre.add(BlockPos3i.of(x, y, z));

        ClipboardImpl out = new ClipboardImpl(new ClipboardMetadataImpl());
        Set<BlockPos3i> written = new HashSet<>();
        int set = 0;
        for (Iterator<ClipboardBlockEntry> it = cb.streamBlocks().iterator(); it.hasNext(); ) {
            ClipboardBlockEntry e = it.next();
            BlockPos3i p = e.position();
            if (p == null) continue;
            written.add(p);
            if (centre.contains(p)) {
                Block chosen = pattern.apply(null, p, e.block());
                out.set(p, chosen != null ? chosen : e.block(), null);
                set++;
            } else if (e.block() != null) {
                out.set(p, e.block(), null);
            }
        }
        for (BlockPos3i p : centre) {
            if (written.contains(p)) continue;
            Block chosen = pattern.apply(null, p, null);
            if (chosen != null) { out.set(p, chosen, null); set++; }
        }
        out.carryOver(cb);
        replaceHeld(player, out);
        return set;
    }

    private static int[] centres(int n) {
        return (n % 2 == 1) ? new int[]{n / 2} : new int[]{n / 2 - 1, n / 2};
    }

    public static Clipboard held(ServerPlayerEntity player) {
        if (player == null) return null;
        Clipboard cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        return (cb == null || cb.getBlockCount() == 0) ? null : cb;
    }

    public static void replaceHeld(ServerPlayerEntity player, Clipboard next) {
        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), next);
        ClipboardHistory.push(player.getUuidAsString(), next);
    }

    public static int[] extents(Clipboard cb) {
        int[] ext = {0, 0, 0};
        cb.streamBlocks().forEach(e -> {
            BlockPos3i p = e.position();
            if (p == null) return;
            ext[0] = Math.max(ext[0], p.getX());
            ext[1] = Math.max(ext[1], p.getY());
            ext[2] = Math.max(ext[2], p.getZ());
        });
        return ext;
    }

    private static int idx(int x, int y, int z, int w, int h) {
        return x + w * (y + h * z);
    }

    /** An axis word of {@link dev.buildpali.core.logic.type.Axis#SET} ({@code north} = {@code z}); {@code x} for anything else. */
    private static ClipboardTransform.FlipAxis parseFlipAxis(String axis) {
        String word = axis.toLowerCase(Locale.ROOT);
        if (!dev.buildpali.core.logic.type.Axis.SET.accepts(word)) return ClipboardTransform.FlipAxis.X;
        switch (dev.buildpali.core.logic.type.Axis.SET.parse(word)) {
            case Y: return ClipboardTransform.FlipAxis.Y;
            case Z: return ClipboardTransform.FlipAxis.Z;
            default: return ClipboardTransform.FlipAxis.X;
        }
    }
}
