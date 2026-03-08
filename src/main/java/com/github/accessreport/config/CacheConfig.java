package com.github.accessreport.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Configures Caffeine as the Spring Cache provider.
 *
 * <p>Cache settings:
 * <ul>
 *   <li>Maximum 100 cached organizations</li>
 *   <li>Entries expire 5 minutes after they are written</li>
 *   <li>Statistics recording enabled (visible at {@code /actuator/metrics})</li>
 * </ul>
 * </p>
 */
@Configuration
public class CacheConfig {

    /** Name of the cache that stores per-organization access reports. */
    public static final String ACCESS_REPORTS_CACHE = "accessReports";

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(ACCESS_REPORTS_CACHE);
        manager.setCaffeine(
                Caffeine.newBuilder()
                        .maximumSize(100)
                        .expireAfterWrite(5, TimeUnit.MINUTES)
                        .recordStats()
        );
        return manager;
    }
}
