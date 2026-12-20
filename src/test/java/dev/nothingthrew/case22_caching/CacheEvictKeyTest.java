package dev.nothingthrew.case22_caching;

import static org.assertj.core.api.Assertions.assertThat;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
@Import(CachingSwitchedOn.class)
class CacheEvictKeyTest {

    @Autowired
    PriceList priceList;

    @Autowired
    PriceRepository prices;

    @Autowired
    CacheManager cacheManager;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void oneCachedPriceOfTen() {
        jdbc.update("delete from prices");
        cacheManager
                .getCache("prices")
                .clear();
        prices.save(new Price("BOOK", 10));
        assertThat(priceList.priceOf("BOOK")).isEqualTo(10);   // now cached
    }

    @Test
    void evictWithTheDefaultKeyRemovesNothingAndTheOldPriceKeepsComingBack() {
        priceList.changePrice("BOOK", 20);   // nothing throws

        assertThat(priceInDatabase()).isEqualTo(20);
        assertThat(priceList.priceOf("BOOK")).isEqualTo(10);   // the application still answers with the old price
    }

    @Test
    void springBootsDefaultCacheIsAPlainMapWithoutAnExpiryTime() {
        assertThat(cacheManager.getClass().getSimpleName()).isEqualTo("ConcurrentMapCacheManager");
    }

    @Test
    void evictWithTheSkuAsKeyMakesTheNextReadGoToTheDatabase() {
        priceList.changePriceEvictingBySku("BOOK", 20);

        assertThat(priceInDatabase()).isEqualTo(20);
        assertThat(priceList.priceOf("BOOK")).isEqualTo(20);
    }

    private int priceInDatabase() {
        return jdbc.queryForObject("select amount from prices where sku = 'BOOK'", Integer.class);
    }
}
