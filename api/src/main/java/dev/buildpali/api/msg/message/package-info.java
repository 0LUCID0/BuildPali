/**
 * Package <code>dev.buildpali.api.msg.message</code>.
 *
 *
 * <h2>🧭 Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2>📦 Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.msg.message.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link MessageBundle}</strong> - SPI representing a logical bundle of messages. A MessageBundle groups a MessageCatalog under a bundle ID. Typical bundles: "core", "platform-fabric", "platfo...
 *   </li>
 *   <li><strong>{@link MessageKey}</strong> - Represents a message key for internationalization. Message keys are used to look up localized strings.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>key()</code>, <code>of()</code>, <code>toString()</code>, <code>equals()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.msg.message;