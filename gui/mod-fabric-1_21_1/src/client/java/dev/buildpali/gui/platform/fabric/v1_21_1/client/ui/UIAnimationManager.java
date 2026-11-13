package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/**
 * UI 애니메이션 관리 모듈
 * Axiom 스타일의 부드러운 애니메이션 구현
 */
public class UIAnimationManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-animation");

    /**
     * 애니메이션 상태 추적
     */
    private static class AnimationState {
        long startTime;
        int duration;
        AnimationType type;
        boolean isActive;

        AnimationState(int duration, AnimationType type) {
            this.startTime = System.currentTimeMillis();
            this.duration = duration;
            this.type = type;
            this.isActive = true;
        }

        float getProgress() {
            long elapsed = System.currentTimeMillis() - startTime;
            float progress = (float) elapsed / duration;
            return Math.min(progress, 1.0f);
        }

        boolean isFinished() {
            return getProgress() >= 1.0f;
        }
    }

    public enum AnimationType {
        FADE_IN,        // 페이드 인
        FADE_OUT,       // 페이드 아웃
        SLIDE_IN_LEFT,  // 좌측에서 슬라이드
        SLIDE_IN_RIGHT, // 우측에서 슬라이드
        SLIDE_OUT_LEFT, // 좌측으로 슬라이드
        SLIDE_OUT_RIGHT,// 우측으로 슬라이드
        SCALE_UP,       // 확대
        SCALE_DOWN,     // 축소
        RIPPLE          // 리플 효과
    }

    private static final Map<String, AnimationState> activeAnimations = new HashMap<>();

    /**
     * 페이드 인 애니메이션 시작
     */
    public static void startFadeIn(String animationKey, int duration) {
        activeAnimations.put(animationKey, new AnimationState(duration, AnimationType.FADE_IN));
        LOGGER.debug("Started FADE_IN animation: {}", animationKey);
    }

    /**
     * 페이드 아웃 애니메이션 시작
     */
    public static void startFadeOut(String animationKey, int duration) {
        activeAnimations.put(animationKey, new AnimationState(duration, AnimationType.FADE_OUT));
        LOGGER.debug("Started FADE_OUT animation: {}", animationKey);
    }

    /**
     * 슬라이드 인 애니메이션 시작 (좌측)
     */
    public static void startSlideInLeft(String animationKey, int duration) {
        activeAnimations.put(animationKey, new AnimationState(duration, AnimationType.SLIDE_IN_LEFT));
        LOGGER.debug("Started SLIDE_IN_LEFT animation: {}", animationKey);
    }

    /**
     * 슬라이드 인 애니메이션 시작 (우측)
     */
    public static void startSlideInRight(String animationKey, int duration) {
        activeAnimations.put(animationKey, new AnimationState(duration, AnimationType.SLIDE_IN_RIGHT));
        LOGGER.debug("Started SLIDE_IN_RIGHT animation: {}", animationKey);
    }

    /**
     * 슬라이드 아웃 애니메이션 시작 (좌측)
     */
    public static void startSlideOutLeft(String animationKey, int duration) {
        activeAnimations.put(animationKey, new AnimationState(duration, AnimationType.SLIDE_OUT_LEFT));
        LOGGER.debug("Started SLIDE_OUT_LEFT animation: {}", animationKey);
    }

    /**
     * 슬라이드 아웃 애니메이션 시작 (우측)
     */
    public static void startSlideOutRight(String animationKey, int duration) {
        activeAnimations.put(animationKey, new AnimationState(duration, AnimationType.SLIDE_OUT_RIGHT));
        LOGGER.debug("Started SLIDE_OUT_RIGHT animation: {}", animationKey);
    }

    /**
     * 확대 애니메이션 시작
     */
    public static void startScaleUp(String animationKey, int duration) {
        activeAnimations.put(animationKey, new AnimationState(duration, AnimationType.SCALE_UP));
        LOGGER.debug("Started SCALE_UP animation: {}", animationKey);
    }

    /**
     * 축소 애니메이션 시작
     */
    public static void startScaleDown(String animationKey, int duration) {
        activeAnimations.put(animationKey, new AnimationState(duration, AnimationType.SCALE_DOWN));
        LOGGER.debug("Started SCALE_DOWN animation: {}", animationKey);
    }

    /**
     * 리플 효과 시작
     */
    public static void startRipple(String animationKey, int duration) {
        activeAnimations.put(animationKey, new AnimationState(duration, AnimationType.RIPPLE));
        LOGGER.debug("Started RIPPLE animation: {}", animationKey);
    }

    /**
     * 애니메이션 진행률 가져오기
     */
    public static float getProgress(String animationKey) {
        AnimationState state = activeAnimations.get(animationKey);
        if (state == null) {
            return 0.0f;
        }

        if (state.isFinished()) {
            activeAnimations.remove(animationKey);
            return 1.0f;
        }

        return state.getProgress();
    }

    /**
     * 애니메이션 유형 가져오기
     */
    public static AnimationType getAnimationType(String animationKey) {
        AnimationState state = activeAnimations.get(animationKey);
        return state != null ? state.type : null;
    }

    /**
     * 애니메이션이 활성화되어 있는지 확인
     */
    public static boolean isAnimating(String animationKey) {
        AnimationState state = activeAnimations.get(animationKey);
        return state != null && !state.isFinished();
    }

    /**
     * 애니메이션 취소
     */
    public static void cancelAnimation(String animationKey) {
        activeAnimations.remove(animationKey);
        LOGGER.debug("Cancelled animation: {}", animationKey);
    }

    /**
     * 모든 애니메이션 취소
     */
    public static void cancelAllAnimations() {
        activeAnimations.clear();
        LOGGER.debug("Cancelled all animations");
    }

    /**
     * 페이드 값 계산 (0.0 ~ 1.0)
     */
    public static float calculateFade(String animationKey) {
        AnimationType type = getAnimationType(animationKey);
        if (type == null) return 1.0f;

        float progress = getProgress(animationKey);

        return switch (type) {
            case FADE_IN -> easeOut(progress);    // 부드러운 페이드 인
            case FADE_OUT -> 1.0f - easeOut(progress);  // 부드러운 페이드 아웃
            default -> 1.0f;
        };
    }

    /**
     * 슬라이드 X 오프셋 계산
     */
    public static int calculateSlideX(String animationKey, int maxDistance) {
        AnimationType type = getAnimationType(animationKey);
        if (type == null) return 0;

        float progress = getProgress(animationKey);
        float easedProgress = easeOut(progress);

        return switch (type) {
            case SLIDE_IN_LEFT -> (int) (maxDistance * (1.0f - easedProgress));
            case SLIDE_IN_RIGHT -> (int) (-maxDistance * (1.0f - easedProgress));
            case SLIDE_OUT_LEFT -> (int) (-maxDistance * easedProgress);
            case SLIDE_OUT_RIGHT -> (int) (maxDistance * easedProgress);
            default -> 0;
        };
    }

    /**
     * 스케일 값 계산 (0.5 ~ 1.5)
     */
    public static float calculateScale(String animationKey) {
        AnimationType type = getAnimationType(animationKey);
        if (type == null) return 1.0f;

        float progress = getProgress(animationKey);
        float easedProgress = easeOut(progress);

        return switch (type) {
            case SCALE_UP -> 1.0f + (0.2f * easedProgress);      // 1.0 ~ 1.2
            case SCALE_DOWN -> 1.0f - (0.1f * easedProgress);    // 1.0 ~ 0.9
            default -> 1.0f;
        };
    }

    /**
     * 리플 반경 계산
     */
    public static int calculateRippleRadius(String animationKey, int maxRadius) {
        AnimationType type = getAnimationType(animationKey);
        if (type != AnimationType.RIPPLE) return 0;

        float progress = getProgress(animationKey);
        return (int) (maxRadius * easeOut(progress));
    }

    /**
     * 리플 알파 계산 (점점 투명해짐)
     */
    public static float calculateRippleAlpha(String animationKey) {
        AnimationType type = getAnimationType(animationKey);
        if (type != AnimationType.RIPPLE) return 0.0f;

        float progress = getProgress(animationKey);
        return (1.0f - progress) * 0.3f;  // 최대 30% 투명도
    }

    /**
     * Easing 함수: Ease Out (cubic)
     * 시작은 빠르고 끝은 느려짐 (자연스러운 효과)
     */
    private static float easeOut(float t) {
        float p = 1.0f - t;
        return 1.0f - (p * p * p);
    }

    /**
     * Easing 함수: Ease In (cubic)
     * 시작은 느리고 끝은 빨라짐
     */
    private static float easeIn(float t) {
        return t * t * t;
    }

    /**
     * Easing 함수: Ease In Out (cubic)
     * 시작과 끝이 느리고 중간이 빨라짐
     */
    private static float easeInOut(float t) {
        if (t < 0.5f) {
            return 4.0f * t * t * t;
        } else {
            float p = 1.0f - (2.0f * t - 1.0f);
            return 1.0f - (p * p * p) * 0.5f;
        }
    }

    /**
     * 활성 애니메이션 개수
     */
    public static int getActiveAnimationCount() {
        return activeAnimations.size();
    }

    /**
     * 디버그 정보 출력
     */
    public static void debugPrintAnimations() {
        LOGGER.info("=== Active Animations ===");
        activeAnimations.forEach((key, state) -> {
            LOGGER.info(String.format(Locale.ROOT, "%s: %s - %.1f%%", key, state.type, state.getProgress() * 100));
        });
    }
}

