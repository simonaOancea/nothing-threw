package dev.nothingthrew.case22_caching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// Same code, with the cache manager wrapped in a TransactionAwareCacheManagerProxy.
@PlainSpringTest
@Import({CachingSwitchedOn.class, TransactionAwareCache.class})
class TransactionAwareCacheAfterRollbackTest {

    @Autowired
    SeasonalSale sale;

    @Autowired
    PriceList priceList;

    @Autowired
    PriceRepository prices;

    @Autowired
    CacheManager cacheManager;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void twoPricesOfTen() {
        jdbc.update("delete from prices");
        cacheManager
                .getCache("prices")
                .clear();
        prices.save(new Price("BOOK", 10));
        prices.save(new Price("PEN", 10));
    }

    @Test
    void transactionAwareCacheDropsThePriceTogetherWithTheRollback() {
        assertThatThrownBy(() -> sale.apply(CacheAfterRollbackTest.bookThenAnInvalidPen()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(priceList.priceOf("BOOK")).isEqualTo(10);
    }

    @Test
    void transactionAwareCacheStillStoresThePriceWhenTheSaleCommits() {
        sale.apply(Map.of("BOOK", 5));
        jdbc.update("update prices set amount = 99 where sku = 'BOOK'");   // behind the application's back

        assertThat(priceList.priceOf("BOOK")).isEqualTo(5);   // answered from the cache
    }
}
