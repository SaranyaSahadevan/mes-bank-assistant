package com.saranya.chatbot.service;

import com.saranya.chatbot.bank.AuditLog;
import com.saranya.chatbot.bank.BankTools;
import com.saranya.chatbot.bank.DocumentStore;
import com.saranya.chatbot.client.ChatMessage;
import com.saranya.chatbot.client.ClaudeApi;
import com.saranya.chatbot.client.ClaudeReply;
import com.saranya.chatbot.client.ToolCall;
import com.saranya.chatbot.config.AnthropicProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the service with a fake Claude: no network and no API key needed. */
class ChatServiceTest {

    /** Records every call and returns the prepared replies one by one. */
    static class FakeClaude implements ClaudeApi {
        final List<List<ChatMessage>> calls = new ArrayList<>();
        final List<ClaudeReply> replies = new ArrayList<>();

        @Override
        public ClaudeReply send(String system, List<ChatMessage> messages, List<Map<String, Object>> tools) {
            calls.add(messages);
            return replies.remove(0);
        }
    }

    private static ClaudeReply text(String t) {
        return new ClaudeReply(t, "end_turn", List.of(), List.of(), 100, 20, 50);
    }

    private FakeClaude claude;
    private ChatService service;
    private Path auditFile;

    @BeforeEach
    void setUp(@TempDir Path dir) {
        claude = new FakeClaude();
        auditFile = dir.resolve("audit.jsonl");
        AnthropicProperties props = new AnthropicProperties("key", "model", "http://x", 500, 4, 30, 3, "system");
        DocumentStore docs = new DocumentStore(Map.of(
                "fees.txt", "Card replacement fee: replacing a lost card costs 10 EUR."));
        service = new ChatService(claude, props, docs, new BankTools(), new AuditLog(auditFile));
    }

    @Test
    void putsDocumentPassagesInThePromptAndReturnsSources() {
        claude.replies.add(text("It costs 10 EUR (source: fees.txt)"));
        ChatResponse r = service.chat(null, "How much to replace a lost card?");

        assertEquals(List.of("fees.txt"), r.sources());
        String sent = claude.calls.get(0).get(0).content().toString();
        assertTrue(sent.contains("costs 10 EUR"));
        assertTrue(sent.contains("Customer question"));
    }

    @Test
    void runsTheToolWhenClaudeAsksForIt() {
        Map<String, Object> toolBlock = Map.of("type", "tool_use", "id", "t1", "name", "get_balance",
                "input", Map.of("account_id", "ACC-1001"));
        claude.replies.add(new ClaudeReply("", "tool_use",
                List.of(new ToolCall("t1", "get_balance", Map.of("account_id", "ACC-1001"))),
                List.of(toolBlock), 100, 20, 50));
        claude.replies.add(text("Your balance is 2540.75 EUR"));

        ChatResponse r = service.chat("s1", "Balance of ACC-1001?");

        assertEquals(List.of("get_balance"), r.toolsUsed());
        assertEquals(200, r.inputTokens());
        assertEquals(2, claude.calls.size());
        // second call must contain the tool result with the balance
        assertTrue(claude.calls.get(1).toString().contains("2540.75"));
    }

    @Test
    void keepsOnlyPlainHistoryAndTrimsIt() {
        for (int i = 1; i <= 5; i++) {
            claude.replies.add(text("a" + i));
            service.chat("s1", "question " + i);
        }
        List<ChatMessage> lastCall = claude.calls.get(4);
        assertTrue(lastCall.size() <= 4);
        assertEquals("user", lastCall.get(0).role());
    }

    @Test
    void failedCallIsNotRememberedAndNothingIsAudited() throws Exception {
        ClaudeApi failing = (s, m, t) -> {
            throw new IllegalStateException("boom");
        };
        AnthropicProperties props = new AnthropicProperties("key", "model", "http://x", 500, 4, 30, 3, "system");
        ChatService failingService = new ChatService(failing, props, new DocumentStore(Map.of()),
                new BankTools(), new AuditLog(auditFile));
        try {
            failingService.chat("s2", "hello");
        } catch (IllegalStateException expected) {
            // expected
        }
        assertTrue(!Files.exists(auditFile));
    }

    @Test
    void writesAnAuditRecord() throws Exception {
        claude.replies.add(text("ok"));
        service.chat("s1", "How much to replace a lost card?");
        String line = Files.readString(auditFile);
        assertTrue(line.contains("fees.txt"));
        assertTrue(line.contains("\"inputTokens\":100"));
    }
}
