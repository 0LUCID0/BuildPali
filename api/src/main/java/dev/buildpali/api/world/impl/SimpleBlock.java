package dev.buildpali.api.world.impl;

import dev.buildpali.api.world.Block;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Block 인터페이스의 표준 불변 구현체.
 *
 * <p>모든 모듈에서 Block이 필요할 때 이 클래스를 사용한다.
 * 중복 구현을 방지하기 위한 공통 클래스.</p>
 *
 * <h2>사용 예시</h2>
 * <pre>{@code
 * Block stone = SimpleBlock.of("minecraft:stone");
 * Block oakLog = SimpleBlock.of("minecraft:oak_log", Map.of("axis", "y"));
 * Block rotated = oakLog.withProperty("axis", "x");
 * }</pre>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public final class SimpleBlock implements Block {

    private static final Map<String, SimpleBlock> CACHE = new HashMap<>();
    private static final int CACHE_SIZE = 1024;

    private final String id;
    private final Map<String, String> properties;
    private final String dataKey;
    private final int cachedHash;

    /**
     * 블록 ID만으로 생성한다.
     *
     * @param id 블록 ID (예: "minecraft:stone")
     */
    public SimpleBlock(String id) {
        this(id, Collections.emptyMap(), null);
    }

    /**
     * 블록 ID와 속성으로 생성한다.
     *
     * @param id 블록 ID
     * @param properties 블록 속성
     */
    public SimpleBlock(String id, Map<String, String> properties) {
        this(id, properties, null);
    }

    /**
     * 블록 ID, 속성, 인스턴스 데이터 키(SNBT)로 생성한다.
     *
     * @param id 블록 ID
     * @param properties 블록 속성
     * @param dataKey 블록 엔티티 SNBT 또는 null
     */
    public SimpleBlock(String id, Map<String, String> properties, String dataKey) {
        this.id = Objects.requireNonNull(id, "id cannot be null");
        this.properties = properties == null || properties.isEmpty()
            ? Collections.emptyMap()
            : Collections.unmodifiableMap(new HashMap<>(properties));
        this.dataKey = dataKey;
        this.cachedHash = 31 * (31 * this.id.hashCode() + this.properties.hashCode()) + Objects.hashCode(this.dataKey);
    }

    /**
     * 블록을 생성한다 (캐싱 사용).
     *
     * @param id 블록 ID
     * @return Block 인스턴스
     */
    public static SimpleBlock of(String id) {
        // 속성 없는 블록은 캐싱
        if (CACHE.size() < CACHE_SIZE) {
            return CACHE.computeIfAbsent(id, SimpleBlock::new);
        }
        return new SimpleBlock(id);
    }

    /**
     * 블록을 생성한다.
     *
     * @param id 블록 ID
     * @param properties 블록 속성
     * @return Block 인스턴스
     */
    public static SimpleBlock of(String id, Map<String, String> properties) {
        if (properties == null || properties.isEmpty()) {
            return of(id);
        }
        return new SimpleBlock(id, properties, null);
    }

    /**
     * 블록 ID, 속성, 인스턴스 데이터 키로 생성한다.
     */
    public static SimpleBlock of(String id, Map<String, String> properties, String dataKey) {
        if (dataKey == null) {
            return of(id, properties);
        }
        return new SimpleBlock(id, properties, dataKey);
    }

    /**
     * 블록 ID 문자열에서 파싱한다.
     *
     * <p>형식: "minecraft:oak_stairs[facing=north,half=bottom]"</p>
     *
     * @param blockString 블록 문자열
     * @return Block 인스턴스
     */
    public static SimpleBlock parse(String blockString) {
        if (blockString == null || blockString.isEmpty()) {
            return of("minecraft:air");
        }

        int bracketStart = blockString.indexOf('[');
        if (bracketStart == -1) {
            return of(blockString);
        }

        String id = blockString.substring(0, bracketStart);
        String propsStr = blockString.substring(bracketStart + 1, blockString.length() - 1);

        Map<String, String> props = new HashMap<>();
        int start = 0;
        int len = propsStr.length();
        while (start < len) {
            int comma = propsStr.indexOf(',', start);
            if (comma < 0) comma = len;
            int eq = propsStr.indexOf('=', start);
            if (eq > start && eq < comma) {
                props.put(propsStr.substring(start, eq), propsStr.substring(eq + 1, comma));
            }
            start = comma + 1;
        }

        return of(id, props);
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public Map<String, String> getProperties() {
        return properties;
    }

    @Override
    public Block withProperty(String name, String value) {
        Map<String, String> newProps = new HashMap<>(properties);
        newProps.put(name, value);
        return new SimpleBlock(id, newProps, dataKey);
    }

    @Override
    public String getDataKey() {
        return dataKey;
    }

    /**
     * 속성 값을 가져온다.
     *
     * @param name 속성 이름
     * @return 속성 값 또는 null
     */
    public String getProperty(String name) {
        return properties.get(name);
    }

    /**
     * 속성 값을 가져온다 (기본값 지정).
     *
     * @param name 속성 이름
     * @param defaultValue 기본값
     * @return 속성 값 또는 기본값
     */
    public String getProperty(String name, String defaultValue) {
        return properties.getOrDefault(name, defaultValue);
    }

    /**
     * 전체 블록 문자열을 반환한다.
     *
     * @return "minecraft:oak_stairs[facing=north,half=bottom]" 형태
     */
    public String toBlockString() {
        if (properties.isEmpty()) {
            return id;
        }
        StringBuilder sb = new StringBuilder(id);
        sb.append('[');
        boolean first = true;
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            if (!first) sb.append(',');
            sb.append(entry.getKey()).append('=').append(entry.getValue());
            first = false;
        }
        sb.append(']');
        return sb.toString();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof SimpleBlock)) return false;
        SimpleBlock other = (SimpleBlock) obj;
        return id.equals(other.id) && properties.equals(other.properties) && Objects.equals(dataKey, other.dataKey);
    }

    @Override
    public int hashCode() {
        return cachedHash;
    }

    @Override
    public String toString() {
        return toBlockString();
    }
}

