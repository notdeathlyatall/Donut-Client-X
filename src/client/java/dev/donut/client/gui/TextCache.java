package dev.donut.client.gui;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Tiny memo for UI text metrics. Entries are only reused while the {@code owner}
 * they were computed with is unchanged (normally the {@code Font}), so a font
 * reload or a mixin replacing the font can never return a stale measurement.
 * The cache is bounded: reaching the cap simply clears it, which keeps the
 * steady-state cost of a frame independent of how much text it drew.
 */
final class TextCache<V> {
    static final int MAX_ENTRIES = 2048;

    private final Map<String, V> values = new HashMap<>();
    private Object owner;

    V get(String key, Object owner, Function<String, V> compute) {
        if (this.owner != owner) {
            this.owner = owner;
            values.clear();
        }
        V cached = values.get(key);
        if (cached != null) return cached;
        V computed = compute.apply(key);
        if (values.size() >= MAX_ENTRIES) values.clear();
        values.put(key, computed);
        return computed;
    }

    void clear() {
        values.clear();
        owner = null;
    }

    int size() {
        return values.size();
    }
}
