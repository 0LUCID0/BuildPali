package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.buildpali.gui.common.ai.AiChatMessage;
import dev.buildpali.gui.common.ai.AiChatTurnReducer;
import dev.buildpali.gui.common.ai.AiProjectContext;
import dev.buildpali.gui.common.ai.ProjectObjectRef;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 프로젝트 및 세션 총괄 싱글톤 매니저 (AiProjectManager).
 * 로컬 디스크 (config/buildpali/ai/projects/) 영속화 및 CRUD, 세션 전환을 담당합니다.
 */
public final class AiProjectManager {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-ai-project");
    private static final Path ROOT_DIR = Paths.get("config", "buildpali", "ai", "projects");
    private static final Path PROJECTS_FILE = ROOT_DIR.resolve("projects.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final AiProjectManager INSTANCE = new AiProjectManager();

    private final List<AiProject> projects = new ArrayList<>();
    private String activeProjectId;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    private AiProjectManager() {
        loadFromDisk();
    }

    public static AiProjectManager getInstance() {
        return INSTANCE;
    }

    public void addListener(Runnable listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    public void notifyChanged() {
        for (Runnable r : listeners) {
            try {
                r.run();
            } catch (Exception ex) {
                LOG.debug("Error in AiProjectManager change listener", ex);
            }
        }
    }

    public synchronized List<AiProject> getProjects() {
        return Collections.unmodifiableList(new ArrayList<>(projects));
    }

    public synchronized AiProject getActiveProject() {
        if (projects.isEmpty()) {
            createDefaultProject();
        }
        for (AiProject p : projects) {
            if (p.getId().equals(activeProjectId)) {
                return p;
            }
        }
        activeProjectId = projects.get(0).getId();
        return projects.get(0);
    }

    public synchronized AiSession getActiveSession() {
        AiProject active = getActiveProject();
        return active != null ? active.getActiveSession() : null;
    }

    public synchronized AiProject createProject(String name) {
        AiProject project = new AiProject(UUID.randomUUID().toString(), name);
        projects.add(0, project);
        activeProjectId = project.getId();
        saveToDisk();
        notifyChanged();
        return project;
    }

    public synchronized void selectProject(String projectId) {
        if (projectId != null && !projectId.equals(activeProjectId)) {
            for (AiProject p : projects) {
                if (p.getId().equals(projectId)) {
                    activeProjectId = projectId;
                    saveToDisk();
                    notifyChanged();
                    return;
                }
            }
        }
    }

    public synchronized AiSession createSession(String title) {
        AiProject active = getActiveProject();
        if (active != null) {
            AiSession session = active.createSession(title);
            saveToDisk();
            notifyChanged();
            return session;
        }
        return null;
    }

    public synchronized void selectSession(String sessionId) {
        AiProject active = getActiveProject();
        if (active != null && sessionId != null) {
            active.setActiveSessionId(sessionId);
            saveToDisk();
            notifyChanged();
        }
    }

    public synchronized boolean deleteSession(String sessionId) {
        AiProject active = getActiveProject();
        if (active != null) {
            boolean ok = active.deleteSession(sessionId);
            if (ok) {
                saveToDisk();
                notifyChanged();
            }
            return ok;
        }
        return false;
    }

    public synchronized boolean deleteProject(String projectId) {
        if (projectId == null || projects.size() <= 1) {
            return false;
        }
        boolean ok = projects.removeIf(p -> p.getId().equals(projectId));
        if (ok) {
            if (projectId.equals(activeProjectId)) {
                activeProjectId = projects.get(0).getId();
            }
            // 디스크 정리
            try {
                Path pDir = ROOT_DIR.resolve(projectId);
                if (Files.exists(pDir)) {
                    Files.deleteIfExists(pDir.resolve("sessions.json"));
                    Files.deleteIfExists(pDir);
                }
            } catch (Exception ex) {
                LOG.warn("Failed to delete project folder: {}", projectId, ex);
            }
            saveToDisk();
            notifyChanged();
        }
        return ok;
    }

    private void createDefaultProject() {
        AiProject def = new AiProject(UUID.randomUUID().toString(), "Default Project");
        projects.add(def);
        activeProjectId = def.getId();
    }

    public synchronized void saveToDisk() {
        try {
            Files.createDirectories(ROOT_DIR);
            // 1. Projects metadata
            List<ProjectMetaDto> metaList = new ArrayList<>();
            for (AiProject p : projects) {
                ProjectMetaDto dto = new ProjectMetaDto();
                dto.id = p.getId();
                dto.name = p.getName();
                dto.createdAt = p.getCreatedAt();
                dto.updatedAt = p.getUpdatedAt();
                dto.activeSessionId = p.getActiveSessionId();
                dto.context = p.getContext();
                dto.objects = p.getObjects();
                metaList.add(dto);

                // 2. Individual Project sessions
                Path pDir = ROOT_DIR.resolve(p.getId());
                Files.createDirectories(pDir);
                Path sessionFile = pDir.resolve("sessions.json");
                try (Writer w = Files.newBufferedWriter(sessionFile)) {
                    GSON.toJson(p.getSessions(), w);
                }
            }

            ProjectsIndexDto index = new ProjectsIndexDto();
            index.activeProjectId = activeProjectId;
            index.projects = metaList;
            try (Writer w = Files.newBufferedWriter(PROJECTS_FILE)) {
                GSON.toJson(index, w);
            }
        } catch (Exception ex) {
            LOG.error("Failed to save AI projects to disk", ex);
        }
    }

    public synchronized void loadFromDisk() {
        projects.clear();
        if (!Files.exists(PROJECTS_FILE)) {
            createDefaultProject();
            return;
        }

        try (Reader r = Files.newBufferedReader(PROJECTS_FILE)) {
            ProjectsIndexDto index = GSON.fromJson(r, ProjectsIndexDto.class);
            if (index != null && index.projects != null && !index.projects.isEmpty()) {
                activeProjectId = index.activeProjectId;
                for (ProjectMetaDto dto : index.projects) {
                    AiProject p = new AiProject(dto.id, dto.name);
                    p.setCreatedAt(dto.createdAt);
                    p.setUpdatedAt(dto.updatedAt);
                    p.setContext(dto.context);
                    if (dto.objects != null) {
                        for (ProjectObjectRef o : dto.objects) p.addObject(o);
                    }

                    // 개별 세션 파일 로드
                    Path sessionFile = ROOT_DIR.resolve(p.getId()).resolve("sessions.json");
                    if (Files.exists(sessionFile)) {
                        try (Reader sReader = Files.newBufferedReader(sessionFile)) {
                            List<AiSession> loadedSessions = GSON.fromJson(sReader, new TypeToken<ArrayList<AiSession>>() {}.getType());
                            if (loadedSessions != null && !loadedSessions.isEmpty()) {
                                for (AiSession s : loadedSessions) {
                                    s.setMessages(AiChatTurnReducer.clearStaleThinking(s.getMessages()));
                                }
                                p.setSessions(loadedSessions, dto.activeSessionId);
                            }
                        }
                    }
                    p.ensureActiveSession();
                    projects.add(p);
                }
            }
        } catch (Exception ex) {
            LOG.error("Failed to load AI projects from disk", ex);
        }

        if (projects.isEmpty()) {
            createDefaultProject();
        }
    }

    private static class ProjectsIndexDto {
        String activeProjectId;
        List<ProjectMetaDto> projects;
    }

    private static class ProjectMetaDto {
        String id;
        String name;
        long createdAt;
        long updatedAt;
        String activeSessionId;
        AiProjectContext context;
        List<ProjectObjectRef> objects;
    }
}
