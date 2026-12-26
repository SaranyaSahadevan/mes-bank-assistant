package com.saranya.chatbot.bank;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class BankToolsTest {

    private final BankTools tools = new BankTools();

    @Test
    void returnsBalanceForKnownAccount() {
        assertTrue(tools.execute("get_balance", Map.of("account_id", "acc-1001")).contains("2540.75"));
    }

    @Test
    void reportsUnknownAccount() {
        assertTrue(tools.execute("get_balance", Map.of("account_id", "ACC-9")).contains("not found"));
    }

    @Test
    void rejectsUnknownTool() {
        assertTrue(tools.execute("transfer_money", Map.of()).contains("Unknown tool"));
    }
}
