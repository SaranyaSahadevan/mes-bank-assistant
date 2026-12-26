package com.saranya.chatbot.service;

import java.util.List;

/** What our own REST endpoint returns to the browser. */
public record ChatResponse(String sessionId, String reply, List<String> sources, List<String> toolsUsed,
                           int inputTokens, int outputTokens, long latencyMs) {
}
