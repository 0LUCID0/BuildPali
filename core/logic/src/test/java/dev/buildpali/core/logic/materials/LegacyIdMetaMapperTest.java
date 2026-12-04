package dev.buildpali.core.logic.materials;

import dev.buildpali.api.materials.MappingException;
import dev.buildpali.api.materials.UnknownMappingPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins how legacy numeric id:meta strings map to modern block ids, and what the reject and fallback policies do with unknowns.
 */
class LegacyIdMetaMapperTest {

    private LegacyIdMetaMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new LegacyIdMetaMapper(UnknownMappingPolicy.REJECT, "minecraft:air");
    }

    @Test
    void testBasicMappings() throws Exception {
        assertEquals("minecraft:stone", mapper.mapLegacyToCanonical("1:0"));
        assertEquals("minecraft:stone", mapper.mapLegacyToCanonical("1"));
        assertEquals("minecraft:granite", mapper.mapLegacyToCanonical("1:1"));
        assertEquals("minecraft:polished_granite", mapper.mapLegacyToCanonical("1:2"));
        assertEquals("minecraft:red_wool", mapper.mapLegacyToCanonical("35:14"));
        assertEquals("minecraft:birch_planks", mapper.mapLegacyToCanonical("5:2"));
        assertEquals("minecraft:light_blue_stained_glass", mapper.mapLegacyToCanonical("95:3"));
        assertEquals("minecraft:white_concrete", mapper.mapLegacyToCanonical("251:0"));
    }

    @Test
    void testUnknownPolicyReject() {
        assertThrows(MappingException.class, () -> mapper.mapLegacyToCanonical("9999:99"));
    }

    @Test
    void testUnknownPolicyFallback() throws Exception {
        LegacyIdMetaMapper fallbackMapper = new LegacyIdMetaMapper(UnknownMappingPolicy.WARN_AND_FALLBACK, "minecraft:bedrock");
        // Numeric pattern produces placeholder legacy:9999_99
        String mapped = fallbackMapper.mapLegacyToCanonical("9999:99");
        assertEquals("legacy:9999_99", mapped);

        // Non-numeric legacy string falls back to configured fallback
        String fallbackMapped = fallbackMapper.mapLegacyToCanonical("invalid_non_numeric");
        assertEquals("minecraft:bedrock", fallbackMapped);
    }

    @Test
    void testInvalidInputs() {
        assertThrows(MappingException.class, () -> mapper.mapLegacyToCanonical(null));
        assertThrows(MappingException.class, () -> mapper.mapLegacyToCanonical("   "));
    }
}
