package com.saranya.chatbot.client;

/**
 * One message in the conversation. role is "user" or "assistant".
 * content is normally a String. For tool use it is a list of content blocks (Map objects).
 */
public record ChatMessage(String role, Object content) {
}
