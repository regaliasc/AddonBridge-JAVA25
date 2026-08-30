package fr.linesia.addonbridge.runtime;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Diagnostics {

    private static final Map<String, Integer> COUNTERS = new ConcurrentHashMap<>();

    private Diagnostics() {
    }

    public static void count(String key) {
        COUNTERS.merge(key, 1, Integer::sum);
    }

    public static Map<String, Integer> counters() {
        return COUNTERS;
    }

    public static void clear() {
        COUNTERS.clear();
    }
}
