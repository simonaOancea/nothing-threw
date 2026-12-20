package dev.nothingthrew.case22_caching;

import org.springframework.cache.annotation.EnableCaching;

// The switch for @Cacheable and friends. Deliberately not a @Configuration: a test adds it with @Import.
// Spring Boot then sets up its default cache, a ConcurrentHashMap per cache name.
@EnableCaching
public class CachingSwitchedOn {
}
