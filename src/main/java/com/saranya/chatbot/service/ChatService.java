package com.saranya.chatbot.service;

import com.saranya.chatbot.bank.AuditLog;
import com.saranya.chatbot.bank.BankTools;
import com.saranya.chatbot.bank.DocumentStore;
import com.saranya.chatbot.client.ChatMessage;
import com.saranya.chatbot.client.ClaudeApi;
import com.saranya.chatbot.client.ClaudeReply;
import com.saranya.chatbot.client.ToolCall;
import com.saranya.chatbot.config.AnthropicProperties;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The heart of the assistant. For each question it:
 * 1. searches the bank documents (RAG) and puts the best passages into the prompt,
 * 2. sends the conversation to Claude together with the tool descriptions,
 * 3. runs the tools that Claude asks for and sends the results back (tool use),
 * 4. writes an audit record and returns the answer with its sources.
 * Only the plain questions and answers are kept as history, so the history stays small.
 */
@Service
public class ChatService {

    private static final int TOP_PASSAGES = 3;
    private static final int MAX_TOOL_ROUNDS = 3;

    private final ClaudeApi claude;
    private final AnthropicProperties props;
    private final DocumentStore documents;
    private final BankTools tools;
    private final AuditLog auditLog;
    private final Map<String, List<ChatMessage>> sessions = new ConcurrentHashMap<>();

    public ChatService(ClaudeApi claude, AnthropicProperties props, DocumentStore documents,
                       BankTools tools, AuditLog auditLog) {
        this.claude = claude;
        this.props = props;
        this.documents = documents;
        this.tools = tools;
        this.auditLog = auditLog;
    }

    public ChatResponse chat(String sessionId, String question) {
        String id = (sessionId == null || sessionId.isBlank()) ? UUID.randomUUID().toString() : sessionId;
        List<ChatMessage> history = sessions.computeIfAbsent(id, key -> new ArrayList<>());

        synchronized (history) {
            // 1. retrieval
            List<DocumentStore.Chunk> passages = documents.search(question, TOP_PASSAGES);
            LinkedHashSet<String> sources = new LinkedHashSet<>();
            for (DocumentStore.Chunk passage : passages) {
                sources.add(passage.docName());
            }

            // plain history plus the new question, trimmed to the allowed size
            List<ChatMessage> pending = new ArrayList<>(history);
            pending.add(new ChatMessage("user", question));
            trim(pending);

            // the version we send has the document passages added to the last question
            List<ChatMessage> working = new ArrayList<>(pending.subList(0, pending.size() - 1));
            working.add(new ChatMessage("user", withContext(question, passages)));

            // 2 and 3. call Claude, run tools if it asks, repeat
            int inputTokens = 0;
            int outputTokens = 0;
            long latencyMs = 0;
            List<String> toolsUsed = new ArrayList<>();
            ClaudeReply reply;
            int rounds = 0;
            while (true) {
                reply = claude.send(props.systemPrompt(), List.copyOf(working), tools.definitions());
                inputTokens += reply.inputTokens();
                outputTokens += reply.outputTokens();
                latencyMs += reply.latencyMs();
                if (!reply.wantsTool() || rounds >= MAX_TOOL_ROUNDS) {
                    break;
                }
                rounds++;
                working.add(new ChatMessage("assistant", reply.content()));
                List<Map<String, Object>> results = new ArrayList<>();
                for (ToolCall call : reply.toolCalls()) {
                    toolsUsed.add(call.name());
                    results.add(Map.of(
                            "type", "tool_result",
                            "tool_use_id", call.id(),
                            "content", tools.execute(call.name(), call.input())));
                }
                working.add(new ChatMessage("user", results));
            }

            String answer = reply.text().isBlank() ? "Sorry, I could not produce an answer." : reply.text();

            // 4. remember the plain conversation, and write the audit record
            pending.add(new ChatMessage("assistant", answer));
            history.clear();
            history.addAll(pending);

            List<String> sourceList = new ArrayList<>(sources);
            auditLog.record(id, question, sourceList, toolsUsed, answer, inputTokens, outputTokens, latencyMs);
            return new ChatResponse(id, answer, sourceList, toolsUsed, inputTokens, outputTokens, latencyMs);
        }
    }

    public void clear(String sessionId) {
        sessions.remove(sessionId);
    }

    private static String withContext(String question, List<DocumentStore.Chunk> passages) {
        StringBuilder sb = new StringBuilder();
        if (passages.isEmpty()) {
            sb.append("No matching passages were found in the bank's documents.\n\n");
        } else {
            sb.append("Passages from the bank's documents:\n\n");
            for (DocumentStore.Chunk passage : passages) {
                sb.append('[').append(passage.docName()).append("]\n").append(passage.text()).append("\n\n");
            }
        }
        return sb.append("Customer question: ").append(question).toString();
    }

    /** Drops the oldest messages, and makes sure the history starts with a "user" message. */
    private void trim(List<ChatMessage> messages) {
        int max = props.maxHistoryMessages();
        while (messages.size() > max && messages.size() > 1) {
            messages.remove(0);
        }
        while (messages.size() > 1 && !"user".equals(messages.get(0).role())) {
            messages.remove(0);
        }
    }
}
