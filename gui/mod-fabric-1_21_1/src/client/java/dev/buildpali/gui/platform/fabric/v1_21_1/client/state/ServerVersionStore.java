package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.core.platform.fabric.v1_21_1.network.WireFormat;

/**
 * Which BuildPali the connected server runs, and whether the editor can talk to it.
 */
public final class ServerVersionStore {

    /** @param mod its version, "" when it is not one a release could have */
    public record Server(int wire, String mod) {}

    private static volatile Server server;

    private ServerVersionStore() {}

    public static void set(int wire, String mod) {
        // the name comes from the server and goes into a link and on the screen
        server = new Server(wire, mod != null && mod.matches("[0-9A-Za-z][0-9A-Za-z.+-]{0,63}") ? mod : "");
    }

    /** Null on a server without the mod, and off a server. */
    public static Server get() {
        return server;
    }

    public static void clear() {
        server = null;
    }

    /** The server has the mod, but its packets are written in another format: the editor stays locked. */
    public static boolean speaksAnother() {
        Server s = server;
        return s != null && s.wire() != WireFormat.NUMBER;
    }
}
