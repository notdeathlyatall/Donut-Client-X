package dev.donut.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** The UI text memo must never return a measurement from another font. */
class TextCacheTest {
    @Test
    void reusesTheMeasurementForTheSameOwner() {
        TextCache<Integer> cache = new TextCache<>();
        AtomicInteger calls = new AtomicInteger();
        Object font = new Object();
        for (int i = 0; i < 50; i++) {
            assertEquals(12, cache.get("Freecam", font, key -> calls.incrementAndGet() + 11));
        }
        assertEquals(1, calls.get(), "Repeated frames must reuse the measured width");
        assertEquals(1, cache.size());
    }

    @Test
    void invalidatesWhenTheOwnerChanges() {
        TextCache<Integer> cache = new TextCache<>();
        AtomicInteger calls = new AtomicInteger();
        Object first = new Object(), second = new Object();
        assertEquals(1, cache.get("HUD", first, key -> calls.incrementAndGet()));
        assertEquals(12, cache.get("HUD", second, key -> calls.incrementAndGet() + 10));
        assertEquals(2, calls.get(), "A different font must be measured again");
        assertEquals(1, cache.size(), "Entries for the previous font must be dropped");
    }

    @Test
    void staysBoundedUnderUnboundedText() {
        TextCache<Integer> cache = new TextCache<>();
        Object font = new Object();
        for (int i = 0; i < TextCache.MAX_ENTRIES * 3; i++) {
            cache.get("search-" + i, font, String::length);
            assertEquals(true, cache.size() <= TextCache.MAX_ENTRIES);
        }
        assertEquals(7, cache.get("search-", font, String::length), "Clearing must not corrupt lookups");
    }

    @Test
    void clearForgetsBothTheValuesAndTheOwner() {
        TextCache<Integer> cache = new TextCache<>();
        AtomicInteger calls = new AtomicInteger();
        Object font = new Object();
        cache.get("BlockESP", font, key -> calls.incrementAndGet());
        cache.clear();
        cache.get("BlockESP", font, key -> calls.incrementAndGet());
        assertEquals(2, calls.get());
    }
}
