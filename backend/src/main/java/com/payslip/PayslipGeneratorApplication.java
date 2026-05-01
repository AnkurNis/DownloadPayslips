package com.payslip;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

@Slf4j
@SpringBootApplication(exclude = {
        SecurityAutoConfiguration.class,
        SecurityFilterAutoConfiguration.class,
        UserDetailsServiceAutoConfiguration.class   // ← fixes the startup error
})
public class PayslipGeneratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayslipGeneratorApplication.class, args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        String appPin = System.getenv("APP_PIN");
        boolean pinSet = appPin != null && !appPin.isBlank();
        log.info("========================================");
        log.info("  Niscom Payroll started successfully");
        log.info("  APP_PIN env var set: {}", pinSet);
        log.info("  Active PIN: {}", pinSet ? "[from APP_PIN env var]" : "[default: 123456]");
        log.info("========================================");
    }
}
