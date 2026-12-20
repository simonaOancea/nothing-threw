package dev.nothingthrew.case22_caching;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PriceList {

    private final PriceRepository prices;

    PriceList(PriceRepository prices) {
        this.prices = prices;
    }

    @Cacheable("prices")   // key: the sku
    @Transactional(readOnly = true)
    public int priceOf(String sku) {
        return prices
                .findById(sku)
                .orElseThrow()
                .getAmount();
    }

    @CacheEvict("prices")   // key: the sku AND the new price together, so it never matches an entry
    @Transactional
    public void changePrice(String sku, int newPrice) {
        prices
                .findById(sku)
                .orElseThrow()
                .changeTo(newPrice);
    }

    // The fix: say which parameter is the key.
    @CacheEvict(cacheNames = "prices", key = "#sku")
    @Transactional
    public void changePriceEvictingBySku(String sku, int newPrice) {
        prices
                .findById(sku)
                .orElseThrow()
                .changeTo(newPrice);
    }

    // Writes the new price to the database and puts it in the cache straight away.
    @CachePut(cacheNames = "prices", key = "#sku")
    @Transactional
    public int changePriceAndCacheIt(String sku, int newPrice) {
        prices
                .findById(sku)
                .orElseThrow()
                .changeTo(newPrice);
        return newPrice;
    }
}
