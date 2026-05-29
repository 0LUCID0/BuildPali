package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.state.property.Property;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 인게임 BlockState/NBT 실시간 에디터
 *
 * 기능 10: Inspector Mode
 * - 블록을 꺼내기 전에 방향, 속성 등을 미리 세팅
 * - BlockState 속성 실시간 편집
 */
public class BlockStateInspector {

    private Block inspectedBlock = null;
    private BlockState currentState = null;
    private NbtCompound customNbt = null;

    // 편집 가능한 속성 목록
    private final Map<String, PropertyEditor> propertyEditors = new LinkedHashMap<>();

    public static class PropertyEditor {
        public final Property<?> property;
        public final List<String> allowedValues;
        public String currentValue;

        public PropertyEditor(Property<?> property, BlockState state) {
            this.property = property;
            this.allowedValues = new ArrayList<>();

            // 허용된 값 수집
            for (Comparable<?> value : property.getValues()) {
                allowedValues.add(value.toString());
            }

            // 현재 값
            this.currentValue = state.get(property).toString();
        }

        /**
         * 다음 값으로 순환
         */
        public void cycleValue() {
            int index = allowedValues.indexOf(currentValue);
            index = (index + 1) % allowedValues.size();
            currentValue = allowedValues.get(index);
        }

        /**
         * 특정 값으로 설정
         */
        public void setValue(String value) {
            if (allowedValues.contains(value)) {
                currentValue = value;
            }
        }

        /**
         * 속성 이름
         */
        public String getName() {
            return property.getName();
        }
    }

    /**
     * 블록 검사 시작
     */
    public void inspect(Block block) {
        if (block == null) {
            clear();
            return;
        }

        this.inspectedBlock = block;
        this.currentState = block.getDefaultState();
        this.customNbt = new NbtCompound();

        // 속성 에디터 생성
        propertyEditors.clear();
        for (Property<?> property : currentState.getProperties()) {
            propertyEditors.put(property.getName(), new PropertyEditor(property, currentState));
        }
    }

    /**
     * 검사 중인 블록
     */
    public Block getInspectedBlock() {
        return inspectedBlock;
    }

    /**
     * 현재 상태
     */
    public BlockState getCurrentState() {
        return applyEditorValues();
    }

    /**
     * 속성 에디터 목록
     */
    public List<PropertyEditor> getPropertyEditors() {
        return new ArrayList<>(propertyEditors.values());
    }

    /**
     * 특정 속성 에디터
     */
    public PropertyEditor getPropertyEditor(String propertyName) {
        return propertyEditors.get(propertyName);
    }

    /**
     * 속성 값 변경
     */
    public void setPropertyValue(String propertyName, String value) {
        PropertyEditor editor = propertyEditors.get(propertyName);
        if (editor != null) {
            editor.setValue(value);
        }
    }

    /**
     * 속성 값 순환
     */
    public void cyclePropertyValue(String propertyName) {
        PropertyEditor editor = propertyEditors.get(propertyName);
        if (editor != null) {
            editor.cycleValue();
        }
    }

    /**
     * 에디터 값을 BlockState에 적용
     */
    private BlockState applyEditorValues() {
        if (inspectedBlock == null) return null;

        BlockState state = inspectedBlock.getDefaultState();

        for (PropertyEditor editor : propertyEditors.values()) {
            state = applyPropertyValue(state, editor.property, editor.currentValue);
        }

        return state;
    }

    /**
     * 속성 값 적용 (제네릭 처리)
     */
    @SuppressWarnings("unchecked")
    private <T extends Comparable<T>> BlockState applyPropertyValue(
            BlockState state, Property<T> property, String valueStr) {

        for (T value : property.getValues()) {
            if (value.toString().equals(valueStr)) {
                return state.with(property, value);
            }
        }

        return state;
    }

    /**
     * NBT 데이터 설정
     */
    public void setNbt(NbtCompound nbt) {
        this.customNbt = nbt != null ? nbt.copy() : new NbtCompound();
    }

    /**
     * NBT 데이터 가져오기
     */
    public NbtCompound getNbt() {
        return customNbt != null ? customNbt.copy() : new NbtCompound();
    }

    /**
     * 검사 종료
     */
    public void clear() {
        inspectedBlock = null;
        currentState = null;
        customNbt = null;
        propertyEditors.clear();
    }

    /**
     * 검사 중인지 확인
     */
    public boolean isInspecting() {
        return inspectedBlock != null;
    }

    /**
     * 일반적인 속성들에 대한 편의 메서드
     */

    /**
     * 방향(Facing) 설정
     */
    public void setFacing(String direction) {
        setPropertyValue("facing", direction);
    }

    /**
     * 축(Axis) 설정
     */
    public void setAxis(String axis) {
        setPropertyValue("axis", axis);
    }

    /**
     * 전원(Powered) 설정
     */
    public void setPowered(boolean powered) {
        setPropertyValue("powered", String.valueOf(powered));
    }

    /**
     * 물 침수(Waterlogged) 설정
     */
    public void setWaterlogged(boolean waterlogged) {
        setPropertyValue("waterlogged", String.valueOf(waterlogged));
    }

    /**
     * 켜짐/꺼짐(Lit) 설정
     */
    public void setLit(boolean lit) {
        setPropertyValue("lit", String.valueOf(lit));
    }

    /**
     * 속성 정보 문자열 생성
     */
    public String getPropertiesString() {
        if (!isInspecting()) return "";

        StringBuilder sb = new StringBuilder();
        BlockState state = getCurrentState();

        for (Property<?> property : state.getProperties()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(property.getName())
              .append("=")
              .append(state.get(property).toString());
        }

        return sb.toString();
    }

    /**
     * 프리셋 적용
     */
    public void applyPreset(InspectorPreset preset) {
        if (!isInspecting()) return;

        switch (preset) {
            case NORTH_FACING:
                setFacing("north");
                break;
            case SOUTH_FACING:
                setFacing("south");
                break;
            case EAST_FACING:
                setFacing("east");
                break;
            case WEST_FACING:
                setFacing("west");
                break;
            case UP_FACING:
                setFacing("up");
                break;
            case DOWN_FACING:
                setFacing("down");
                break;
            case WATERLOGGED:
                setWaterlogged(true);
                break;
            case NOT_WATERLOGGED:
                setWaterlogged(false);
                break;
            case POWERED:
                setPowered(true);
                break;
            case UNPOWERED:
                setPowered(false);
                break;
            case LIT:
                setLit(true);
                break;
            case UNLIT:
                setLit(false);
                break;
        }
    }

    public enum InspectorPreset {
        NORTH_FACING("북쪽 향함"),
        SOUTH_FACING("남쪽 향함"),
        EAST_FACING("동쪽 향함"),
        WEST_FACING("서쪽 향함"),
        UP_FACING("위쪽 향함"),
        DOWN_FACING("아래쪽 향함"),
        WATERLOGGED("물 침수"),
        NOT_WATERLOGGED("물 없음"),
        POWERED("전원 켜짐"),
        UNPOWERED("전원 꺼짐"),
        LIT("불 켜짐"),
        UNLIT("불 꺼짐");

        public final String displayName;

        InspectorPreset(String displayName) {
            this.displayName = displayName;
        }
    }
}

