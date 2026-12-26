package com.saranya.chatbot.web;

import com.saranya.chatbot.client.ClaudeApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/** Turns exceptions into clear JSON errors instead of a stack trace. */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ClaudeApiException.class)
    public ResponseEntity<Map<String, String>> handleClaudeError(ClaudeApiException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleConfigError(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", e.getMessage()));
    }
}
