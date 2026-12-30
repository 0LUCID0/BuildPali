package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.UpdateNotice.Notice;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.UpdateNotice.Release;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which version the editor's label recommends, and what is read from the release site's answer. */
class UpdateNoticeTest {

    private static final Release NEW = new Release("1.3.0", "faster");

    @Test
    void recommendsANewerReleaseOnly() {
        assertEquals(new Notice("1.3.0", "faster", false), UpdateNotice.choose("1.2.0", NEW, null, ""));
        assertEquals(new Notice("1.3.0", "faster", false), UpdateNotice.choose("1.3.0-SNAPSHOT", NEW, null, ""));
        assertNull(UpdateNotice.choose("1.3.0", NEW, null, ""));
        assertNull(UpdateNotice.choose("1.10.0", NEW, null, ""));   // by number, not by letter
        assertNull(UpdateNotice.choose("1.2.0", NEW, null, "1.3.0"));
        assertNull(UpdateNotice.choose("1.2.0", null, null, ""));   // offline
        assertNull(UpdateNotice.choose("1.2.0", new Release("next build!", ""), null, ""));
    }

    @Test
    void onAServerRecommendsItsVersion() {
        assertNull(UpdateNotice.choose("1.2.0", NEW, "1.2.0", ""));   // the newest would lock the editor there
        assertEquals(new Notice("1.1.0", "", true), UpdateNotice.choose("1.2.0", NEW, "1.1.0", ""));
        assertEquals(new Notice("1.3.0", "faster", true), UpdateNotice.choose("1.2.0", NEW, "1.3.0", ""));
        assertNull(UpdateNotice.choose("1.2.0", NEW, "1.1.0", "1.1.0"));
    }

    @Test
    void readsTheSitesAnswer() {
        assertEquals(new Release("1.3.0", "Changes\n- a fix"),
            UpdateNotice.read("{\"tag_name\":\"v1.3.0\",\"body\":\"## Changes\\r\\n- a **fix**\"}"));
        assertEquals(new Release("1.3.0", ""), UpdateNotice.read("{\"tag_name\":\"1.3.0\",\"body\":null}"));
        assertNull(UpdateNotice.read("{\"message\":\"Not Found\"}"));
        assertNull(UpdateNotice.read("<html>"));
        assertTrue(UpdateNotice.read("{\"tag_name\":\"v1\",\"body\":\"" + "x".repeat(5000) + "\"}").notes().length() < 1000);
    }

    @Test
    void aServersNameCannotLeadTheLinkElsewhere() {
        ServerVersionStore.set(1, "../../evil/releases");
        assertEquals("", ServerVersionStore.get().mod());
        ServerVersionStore.set(2, "1.0.0+mc1.21.1");
        assertTrue(ServerVersionStore.speaksAnother());
        assertEquals("https://example.com/releases/tag/v1.0.0%2Bmc1.21.1",
            UpdateNotice.page("https://example.com", ServerVersionStore.get().mod()));
        assertEquals("https://example.com/releases", UpdateNotice.page("https://example.com", ""));
        ServerVersionStore.clear();
    }
}
