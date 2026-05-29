/**
 * {{dev.buildpali.api}}
 *
 * <h2>📦 Central API Module</h2>
 * <p><strong>Root package for all shared API contracts</strong> | Java 8+ | Platform-agnostic
 *
 * <h3>📁 Sub-packages</h3>
 * <ul>
 * <li><strong>annotations/</strong> - Custom annotation framework (marker, config, validation)
 * <li><strong>capabilities/</strong> - Capability provider registry & negotiation
 * <li><strong>clipboard/</strong> - Schematic save/load, clipboard state management
 * <li><strong>command/</strong> - Command registration & execution contracts
 * <li><strong>concurrency/</strong> - Async task scheduling, future handling, work queues
 * <li><strong>edit/</strong> - Block editing operations (set, replace, transform)
 * <li><strong>history/</strong> - Undo/redo transaction management
 * <li><strong>identity/</strong> - Player identity resolution & permission caching
 * <li><strong>io/</strong> - File I/O abstractions for schematics & data
 * <li><strong>macro/</strong> - Command macro recording & playback
 * <li><strong>materials/</strong> - Material database (properties, variants, regex)
 * <li><strong>math/</strong> - Vector math, rotation, interpolation utilities
 * <li><strong>maze/</strong> - Maze generation algorithms
 * <li><strong>msg/</strong> - Message formatting & localization
 * <li><strong>nbt/</strong> - NBT tag manipulation helpers
 * <li><strong>platform/</strong> - Platform abstraction layer (MC version detection)
 * <li><strong>preset/</strong> - Preset configuration & serialization
 * <li><strong>region/</strong> - World region data containers
 * <li><strong>schematic/</strong> - Schematic format (load/save/transform)
 * <li><strong>shape/</strong> - Shape generation contracts (sphere, cylinder, etc.)
 * <li><strong>spi/</strong> - Service Provider Interface for extensibility
 * <li><strong>ui/</strong> - UI element contracts & rendering callbacks
 * <li><strong>world/</strong> - World view, block access, biome queries, entity data
 * </ul>
 *
 * <h3>🎯 Purpose</h3>
 * <p>Defines all cross-cutting interfaces implemented by core, gui, 3dio, ai, terrain modules.
 * No implementation, no dependencies on Minecraft libraries — pure contracts for platform isolation.</p>
 *
 * <h3>⚙️ Key Contracts</h3>
 * <ul>
 * <li><code>EditOperation</code> — Edit transaction framework (undo/redo support)
 * <li><code>Clipboard</code> — Schematic clipboard state
 * <li><code>CommandContext</code> — Command execution environment
 * <li><code>Player</code> — Player identity, permissions
 * <li><code>World</code> — Block access, entity queries
 * <li><code>Shape</code> — 3D shape generation
 * <li><code>WorkQueue</code> — Async task scheduling
 * <li><code>UIElement</code> — Client-side UI rendering
 * </ul>
 *
 */
package dev.buildpali.api;

