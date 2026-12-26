package com.saranya.chatbot.client;

import java.util.List;
import java.util.Map;

/**
 * What we get back from Claude.
 * text: the text blocks joined together. stopReason: "end_turn" or "tool_use".
 * toolCalls: tools Claude wants us to run. content: the raw content blocks (needed to answer a tool call).
 */
public record ClaudeReply(String text, String stopReason, List<ToolCall> toolCalls,
                          List<Map<String, Object>> content,
                          int inputTokens, int outputTokens, long latencyMs) {

    public boolean wantsTool() {
        return "tool_use".equals(stopReason) && toolCalls != null && !toolCalls.isEmpty();
    }
}
