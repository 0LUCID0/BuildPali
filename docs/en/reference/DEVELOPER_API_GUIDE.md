# Developer & Addon API Guide (`:api`)

BuildPali's `:api` module (`dev.buildpali.api`) is a **MIT-licensed**, pure Java 8 contract library with **zero** dependencies on Minecraft, Fabric, or Netty. External mods under any license can depend on `:api` to register custom schematic formats, brushes, patterns, masks, shapes, commands, and edit lifecycle listeners.

---

## 1. Module Licenses & Boundaries

| Module | License | Platform Dependency | Role |
|---|---|---|---|
| **`:api`** | **MIT** | None (pure Java 8) | Public SPI (`BuildPaliExtension`, `CoreServices`), pattern/mask/brush/clipboard/history contracts |
| **`:core` · `:gui` · `:terrain` · `:3dio` · `:ai`** | **LGPL-3.0** | `:logic` none / `:mod-*` Fabric | Implementation modules. External addons should depend on `:api` |

---

## 2. Extension Entry Point (`BuildPaliExtension`)

Implement `BuildPaliExtension` and list your class name in `META-INF/services/dev.buildpali.api.spi.BuildPaliExtension`. Core discovers extensions automatically via Java `ServiceLoader` ordered by `getPriority()` (lower loads first).

```java
package com.example.myaddon;

import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.api.spi.CoreServices;

public final class MyBuildAddon implements BuildPaliExtension {

    @Override
    public String getModuleId() {
        return "my_addon";
    }

    @Override
    public String getDisplayName() {
        return "My Build Addon";
    }

    @Override
    public void onEnable(CoreServices services) {
        // Register brushes, shapes, commands, schematic formats, or listeners
    }

    @Override
    public void onDisable() {
        // Clean up resources on shutdown
    }
}
```

### Services Exposed by `CoreServices`

| Method | Return Type | Purpose |
|---|---|---|
| `getSelection(playerId)` | `SelectionAccess` | Read/update a player's active selection |
| `getClipboard(playerId)` | `ClipboardAccess` | Read/write a player's clipboard |
| `getHistoryService()` | `HistoryService` | Integrate with branching undo/redo history |
| `createBatchQueue(worldAccess)` | `BatchQueue` | Create an MSPT-budgeted async block commit queue |
| `getCommandRegistry()` | `CommandRegistry` | Register `/bp` commands |
| `getBrushRegistry()` | `BrushRegistry` | Register custom brushes |
| `getShapeRegistry()` | `ShapeRegistry` | Register custom geometric primitives |
| `getScheduler()` | `Scheduler` | Schedule main/worker thread tasks |
| `getConfig()` | `ConfigAccess` | Read mod configuration |

---

## 3. Registering a Custom Schematic Format (`ClipboardIO` · `ClipboardFormats`)

Register a `ClipboardIO` implementation to make the format available to `/bp schematic list`, `/bp schematic load` and the editor browser. `/bp schematic save tower` still saves the clipboard as `.nbt`.

```java
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.ClipboardFormats;
import dev.buildpali.api.clipboard.ClipboardIO;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class CustomBlueprintIO implements ClipboardIO {

    @Override
    public String getFormatId() { return "custom_bp"; }

    @Override
    public String getFileExtension() { return "mybp"; }

    @Override
    public void write(ClipboardData data, OutputStream output) throws IOException {
        // Serialize ClipboardData
    }

    @Override
    public ClipboardData read(InputStream input) throws IOException {
        // Deserialize ClipboardData
        return null;
    }
}

// Inside onEnable(...):
ClipboardFormats.register(new CustomBlueprintIO());
```

Override `canWrite()` to return `false` for read-only import formats.

---

## 4. Custom Patterns (`Pattern`) & Masks (`Mask`)

Implementations must be **stateless** and read all world/random/region data through `PatternContext` or `MaskContext`:

```java
import dev.buildpali.api.edit.mask.Mask;
import dev.buildpali.api.edit.mask.MaskContext;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

public final class CheckerPattern implements Pattern {
    private final Block a;
    private final Block b;

    public CheckerPattern(Block a, Block b) {
        this.a = a;
        this.b = b;
    }

    @Override
    public String getId() { return "checker"; }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        return ((pos.getX() + pos.getY() + pos.getZ()) & 1) == 0 ? a : b;
    }
}

public final class EvenYMask implements Mask {
    @Override
    public String getId() { return "even_y"; }

    @Override
    public boolean test(MaskContext ctx, BlockPos3i pos, Block currentBlock) {
        return (pos.getY() & 1) == 0;
    }
}
```

!!! warning "Performance & Snapshot Contracts"
    - `Pattern.readsCurrentBlock()`: Return `true` only when `apply()` inspects `currentBlock` so off-thread planning avoids unnecessary world reads.
    - `Pattern.readDistance()` / `Mask.readDistance()`: Declare the Chebyshev neighborhood radius you read so edit sessions preserve pre-edit snapshots safely.
    - `Pattern.needsAllCells()`: Return `true` only for global-ratio patterns (like `exact(...)`) that require all target coordinates upfront.

---

## 5. Subscribing to Edit Events (`EditEvents`)

Logging plugins, protection mods, and automation runners can observe edits via `EditEvents.addListener(...)`:

```java
import dev.buildpali.api.history.EditEvents;

EditEvents.Listener listener = new EditEvents.Listener() {
    @Override
    public void started(String sourceId, String editId) {}

    @Override
    public void finished(String sourceId, String editId, EditEvents.Status status, int changed) {
        // status: RECORDED | REVERTED | EMPTY
    }

    @Override
    public void sectionReplaced(String worldName, int sx, int sy, int sz, int changedBlocks) {
        // Fired when a whole 16x16x16 section is replaced directly in fast mode
    }
};

EditEvents.addListener(listener);
// Always call EditEvents.removeListener(listener) on disable.
```

Listeners run synchronously on the finishing thread and must return quickly without blocking I/O.

---

## Related Docs

- [Contributing Guidelines](CONTRIBUTING_GUIDE.md)
- [Architecture Rules (`docs/STRUCTURE.md`)](https://github.com/0LUCID0/BuildPali/blob/develop/docs/STRUCTURE.md)
