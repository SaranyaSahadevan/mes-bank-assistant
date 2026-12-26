package com.saranya.chatbot.bank;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditLogTest {

    @Test
    void masksCardNumbers() {
        assertEquals("my card is ****", AuditLog.mask("my card is 4111 1111 1111 1111"));
        assertEquals("amount 500", AuditLog.mask("amount 500"));
    }

    @Test
    void writesOneLinePerRecordWithoutCardNumber(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("logs/audit.jsonl");
        AuditLog log = new AuditLog(file);
        log.record("s1", "card 4111111111111111 lost", List.of("cards.txt"), List.of(), "Block it", 10, 5, 120);
        log.record("s1", "second", List.of(), List.of("get_balance"), "ok", 1, 1, 1);

        List<String> lines = Files.readAllLines(file);
        assertEquals(2, lines.size());
        assertFalse(lines.get(0).contains("4111111111111111"));
        assertTrue(lines.get(0).contains("\"sources\":[\"cards.txt\"]"));
        assertTrue(lines.get(1).contains("get_balance"));
    }
}
