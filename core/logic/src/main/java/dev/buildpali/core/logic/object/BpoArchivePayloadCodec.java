package dev.buildpali.core.logic.object;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.world.Vector3f;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteReader;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteWriter;

import java.io.IOException;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Serializes and materializes entities, procedural recipes, and deduplicated block keys for {@code .bpobj} archives.
 * <p>Parts: entity and vector binary codec · procedural recipe binary codec · deduplication keys and archived value records
 */
final class BpoArchivePayloadCodec {

    private static final byte RECIPE_GENERIC = 0;
    private static final byte RECIPE_SHAPE_GRAMMAR = 1;
    private static final byte RECIPE_NOISE_TERRAIN = 2;
    private static final byte RECIPE_SHAPE_FIELD = 3;

    private static final Gson GSON = new Gson();
    private static final Type NBT_MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    private BpoArchivePayloadCodec() {}

    static int internBlock(Block block, List<Block> palette, Map<BlockKey, Integer> paletteIndex) {
        BlockKey key = new BlockKey(block.getId(), block.getProperties(), block.getDataKey());
        Integer existing = paletteIndex.get(key);
        if (existing != null) {
            return existing;
        }
        int idx = palette.size();
        palette.add(block);
        paletteIndex.put(key, idx);
        return idx;
    }

    static void writeEntity(FastByteWriter out, EntityData entity) {
        out.writeString(entity.getEntityType() != null ? entity.getEntityType() : "");
        writeVector3f(out, entity.getPosition());
        writeVector3f(out, entity.getVelocity());
        Map<String, Object> nbt = entity.getNbtData();
        out.writeString((nbt == null || nbt.isEmpty()) ? "" : GSON.toJson(nbt));
    }

    static EntityData readEntity(FastByteReader in) throws IOException {
        String type = in.readString();
        Vector3f pos = readVector3f(in);
        Vector3f vel = readVector3f(in);
        String nbtJson = in.readString();
        Map<String, Object> nbt = nbtJson.isEmpty()
            ? Collections.<String, Object>emptyMap()
            : GSON.<Map<String, Object>>fromJson(nbtJson, NBT_MAP_TYPE);
        return new ArchivedEntityData(type, pos, vel, nbt);
    }

    static void skipEntity(FastByteReader in) throws IOException {
        in.readString(); // type
        in.skip(24);     // 6 floats (pos + vel)
        in.readString(); // nbtJson
    }

    private static void writeVector3f(FastByteWriter out, Vector3f v) {
        if (v == null) {
            out.writeIntBE(0);
            out.writeIntBE(0);
            out.writeIntBE(0);
        } else {
            out.writeIntBE(Float.floatToRawIntBits(v.getX()));
            out.writeIntBE(Float.floatToRawIntBits(v.getY()));
            out.writeIntBE(Float.floatToRawIntBits(v.getZ()));
        }
    }

    private static Vector3f readVector3f(FastByteReader in) throws IOException {
        float x = Float.intBitsToFloat(in.readIntBE());
        float y = Float.intBitsToFloat(in.readIntBE());
        float z = Float.intBitsToFloat(in.readIntBE());
        return new Vector3f(x, y, z);
    }

