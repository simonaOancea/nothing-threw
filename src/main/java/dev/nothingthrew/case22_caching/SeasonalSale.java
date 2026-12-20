package dev.nothingthrew.case22_caching;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeasonalSale {

    private final PriceList priceList;

    SeasonalSale(PriceList priceList) {
        this.priceList = priceList;
    }

    // All or nothing: one transaction around every price change.
    @Transactional
    public void apply(Map<String, Integer> newPrices) {
        newPrices.forEach((sku, newPrice) -> {
            if (newPrice <= 0) {
                throw new IllegalArgumentException("a price must be positive: " + sku);
            }
            priceList.changePriceAndCacheIt(sku, newPrice);   // joins this transaction, and fills the cache now
        });
    }
}
