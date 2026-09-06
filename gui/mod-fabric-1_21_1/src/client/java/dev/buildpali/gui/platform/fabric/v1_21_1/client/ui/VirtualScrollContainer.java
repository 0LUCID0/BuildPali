package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * 📦 가상 스크롤 뷰 컨테이너 (VirtualScrollContainer)
 * 대규모 데이터(5,000개 이상의 블록, 스키매틱 목록, NBT 트리)를 렌더링할 때
 * 화면에 실제로 보이는 슬롯(예: 15~20개)만 인스턴스화하고 스크롤 시 데이터를 재활용하는
 * 객체 풀링(Object Pooling) 기술을 적용하여 GC(Garbage Collector) 렉을 완전히 방어한다.
 */
public class VirtualScrollContainer<T> {

    private final int containerWidth;
    private final int containerHeight;
    private final int itemHeight;
    private final int visibleSlotCount;

    private final List<T> dataList = new ArrayList<>();
    private final List<Component> slotPool = new ArrayList<>();
    private final FlowLayout rootContainer;
    private final BiConsumer<Component, T> binder;

    private int currentScrollIndex = 0;

    public VirtualScrollContainer(int width, int height, int itemHeight,
                                  Function<Integer, Component> slotFactory,
                                  BiConsumer<Component, T> binder) {
        this.containerWidth = width;
        this.containerHeight = height;
        this.itemHeight = Math.max(16, itemHeight);
        this.visibleSlotCount = (height / this.itemHeight) + 2; // 여유 슬롯 2개
        this.binder = binder;

        this.rootContainer = Containers.verticalFlow(Sizing.fixed(containerWidth), Sizing.fixed(containerHeight));
        this.rootContainer.padding(Insets.of(2));
        this.rootContainer.gap(2);

        // 1. 보이는 수량만큼만 슬롯 컴포넌트 풀을 사전 생성 (최대 20개 내외)
        for (int i = 0; i < visibleSlotCount; i++) {
            Component slot = slotFactory.apply(i);
            slotPool.add(slot);
            rootContainer.child(slot);
        }
    }

    /**
     * 전체 데이터 소스를 설정하고 가상 뷰포트를 첫 위치로 갱신한다.
     */
    public void setData(List<T> newData) {
        dataList.clear();
        if (newData != null) {
            dataList.addAll(newData);
        }
        setScrollOffset(0);
    }

    /**
     * 스크롤 델타값을 받아 뷰포트 내 슬롯 데이터를 순간 교체한다. (객체 재할당 0개)
     */
    public void scroll(int delta) {
        setScrollOffset(currentScrollIndex + delta);
    }

    /**
     * 특정 인덱스 위치로 스크롤 오프셋을 설정한다.
     */
    public void setScrollOffset(int newIndex) {
        int maxIndex = Math.max(0, dataList.size() - visibleSlotCount);
        this.currentScrollIndex = Math.max(0, Math.min(maxIndex, newIndex));

        // 슬롯 풀에 새로운 데이터 바인딩 (Heap 메모리 할당 없이 데이터만 주입)
        for (int i = 0; i < slotPool.size(); i++) {
            Component slot = slotPool.get(i);
            int dataIndex = currentScrollIndex + i;

            if (dataIndex < dataList.size()) {
                T dataItem = dataList.get(dataIndex);
                if (binder != null) {
                    binder.accept(slot, dataItem);
                }
            } else {
                // 데이터 범위를 벗어난 슬롯은 빈 상태(null)로 안전하게 초기화
                if (binder != null) {
                    binder.accept(slot, null);
                }
            }
        }
    }


    public FlowLayout getContainer() {
        return rootContainer;
    }

    public int getCurrentScrollIndex() {
        return currentScrollIndex;
    }

    public int getTotalItemCount() {
        return dataList.size();
    }
}
