package com.saranya.chatbot.client;

import java.util.List;
import java.util.Map;

/**
 * Abstraction over the LLM call. The real implementation calls the Claude API;
 * unit tests use a fake one, so tests need no network and no API key.
 */
public interface ClaudeApi {

    ClaudeReply send(String systemPrompt, List<ChatMessage> messages, List<Map<String, Object>> tools);
}
