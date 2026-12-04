package dev.buildpali.ai.logic.feedback;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import dev.buildpali.api.math.MathUtil;

/** Scores Korean user feedback from -1 to 1 by matching a small positive/negative word list, for the feedback analyzer. */
public class SentimentAnalyzer {
    public enum SentimentType {
        VERY_POSITIVE(1.0, "Very Positive"),
        POSITIVE(0.5, "Positive"),
        NEUTRAL(0.0, "Neutral"),
        NEGATIVE(-0.5, "Negative"),
        VERY_NEGATIVE(-1.0, "Very Negative");
        public final double score;
        public final String displayName;
        SentimentType(double score, String displayName) {
            this.score = score;
            this.displayName = displayName;
        }
    }
    private static final Map<String, Double> POSITIVE_WORDS;
    private static final Map<String, Double> NEGATIVE_WORDS;
    static {
        Map<String, Double> pos = new HashMap<String, Double>();
        pos.put("\uC88B", 0.8);
        pos.put("\uD6C4\uB968", 1.0);
        pos.put("\uC644\uBC15", 1.0);
        pos.put("\uD6C4\uB968\uD55C", 1.0);
        pos.put("\uBA4B\uC9C4", 0.9);
        pos.put("\uD0C1\uC6D4", 0.9);
        pos.put("\uC6B0\uC218", 0.9);
        pos.put("\uB9CC\uC871", 0.8);
        pos.put("\uCD94\uCC9C", 0.7);
        pos.put("\uAC10\uC0AC", 0.7);
        pos.put("\uC815\uD655", 0.8);
        pos.put("\uBE60\uB978", 0.7);
        pos.put("\uD6A8\uC728", 0.7);
        pos.put("\uCC3D\uC758", 0.8);
        POSITIVE_WORDS = Collections.unmodifiableMap(pos);
        Map<String, Double> neg = new HashMap<String, Double>();
        neg.put("\uB098\uC05C", -0.8);
        neg.put("\uCD5C\uC545", -1.0);
        neg.put("\uB04C\uCC8D\uD55C", -0.9);
        neg.put("\uBD88\uB9CC", -0.7);
        neg.put("\uBB38\uC81C", -0.6);
        neg.put("\uBC84\uADF8", -0.8);
        neg.put("\uC624\uB958", -0.7);
        neg.put("\uB290\uB9B0", -0.6);
        neg.put("\uBE44\uD6A8\uC728", -0.7);
        neg.put("\uBCF5\uC7A1", -0.5);
        neg.put("\uC774\uD574\uBABB", -0.7);
        neg.put("\uD63C\uB780", -0.6);
        neg.put("\uC798\uBABB", -0.8);
        neg.put("\uC2E4\uD328", -0.8);
        neg.put("\uC548\uB428", -0.7);
        NEGATIVE_WORDS = Collections.unmodifiableMap(neg);
    }
    public double analyzeSentiment(String text) {
        if (text == null || text.isEmpty()) return 0;
        double score = 0;
        int wordCount = 0;
        for (Map.Entry<String, Double> entry : POSITIVE_WORDS.entrySet()) {
            if (text.contains(entry.getKey())) { score += entry.getValue(); wordCount++; }
        }
        for (Map.Entry<String, Double> entry : NEGATIVE_WORDS.entrySet()) {
            if (text.contains(entry.getKey())) { score += entry.getValue(); wordCount++; }
        }
        if (wordCount > 0) score = score / wordCount;
        return MathUtil.clamp(score, -1.0, 1.0);
    }
    public SentimentType getSentimentType(String text) {
        double score = analyzeSentiment(text);
        if (score > 0.7) return SentimentType.VERY_POSITIVE;
        if (score > 0.2) return SentimentType.POSITIVE;
        if (score < -0.7) return SentimentType.VERY_NEGATIVE;
        if (score < -0.2) return SentimentType.NEGATIVE;
        return SentimentType.NEUTRAL;
    }
    public List<String> extractSentimentKeywords(String text) {
        List<String> keywords = new ArrayList<String>();
        for (String word : POSITIVE_WORDS.keySet()) {
            if (text.contains(word)) keywords.add("+" + word);
        }
        for (String word : NEGATIVE_WORDS.keySet()) {
            if (text.contains(word)) keywords.add("-" + word);
        }
        return keywords;
    }
}