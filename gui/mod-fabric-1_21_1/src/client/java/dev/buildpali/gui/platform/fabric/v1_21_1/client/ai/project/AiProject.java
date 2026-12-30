package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project;

import dev.buildpali.gui.common.ai.AiProjectContext;
import dev.buildpali.gui.common.ai.ProjectObjectRef;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * 프로젝트 단위 작업 공간 (AiProject).
 * 복수의 세션(Thread)과 고유 건축 컨텍스트(BBox, 스타일, 오브젝트 참조)를 소유합니다.
 */
public class AiProject {

    private String id;
    private String name;
    private long createdAt;
    private long updatedAt;
    private String activeSessionId;
    private AiProjectContext context = new AiProjectContext();
    private final List<ProjectObjectRef> objects = new ArrayList<>();
    private final List<AiSession> sessions = new ArrayList<>();

    public AiProject() {
        this.id = UUID.randomUUID().toString();
        this.name = "Default Project";
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = this.createdAt;
        ensureActiveSession();
    }

    public AiProject(String id, String name) {
        this.id = id != null ? id : UUID.randomUUID().toString();
        this.name = name != null && !name.isBlank() ? name : "Default Project";
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = this.createdAt;
        ensureActiveSession();
    }

    public void ensureActiveSession() {
        if (sessions.isEmpty()) {
            AiSession first = new AiSession();
            sessions.add(first);
            activeSessionId = first.getId();
        } else if (activeSessionId == null || getActiveSession() == null) {
            activeSessionId = sessions.get(0).getId();
        }
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) {
        this.name = name != null && !name.isBlank() ? name : "Project";
        this.updatedAt = System.currentTimeMillis();
    }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public String getActiveSessionId() { return activeSessionId; }
    public void setActiveSessionId(String activeSessionId) {
        this.activeSessionId = activeSessionId;
        this.updatedAt = System.currentTimeMillis();
    }

    public AiProjectContext getContext() { return context; }
    public void setContext(AiProjectContext context) {
        this.context = context != null ? context : new AiProjectContext();
        this.updatedAt = System.currentTimeMillis();
    }

    public synchronized List<ProjectObjectRef> getObjects() {
        return Collections.unmodifiableList(new ArrayList<>(objects));
    }

    public synchronized void addObject(ProjectObjectRef obj) {
        if (obj != null) {
            objects.removeIf(o -> o.getId().equals(obj.getId()));
            objects.add(obj);
            this.updatedAt = System.currentTimeMillis();
        }
    }

    public synchronized void removeObject(String objectId) {
        if (objectId != null) {
            objects.removeIf(o -> o.getId().equals(objectId));
            this.updatedAt = System.currentTimeMillis();
        }
    }

    public synchronized List<AiSession> getSessions() {
        return Collections.unmodifiableList(new ArrayList<>(sessions));
    }

    public synchronized void setSessions(List<AiSession> newSessions, String activeId) {
        sessions.clear();
        if (newSessions != null && !newSessions.isEmpty()) {
            sessions.addAll(newSessions);
        }
        ensureActiveSession();
        if (activeId != null) {
            for (AiSession s : sessions) {
                if (s.getId().equals(activeId)) {
                    this.activeSessionId = activeId;
                    break;
                }
            }
        }
        this.updatedAt = System.currentTimeMillis();
    }

    public synchronized AiSession getActiveSession() {
        if (activeSessionId == null && !sessions.isEmpty()) {
            activeSessionId = sessions.get(0).getId();
        }
        for (AiSession s : sessions) {
            if (s.getId().equals(activeSessionId)) {
                return s;
            }
        }
        return sessions.isEmpty() ? null : sessions.get(0);
    }

    public synchronized AiSession createSession(String title) {
        AiSession session = new AiSession(UUID.randomUUID().toString(), title);
        sessions.add(0, session); // 신규 세션을 최상단에 배치
        activeSessionId = session.getId();
        this.updatedAt = System.currentTimeMillis();
        return session;
    }

    public synchronized boolean deleteSession(String sessionId) {
        if (sessionId == null || sessions.size() <= 1) {
            // 최소 1개의 세션은 항상 유지
            return false;
        }
        boolean removed = sessions.removeIf(s -> s.getId().equals(sessionId));
        if (removed) {
            if (sessionId.equals(activeSessionId)) {
                activeSessionId = sessions.get(0).getId();
            }
            this.updatedAt = System.currentTimeMillis();
        }
        return removed;
    }
}
