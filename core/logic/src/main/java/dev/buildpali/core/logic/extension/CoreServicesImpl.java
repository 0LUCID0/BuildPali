package dev.buildpali.core.logic.extension;

import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.shape.ShapeRegistry;
import dev.buildpali.api.spi.BrushRegistry;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.ConfigAccess;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.spi.SelectionAccess;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * CoreServices의 기본 구현체.
 *
 * <p>Platform 모듈에서 실제 구현체를 제공하고, 이 클래스는 그것들을 위임한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class CoreServicesImpl implements CoreServices {

    private final Map<String, SelectionAccess> selectionMap = new HashMap<>();
    private final Map<String, ClipboardAccess> clipboardMap = new HashMap<>();

    private Function<String, SelectionAccess> selectionProvider;
    private Function<String, ClipboardAccess> clipboardProvider;
    private Supplier<HistoryService> historyProvider;
    private Function<WorldAccess, BatchQueue> batchQueueFactory;
    private Supplier<CommandRegistry> commandRegistryProvider;
    private Supplier<BrushRegistry> brushRegistryProvider;
    private Supplier<Scheduler> schedulerProvider;
    private Supplier<ConfigAccess> configProvider;
    private Supplier<ShapeRegistry> shapeRegistryProvider;

    /**
     * Selection 제공자를 설정한다.
     */
    public void setSelectionProvider(Function<String, SelectionAccess> provider) {
        this.selectionProvider = provider;
    }

    /**
     * History 서비스 제공자를 설정한다.
     */
    public void setHistoryProvider(Supplier<HistoryService> provider) {
        this.historyProvider = provider;
    }

    @Override
    public SelectionAccess getSelection(String playerId) {
        if (selectionProvider != null) {
            return selectionProvider.apply(playerId);
        }
        return selectionMap.get(playerId);
    }

    @Override
    public ClipboardAccess getClipboard(String playerId) {
        if (clipboardProvider != null) {
            return clipboardProvider.apply(playerId);
        }
        return clipboardMap.get(playerId);
    }

    @Override
    public HistoryService getHistoryService() {
        return historyProvider != null ? historyProvider.get() : null;
    }

    @Override
    public BatchQueue createBatchQueue(WorldAccess worldAccess) {
        return batchQueueFactory != null ? batchQueueFactory.apply(worldAccess) : null;
    }

    @Override
    public CommandRegistry getCommandRegistry() {
        return commandRegistryProvider != null ? commandRegistryProvider.get() : null;
    }

    @Override
    public BrushRegistry getBrushRegistry() {
        return brushRegistryProvider != null ? brushRegistryProvider.get() : null;
    }

    @Override
    public Scheduler getScheduler() {
        return schedulerProvider != null ? schedulerProvider.get() : null;
    }

    @Override
    public ConfigAccess getConfig() {
        return configProvider != null ? configProvider.get() : null;
    }

    @Override
    public ShapeRegistry getShapeRegistry() {
        return shapeRegistryProvider != null ? shapeRegistryProvider.get() : null;
    }
}

