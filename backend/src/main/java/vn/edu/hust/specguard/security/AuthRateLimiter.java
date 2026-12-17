package vn.edu.hust.specguard.security;

import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/** Bounded, per-peer fixed window. No trust in client-supplied forwarding headers. */
public final class AuthRateLimiter {
    private final int limit, maxKeys;
    private final long windowNanos;
    private final LongSupplier clock;
    private final Map<String, Window> windows = new LinkedHashMap<>();
    private record Window(long start, int count) {}

    public AuthRateLimiter(int limit, Duration window, int maxKeys) {
        this(limit, window, maxKeys, System::nanoTime);
    }

    AuthRateLimiter(int limit, Duration window, int maxKeys, LongSupplier clock) {
        if (limit < 1 || maxKeys < 1 || window.isNegative() || window.isZero())
            throw new IllegalArgumentException("Invalid limiter configuration");
        this.limit = limit;
        this.maxKeys = maxKeys;
        this.windowNanos = window.toNanos();
        this.clock = clock;
    }

    public synchronized boolean allow(String key) {
        long now = clock.getAsLong();
        Iterator<Window> iterator = windows.values().iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().start() >= windowNanos) iterator.remove();
            else break;
        }
        Window old = windows.get(key);
        if (old == null) {
            // Fail closed until an active entry expires, rather than evicting it.
            if (windows.size() >= maxKeys) return false;
            windows.put(key, new Window(now, 1));
            return true;
        }
        if (old.count() >= limit) return false;
        windows.put(key, new Window(old.start(), old.count() + 1));
        return true;
    }
}
