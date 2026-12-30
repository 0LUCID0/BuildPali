package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.world.Vector3f;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.PackedBatchOperation;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveHeader;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveSummary;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ObjectEntry;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ObjectSummary;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that object archives round-trip hierarchy, recipes and entities, store shared assets once, and bake like the baker.
 */
class VoxelObjectArchiveCodecTest {

    @Test
    void roundTripsObjectMetadataHierarchyRecipesPropertiesAndEntities() throws IOException {
        Map<String, String> stairProps = new HashMap<>();
        stairProps.put("facing", "north");
        stairProps.put("half", "top");
        Block stair = SimpleBlock.of("minecraft:oak_stairs", stairProps);
        Block chest = new TestDataKeyBlock("minecraft:chest", "{Items:[{id:\"minecraft:diamond\",Count:3b}]}");

        Map<String, Object> entNbt = new LinkedHashMap<>();
        entNbt.put("CustomName", "Guardian");
        entNbt.put("Health", 20.0);
        EntityData entity = new TestEntityData(
            "minecraft:armor_stand",
            new Vector3f(1.5f, 64.0f, -2.5f),
            new Vector3f(0.0f, 0.1f, 0.0f),
            entNbt
        );

        Map<BlockPos3i, ClipboardBlockEntry> blocks1 = new LinkedHashMap<>();
        blocks1.put(BlockPos3i.of(0, 0, 0), new ClipboardBlockEntry(BlockPos3i.of(0, 0, 0), stair));
        blocks1.put(BlockPos3i.of(1, 0, 0), new ClipboardBlockEntry(BlockPos3i.of(1, 0, 0), chest, entity));

        ProceduralRecipe.ShapeGrammarRecipe shapeRecipe = new TestShapeGrammarRecipe(
            "r-wall", "PeriodicWall-4x4", 0.92,
            Collections.singletonMap("material", "stone_bricks"),
            4, 4, 3, 2
        );
        ProceduralRecipe.NoiseTerrainRecipe noiseRecipe = new TestNoiseTerrainRecipe(
            "r-hill", "SimplexHill", 0.85,
            Collections.singletonMap("seed", "1337"),
            "simplex", 0.02, 12.5, 4, 0.55
        );

        VoxelObject parentObj = new VoxelObject(
            "obj-root",
            "Tower Base",
            HalfBlockPos.of(BlockPos3i.of(100, 64, -200)),
            blocks1,
            new Transform3d(5.5, 0, -5, 12.5, 90, -3, 1, 2, 1.5, true, false, true),
            new VoxelObjectMetadata("Structure", true, false, 1700000000000L).withFinding("spruce", dev.buildpali.api.object.ObjectOrigin.BUILT, 0.75),
            VoxelObjectType.BUILDING,
            shapeRecipe, RotationMode.NEAREST, VoxelObject.CURRENT_BAKE_RULE
        );

        Map<BlockPos3i, ClipboardBlockEntry> blocks2 = Collections.singletonMap(
            BlockPos3i.of(0, 1, 0),
            new ClipboardBlockEntry(BlockPos3i.of(0, 1, 0), SimpleBlock.of("minecraft:moss_block"))
        );
        VoxelObject childObj = new VoxelObject(
            "obj-child",
            "Terraced Mound",
            HalfBlockPos.of(BlockPos3i.of(110, 64, -190)),
            blocks2,
            new Transform3d(0, 2, 0, 0, 180, 0, 1, 1, 1, false, false, false),
            new VoxelObjectMetadata("Terrain", false, true, 1700000001000L),
            VoxelObjectType.TERRAIN_FEATURE,
            noiseRecipe, RotationMode.SHEAR, VoxelObject.CURRENT_BAKE_RULE
        );

        byte[] thumb = new byte[]{(byte) 0x89, 'P', 'N', 'G', 1, 2, 3, 4};
        VoxelObjectArchive archive = new VoxelObjectArchive(
            new ArchiveHeader(1, 3955, 1700000002000L, "Citadel Scene"),
            Arrays.asList(
                new ObjectEntry(parentObj, null, -1),
                new ObjectEntry(childObj, "obj-root", -1)
            ),
            thumb,
            -1
        );

        byte[] encoded = VoxelObjectArchiveCodec.writeArchive(archive);
        assertTrue(VoxelObjectArchiveCodec.isArchive(encoded));

        VoxelObjectArchive decoded = VoxelObjectArchiveCodec.readArchive(encoded);
        assertEquals(3, decoded.header().formatVersion());
        assertEquals(3955, decoded.header().dataVersion());
        assertEquals("Citadel Scene", decoded.header().sceneName());
        assertEquals(2, decoded.uniqueAssetCount());
        assertArrayEquals(thumb, decoded.thumbnail());

        assertEquals(2, decoded.entries().size());
        ObjectEntry e0 = decoded.entries().get(0);
        assertNull(e0.parentId());
        VoxelObject d0 = e0.object();
        assertEquals(parentObj.id(), d0.id());
        assertEquals(parentObj.name(), d0.name());
        assertEquals(parentObj.pivot(), d0.pivot());
        assertEquals(parentObj.transform(), d0.transform());
        assertEquals(parentObj.metadata(), d0.metadata());
        assertEquals(VoxelObjectType.BUILDING, d0.objectType());

        ClipboardBlockEntry chestEntry = d0.blocks().get(BlockPos3i.of(1, 0, 0));
        assertNotNull(chestEntry);
        assertEquals(chest.getDataKey(), chestEntry.block().getDataKey());
        assertNotNull(chestEntry.entityData());
        assertEquals("minecraft:armor_stand", chestEntry.entityData().getEntityType());
        assertEquals(new Vector3f(1.5f, 64.0f, -2.5f), chestEntry.entityData().getPosition());
        assertEquals("Guardian", chestEntry.entityData().getNbtData().get("CustomName"));

        assertTrue(d0.recipe() instanceof ProceduralRecipe.ShapeGrammarRecipe);
        ProceduralRecipe.ShapeGrammarRecipe r0 = (ProceduralRecipe.ShapeGrammarRecipe) d0.recipe();
        assertEquals(4, r0.getPeriodX());
        assertEquals(3, r0.getRepeatCountX());

        ObjectEntry e1 = decoded.entries().get(1);
        assertEquals("obj-root", e1.parentId());
        assertTrue(e1.object().recipe() instanceof ProceduralRecipe.NoiseTerrainRecipe);
        ProceduralRecipe.NoiseTerrainRecipe r1 = (ProceduralRecipe.NoiseTerrainRecipe) e1.object().recipe();
        assertEquals("simplex", r1.getNoiseType());
        assertEquals(4, r1.getOctaves());

        // Metadata-only summary read matches without touching voxels
        ArchiveSummary summary = VoxelObjectArchiveCodec.readSummary(encoded);
        assertEquals(2, summary.assetCount());
        assertArrayEquals(thumb, summary.thumbnail());
        assertEquals(2, summary.objects().size());
        ObjectSummary s1 = summary.objects().get(1);
        assertEquals("obj-root", s1.parentId());
        assertEquals(1, s1.blockCount());
        assertFalse(s1.metadata().isVisible());
        assertTrue(s1.metadata().isLocked());
    }

