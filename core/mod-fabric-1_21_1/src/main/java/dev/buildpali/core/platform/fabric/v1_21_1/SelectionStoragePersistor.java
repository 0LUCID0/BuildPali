package dev.buildpali.core.platform.fabric.v1_21_1;

import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionStorage;
import java.nio.file.Path;
import java.util.Map;

/**
 * Lightweight placeholder persistor delegating to SelectionStorage static helpers.
 */
public class SelectionStoragePersistor {

    private final Path file;

    public SelectionStoragePersistor() {
        this.file = null;
    }

    public SelectionStoragePersistor(Path file) {
        this.file = file;
    }

    public void saveAll(Map<String, SelectionStorage.PersistedSelection> data) {
        if (file != null) SelectionStorage.save(file, data);
    }

    public Map<String, SelectionStorage.PersistedSelection> loadAll() {
        if (file != null) return SelectionStorage.load(file);
        return java.util.Collections.emptyMap();
    }
}
