// dev/buildpali/api/msg/MessageCatalog.java
package dev.buildpali.api.msg;

import java.util.Locale;
import dev.buildpali.api.msg.message.MessageKey;

/**
 * Service Provider Interface for message template lookup.
 *
 * A MessageCatalog provides raw templates (not yet rendered).
 * Example template: "Pasted {count} blocks in {ms} ms"
 *
 * The MessageProvider is responsible for rendering parameters into
 * the template.
 */
public interface MessageCatalog {

    /**
     * Lookup a template string for a message key, optionally considering
     * the locale. Implementations may perform direct lookup by locale,
     * fallback to a default locale, or return null.
     *
     * @param key the message key ("buildpali.command.paste.success")
     * @param locale the locale requested
     * @return the template string, or null if not found
     */
    String lookup(MessageKey key, Locale locale);
}