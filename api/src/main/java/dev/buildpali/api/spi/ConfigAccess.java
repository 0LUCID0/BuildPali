package dev.buildpali.api.spi;

/**
 * 설정 접근 인터페이스.
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface ConfigAccess {

    /**
     * 정수 설정값을 가져온다.
     *
     * @param key 설정 키
     * @param defaultValue 기본값
     * @return 설정값
     */
    int getInt(String key, int defaultValue);

    /**
     * 실수 설정값을 가져온다.
     *
     * @param key 설정 키
     * @param defaultValue 기본값
     * @return 설정값
     */
    double getDouble(String key, double defaultValue);

    /**
     * 불리언 설정값을 가져온다.
     *
     * @param key 설정 키
     * @param defaultValue 기본값
     * @return 설정값
     */
    boolean getBoolean(String key, boolean defaultValue);

    /**
     * 문자열 설정값을 가져온다.
     *
     * @param key 설정 키
     * @param defaultValue 기본값
     * @return 설정값
     */
    String getString(String key, String defaultValue);

    /**
     * 틱당 시간 예산(ms)을 반환한다.
     *
     * @return 시간 예산 (밀리초)
     */
    int getTickTimeBudgetMs();

    /**
     * 히스토리 최대 undo 횟수를 반환한다.
     *
     * @return 최대 횟수
     */
    int getHistoryMaxUndoCount();

    /**
     * 클립보드 최대 블록 수를 반환한다.
     *
     * @return 최대 블록 수
     */
    int getClipboardMaxBlocks();
}
