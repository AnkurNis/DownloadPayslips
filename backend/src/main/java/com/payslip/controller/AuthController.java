package com.payslip.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Validates the access PIN.
 *
 * Reads the PIN directly from the APP_PIN environment variable at runtime.
 * Falls back to "123456" if APP_PIN is not set (local development).
 *
 * On Railway: Dashboard → Service → Variables → APP_PIN = your6digitpin
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @PostMapping("/verify")
    public ResponseEntity<Void> verifyPin(@RequestBody Map<String, String> body) {
        String submitted = body.getOrDefault("pin", "").trim();

        if (submitted.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        // Read directly from environment variable — bypasses all Spring
        // property binding layers that can cause issues on Railway.
        // Falls back to "123456" for local development.
        String appPin = System.getenv("APP_PIN");
        String correctPin = (appPin != null && !appPin.isBlank()) ? appPin.trim() : "123456";

        log.info("PIN check — APP_PIN env var present: {}", appPin != null);

        if (constantTimeEquals(submitted, correctPin)) {
            log.info("PIN verification successful");
            return ResponseEntity.ok().build();
        }

        log.warn("PIN verification failed — submitted length: {}, expected length: {}",
                submitted.length(), correctPin.length());
        return ResponseEntity.status(401).build();
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) return false;
        int result = 0;
        for (int i = 0; i < a.length(); i++) {
            result |= a.charAt(i) ^ b.charAt(i);
        }
        return result == 0;
    }
}
