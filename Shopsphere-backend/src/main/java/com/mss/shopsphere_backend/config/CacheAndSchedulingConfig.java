package com.mss.shopsphere_backend.config;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables Spring Cache and scheduled background tasks (used by the Transactional Outbox publisher).
 *
 * Uses an in-memory {@link ConcurrentMapCacheManager} while Redis is not installed locally.
 * When Redis is provisioned (see docker-compose.phase11.yml), add spring-boot-starter-data-redis
 * and register a RedisCacheManager bean with per-cache TTLs (inventory is never cached).
 */
@Configuration
@EnableCaching
@EnableScheduling
public class CacheAndSchedulingConfig {

    public static final String CACHE_CATEGORIES = "categories";
    public static final String CACHE_ADMIN_DASHBOARD = "adminDashboard";
    public static final String CACHE_BEST_SELLERS = "bestSellers";

    @Bean
    @ConditionalOnProperty(name = "shopsphere.cache.enabled", havingValue = "true", matchIfMissing = true)
    public CacheManager cacheManager() {
        ConcurrentMapCacheManager manager = new ConcurrentMapCacheManager();
        manager.setCacheNames(List.of(CACHE_CATEGORIES, CACHE_ADMIN_DASHBOARD, CACHE_BEST_SELLERS));
        return manager;
    }
}
