package com.saranya.chatbot.bank;

import com.saranya.chatbot.service.ChatResponse;
import com.saranya.chatbot.service.ChatService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Optional evaluation: asks the questions in eval-questions.txt to the real model and checks
 * whether the answer contains the expected keywords. Prints pass rate, tokens and latency.
 * Run with:  mvn spring-boot:run -Dspring-boot.run.arguments=--bank.eval=true
 */
@Component
@ConditionalOnProperty(name = "bank.eval", havingValue = "true")
public class EvalRunner implements CommandLineRunner {

    private final ChatService chatService;

    public EvalRunner(ChatService chatService) {
        this.chatService = chatService;
    }

    @Override
    public void run(String... args) throws Exception {
        String content;
        try (InputStream in = getClass().getResourceAsStream("/eval-questions.txt")) {
            content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        int checked = 0;
        int passed = 0;
        int inputTokens = 0;
        int outputTokens = 0;
        long totalLatency = 0;
        int questions = 0;

        for (String line : content.split("\\R")) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\\|", -1);
            String question = parts[0];
            String keywords = parts.length > 1 ? parts[1] : "";

            ChatResponse response = chatService.chat(null, question);
            questions++;
            inputTokens += response.inputTokens();
            outputTokens += response.outputTokens();
            totalLatency += response.latencyMs();

            String verdict;
            if (keywords.isBlank()) {
                verdict = "CHECK BY HAND";
            } else {
                checked++;
                boolean ok = true;
                for (String keyword : keywords.split(";")) {
                    if (!response.reply().toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT))) {
                        ok = false;
                    }
                }
                if (ok) {
                    passed++;
                }
                verdict = ok ? "PASS" : "FAIL";
            }
            System.out.println("[" + verdict + "] " + question);
            System.out.println("        -> " + response.reply().replace("\n", " "));
        }

        System.out.println();
        System.out.println("Passed " + passed + " of " + checked + " checked questions");
        System.out.println("Total tokens: " + inputTokens + " input, " + outputTokens + " output");
        System.out.println("Average latency: " + (questions == 0 ? 0 : totalLatency / questions) + " ms");
        System.exit(0);
    }
}
