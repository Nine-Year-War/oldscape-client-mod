import java.io.Serial;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A bounded least-recently-used cache. Reads and writes both count as use; once full, adding a new
 * key evicts the entry that was used longest ago.
 *
 * <p>Replaces {@code org.apache.commons.collections4.map.LRUMap}, which the client only used for
 * {@code get}, {@code put} and {@code clear}. Not thread-safe, same as before.
 */
public final class LruCache<K, V> extends LinkedHashMap<K, V> {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int capacity;

    public LruCache(int capacity) {
        super(16, 0.75f, true);
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be positive: " + capacity);
        }
        this.capacity = capacity;
    }

    public int maxSize() {
        return capacity;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
        return size() > capacity;
    }

}
