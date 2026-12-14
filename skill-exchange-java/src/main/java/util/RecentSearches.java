package util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Remembers the last 5 searches. A LinkedHashMap in access-order drops the oldest automatically. */
public class RecentSearches {
    private static final int MAX = 5;

    private final Map<String, Boolean> map = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
            return size() > MAX;
        }
    };

    public void add(String keyword) { map.put(keyword.toLowerCase(), true); }

    /** Newest first. */
    public List<String> list() {
        List<String> l = new ArrayList<>(map.keySet());
        java.util.Collections.reverse(l);
        return l;
    }
}
