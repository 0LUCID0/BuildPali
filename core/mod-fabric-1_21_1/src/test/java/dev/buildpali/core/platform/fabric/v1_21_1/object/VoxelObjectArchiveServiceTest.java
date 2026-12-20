package dev.buildpali.core.platform.fabric.v1_21_1.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.object.VoxelObjectArchive;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveHeader;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveSummary;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ObjectEntry;
import dev.buildpali.core.logic.object.VoxelObjectArchiveCodec;
import dev.buildpali.core.platform.fabric.v1_21_1.io.BlueprintThumbnail;
import dev.buildpali.core.platform.fabric.v1_21_1.io.BlueprintThumbnail.DecodedThumbnail;
import dev.buildpali.core.platform.fabric.v1_21_1.network.ObjectThumbRequestPayload;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;

/**
 * Pins that object archives save, list, load and delete under safe names only, and that their BPT1 thumbnails stay intact.
 */
class VoxelObjectArchiveServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void blueprintThumbnailEncodesAndDecodesBpt1Losslessly() throws IOException {
        int width = 8;
        int height = 6;
        int[] pixels = new int[width * height];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = 0xFF000000 | ((i * 17) & 0xFF) << 16 | ((i * 7) & 0xFF) << 8 | (i & 0xFF);
        }

        byte[] encoded = BlueprintThumbnail.encodeAbgrThumbnail(width, height, pixels);
        assertEquals("BPT1", new String(encoded, 0, 4, StandardCharsets.US_ASCII));

        DecodedThumbnail decoded = BlueprintThumbnail.decodeAbgrThumbnail(encoded);
        assertEquals(width, decoded.width());
        assertEquals(height, decoded.height());
        assertArrayEquals(pixels, decoded.abgrPixels());

        assertThrows(IOException.class, () -> BlueprintThumbnail.decodeAbgrThumbnail(new byte[]{1, 2, 3, 4}));
        byte[] badMagic = encoded.clone();
        badMagic[0] = 'X';
        assertThrows(IOException.class, () -> BlueprintThumbnail.decodeAbgrThumbnail(badMagic));
    }

    @Test
    void saveSummaryLoadListAndDeleteRoundTrip() throws IOException {
        VoxelObjectArchiveService service = new VoxelObjectArchiveService(tempDir);

        Block stone = SimpleBlock.of("minecraft:stone");
        Block oakLog = SimpleBlock.of("minecraft:oak_log", Map.of("axis", "y"));

        Map<BlockPos3i, ClipboardBlockEntry> blocksA = new LinkedHashMap<>();
        blocksA.put(BlockPos3i.of(0, 0, 0), new ClipboardBlockEntry(BlockPos3i.of(0, 0, 0), stone));
        blocksA.put(BlockPos3i.of(0, 1, 0), new ClipboardBlockEntry(BlockPos3i.of(0, 1, 0), stone));

        Map<BlockPos3i, ClipboardBlockEntry> blocksB = new LinkedHashMap<>();
        blocksB.put(BlockPos3i.of(0, 0, 0), new ClipboardBlockEntry(BlockPos3i.of(0, 0, 0), oakLog));

        VoxelObject wall = new VoxelObject(
            "obj-wall-01",
            "Wall Segment",
            HalfBlockPos.of(BlockPos3i.of(10, 64, 20)),
            blocksA,
            Transform3d.identity(),
            new VoxelObjectMetadata("Structure", true, false, 1700000000000L),
            VoxelObjectType.BUILDING,
            null, RotationMode.SHEAR, VoxelObject.CURRENT_BAKE_RULE
        );
        VoxelObject hiddenPillar = new VoxelObject(
            "obj-pillar-02",
            "Hidden Pillar",
            HalfBlockPos.of(BlockPos3i.of(14, 64, 20)),
            blocksB,
            Transform3d.identity(),
            new VoxelObjectMetadata("Prop", false, true, 1700000001000L),
            VoxelObjectType.DECORATION,
            null, RotationMode.SHEAR, VoxelObject.CURRENT_BAKE_RULE
        );

        VoxelObjectArchiveService.SaveResult saveResult =
            service.saveSessionObjects("tower_v1.bpobj", List.of(wall, hiddenPillar), false);

        assertEquals("tower_v1", saveResult.name());
        assertTrue(Files.isRegularFile(saveResult.path()));
        assertTrue(saveResult.byteSize() > 0);
        assertEquals(2, saveResult.objectCount());
        assertEquals(2, saveResult.uniqueAssetCount());
        assertFalse(saveResult.hasThumbnail());

        assertEquals(List.of("tower_v1"), service.listArchives());

        ArchiveSummary summary = service.readSummary("tower_v1");
        assertEquals(2, summary.objects().size());
        assertEquals(2, summary.assetCount());
        assertEquals("Wall Segment", summary.objects().get(0).name());
        assertEquals(2, summary.objects().get(0).blockCount());
        assertFalse(summary.objects().get(1).metadata().isVisible());

        String playerUuid = "test-archive-" + UUID.randomUUID();
        VoxelObjectSessionManager sessionManager = VoxelObjectSessionManager.getInstance();
        VoxelObjectArchive loaded = service.loadIntoSession("tower_v1", sessionManager, playerUuid);
        assertEquals(2, loaded.objects().size());

        List<VoxelObject> sessionList = sessionManager.getObjectList(playerUuid);
        assertEquals(2, sessionList.size());
        assertEquals("obj-wall-01", sessionList.get(0).id());
        assertEquals("obj-pillar-02", sessionList.get(1).id());
        assertFalse(sessionList.get(1).metadata().isVisible());

        assertTrue(service.deleteArchive("tower_v1"));
        assertFalse(service.deleteArchive("tower_v1"));
        assertTrue(service.listArchives().isEmpty());
        assertThrows(FileNotFoundException.class, () -> service.readSummary("tower_v1"));
    }

    @Test
    void archiveSummaryPreservesEmbeddedBpt1Thumbnail() throws IOException {
        VoxelObjectArchiveService service = new VoxelObjectArchiveService(tempDir);

        int[] thumbPixels = new int[4 * 4];
        for (int i = 0; i < thumbPixels.length; i++) {
            thumbPixels[i] = 0xFF112233 + i;
        }
        byte[] encodedThumb = BlueprintThumbnail.encodeAbgrThumbnail(4, 4, thumbPixels);

        Map<BlockPos3i, ClipboardBlockEntry> blocks = Map.of(
            BlockPos3i.of(0, 0, 0),
            new ClipboardBlockEntry(BlockPos3i.of(0, 0, 0), SimpleBlock.of("minecraft:bricks"))
        );
        VoxelObject obj = new VoxelObject(
            "obj-thumb",
            "Thumb Box",
            HalfBlockPos.of(BlockPos3i.of(0, 0, 0)),
            blocks,
            Transform3d.identity(),
            VoxelObjectMetadata.createDefault("Default"),
            VoxelObjectType.DECORATION,
            null, RotationMode.SHEAR, VoxelObject.CURRENT_BAKE_RULE
        );

        Path target = service.resolveArchivePath("thumb_test");
        VoxelObjectArchive archive = new VoxelObjectArchive(
            new ArchiveHeader(1, 3955, 1700000002000L, "thumb_test"),
            List.of(new ObjectEntry(obj, null, -1)),
            encodedThumb,
            1
        );
        VoxelObjectArchiveCodec.write(target, archive);

        ArchiveSummary summary = service.readSummary("thumb_test");
        assertNotNull(summary.thumbnail());
        DecodedThumbnail decoded = BlueprintThumbnail.decodeAbgrThumbnail(summary.thumbnail());
        assertEquals(4, decoded.width());
        assertEquals(4, decoded.height());
        assertArrayEquals(thumbPixels, decoded.abgrPixels());
    }

    @Test
    void rejectsPathTraversalAndInvalidArchiveNames() {
        VoxelObjectArchiveService service = new VoxelObjectArchiveService(tempDir);

        assertEquals("my-build_01", service.sanitizeName(" my-build_01.bpobj "));
        assertThrows(IllegalArgumentException.class, () -> service.sanitizeName(null));
        assertThrows(IllegalArgumentException.class, () -> service.sanitizeName("   "));
        assertThrows(IllegalArgumentException.class, () -> service.sanitizeName("."));
        assertThrows(IllegalArgumentException.class, () -> service.sanitizeName(".."));
        assertThrows(IllegalArgumentException.class, () -> service.sanitizeName("../escape"));
        assertThrows(IllegalArgumentException.class, () -> service.resolveArchivePath("dir/name"));
        assertThrows(IllegalArgumentException.class, () -> service.resolveArchivePath("dir\\name"));
        assertThrows(IllegalArgumentException.class, () -> service.deleteArchive("../other"));
    }

    @Test
    void acceptClientThumbnailUpgradesSavedArchiveOnlyWhenRequested() throws IOException {
        VoxelObjectArchiveService service = new VoxelObjectArchiveService(tempDir);

        Map<BlockPos3i, ClipboardBlockEntry> blocks = Map.of(
            BlockPos3i.of(0, 0, 0),
            new ClipboardBlockEntry(BlockPos3i.of(0, 0, 0), SimpleBlock.of("minecraft:stone_bricks"))
        );
        VoxelObject obj = new VoxelObject(
            "obj-hybrid",
            "Brick House",
            HalfBlockPos.of(BlockPos3i.of(0, 0, 0)),
            blocks,
            Transform3d.identity(),
            VoxelObjectMetadata.createDefault("Default"),
            VoxelObjectType.BUILDING,
            null, RotationMode.SHEAR, VoxelObject.CURRENT_BAKE_RULE
        );

        service.saveSessionObjects("hybrid_house", List.of(obj), false, "player-hybrid");
        assertNull(service.readSummary("hybrid_house").thumbnail());

        int size = 16;
        int[] texturedPixels = new int[size * size];
        for (int i = 0; i < texturedPixels.length; i++) {
            texturedPixels[i] = 0xFFAA5500 + (i & 0xFF);
        }
        byte[] uploadedBpt1 = BlueprintThumbnail.encodeAbgrThumbnail(size, size, texturedPixels);
        assertNotNull(uploadedBpt1);

        // Unsolicited upload without pending request is ignored
        assertFalse(service.acceptClientThumbnail("player-hybrid", "hybrid_house", uploadedBpt1));
        assertNull(service.readSummary("hybrid_house").thumbnail());

        // Pending request authorizes one upload, then consumes the token
        service.registerPendingClientThumbnail("player-hybrid", "hybrid_house");
        assertTrue(service.acceptClientThumbnail("player-hybrid", "hybrid_house", uploadedBpt1));
        assertFalse(service.acceptClientThumbnail("player-hybrid", "hybrid_house", uploadedBpt1));

        DecodedThumbnail decoded = BlueprintThumbnail.decodeAbgrThumbnail(service.readSummary("hybrid_house").thumbnail());
        assertEquals(size, decoded.width());
        assertEquals(size, decoded.height());
        assertArrayEquals(texturedPixels, decoded.abgrPixels());
        assertEquals("minecraft:stone_bricks",
            VoxelObjectArchiveCodec.read(service.resolveArchivePath("hybrid_house"))
                .objects().get(0).blocks().get(BlockPos3i.of(0, 0, 0)).block().getId());
    }

    @Test
    void objectThumbRequestPayloadPacksAndUnpacksRelativeBlocks() throws IOException {
        Map<BlockPos, Integer> blocks = new LinkedHashMap<>();
        blocks.put(new BlockPos(0, 0, 0), 1);
        blocks.put(new BlockPos(3, 5, 2), 42);
        blocks.put(new BlockPos(10, 12, 8), 1024);

        byte[] packed = ObjectThumbRequestPayload.packBlocks(blocks);
        assertNotNull(packed);
        assertEquals(blocks, ObjectThumbRequestPayload.unpackBlocks(packed));
    }
}
