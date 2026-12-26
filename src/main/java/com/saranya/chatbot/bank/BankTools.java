package com.saranya.chatbot.bank;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The tools Claude may ask us to run (tool use / function calling).
 * Here there is one mock tool that returns a made-up balance. No real customer data is used.
 */
@Component
public class BankTools {

    private static final Map<String, String> BALANCES = Map.of(
            "ACC-1001", "2540.75",
            "ACC-1002", "120.00");

    /** The tool description that we send to Claude, so it knows the tool exists and how to call it. */
    public List<Map<String, Object>> definitions() {
        Map<String, Object> accountId = Map.of(
                "type", "string",
                "description", "The customer's account id, for example ACC-1001");
        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of("account_id", accountId),
                "required", List.of("account_id"));
        Map<String, Object> getBalance = Map.of(
                "name", "get_balance",
                "description", "Returns the current balance of a demo bank account. "
                        + "Use it only when the customer asks for an account balance.",
                "input_schema", schema);
        return List.of(getBalance);
    }

    /** Runs the tool that Claude asked for and returns the result as text. */
    public String execute(String name, Map<String, Object> input) {
        if (!"get_balance".equals(name)) {
            return "Unknown tool: " + name;
        }
        Object raw = input == null ? null : input.get("account_id");
        if (raw == null) {
            return "Missing account_id";
        }
        String accountId = raw.toString().trim().toUpperCase(Locale.ROOT);
        String balance = BALANCES.get(accountId);
        if (balance == null) {
            return "Account " + accountId + " was not found.";
        }
        return "Balance of " + accountId + ": " + balance + " EUR (demo data)";
    }
}
