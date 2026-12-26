package com.saranya.chatbot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings for the Claude API. Values come from application.yml and environment variables.
 */
@ConfigurationProperties(prefix = "anthropic")
public record AnthropicProperties(
        String apiKey,
        @DefaultValue("claude-haiku-4-5-20251001") String model,
        @DefaultValue("https://api.anthropic.com") String baseUrl,
        @DefaultValue("500") int maxTokens,
        @DefaultValue("12") int maxHistoryMessages,
        @DefaultValue("30") int timeoutSeconds,
        @DefaultValue("3") int maxRetries,
        @DefaultValue("You are a friendly, concise assistant.") String systemPrompt) {
}
