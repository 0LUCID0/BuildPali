package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Writes undo or redo steps that overflow memory to a per-source file and reads the latest one back, for {@link HistoryStore}.
 */
interface ChangeSetSerializer {
    void append(Path file, ChangeSet changeSet, boolean undo) throws IOException;
    ChangeSet poll(Path file, boolean undo) throws IOException;
}

