package dev.buildpali.core.logic.preset;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Unified BuildPali preset pack model ({@code {"buildpali_presets": 1, ...}}) holding user or
 * distributed patterns, masks, deform presets, armor-stand poses, tool settings, command aliases,
 * and macros in one portable JSON bundle (Java 8 compatible for :core:logic).
 */
public final class PresetPack {

    public static final int CURRENT_VERSION = 1;

    private int formatVersion = CURRENT_VERSION;
    private String name = "";
    private String description = "";
    private transient String sourceFile = "";

    private Map<String, String> patterns = new LinkedHashMap<>();
    private Map<String, String> masks = new LinkedHashMap<>();
    private Map<String, Map<String, String>> deform = new LinkedHashMap<>();
    private Map<String, Map<String, String>> poses = new LinkedHashMap<>();
    private Map<String, Map<String, String>> tools = new LinkedHashMap<>();
    private Map<String, String> aliases = new LinkedHashMap<>();
    private Map<String, String> words = new LinkedHashMap<>();
    private Map<String, List<String>> macros = new LinkedHashMap<>();
    /** False when the pack's aliases work only under /bp, not as top-level commands of their own. */
    private boolean rootCommands = true;
    /** The mod that makes this pack start switched off (its commands would stand in for that mod's own); empty for none. */
    private String offWithMod = "";

    public PresetPack() {}

    public PresetPack(String name, String description) {
        this.name = name != null ? name : "";
        this.description = description != null ? description : "";
    }

    public int getFormatVersion() {
        return formatVersion;
    }

    public void setFormatVersion(int formatVersion) {
        this.formatVersion = formatVersion > 0 ? formatVersion : CURRENT_VERSION;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name != null ? name : "";
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description != null ? description : "";
    }

    public String getSourceFile() {
        return sourceFile;
    }

    public void setSourceFile(String sourceFile) {
        this.sourceFile = sourceFile != null ? sourceFile : "";
    }

    public Map<String, String> getPatterns() {
        return patterns;
    }

    public void setPatterns(Map<String, String> patterns) {
        this.patterns = patterns != null ? new LinkedHashMap<>(patterns) : new LinkedHashMap<>();
    }

    public Map<String, String> getMasks() {
        return masks;
    }

    public void setMasks(Map<String, String> masks) {
        this.masks = masks != null ? new LinkedHashMap<>(masks) : new LinkedHashMap<>();
    }

    public Map<String, Map<String, String>> getDeform() {
        return deform;
    }

    public void setDeform(Map<String, Map<String, String>> deform) {
        this.deform = deform != null ? new LinkedHashMap<>(deform) : new LinkedHashMap<>();
    }

    public Map<String, Map<String, String>> getPoses() {
        return poses;
    }

    public void setPoses(Map<String, Map<String, String>> poses) {
        this.poses = poses != null ? new LinkedHashMap<>(poses) : new LinkedHashMap<>();
    }

    public Map<String, Map<String, String>> getTools() {
        return tools;
    }

    public void setTools(Map<String, Map<String, String>> tools) {
        this.tools = tools != null ? new LinkedHashMap<>(tools) : new LinkedHashMap<>();
    }

    public Map<String, String> getAliases() {
        return aliases;
    }

    public void setAliases(Map<String, String> aliases) {
        this.aliases = aliases != null ? new LinkedHashMap<>(aliases) : new LinkedHashMap<>();
    }

    /** Word aliases: a word typed for a keyword argument mapped to the canonical word it stands for ({@code n} = {@code north}). */
    public Map<String, String> getWords() {
        return words;
    }

    public void setWords(Map<String, String> words) {
        this.words = words != null ? new LinkedHashMap<>(words) : new LinkedHashMap<>();
    }

    public Map<String, List<String>> getMacros() {
        return macros;
    }

    public void setMacros(Map<String, List<String>> macros) {
        this.macros = macros != null ? new LinkedHashMap<>(macros) : new LinkedHashMap<>();
    }

    public boolean isRootCommands() {
        return rootCommands;
    }

    public void setRootCommands(boolean rootCommands) {
        this.rootCommands = rootCommands;
    }

    public String getOffWithMod() {
        return offWithMod;
    }

    public void setOffWithMod(String modId) {
        this.offWithMod = modId != null ? modId : "";
    }

    public int totalEntries() {
        return patterns.size() + masks.size() + deform.size() + poses.size()
            + tools.size() + aliases.size() + words.size() + macros.size();
    }

    public String sectionSummary() {
        StringBuilder sb = new StringBuilder();
        appendCount(sb, "patterns", patterns.size());
        appendCount(sb, "masks", masks.size());
        appendCount(sb, "deform", deform.size());
        appendCount(sb, "poses", poses.size());
        appendCount(sb, "tools", tools.size());
        appendCount(sb, "aliases", aliases.size());
        appendCount(sb, "words", words.size());
        appendCount(sb, "macros", macros.size());
        return sb.length() == 0 ? "-" : sb.toString();
    }

    private static void appendCount(StringBuilder sb, String label, int count) {
        if (count <= 0) return;
        if (sb.length() > 0) sb.append(", ");
        sb.append(label).append('=').append(count);
    }

    public Map<String, String> unmodifiablePatterns() {
        return Collections.unmodifiableMap(patterns);
    }
}
