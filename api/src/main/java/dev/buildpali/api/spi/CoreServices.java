package dev.buildpali.api.spi;
import dev.buildpali.api.shape.ShapeRegistry;


import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;

/**
 * Core 모듈이 확장 모듈에 제공하는 서비스 인터페이스.
 *
 * <p>확장 모듈은 이 인터페이스를 통해 core의 기능에 접근한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface CoreServices {

    /**
     * 플레이어의 선택 영역 서비스를 반환한다.
     *
     * @param playerId 플레이어 UUID 문자열
     * @return SelectionService 인스턴스
     */
    SelectionAccess getSelection(String playerId);

    /**
     * 플레이어의 클립보드 서비스를 반환한다.
     *
     * @param playerId 플레이어 UUID 문자열
     * @return ClipboardAccess 인스턴스
     */
    ClipboardAccess getClipboard(String playerId);

    /**
     * 히스토리(undo/redo) 서비스를 반환한다.
     *
     * @return HistoryService 인스턴스
     */
    HistoryService getHistoryService();

    /**
     * 월드에 대한 BatchQueue를 생성한다.
     *
     * @param worldAccess 월드 접근 인터페이스
     * @return BatchQueue 인스턴스
     */
    BatchQueue createBatchQueue(WorldAccess worldAccess);

    /**
     * 명령어 레지스트리를 반환한다.
     *
     * @return CommandRegistry 인스턴스
     */
    CommandRegistry getCommandRegistry();

    /**
     * 브러시 레지스트리를 반환한다.
     *
     * @return BrushRegistry 인스턴스
     */
    BrushRegistry getBrushRegistry();

    /**
     * 스케줄러를 반환한다.
     *
     * @return Scheduler 인스턴스
     */
    Scheduler getScheduler();

    /**
     * 설정 접근 인터페이스를 반환한다.
     *
     * @return ConfigAccess 인스턴스
     */
    ConfigAccess getConfig();

    /**
     * 도형 레지스트리를 반환한다.
     *
     * @return ShapeRegistry 인스턴스
     */
    ShapeRegistry getShapeRegistry();
}

