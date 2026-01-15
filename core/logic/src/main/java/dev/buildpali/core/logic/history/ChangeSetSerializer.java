package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;

import java.io.IOException;
import java.nio.file.Path;

interface ChangeSetSerializer {
    void append(Path file, ChangeSet changeSet, boolean undo) throws IOException;
    ChangeSet poll(Path file, boolean undo) throws IOException;
}