    static void writeRecipe(FastByteWriter out, ProceduralRecipe recipe) {
        if (recipe == null) {
            out.writeBoolean(false);
            return;
        }
        out.writeBoolean(true);
        if (recipe instanceof ProceduralRecipe.ShapeGrammarRecipe) {
            out.writeByte(RECIPE_SHAPE_GRAMMAR);
        } else if (recipe instanceof ProceduralRecipe.NoiseTerrainRecipe) {
            out.writeByte(RECIPE_NOISE_TERRAIN);
        } else if (recipe instanceof ProceduralRecipe.ShapeFieldRecipe) {
            out.writeByte(RECIPE_SHAPE_FIELD);
        } else {
            out.writeByte(RECIPE_GENERIC);
        }

        out.writeString(recipe.id());
        out.writeString(recipe.ruleType());
        out.writeDouble(recipe.confidence());
        Map<String, String> params = recipe.parameters();
        if (params == null || params.isEmpty()) {
            out.writeVarInt(0);
        } else {
            Map<String, String> sorted = new TreeMap<String, String>(params);
            out.writeVarInt(sorted.size());
            for (Map.Entry<String, String> e : sorted.entrySet()) {
                out.writeString(e.getKey());
                out.writeString(e.getValue());
            }
        }

        if (recipe instanceof ProceduralRecipe.ShapeGrammarRecipe) {
            ProceduralRecipe.ShapeGrammarRecipe sg = (ProceduralRecipe.ShapeGrammarRecipe) recipe;
            out.writeVarInt(sg.getPeriodX());
            out.writeVarInt(sg.getPeriodZ());
            out.writeVarInt(sg.getRepeatCountX());
            out.writeVarInt(sg.getRepeatCountZ());
        } else if (recipe instanceof ProceduralRecipe.NoiseTerrainRecipe) {
            ProceduralRecipe.NoiseTerrainRecipe nt = (ProceduralRecipe.NoiseTerrainRecipe) recipe;
            out.writeString(nt.getNoiseType());
            out.writeDouble(nt.getFrequency());
            out.writeDouble(nt.getAmplitude());
            out.writeVarInt(nt.getOctaves());
            out.writeDouble(nt.getRoughness());
        } else if (recipe instanceof ProceduralRecipe.ShapeFieldRecipe) {
            ProceduralRecipe.ShapeFieldRecipe sf = (ProceduralRecipe.ShapeFieldRecipe) recipe;
            out.writeString(sf.getShapeType());
            Map<String, Double> numbers = new TreeMap<String, Double>(sf.getShapeParameters());
            out.writeVarInt(numbers.size());
            for (Map.Entry<String, Double> e : numbers.entrySet()) {
                out.writeString(e.getKey());
                out.writeDouble(e.getValue());
            }
            out.writeBoolean(sf.isHollow());
            out.writeString(sf.getAxis());
            out.writeString(sf.getBlockState());
        }
    }

    static ProceduralRecipe readRecipe(FastByteReader in) throws IOException {
        if (!in.readBoolean()) {
            return null;
        }
        int kind = in.readByte();
        String id = in.readString();
        String ruleType = in.readString();
        double confidence = in.readDouble();
        int paramCount = in.readVarInt();
        Map<String, String> params = new LinkedHashMap<String, String>(paramCount * 2);
        for (int i = 0; i < paramCount; i++) {
            params.put(in.readString(), in.readString());
        }

        if (kind == RECIPE_SHAPE_GRAMMAR) {
            int px = in.readVarInt();
            int pz = in.readVarInt();
            int rx = in.readVarInt();
            int rz = in.readVarInt();
            return new ArchivedShapeGrammarRecipe(id, ruleType, confidence, params, px, pz, rx, rz);
        }
        if (kind == RECIPE_NOISE_TERRAIN) {
            String noiseType = in.readString();
            double freq = in.readDouble();
            double amp = in.readDouble();
            int octaves = in.readVarInt();
            double rough = in.readDouble();
            return new ArchivedNoiseTerrainRecipe(id, ruleType, confidence, params, noiseType, freq, amp, octaves, rough);
        }
        if (kind == RECIPE_SHAPE_FIELD) {
            String shapeType = in.readString();
            int count = in.readVarInt();
            Map<String, Double> numbers = new TreeMap<String, Double>();
            for (int i = 0; i < count; i++) numbers.put(in.readString(), in.readDouble());
            boolean hollow = in.readBoolean();
            String axis = in.readString();
            String blockState = in.readString();
            return new ShapeObjectRecipe(shapeType, numbers, hollow, axis, blockState);
        }
        return new ArchivedProceduralRecipe(id, ruleType, confidence, params);
    }

    static final class BlockKey {
        final String id;
        final Map<String, String> sortedProps;
        final String dataKey;
        final int hash;

        BlockKey(String id, Map<String, String> props, String dataKey) {
            this.id = id;
            this.sortedProps = (props == null || props.isEmpty())
                ? Collections.<String, String>emptyMap()
                : new TreeMap<String, String>(props);
            this.dataKey = dataKey;
            int h = 31 * id.hashCode() + this.sortedProps.hashCode();
            this.hash = 31 * h + (dataKey != null ? dataKey.hashCode() : 0);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BlockKey)) return false;
            BlockKey other = (BlockKey) o;
            return id.equals(other.id)
                && sortedProps.equals(other.sortedProps)
                && (dataKey == null ? other.dataKey == null : dataKey.equals(other.dataKey));
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    static final class ByteKey {
        final byte[] bytes;
        final int hash;

        ByteKey(byte[] bytes) {
            this.bytes = bytes;
            this.hash = Arrays.hashCode(bytes);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ByteKey)) return false;
            return Arrays.equals(bytes, ((ByteKey) o).bytes);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    static final class DataKeyBlock implements Block {
        private final Block delegate;
        private final String dataKey;

        DataKeyBlock(Block delegate, String dataKey) {
            this.delegate = delegate;
            this.dataKey = dataKey;
        }

        @Override
        public String getId() {
            return delegate.getId();
        }

        @Override
        public Map<String, String> getProperties() {
            return delegate.getProperties();
        }

        @Override
        public Block withProperty(String name, String value) {
            return new DataKeyBlock(delegate.withProperty(name, value), dataKey);
        }

        @Override
        public String getDataKey() {
            return dataKey;
        }
    }

