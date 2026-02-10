package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

/**
 * Configuration for the AI bridge.
 * Supports both OpenAI API and local LLM (Ollama, LM Studio, etc.)
 */
public final class AiConfig {
    private String openAiApiKey = "";
    private String model = "gpt-4o";
    private String baseUrl = "https://api.openai.com/v1/chat/completions";
    private double temperature = 0.4;
    private int maxTokens = 512;
    /** If true, execute without prompting. Defaults to false (preview first). */
    private boolean autoExecute = false;
    /** If true, use local LLM instead of OpenAI */
    private boolean useLocalLlm = true;
    /** Local LLM endpoint (e.g., http://localhost:11434/api/chat for Ollama) */
    private String localLlmUrl = "http://localhost:11434/api/chat";
    /** Local LLM model name (e.g., "llama2", "mistral", "neural-chat") */
    private String localLlmModel = "mistral";
    /** Cache TTL for local model list (seconds). */
    private long localModelsCacheTtlSeconds = 300;
    /** Enable Chain of Thought reasoning for better planning */
    private boolean enableChainOfThought = true;
    /** Enable few-shot examples in prompts */
    private boolean enableFewShot = true;

    public String getOpenAiApiKey() {
        return openAiApiKey;
    }

    public void setOpenAiApiKey(String openAiApiKey) {
        this.openAiApiKey = openAiApiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    public boolean isAutoExecute() {
        return autoExecute;
    }

    public void setAutoExecute(boolean autoExecute) {
        this.autoExecute = autoExecute;
    }

    public boolean isUseLocalLlm() {
        return useLocalLlm;
    }

    public void setUseLocalLlm(boolean useLocalLlm) {
        this.useLocalLlm = useLocalLlm;
    }

    public String getLocalLlmUrl() {
        return localLlmUrl;
    }

    public void setLocalLlmUrl(String localLlmUrl) {
        this.localLlmUrl = localLlmUrl;
    }

    public String getLocalLlmModel() {
        return localLlmModel;
    }

    public void setLocalLlmModel(String localLlmModel) {
        this.localLlmModel = localLlmModel;
    }

    public long getLocalModelsCacheTtlSeconds() {
        return localModelsCacheTtlSeconds;
    }

    public void setLocalModelsCacheTtlSeconds(long localModelsCacheTtlSeconds) {
        this.localModelsCacheTtlSeconds = localModelsCacheTtlSeconds;
    }

    public boolean hasApiKey() {
        // API 키는 로컬 LLM 사용 시 필수 아님
        if (useLocalLlm) {
            return true;
        }
        return openAiApiKey != null && !openAiApiKey.isBlank();
    }

    public boolean isEnableChainOfThought() {
        return enableChainOfThought;
    }

    public void setEnableChainOfThought(boolean enableChainOfThought) {
        this.enableChainOfThought = enableChainOfThought;
    }

    public boolean isEnableFewShot() {
        return enableFewShot;
    }

    public void setEnableFewShot(boolean enableFewShot) {
        this.enableFewShot = enableFewShot;
    }
}
