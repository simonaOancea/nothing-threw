package dev.nothingthrew.case22_caching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.nothingthrew.PlainSpringTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@PlainSpringTest
@Import(CachingSwitchedOn.class)
class CacheAfterRollbackTest {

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
    void cacheKeepsThePriceThatTheDatabaseRolledBack() {
        assertThatThrownBy(() -> sale.apply(bookThenAnInvalidPen()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(priceInDatabase("BOOK")).isEqualTo(10);     // rolled back, as intended
        assertThat(priceList.priceOf("BOOK")).isEqualTo(5);    // the application answers with a price that never was
    }

    static Map<String, Integer> bookThenAnInvalidPen() {
        Map<String, Integer> newPrices = new LinkedHashMap<>();
        newPrices.put("BOOK", 5);
        newPrices.put("PEN", 0);   // invalid: the whole sale is rolled back
        return newPrices;
    }

    private int priceInDatabase(String sku) {
        return jdbc.queryForObject("select amount from prices where sku = ?", Integer.class, sku);
    }
}
