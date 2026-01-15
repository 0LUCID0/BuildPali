package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

/**
 * Configuration for the AI bridge.
 */
public final class AiConfig {
    private String openAiApiKey = "";
    private String model = "gpt-4o-mini";
    private String baseUrl = "https://api.openai.com/v1/chat/completions";
    private double temperature = 0.4;
    private int maxTokens = 512;
    /** If true, execute without prompting. Defaults to false (preview first). */
    private boolean autoExecute = false;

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

    public boolean hasApiKey() {
        return openAiApiKey != null && !openAiApiKey.isBlank();
    }
}
