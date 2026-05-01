package com.payslip.util;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Disables Spring Security's default behaviour (the browser login popup
 * and Basic Auth challenge) since we handle authentication ourselves
 * via the PIN gate in AuthController + the React LoginScreen.
 *
 * Without this class, Spring Security auto-configures itself when it finds
 * a security dependency on the classpath (pulled in transitively by iText or POI)
 * and locks down every endpoint with HTTP Basic Auth — showing the browser's
 * "Username / Password" dialog instead of our React app.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // Disable CSRF — not needed for a stateless API with no cookies
            .csrf(AbstractHttpConfigurer::disable)

            // Disable HTTP Basic Auth — removes the browser login popup
            .httpBasic(AbstractHttpConfigurer::disable)

            // Disable the default form login page
            .formLogin(AbstractHttpConfigurer::disable)

            // Allow ALL requests through — our own PIN gate (AuthController
            // + React LoginScreen) handles access control
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());

        return http.build();
    }
}
