package com.saranya.chatbot.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saranya.chatbot.config.AnthropicProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Calls the Claude Messages API (POST /v1/messages), including tool definitions.
 * Handles: timeouts, retries with exponential backoff for rate limits (429),
 * server errors (5xx) and network errors, and logs latency and token usage for every call.
 */
@Component
public class ClaudeClient implements ClaudeApi {

    private static final Logger log = LoggerFactory.getLogger(ClaudeClient.class);
    private static final String ANTHROPIC_VERSION = "2023-06-01";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final AnthropicProperties props;
    private final RestClient restClient;

    public ClaudeClient(AnthropicProperties props, RestClient.Builder builder) {
        this.props = props;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(props.timeoutSeconds()));

        this.restClient = builder
                .baseUrl(props.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public ClaudeReply send(String systemPrompt, List<ChatMessage> messages, List<Map<String, Object>> tools) {
        if (props.apiKey() == null || props.apiKey().isBlank()) {
            throw new IllegalStateException("ANTHROPIC_API_KEY is not set");
        }

        Map<String, Object> body = new HashMap<>();
        body.put("model", props.model());
        body.put("max_tokens", props.maxTokens());
        body.put("system", systemPrompt);
        body.put("messages", messages);
        if (tools != null && !tools.isEmpty()) {
            body.put("tools", tools);
        }

        int attempt = 0;
        while (true) {
            attempt++;
            long start = System.nanoTime();
            try {
                JsonNode json = restClient.post()
                        .uri("/v1/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("x-api-key", props.apiKey())
                        .header("anthropic-version", ANTHROPIC_VERSION)
                        .body(body)
                        .retrieve()
                        .body(JsonNode.class);

                long latencyMs = (System.nanoTime() - start) / 1_000_000;
                ClaudeReply reply = parse(json, latencyMs);
                log.info("Claude call ok: model={} latencyMs={} inputTokens={} outputTokens={} stop={} attempt={}",
                        props.model(), latencyMs, reply.inputTokens(), reply.outputTokens(),
                        reply.stopReason(), attempt);
                return reply;

            } catch (RestClientResponseException e) {
                int status = e.getStatusCode().value();
                boolean retryable = status == 429 || status >= 500;
                if (!retryable || attempt > props.maxRetries()) {
                    String reason = errorMessage(e.getResponseBodyAsString());
                    log.error("Claude call failed: status={} attempt={} reason={}", status, attempt, reason);
                    throw new ClaudeApiException("Claude API returned HTTP " + status + ": " + reason, e);
                }
                log.warn("Claude call got HTTP {} (attempt {}), will retry", status, attempt);
            } catch (ResourceAccessException e) {
                // network problem or timeout
                if (attempt > props.maxRetries()) {
                    throw new ClaudeApiException("Could not reach the Claude API: " + e.getMessage(), e);
                }
                log.warn("Network problem calling Claude (attempt {}), will retry: {}", attempt, e.getMessage());
            }
            backoff(attempt);
        }
    }

    /** Pulls the human readable message out of Claude's error JSON, for example "credit balance is too low". */
    private static String errorMessage(String body) {
        try {
            String message = MAPPER.readTree(body).path("error").path("message").asText();
            return message.isBlank() ? body : message;
        } catch (Exception ex) {
            return body;
        }
    }

    /** Reads the JSON answer: text blocks, tool_use blocks, stop reason and token usage. */
    private ClaudeReply parse(JsonNode json, long latencyMs) {
        StringBuilder text = new StringBuilder();
        List<ToolCall> toolCalls = new ArrayList<>();
        for (JsonNode block : json.path("content")) {
            String type = block.path("type").asText();
            if ("text".equals(type)) {
                text.append(block.path("text").asText());
            } else if ("tool_use".equals(type)) {
                Map<String, Object> input = MAPPER.convertValue(
                        block.path("input"), new TypeReference<Map<String, Object>>() { });
                toolCalls.add(new ToolCall(block.path("id").asText(), block.path("name").asText(), input));
            }
        }
        List<Map<String, Object>> rawContent = MAPPER.convertValue(
                json.path("content"), new TypeReference<List<Map<String, Object>>>() { });
        return new ClaudeReply(
                text.toString(),
                json.path("stop_reason").asText(),
                toolCalls,
                rawContent,
                json.path("usage").path("input_tokens").asInt(),
                json.path("usage").path("output_tokens").asInt(),
                latencyMs);
    }

    /** Waits 0.5s, 1s, 2s, ... before the next try. */
    private void backoff(int attempt) {
        try {
            Thread.sleep(500L * (1L << (attempt - 1)));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new ClaudeApiException("Interrupted while waiting to retry", ie);
        }
    }
}
