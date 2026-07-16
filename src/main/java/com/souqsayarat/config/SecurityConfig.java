package com.souqsayarat.config;

import com.souqsayarat.auth.infrastructure.security.JwtAuthenticationFilter;
import com.souqsayarat.auth.infrastructure.security.JwtService;
import com.souqsayarat.dealer.DealerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
public class SecurityConfig {

    /**
     * Builds the stateless API security chain and installs bearer-token authentication.
     *
     * @param http Spring Security HTTP builder
     * @param jwtService JWT validation adapter
     * @param dealerRepository repository used to enforce current bans and roles
     * @param corsConfigurationSource configured CORS rules
     * @return built security filter chain
     * @throws Exception when Spring Security cannot construct the chain
     */
    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService, DealerRepository dealerRepository,
                                    CorsConfigurationSource corsConfigurationSource) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/listings/mine", "/api/listings/recommended").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/dealers/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/listings/**", "/api/dealers/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/dealers", "/api/auth/login", "/api/auth/google",
                                "/api/auth/refresh",
                                "/api/auth/password/forgot", "/api/auth/password/reset",
                                "/api/auth/email-verification/request", "/api/auth/email-verification/confirm").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/google/link").authenticated()
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        // Generated API docs; the endpoints themselves are disabled by the prod profile.
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, dealerRepository),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * Builds CORS rules from the configured comma-separated origin patterns.
     *
     * @param allowedOriginPatterns comma-separated browser origin patterns
     * @return CORS source registered for API routes
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origin-patterns}") String allowedOriginPatterns) {
        List<String> origins = Arrays.stream(allowedOriginPatterns.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();

        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Request-Id"));
        configuration.setExposedHeaders(List.of(
                "X-Request-Id",
                "X-RateLimit-Limit",
                "X-RateLimit-Remaining",
                "Retry-After"));
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
