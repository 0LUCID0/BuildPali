package dev.buildpali.ai.logic.pipeline;

import java.util.*;

/**
 * 모듈 실행 결과: 실행할 명령 목록 + 다음 모듈에 넘길 아티팩트 + 메모/주석.
 */
public final class ModuleResult {

    private final String moduleId;
    private final List<String> commands;
    private final Map<String, ModuleArtifact> artifacts;
    private final List<String> notes;
    private final String rawResponse;
    private final boolean success;
    private final String errorMessage;

    private ModuleResult(String moduleId, List<String> commands,
                         Map<String, ModuleArtifact> artifacts, List<String> notes,
                         String rawResponse, boolean success, String errorMessage) {
        this.moduleId = moduleId == null ? "" : moduleId;
        this.commands = commands == null ? Collections.<String>emptyList() : Collections.unmodifiableList(new ArrayList<>(commands));
        this.artifacts = artifacts == null ? Collections.<String, ModuleArtifact>emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(artifacts));
        this.notes = notes == null ? Collections.<String>emptyList() : Collections.unmodifiableList(new ArrayList<>(notes));
        this.rawResponse = rawResponse == null ? "" : rawResponse;
        this.success = success;
        this.errorMessage = errorMessage == null ? "" : errorMessage;
    }

    public String moduleId() { return moduleId; }
    public List<String> commands() { return commands; }
    public Map<String, ModuleArtifact> artifacts() { return artifacts; }
    public List<String> notes() { return notes; }
    public String rawResponse() { return rawResponse; }
    public boolean success() { return success; }
    public String errorMessage() { return errorMessage; }

    public static Builder builder(String moduleId) {
        return new Builder(moduleId);
    }

    public static ModuleResult failure(String moduleId, String errorMessage) {
        return new Builder(moduleId).success(false).errorMessage(errorMessage).build();
    }

    public static final class Builder {
        private final String moduleId;
        private List<String> commands = new ArrayList<>();
        private Map<String, ModuleArtifact> artifacts = new LinkedHashMap<>();
        private List<String> notes = new ArrayList<>();
        private String rawResponse = "";
        private boolean success = true;
        private String errorMessage = "";

        public Builder(String moduleId) { this.moduleId = moduleId; }

        public Builder commands(List<String> v) { this.commands = v; return this; }
        public Builder addCommand(String c) { this.commands.add(c); return this; }
        public Builder artifact(String key, ModuleArtifact a) { this.artifacts.put(key, a); return this; }
        public Builder note(String n) { this.notes.add(n); return this; }
        public Builder rawResponse(String r) { this.rawResponse = r; return this; }
        public Builder success(boolean s) { this.success = s; return this; }
        public Builder errorMessage(String m) { this.errorMessage = m; return this; }

        public ModuleResult build() {
            return new ModuleResult(moduleId, commands, artifacts, notes, rawResponse, success, errorMessage);
        }
    }
}

