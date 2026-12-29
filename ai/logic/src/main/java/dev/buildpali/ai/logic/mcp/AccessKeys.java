package dev.buildpali.ai.logic.mcp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import dev.buildpali.api.io.SafeFiles;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The outside programs players let in, each with a key of its own: whose it is, its name and its {@link AccessLevel}.
 * The file keeps only a hash of each key, so reading it gives nobody a way in.
 */
public final class AccessKeys {

    public static final int MAX_PER_OWNER = 8;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final SecureRandom RANDOM = new SecureRandom();

    /** One program: {@code id} is also the source of its edits in the history. */
    public static final class Entry {
        final String id;
        final String owner;
        final String name;
        final String level;
        final String keyHash;

        Entry(String id, String owner, String name, String level, String keyHash) {
            this.id = id;
            this.owner = owner;
            this.name = name;
            this.level = level;
            this.keyHash = keyHash;
        }

        public UUID id() { return UUID.fromString(id); }
        public UUID owner() { return UUID.fromString(owner); }
        /** Owner and program in one command word: {@code Steve.claude}. */
        public String name() { return name; }
        /** The program alone: {@code claude}. */
        public String program() { return name.substring(name.lastIndexOf('.') + 1); }
        /** An unreadable level gives the least, not the default. */
        public AccessLevel level() {
            AccessLevel l = AccessLevel.of(level);
            return l == null ? AccessLevel.LOOK : l;
        }
    }

    /** A new program and its key, which is shown once and kept nowhere. */
    public static final class Created {
        public final Entry entry;
        public final String key;

        Created(Entry entry, String key) {
            this.entry = entry;
            this.key = key;
        }
    }

    private final Path file;
    private final List<Entry> entries = new ArrayList<>();

    private AccessKeys(Path file) {
        this.file = file;
    }

    /** Reads {@code file}. A file that can't be read is an error: starting empty would delete every key at the next change. */
    public static AccessKeys load(Path file) throws IOException {
        AccessKeys keys = new AccessKeys(file);
        if (!Files.exists(file)) return keys;
        try {
            List<Entry> read = GSON.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8),
                new TypeToken<List<Entry>>() {}.getType());
            if (read != null) {
                for (Entry e : read) {
                    if (e == null || e.name == null || e.keyHash == null) throw new IOException("a key without a name or hash in " + file);
                    e.id();
                    e.owner();
                    keys.entries.add(e);
                }
            }
        } catch (JsonParseException | IllegalArgumentException | NullPointerException e) {
            throw new IOException("unreadable: " + file, e);
        }
        return keys;
    }

    /** Whether {@code name} can name a program: letters, digits, _ and -, at most 24. */
    public static boolean isName(String name) {
        return name != null && name.matches("[A-Za-z0-9_-]{1,24}");
    }

    /** Lets a program in, or returns null when the owner has one of that name or {@link #MAX_PER_OWNER} already. */
    public synchronized Created add(UUID owner, String ownerName, String program, AccessLevel level) throws IOException {
        if (!isName(program)) throw new IllegalArgumentException("not a name: " + program);
        String name = ownerName + "." + program;
        if (ofOwner(owner).size() >= MAX_PER_OWNER || named(name) != null) return null;
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String key = "bp_" + hex(bytes);
        Entry e = new Entry(UUID.randomUUID().toString(), owner.toString(), name, level.word(), hash(key));
        List<Entry> next = new ArrayList<>(entries);
        next.add(e);
        save(next);
        return new Created(e, key);
    }

    /** Changes the level; returns the changed entry, or null when {@code id} is gone. */
    public synchronized Entry setLevel(UUID id, AccessLevel level) throws IOException {
        List<Entry> next = new ArrayList<>(entries);
        for (int i = 0; i < next.size(); i++) {
            Entry e = next.get(i);
            if (!e.id().equals(id)) continue;
            Entry changed = new Entry(e.id, e.owner, e.name, level.word(), e.keyHash);
            next.set(i, changed);
            save(next);
            return changed;
        }
        return null;
    }

    public synchronized boolean remove(UUID id) throws IOException {
        List<Entry> next = new ArrayList<>(entries);
        if (!next.removeIf(e -> e.id().equals(id))) return false;
        save(next);
        return true;
    }

    /** The program that has this key, or null. */
    public synchronized Entry byKey(String key) {
        if (key == null || key.trim().isEmpty()) return null;
        byte[] given = hash(key.trim()).getBytes(StandardCharsets.UTF_8);
        Entry found = null;
        for (Entry e : entries) {
            if (MessageDigest.isEqual(given, e.keyHash.getBytes(StandardCharsets.UTF_8))) found = e;
        }
        return found;
    }

    public synchronized Entry byId(UUID id) {
        for (Entry e : entries) if (e.id().equals(id)) return e;
        return null;
    }

    /** By full name, ignoring case. */
    public synchronized Entry named(String name) {
        for (Entry e : entries) if (e.name.equalsIgnoreCase(name)) return e;
        return null;
    }

    public synchronized List<Entry> ofOwner(UUID owner) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries) if (e.owner().equals(owner)) out.add(e);
        return out;
    }

    public synchronized List<Entry> all() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    /** Written first, then in force: a failed write changes nothing. */
    private void save(List<Entry> next) throws IOException {
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        SafeFiles.write(file, GSON.toJson(next) + "\n");
        entries.clear();
        entries.addAll(next);
    }

    private static String hash(String key) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);   // every Java has SHA-256
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format(Locale.ROOT, "%02x", b & 0xFF));
        return sb.toString();
    }
}
