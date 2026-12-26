package com.saranya.chatbot.bank;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentStoreTest {

    private final DocumentStore store = new DocumentStore(Map.of(
            "fees.txt", "Card replacement fee: replacing a lost card costs 10 EUR.\n\nATM withdrawals are free at our ATMs.",
            "loans.txt", "Consumer loan: from 500 EUR to 25000 EUR for 6 to 84 months."));

    @Test
    void findsTheRightDocumentForLostCard() {
        List<DocumentStore.Chunk> result = store.search("What does it cost to replace a lost card?", 2);
        assertEquals("fees.txt", result.get(0).docName());
        assertTrue(result.get(0).text().contains("10 EUR"));
    }

    @Test
    void findsLoanDocument() {
        assertEquals("loans.txt", store.search("How long can a loan last", 1).get(0).docName());
    }

    @Test
    void returnsNothingForUnrelatedQuestion() {
        assertTrue(store.search("weather in Riga", 3).isEmpty());
    }
}
