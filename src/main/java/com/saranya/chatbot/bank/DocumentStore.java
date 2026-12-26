package com.saranya.chatbot.bank;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A very small search engine over the bank's documents (the "R" in RAG: retrieval).
 * Each document is split into passages (paragraphs). A question is compared with each
 * passage by shared words. Rare words count more than common ones (a simple form of TF-IDF).
 */
public class DocumentStore {

    /** One passage of a document. */
    public record Chunk(String docName, String text, Set<String> tokens) {
    }

    private record Scored(Chunk chunk, double score) {
    }

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "are", "what", "how", "much", "does", "can", "you", "your", "with", "from",
            "that", "this", "have", "has", "will", "when", "where", "which", "who", "why", "any", "our",
            "there", "their", "about", "into", "would", "should", "could", "get", "was", "were", "been",
            "but", "not", "all", "per", "long", "tomorrow");

    private final List<Chunk> chunks = new ArrayList<>();
    private final Map<String, Integer> documentFrequency = new HashMap<>();

    /** documents: document name to full text. */
    public DocumentStore(Map<String, String> documents) {
        for (Map.Entry<String, String> doc : documents.entrySet()) {
            for (String part : doc.getValue().split("\\R\\s*\\R")) {
                String text = part.strip();
                if (text.isEmpty()) {
                    continue;
                }
                Set<String> tokens = tokenize(text);
                chunks.add(new Chunk(doc.getKey(), text, tokens));
                for (String token : tokens) {
                    documentFrequency.merge(token, 1, Integer::sum);
                }
            }
        }
    }

    /** Returns up to topK passages that best match the question. Passages with no shared word are left out. */
    public List<Chunk> search(String question, int topK) {
        Set<String> queryTokens = tokenize(question);
        List<Scored> scored = new ArrayList<>();
        for (Chunk chunk : chunks) {
            double score = 0;
            for (String token : queryTokens) {
                if (chunk.tokens().contains(token)) {
                    score += Math.log(1.0 + (double) chunks.size() / documentFrequency.get(token));
                }
            }
            if (score > 0) {
                scored.add(new Scored(chunk, score));
            }
        }
        scored.sort(Comparator.comparingDouble(Scored::score).reversed());
        List<Chunk> result = new ArrayList<>();
        for (int i = 0; i < Math.min(topK, scored.size()); i++) {
            result.add(scored.get(i).chunk());
        }
        return result;
    }

    public int size() {
        return chunks.size();
    }

    static Set<String> tokenize(String text) {
        Set<String> tokens = new HashSet<>();
        for (String word : text.toLowerCase().split("[^a-z0-9]+")) {
            if (word.length() > 2 && !STOP_WORDS.contains(word)) {
                tokens.add(stem(word));
            }
        }
        return tokens;
    }

    /** Very light stemming so that "replacing", "replaced" and "replace" all become "replac". */
    static String stem(String word) {
        String w = word;
        if (w.length() > 4 && w.endsWith("ies")) {
            w = w.substring(0, w.length() - 3) + "y";
        } else if (w.length() > 5 && w.endsWith("ing")) {
            w = w.substring(0, w.length() - 3);
        } else if (w.length() > 4 && w.endsWith("ed")) {
            w = w.substring(0, w.length() - 2);
        } else if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss")) {
            w = w.substring(0, w.length() - 1);
        }
        if (w.length() > 3 && w.endsWith("e")) {
            w = w.substring(0, w.length() - 1);
        }
        return w;
    }
}
