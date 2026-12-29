package dev.buildpali.core.platform.fabric.v1_21_1.service;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The actions inside the editor's and the wand's packets: each names its permission node, and unknown ones do nothing. */
class PacketActionNodesTest {

    @Test
    void everyWandActionHasANode() {
        for (String action : new String[]{"compass", "thru:1,2,3", "jumpto:1,2,3"}) {
            assertEquals("buildpali.navigate", ServerWandActionHandler.nodeFor(action), action);
        }
        for (String action : new String[]{"pos1:1,2,3", "pos2:1,2,3", "hpos1", "hpos2"}) {
            assertEquals("buildpali.selection", ServerWandActionHandler.nodeFor(action), action);
        }
        assertNull(ServerWandActionHandler.nodeFor("something_new:1"));
    }

    @Test
    void coordinatesOutsideTheWorldAreRefused() {
        assertArrayEquals(new int[]{1, -60, 3}, ServerWandActionHandler.parseCoords("1,-60,3"));
        assertNull(ServerWandActionHandler.parseCoords("2147483647,0,0"));
        assertNull(ServerWandActionHandler.parseCoords("0,-2147483648,0"));
        assertNull(ServerWandActionHandler.parseCoords("1,2"));
        assertNull(ServerWandActionHandler.parseCoords("99999999999,2,3"));
    }

    /** Every action the dispatcher compares with, but the two it hands to the command parser and the text throttle. */
    @Test
    void everyOperationDoneOnTheServerHasANode() throws IOException {
        String source = Files.readString(Path.of(
            "src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/EditorOpActionDispatcher.java"));
        String body = source.substring(source.indexOf("static void handleOp("), source.indexOf("static void handleWorld("));
        Set<String> actions = new TreeSet<>();
        Matcher m = Pattern.compile("\"(\\w+)\"\\.equals\\(action\\)").matcher(body);
        while (m.find()) actions.add(m.group(1));
        actions.removeAll(Set.of("bp_command", "teleport", "text"));
        assertTrue(actions.size() > 25, "read too few actions: " + actions);
        for (String action : actions) assertNotNull(EditorOpActionDispatcher.directOpNode(action), action + " has no node");
        assertNull(EditorOpActionDispatcher.directOpNode("something_new"));
    }
}
