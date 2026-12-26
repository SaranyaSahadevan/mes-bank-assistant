package com.saranya.chatbot.bank;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Creates the document store (loads the sample documents) and the audit log. */
@Configuration
public class BankConfig {

    static final List<String> DOCUMENTS = List.of("fees.txt", "cards.txt", "loans.txt", "security.txt", "contact.txt");

    @Bean
    public DocumentStore documentStore() throws IOException {
        Map<String, String> documents = new LinkedHashMap<>();
        for (String name : DOCUMENTS) {
            try (InputStream in = new ClassPathResource("bank-docs/" + name).getInputStream()) {
                documents.put(name, new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return new DocumentStore(documents);
    }

    @Bean
    public AuditLog auditLog(@Value("${bank.audit-file:logs/audit.jsonl}") String auditFile) {
        return new AuditLog(Path.of(auditFile));
    }
}
