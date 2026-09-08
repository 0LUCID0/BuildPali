package dev.buildpali.gui.platform.fabric.v1_21_1.client.component;

import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.validation.FormInputValidator;

/**
 * 유효성 검사 피드백이 포함된 TextBox 컴포넌트.
 * - 입력 시 실시간 검증
 * - 배경색으로 상태 표시 (valid/warning/error)
 * - 옵션으로 자동완성 제안 표시
 */
public class ValidatedTextBoxComponent extends TextBoxComponent {

    private FormInputValidator.ValidationResult lastValidation;
    private String validationType;  // "block", "biome", "free"
    private boolean showSuggestions = true;

    public ValidatedTextBoxComponent(Sizing sizing, String type) {
        super(sizing);
        this.validationType = type;
        this.lastValidation = FormInputValidator.ValidationResult.ok();
    }

    /**
     * Block 검증과 함께 TextBox 생성.
     */
    public static ValidatedTextBoxComponent forBlock(Sizing sizing) {
        return new ValidatedTextBoxComponent(sizing, "block");
    }

    /**
     * Biome 검증과 함께 TextBox 생성.
     */
    public static ValidatedTextBoxComponent forBiome(Sizing sizing) {
        return new ValidatedTextBoxComponent(sizing, "biome");
    }

    /**
     * Radius 검증과 함께 TextBox 생성.
     */
    public static ValidatedTextBoxComponent forRadius(Sizing sizing) {
        return new ValidatedTextBoxComponent(sizing, "radius");
    }

    /**
     * 입력값 변경 시 자동 검증.
     */
    public void setupAutoValidation() {
        this.onChanged().subscribe(newValue -> validateAndUpdate(newValue));
    }

    /**
     * 검증 수행 및 UI 업데이트.
     */
    private void validateAndUpdate(String input) {
        switch (validationType) {
            case "block" -> this.lastValidation = FormInputValidator.validateBlock(input);
            case "biome" -> this.lastValidation = FormInputValidator.validateBiome(input);
            case "radius" -> this.lastValidation = FormInputValidator.validateRadiusString(input);
            default -> this.lastValidation = FormInputValidator.ValidationResult.ok();
        }

        // UI 업데이트 (배경색 변경 등은 owo-lib 스타일 시스템 사용 권장)
        // 여기서는 상태 저장만 수행
    }

    /**
     * 마지막 검증 결과 조회.
     */
    public FormInputValidator.ValidationResult getLastValidation() {
        return this.lastValidation;
    }

    /**
     * 검증 상태 조회 (boolean).
     */
    public boolean isValid() {
        return this.lastValidation.valid;
    }

    /**
     * 오류 메시지 조회.
     */
    public String getErrorMessage() {
        return this.lastValidation.errorMessage;
    }

    /**
     * 제안 조회.
     */
    public String getSuggestion() {
        return this.lastValidation.suggestion;
    }

    /**
     * 유효성 검사 타입 조회.
     */
    public String getValidationType() {
        return this.validationType;
    }

    /**
     * 검증 타입 변경 (동적 사용 시).
     */
    public void setValidationType(String type) {
        this.validationType = type;
    }

    /**
     * 자동완성 제안 활성화/비활성화.
     */
    public void setShowSuggestions(boolean show) {
        this.showSuggestions = show;
    }

    /**
     * 제안을 현재 입력으로 설정 (사용자가 제안 클릭 시 호출).
     */
    public void applySuggestion() {
        if (this.lastValidation != null && this.lastValidation.suggestion != null) {
            this.setText(this.lastValidation.suggestion);
            validateAndUpdate(this.lastValidation.suggestion);
        }
    }

    /**
     * 입력값을 자동 정정 (엄격한 모드).
     */
    public void autoCorrect() {
        String currentText = this.getText();
        String corrected = currentText;

        switch (validationType) {
            case "block" -> corrected = FormInputValidator.autocorrectBlock(currentText);
            case "biome" -> corrected = FormInputValidator.autocorrectBiome(currentText);
            case "radius" -> {
                try {
                    int radius = Integer.parseInt(currentText);
                    corrected = String.valueOf(FormInputValidator.autocorrectRadius(radius));
                } catch (NumberFormatException e) {
                    corrected = "5";
                }
            }
        }

        if (!corrected.equals(currentText)) {
            this.setText(corrected);
            validateAndUpdate(corrected);
        }
    }

    /**
     * 검증 상태 색상 코드 조회 (UI 렌더링용).
     * 0xAARRGGBB 형식
     */
    public int getStatusColor() {
        return switch (this.lastValidation.type) {
            case VALID -> 0xFF90EE90;    // Light green
            case WARNING -> 0xFFFFD700;  // Gold
            case ERROR -> 0xFFFF6B6B;    // Red
        };
    }

    /**
     * 상태 아이콘 텍스트 (UI 표시용).
     */
    public String getStatusIcon() {
        return switch (this.lastValidation.type) {
            case VALID -> "✓";
            case WARNING -> "⚠";
            case ERROR -> "✗";
        };
    }

    /**
     * Tooltip 텍스트 구성.
     */
    public Text getStatusTooltip() {
        if (this.lastValidation.valid) {
            return Text.translatable("gui.validated.valid");
        }

        StringBuilder sb = new StringBuilder();
        if (this.lastValidation.errorMessage != null) {
            sb.append(this.lastValidation.errorMessage);
        }
        if (this.lastValidation.suggestion != null) {
            if (sb.length() > 0) sb.append(" | ");
            sb.append(Text.translatable("gui.validated.suggestion_prefix").getString()).append(this.lastValidation.suggestion);
        }

        return Text.literal(sb.toString());
    }
}