    static final class ArchivedEntityData implements EntityData {
        private final String entityType;
        private final Vector3f position;
        private final Vector3f velocity;
        private final Map<String, Object> nbtData;

        ArchivedEntityData(String entityType, Vector3f position, Vector3f velocity, Map<String, Object> nbtData) {
            this.entityType = entityType;
            this.position = position;
            this.velocity = velocity;
            this.nbtData = Collections.unmodifiableMap(new LinkedHashMap<String, Object>(nbtData));
        }

        @Override
        public String getEntityType() {
            return entityType;
        }

        @Override
        public Vector3f getPosition() {
            return position;
        }

        @Override
        public Vector3f getVelocity() {
            return velocity;
        }

        @Override
        public Map<String, Object> getNbtData() {
            return nbtData;
        }

        @Override
        @SuppressWarnings("unchecked")
        public EntityData withNbt(Object nbt) {
            Map<String, Object> next = (nbt instanceof Map)
                ? (Map<String, Object>) nbt
                : Collections.<String, Object>emptyMap();
            return new ArchivedEntityData(entityType, position, velocity, next);
        }
    }

    static class ArchivedProceduralRecipe implements ProceduralRecipe {
        protected final String id;
        protected final String ruleType;
        protected final double confidence;
        protected final Map<String, String> parameters;

        ArchivedProceduralRecipe(String id, String ruleType, double confidence, Map<String, String> parameters) {
            this.id = id;
            this.ruleType = ruleType;
            this.confidence = confidence;
            this.parameters = Collections.unmodifiableMap(new LinkedHashMap<String, String>(parameters));
        }

        @Override public String id() { return id; }
        @Override public String ruleType() { return ruleType; }
        @Override public double confidence() { return confidence; }
        @Override public Map<String, String> parameters() { return parameters; }
        @Override public String toSummaryString() {
            return ruleType + "(conf=" + confidence + ", params=" + parameters + ")";
        }
    }

    static final class ArchivedShapeGrammarRecipe extends ArchivedProceduralRecipe
        implements ProceduralRecipe.ShapeGrammarRecipe {

        private final int periodX;
        private final int periodZ;
        private final int repeatCountX;
        private final int repeatCountZ;

        ArchivedShapeGrammarRecipe(
            String id,
            String ruleType,
            double confidence,
            Map<String, String> parameters,
            int periodX,
            int periodZ,
            int repeatCountX,
            int repeatCountZ
        ) {
            super(id, ruleType, confidence, parameters);
            this.periodX = periodX;
            this.periodZ = periodZ;
            this.repeatCountX = repeatCountX;
            this.repeatCountZ = repeatCountZ;
        }

        @Override public int getPeriodX() { return periodX; }
        @Override public int getPeriodZ() { return periodZ; }
        @Override public int getRepeatCountX() { return repeatCountX; }
        @Override public int getRepeatCountZ() { return repeatCountZ; }
        @Override public ShapeGrammarRecipe withRepeatCount(int newRepeatX, int newRepeatZ) {
            return new ArchivedShapeGrammarRecipe(id, ruleType, confidence, parameters, periodX, periodZ, newRepeatX, newRepeatZ);
        }
    }

    static final class ArchivedNoiseTerrainRecipe extends ArchivedProceduralRecipe
        implements ProceduralRecipe.NoiseTerrainRecipe {

        private final String noiseType;
        private final double frequency;
        private final double amplitude;
        private final int octaves;
        private final double roughness;

        ArchivedNoiseTerrainRecipe(
            String id,
            String ruleType,
            double confidence,
            Map<String, String> parameters,
            String noiseType,
            double frequency,
            double amplitude,
            int octaves,
            double roughness
        ) {
            super(id, ruleType, confidence, parameters);
            this.noiseType = noiseType;
            this.frequency = frequency;
            this.amplitude = amplitude;
            this.octaves = octaves;
            this.roughness = roughness;
        }

        @Override public String getNoiseType() { return noiseType; }
        @Override public double getFrequency() { return frequency; }
        @Override public double getAmplitude() { return amplitude; }
        @Override public int getOctaves() { return octaves; }
        @Override public double getRoughness() { return roughness; }
    }
}
