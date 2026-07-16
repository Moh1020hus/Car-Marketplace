package com.souqsayarat.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitConfig {

    /**
     * Provides the system clock used for deterministic rate-limit window calculations.
     *
     * @return UTC system clock
     */
    @Bean
    Clock rateLimitClock() {
        return Clock.systemUTC();
    }
}
