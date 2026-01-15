# 다중 진행률(ProgressDisplay) 구현

> 최종 업데이트: 2025-12-31

동시에 여러 작업이 실행될 때 플레이어에게 진행률을 한 화면에 모아서 보여주는 시스템입니다. 기본 구현은 스코어보드(UI) 기반이며, 최대 3개 작업까지 표시합니다.

---

## 개요
- 작업별 진행률/블록 수/속도를 HUD에 표시.
- 여러 작업이 있을 때 리스트 형태로 정렬해 가시성 확보.
- 플레이어 연결/해제 시 HUD 정리.

---

## API 인터페이스
**위치**: `api/src/main/java/dev/buildpali/api/ui/ProgressDisplay.java`
```java
public interface ProgressDisplay {
    void showProgress(String playerId, List<JobProgress> jobs);
    void updateJob(String playerId, String jobId,
                   double progress, int completed, int total, int speed);
    void removeJob(String playerId, String jobId);
    void clearProgress(String playerId);
}
```

### Fabric 구현
**위치**: `core/mod-fabric-1_21_1/.../ui/ScoreboardProgressDisplay.java`

스코어보드에 다음 형식으로 표기:
```
━━ BuildPali ━━
sphere   ███░░ 67%
cyl      ██░░░ 33%
pyramid  █░░░░ 15%
```
- 100ms마다 갱신(예시), 작업 완료/취소 시 항목 제거.
- 플레이어당 최대 3개 작업 표시(필요 시 확장 가능).

---

## 동작 흐름
1. 서버 시작 시 `ScoreboardProgressDisplay` 초기화.
2. 커맨드가 작업을 등록할 때 `updateJob(...)`으로 HUD에 추가.
3. 진행 중 주기적으로 `updateJob(...)` 호출해 진행률/속도 업데이트.
4. 완료/취소 시 `removeJob(...)` 호출해 HUD에서 제거.
5. 플레이어가 로그아웃하면 `onPlayerDisconnect`로 HUD 정리.

### 코드 스니펫
```java
// 서버 라이프사이클
ServerLifecycleEvents.SERVER_STARTING.register(server ->
    progressDisplay = new ScoreboardProgressDisplay(server));
ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
    if (progressDisplay != null) progressDisplay.shutdown();
});
ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
    if (progressDisplay != null) {
        progressDisplay.onPlayerDisconnect(handler.getPlayer().getUuidAsString());
    }
});

// 작업 등록/업데이트/제거 예시
void registerJob(String jobId, String jobName) {
    activeJobProgress.put(jobId, new JobProgress(jobName));
    var display = BuildPaliCoreFabricMod.getProgressDisplay();
    if (display != null) display.updateJob(playerId, jobId, 0, 0, 0, 0);
}

void updateJobProgress(String jobId, double progress, int completed, int total, int speed) {
    var display = BuildPaliCoreFabricMod.getProgressDisplay();
    if (display != null) display.updateJob(playerId, jobId, progress, completed, total, speed);
}

void removeJob(String jobId) {
    var display = BuildPaliCoreFabricMod.getProgressDisplay();
    if (display != null) display.removeJob(playerId, jobId);
}
```

---

## 화면 예시
- 진행 중:
```
━━ BuildPali ━━
sphere   ███░░ 67%
cyl      ██░░░ 33%
```
- 단일 작업:
```
━━ BuildPali ━━
sphere   ███░░ 67%
```
- 다수 작업(최대 3개):
```
━━ BuildPali ━━
sphere   ███░░ 67%
cyl      ██░░░ 33%
pyramid  █░░░░ 15%
```

---

## 참고
- `WORK_QUEUE_IMPL.md` – 동시 작업 제한/대기열
- `ASYNC_EDIT_IMPL.md` – 비동기 편집 파이프라인
- `COMPLETION_TIME_IMPL.md` – 소요 시간 메시지
- `AUTO_PERFORMANCE_IMPL.md` – 자동 속도 조절
