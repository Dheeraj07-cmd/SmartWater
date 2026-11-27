package com.codecrew.smartwater.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @RequestMapping("/{serviceName}")
    public Mono<ResponseEntity<Map<String, Object>>> handleFallback(@PathVariable String serviceName) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", formatServiceName(serviceName)
                + " is temporarily unavailable. Please try again in a few moments.");
        body.put("data", null);
        body.put("timestamp", Instant.now().toString());

        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body));
    }

    private String formatServiceName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Service";
        }
        String cleaned = raw.replace("-", " ");
        return Character.toUpperCase(cleaned.charAt(0)) + cleaned.substring(1);
    }
}