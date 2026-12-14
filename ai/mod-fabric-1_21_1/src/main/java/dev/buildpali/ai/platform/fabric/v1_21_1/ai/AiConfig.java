package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

/**
 * Configuration for the AI bridge.
 * Supports both OpenAI API and local LLM (Ollama, LM Studio, etc.)
 */
public final class AiConfig {
    private static final String DEFAULT_OPENAI_MODEL = "gpt-4o";
    private static final String DEFAULT_OPENAI_CHAT_COMPLETIONS_URL = "https://api.openai.com/v1/chat/completions";
    private static final double DEFAULT_TEMPERATURE = 0.4;
    private static final int DEFAULT_MAX_TOKENS = 2048;
    private static final boolean DEFAULT_AUTO_EXECUTE = false;
    private static final boolean DEFAULT_USE_LOCAL_LLM = true;
    private static final String DEFAULT_LOCAL_LLM_URL = "http://localhost:11434/api/chat";
    private static final String DEFAULT_LOCAL_LLM_MODEL = "qwen2.5-coder:7b";
    private static final long DEFAULT_LOCAL_MODELS_CACHE_TTL_SECONDS = 300;
    private static final boolean DEFAULT_ENABLE_CHAIN_OF_THOUGHT = true;
    private static final boolean DEFAULT_ENABLE_FEW_SHOT = true;
    private static final boolean DEFAULT_ENABLE_NATIVE_TOOLS = true;
    private static final boolean DEFAULT_USE_CONSTRAINED_GRAMMAR = false;

    private String openAiApiKey = "";
    private String model = DEFAULT_OPENAI_MODEL;
    private String baseUrl = DEFAULT_OPENAI_CHAT_COMPLETIONS_URL;
    private double temperature = DEFAULT_TEMPERATURE;
    private int maxTokens = DEFAULT_MAX_TOKENS;
    /** If true, execute without prompting. Defaults to false (preview first). */
    private boolean autoExecute = DEFAULT_AUTO_EXECUTE;
    /** If true, use local LLM instead of OpenAI */
    private boolean useLocalLlm = DEFAULT_USE_LOCAL_LLM;
    /** Local LLM endpoint (e.g., {@code http://localhost:11434/api/chat} for Ollama). */
    private String localLlmUrl = DEFAULT_LOCAL_LLM_URL;
    /** Local LLM model name (e.g., "llama2", "mistral", "neural-chat") */
    private String localLlmModel = DEFAULT_LOCAL_LLM_MODEL;
    /** Cache TTL for local model list (seconds). */
    private long localModelsCacheTtlSeconds = DEFAULT_LOCAL_MODELS_CACHE_TTL_SECONDS;
    /** Enable Chain of Thought reasoning for better planning */
    private boolean enableChainOfThought = DEFAULT_ENABLE_CHAIN_OF_THOUGHT;
    /** Enable few-shot examples in prompts */
    private boolean enableFewShot = DEFAULT_ENABLE_FEW_SHOT;
    /** Enable native OpenAI/Claude tools schema injection */
    private boolean enableNativeTools = DEFAULT_ENABLE_NATIVE_TOOLS;
    /** Attach the live BuildPali JSON schema to local LLM requests (Ollama format). */
    private boolean useConstrainedGrammar = DEFAULT_USE_CONSTRAINED_GRAMMAR;
    /** Optional Ollama {@code think} override ({@code null} leaves the server default). */
    private Boolean localLlmThink = null;

    public boolean isEnableNativeTools() { return enableNativeTools; }
    public void setEnableNativeTools(boolean enableNativeTools) { this.enableNativeTools = enableNativeTools; }
    public boolean isUseConstrainedGrammar() { return useConstrainedGrammar; }
    public void setUseConstrainedGrammar(boolean useConstrainedGrammar) { this.useConstrainedGrammar = useConstrainedGrammar; }
    public Boolean getLocalLlmThink() { return localLlmThink; }
    public void setLocalLlmThink(Boolean localLlmThink) { this.localLlmThink = localLlmThink; }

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
