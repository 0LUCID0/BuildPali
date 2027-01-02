package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** How many of something: grouped, 1,000,000. Where something is: plain, 60240. */
class LocalizationServiceTest {

    @Test
    void whateverIsFilledInTheMessageCanBeSent() {
        var name = net.minecraft.text.Text.literal("x");
        var text = LocalizationService.translated("ai.status.config_file", java.nio.file.Path.of("config.json"), null, 3, true, name);
        var filled = ((net.minecraft.text.TranslatableTextContent) text.getContent()).getArgs();
        // the game's own codec takes these four kinds and throws the message away over any other
        assertArrayEquals(new Object[]{"config.json", "null", 3, true, name}, filled);
    }

    @Test
    void quantitiesAreGroupedFromFourDigits() {
        assertEquals("1,000,000", LocalizationService.display("count", "1000000"));
        assertEquals("2,400", LocalizationService.display("blocks", "2400"));
        assertEquals("999", LocalizationService.display("blocks", "999"));
        assertEquals("-12,345", LocalizationService.display("total", "-12345"));
        assertEquals("4,000,000", LocalizationService.display("completed", "4000000"));
        assertEquals("9,223,372,036,854,775,807", LocalizationService.display("count", String.valueOf(Long.MAX_VALUE)));
        assertEquals("99999999999999999999", LocalizationService.display("count", "99999999999999999999"), "past a long: as it was");
    }

    @Test
    void placesIdsAndTextStayAsTheyAre() {
        assertEquals("60240", LocalizationService.display("z", "60240"));
        assertEquals("10992", LocalizationService.display("x1", "10992"));
        assertEquals("11091", LocalizationService.display("maxX", "11091"));
        assertEquals("1000", LocalizationService.display("sizeX", "1000"));
        assertEquals("6.50", LocalizationService.display("time", "6.50"));
        assertEquals("1000.5", LocalizationService.display("count", "1000.5"), "not a whole number");
        assertEquals("10,000", LocalizationService.display("count", "10,000"), "already grouped");
    }

    @Test
    void blockCountsInsideSentencesAreGrouped() {
        assertEquals("Smoothed 12,345 blocks", LocalizationService.groupBlockCounts("Smoothed 12345 blocks"));
        assertEquals("Painted 1,500 surface blocks", LocalizationService.groupBlockCounts("Painted 1500 surface blocks"));
        assertEquals("removed 4,000,000 blocks", LocalizationService.display("desc", "removed 4000000 blocks"));
        assertEquals("선택 1,000,000블록", LocalizationService.groupBlockCounts("선택 1000000블록"));
        assertEquals("Selection too large: 12,000,000 blocks (max 10000000)",
            LocalizationService.display("message", "Selection too large: 12000000 blocks (max 10000000)"));
        // a place, then a count: only the count
        assertEquals("at 10992, 211, 60240: 2,400 blocks", LocalizationService.groupBlockCounts("at 10992, 211, 60240: 2400 blocks"));
        assertEquals("1 block", LocalizationService.groupBlockCounts("1 block"));
        assertEquals("v1.21.1000 blocks", LocalizationService.groupBlockCounts("v1.21.1000 blocks"), "part of a version");
    }
}