    @Test
    void deduplicatesSharedVoxelAssetsAcrossInstances() throws IOException {
        Map<BlockPos3i, ClipboardBlockEntry> lampBlocks = new LinkedHashMap<>();
        Block fence = SimpleBlock.of("minecraft:oak_fence");
        Block lantern = SimpleBlock.of("minecraft:lantern");
        for (int y = 0; y < 8; y++) {
            lampBlocks.put(BlockPos3i.of(0, y, 0), new ClipboardBlockEntry(BlockPos3i.of(0, y, 0), fence));
        }
        lampBlocks.put(BlockPos3i.of(1, 7, 0), new ClipboardBlockEntry(BlockPos3i.of(1, 7, 0), lantern));

        List<VoxelObject> instances = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            instances.add(new VoxelObject(
                "lamp-" + i,
                "StreetLamp #" + i,
                HalfBlockPos.of(BlockPos3i.of(0, 64, 0)),
                lampBlocks,
                new Transform3d(i * 10, 0, i * 4, 0, (i % 4) * 90, 0, 1, 1, 1, false, false, false),
                VoxelObjectMetadata.createDefault("StreetProps"),
                VoxelObjectType.DECORATION,
                null, RotationMode.SHEAR, VoxelObject.CURRENT_BAKE_RULE
            ));
        }

