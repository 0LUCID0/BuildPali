package dev.buildpali.ai.logic.pipeline;
import java.util.Collections;


import java.util.List;

/**
 * 플랫폼 어댑터가 제공하는 LLM 호출 콜백.
 * logic 모듈은 Minecraft/Fabric 의존성 없이 이 인터페이스로 LLM을 부른다.
 */
public interface ChatFn {

    /** LLM 호출 결과. */
    final class ChatResult {
        public final String rawResponse;
        public final List<String> extractedCommands;

        public ChatResult(String rawResponse, List<String> extractedCommands) {
            this.rawResponse = rawResponse == null ? "" : rawResponse;
            this.extractedCommands = extractedCommands == null ? Collections.<String>emptyList() : extractedCommands;
        }
    }

    /**
     * @param systemPrompt  모듈이 빌드한 시스템 프롬프트
     * @param userPrompt    모듈이 빌드한 사용자 프롬프트
     * @param contextHint   환경 요약 텍스트(원하면 시스템 프롬프트에 합쳐도 됨)
     */
    ChatResult call(String systemPrompt, String userPrompt, String contextHint) throws Exception;
}

