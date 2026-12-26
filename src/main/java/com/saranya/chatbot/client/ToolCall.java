package com.saranya.chatbot.client;

import java.util.Map;

/** Claude asks us to run a tool: id, tool name and the input arguments. */
public record ToolCall(String id, String name, Map<String, Object> input) {
}