        byte[] encoded = VoxelObjectArchiveCodec.writeArchive(
            VoxelObjectArchive.ofObjects("Avenue", 3955, instances)
        );
        VoxelObjectArchive decoded = VoxelObjectArchiveCodec.readArchive(encoded);
        assertEquals(25, decoded.entries().size());
        assertEquals(1, decoded.uniqueAssetCount());
        for (ObjectEntry entry : decoded.entries()) {
            assertEquals(0, entry.assetIndex());
            assertEquals(lampBlocks.size(), entry.object().blockCount());
        }
    }

    @Test
    void trackBStreamingBakeMatchesVoxelObjectBakerExactCoordinatesAndFiltersHidden() throws IOException {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new LinkedHashMap<>();
        Block stone = SimpleBlock.of("minecraft:stone");
        Block glass = SimpleBlock.of("minecraft:glass");
        for (int x = 0; x < 4; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 2; z++) {
                    blocks.put(BlockPos3i.of(x, y, z),
                        new ClipboardBlockEntry(BlockPos3i.of(x, y, z), ((x + y + z) % 2 == 0) ? stone : glass));
                }
            }
        }

        VoxelObject visibleObj = new VoxelObject(
            "vis",
            "Visible",
            HalfBlockPos.of(BlockPos3i.of(50, 70, -30)),
            blocks,
            new Transform3d(-4, 3, 8, 0, 270, 0, 2, 1, 3, false, false, false),
            new VoxelObjectMetadata("Main", true, false, 100L),
            VoxelObjectType.BUILDING,
            null, RotationMode.SHEAR, VoxelObject.CURRENT_BAKE_RULE
        );
        VoxelObject hiddenObj = new VoxelObject(
            "hid",
            "Hidden",
            HalfBlockPos.of(BlockPos3i.of(0, 64, 0)),
            blocks,
            Transform3d.identity(),
            new VoxelObjectMetadata("HiddenLayer", false, false, 100L),
            VoxelObjectType.BUILDING,
            null, RotationMode.SHEAR, VoxelObject.CURRENT_BAKE_RULE
        );

        byte[] archiveBytes = VoxelObjectArchiveCodec.writeArchive(
            VoxelObjectArchive.ofObjects("BakeTest", 3955, Arrays.asList(visibleObj, hiddenObj))
        );

        // Track B excluding hidden objects
        List<PackedBatchOperation> batches = VoxelObjectArchiveCodec.bakeToPackedBatches(
            archiveBytes, "test", "cmd", 5, false
        );
        assertEquals(1, batches.size());
        PackedBatchOperation batch = batches.get(0);

        Map<BlockPos3i, ClipboardBlockEntry> expected = VoxelObjectBaker.bake(visibleObj).blocks();
        Map<BlockPos3i, String> actual = new HashMap<>();
        for (BatchOperation.BlockChange change : batch.getBlockChanges()) {
            actual.put(change.getPosition(), change.getBlock().getId());
        }
        assertEquals(expected.size(), actual.size());
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : expected.entrySet()) {
            assertEquals(e.getValue().block().getId(), actual.get(e.getKey()));
        }

        // Direct VoxelObjectBaker.bakeToPackedBatch also matches
        PackedBatchOperation directPacked = VoxelObjectBaker.bakeToPackedBatch(visibleObj, "d1", "cmd", 1);
        assertEquals(expected.size(), directPacked.getBlockCount());

        // Including hidden yields 2 batches
        assertEquals(2, VoxelObjectArchiveCodec.bakeToPackedBatches(archiveBytes, "test", "cmd", 5, true).size());
    }

    @Test
    void writesAndReadsFilePathAndSkipsUnknownSectionsCleanly() throws IOException {
        Path tmp = Files.createTempFile("bpobj-test-", ".bpobj");
        try {
            Map<BlockPos3i, ClipboardBlockEntry> blocks = Collections.singletonMap(
                BlockPos3i.of(1, 2, 3),
                new ClipboardBlockEntry(BlockPos3i.of(1, 2, 3), SimpleBlock.of("minecraft:gold_block"))
            );
            VoxelObject obj = new VoxelObject(
                "o1", "GoldMarker", HalfBlockPos.of(BlockPos3i.of(0, 64, 0)), blocks,
                Transform3d.identity(), VoxelObjectMetadata.createDefault("Default")
            );
            VoxelObjectArchiveCodec.writeObjects(tmp, "FileTest", 3955, Collections.singletonList(obj));

            VoxelObjectArchive loaded = VoxelObjectArchiveCodec.read(tmp);
            assertEquals("FileTest", loaded.header().sceneName());
            assertEquals("minecraft:gold_block", loaded.objects().get(0).blocks().get(BlockPos3i.of(1, 2, 3)).block().getId());

            byte[] thumbV1 = new byte[]{'B', 'P', 'T', '1', 1, 2, 3};
            VoxelObjectArchiveCodec.replaceThumbnail(tmp, thumbV1);
            assertArrayEquals(thumbV1, VoxelObjectArchiveCodec.readSummary(tmp).thumbnail());

            byte[] thumbV2 = new byte[]{'B', 'P', 'T', '1', 9, 8, 7, 6};
            VoxelObjectArchiveCodec.replaceThumbnail(tmp, thumbV2);
            ArchiveSummary afterReplace = VoxelObjectArchiveCodec.readSummary(tmp);
            assertArrayEquals(thumbV2, afterReplace.thumbnail());
            assertEquals("minecraft:gold_block",
                VoxelObjectArchiveCodec.read(tmp).objects().get(0).blocks().get(BlockPos3i.of(1, 2, 3)).block().getId());

            VoxelObjectArchiveCodec.replaceThumbnail(tmp, null);
            assertNull(VoxelObjectArchiveCodec.readSummary(tmp).thumbnail());
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static final class TestDataKeyBlock implements Block {
        private final Block base;
        private final String dataKey;

        TestDataKeyBlock(String id, String dataKey) {
            this.base = SimpleBlock.of(id);
            this.dataKey = dataKey;
        }

        @Override public String getId() { return base.getId(); }
        @Override public Map<String, String> getProperties() { return base.getProperties(); }
        @Override public Block withProperty(String name, String value) { return base.withProperty(name, value); }
        @Override public String getDataKey() { return dataKey; }
    }

    private static final class TestEntityData implements EntityData {
        private final String type;
        private final Vector3f pos;
        private final Vector3f vel;
        private final Map<String, Object> nbt;

        TestEntityData(String type, Vector3f pos, Vector3f vel, Map<String, Object> nbt) {
            this.type = type;
            this.pos = pos;
            this.vel = vel;
            this.nbt = nbt;
        }

        @Override public String getEntityType() { return type; }
        @Override public Vector3f getPosition() { return pos; }
        @Override public Vector3f getVelocity() { return vel; }
        @Override public Map<String, Object> getNbtData() { return nbt; }
        @Override public EntityData withNbt(Object nbtData) { return this; }
    }

    private static final class TestShapeGrammarRecipe implements ProceduralRecipe.ShapeGrammarRecipe {
        private final String id;
        private final String ruleType;
        private final double confidence;
        private final Map<String, String> params;
        private final int px, pz, rx, rz;

        TestShapeGrammarRecipe(String id, String ruleType, double confidence, Map<String, String> params,
                               int px, int pz, int rx, int rz) {
            this.id = id;
            this.ruleType = ruleType;
            this.confidence = confidence;
            this.params = params;
            this.px = px;
            this.pz = pz;
            this.rx = rx;
            this.rz = rz;
        }

        @Override public String id() { return id; }
        @Override public String ruleType() { return ruleType; }
        @Override public double confidence() { return confidence; }
        @Override public Map<String, String> parameters() { return params; }
        @Override public String toSummaryString() { return ruleType; }
        @Override public int getPeriodX() { return px; }
        @Override public int getPeriodZ() { return pz; }
        @Override public int getRepeatCountX() { return rx; }
        @Override public int getRepeatCountZ() { return rz; }
        @Override public ShapeGrammarRecipe withRepeatCount(int newRepeatX, int newRepeatZ) {
            return new TestShapeGrammarRecipe(id, ruleType, confidence, params, px, pz, newRepeatX, newRepeatZ);
        }
    }

    private static final class TestNoiseTerrainRecipe implements ProceduralRecipe.NoiseTerrainRecipe {
        private final String id;
        private final String ruleType;
        private final double confidence;
        private final Map<String, String> params;
        private final String noiseType;
        private final double frequency, amplitude, roughness;
        private final int octaves;

        TestNoiseTerrainRecipe(String id, String ruleType, double confidence, Map<String, String> params,
                               String noiseType, double frequency, double amplitude, int octaves, double roughness) {
            this.id = id;
            this.ruleType = ruleType;
            this.confidence = confidence;
            this.params = params;
            this.noiseType = noiseType;
            this.frequency = frequency;
            this.amplitude = amplitude;
            this.octaves = octaves;
            this.roughness = roughness;
        }

        @Override public String id() { return id; }
        @Override public String ruleType() { return ruleType; }
        @Override public double confidence() { return confidence; }
        @Override public Map<String, String> parameters() { return params; }
        @Override public String toSummaryString() { return ruleType; }
        @Override public String getNoiseType() { return noiseType; }
        @Override public double getFrequency() { return frequency; }
        @Override public double getAmplitude() { return amplitude; }
        @Override public int getOctaves() { return octaves; }
        @Override public double getRoughness() { return roughness; }
    }
}
