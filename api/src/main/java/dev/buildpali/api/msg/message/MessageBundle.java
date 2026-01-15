// dev/buildpali/api/msg/message/MessageBundle.java
package dev.buildpali.api.msg.message;

import dev.buildpali.api.msg.MessageCatalog;

/**
 * SPI representing a logical bundle of messages.
 *
 * A MessageBundle groups a MessageCatalog under a bundle ID.
 * Typical bundles: "core", "platform-fabric", "platform-forge", "addon-gui", etc.
 *
 * The API layer loads bundles from providers and merges catalogs
 * so MessageProvider can perform lookup(key, locale).
 */
public interface MessageBundle {

    /**
     * Returns the unique bundle identifier (e.g. "core", "fabric", "forge").
     */
    String getId();

    /**
     * Returns the catalog for this bundle.
     * The catalog is responsible for mapping MessageKey + Locale → template string.
     */
    MessageCatalog getCatalog();
}