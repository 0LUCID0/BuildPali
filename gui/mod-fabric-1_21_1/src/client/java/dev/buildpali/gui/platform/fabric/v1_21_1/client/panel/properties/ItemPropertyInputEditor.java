package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties;

import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;

/**
 * 아이템 속성 텍스트/입력 필드 편집기 (ItemPropertyInputEditor)
 * 책임: 편집 중인 필드 상태 관리 및 키보드 타이핑, 백스페이스, 엔터 입력 버퍼 처리 전담
 */
public class ItemPropertyInputEditor {

    public enum EditField {
        NONE, COUNT, DAMAGE, DISPLAY_NAME, LORE, NBT
    }

    private EditField currentEditField = EditField.NONE;
    private int currentLoreIndex = -1;

    private String countInput = "";
    private String damageInput = "";
    private String displayNameInput = "";
    private final List<String> loreInputs = new ArrayList<>();
    private String nbtInput = "";
    private boolean unbreakableInput = false;

    public void clear() {
        currentEditField = EditField.NONE;
        currentLoreIndex = -1;
        countInput = "";
        damageInput = "";
        displayNameInput = "";
        loreInputs.clear();
        nbtInput = "";
        unbreakableInput = false;
    }

    public boolean handleKeyPress(int keyCode, int scanCode, Runnable onApply) {
        if (currentEditField == EditField.NONE) return false;

        // Backspace (GLFW_KEY_BACKSPACE)
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            handleBackspace();
            return true;
        }

        // Enter (GLFW_KEY_ENTER, GLFW_KEY_KP_ENTER) - 적용
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (onApply != null) onApply.run();
            currentEditField = EditField.NONE;
            currentLoreIndex = -1;
            return true;
        }

        return false;
    }

    public boolean handleCharTyped(char chr, int modifiers) {
        if (currentEditField == EditField.NONE) return false;

        switch (currentEditField) {
            case COUNT:
                if (Character.isDigit(chr) && countInput.length() < 3) {
                    countInput += chr;
                    return true;
                }
                break;

            case DAMAGE:
                if (Character.isDigit(chr) && damageInput.length() < 5) {
                    damageInput += chr;
                    return true;
                }
                break;

            case DISPLAY_NAME:
                displayNameInput += chr;
                return true;

            case LORE:
                if (currentLoreIndex >= 0 && currentLoreIndex < loreInputs.size()) {
                    String current = loreInputs.get(currentLoreIndex);
                    loreInputs.set(currentLoreIndex, current + chr);
                    return true;
                }
                break;

            case NBT:
                nbtInput += chr;
                return true;

            default:
                break;
        }

        return false;
    }

    private void handleBackspace() {
        switch (currentEditField) {
            case COUNT:
                if (!countInput.isEmpty()) {
                    countInput = countInput.substring(0, countInput.length() - 1);
                }
                break;

            case DAMAGE:
                if (!damageInput.isEmpty()) {
                    damageInput = damageInput.substring(0, damageInput.length() - 1);
                }
                break;

            case DISPLAY_NAME:
                if (!displayNameInput.isEmpty()) {
                    displayNameInput = displayNameInput.substring(0, displayNameInput.length() - 1);
                }
                break;

            case LORE:
                if (currentLoreIndex >= 0 && currentLoreIndex < loreInputs.size()) {
                    String current = loreInputs.get(currentLoreIndex);
                    if (!current.isEmpty()) {
                        loreInputs.set(currentLoreIndex, current.substring(0, current.length() - 1));
                    }
                }
                break;

            case NBT:
                if (!nbtInput.isEmpty()) {
                    nbtInput = nbtInput.substring(0, nbtInput.length() - 1);
                }
                break;

            default:
                break;
        }
    }

    public static boolean isInField(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    // Getters & Setters
    public EditField getCurrentEditField() { return currentEditField; }
    public void setCurrentEditField(EditField field) { this.currentEditField = field; }

    public int getCurrentLoreIndex() { return currentLoreIndex; }
    public void setCurrentLoreIndex(int index) { this.currentLoreIndex = index; }

    public String getCountInput() { return countInput; }
    public void setCountInput(String countInput) { this.countInput = countInput; }

    public String getDamageInput() { return damageInput; }
    public void setDamageInput(String damageInput) { this.damageInput = damageInput; }

    public String getDisplayNameInput() { return displayNameInput; }
    public void setDisplayNameInput(String displayNameInput) { this.displayNameInput = displayNameInput; }

    public List<String> getLoreInputs() { return loreInputs; }

    public String getNbtInput() { return nbtInput; }
    public void setNbtInput(String nbtInput) { this.nbtInput = nbtInput; }

    public boolean isUnbreakableInput() { return unbreakableInput; }
    public void setUnbreakableInput(boolean unbreakableInput) { this.unbreakableInput = unbreakableInput; }
    public void toggleUnbreakableInput() { this.unbreakableInput = !this.unbreakableInput; }
}
