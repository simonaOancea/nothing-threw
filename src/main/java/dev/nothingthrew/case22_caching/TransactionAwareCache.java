package dev.nothingthrew.case22_caching;

import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;

// A cache that waits for the commit before it stores or removes anything.
// Deliberately not a @Configuration: a test adds it with @Import.
public class TransactionAwareCache {

    @Bean
    CacheManager cacheManager() {
        return new TransactionAwareCacheManagerProxy(new ConcurrentMapCacheManager());
    }
}
