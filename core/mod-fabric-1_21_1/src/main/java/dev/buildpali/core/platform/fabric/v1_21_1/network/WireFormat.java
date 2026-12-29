package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.util.Identifier;

/**
 * The number of the format BuildPali's packets are written in; every packet's name carries it.
 *
 * <p>A client and a server with different numbers don't know each other's packets, so neither ever reads what the other
 * wrote in another format (which would cut the connection): the player joins and types commands, and only the editor is
 * locked. {@link VersionPayload} alone has a name and a format that never change.
 */
public final class WireFormat {

    /**
     * Raise it in a release that changes what a packet holds, or what an action or a list row in one means, so that the
     * release before it would misread it. A new packet does not need it.
     */
    public static final int NUMBER = 1;

    private WireFormat() {}

    /** The name of the packet {@code name} in this format. */
    public static Identifier id(String name) {
        return Identifier.of("buildpali", "w" + NUMBER + "/" + name);
    }
}
