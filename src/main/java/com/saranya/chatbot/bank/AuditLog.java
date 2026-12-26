package com.saranya.chatbot.bank;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;

/**
 * Writes one JSON line for every question and answer: the audit evidence that banks need.
 * Long digit sequences (like card numbers) are masked before anything is written.
 */
public class AuditLog {

    private final Path file;

    public AuditLog(Path file) {
        this.file = file;
    }

    public synchronized void record(String sessionId, String question, List<String> sources, List<String> tools,
                                    String answer, int inputTokens, int outputTokens, long latencyMs) {
        String line = "{"
                + "\"time\":" + quote(Instant.now().toString())
                + ",\"sessionId\":" + quote(sessionId)
                + ",\"question\":" + quote(mask(question))
                + ",\"sources\":" + array(sources)
                + ",\"tools\":" + array(tools)
                + ",\"answer\":" + quote(mask(answer))
                + ",\"inputTokens\":" + inputTokens
                + ",\"outputTokens\":" + outputTokens
                + ",\"latencyMs\":" + latencyMs
                + "}\n";
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(file, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write the audit log", e);
        }
    }

    /** Replaces any run of 12 to 19 digits (also with spaces or dashes between them) by ****. */
    static String mask(String text) {
        return text == null ? "" : text.replaceAll("(?:\\d[ -]?){12,19}", "****");
    }

    private static String array(List<String> values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(quote(values.get(i)));
        }
        return sb.append(']').toString();
    }

    private static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : (s == null ? "" : s).toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c < 0x20 ? " " : String.valueOf(c));
            }
        }
        return sb.append('"').toString();
    }
}
