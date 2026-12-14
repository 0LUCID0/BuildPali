package dev.buildpali.core.logic.history;

/**
 * Selects where committed edit history steps live between in-memory speed and disk persistence.
 */
public enum HistoryStorageMode {
    MEMORY,
    HYBRID,
    DISK
}
