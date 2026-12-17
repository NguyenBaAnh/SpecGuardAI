package vn.edu.hust.specguard.security;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class AuthRateLimiterTest {
    @Test void limitsAndResetsPerKey() {
        AtomicLong time = new AtomicLong();
        var limiter = new AuthRateLimiter(2, Duration.ofSeconds(60), 10, time::get);
        assertTrue(limiter.allow("ip:login"));
        assertTrue(limiter.allow("ip:login"));
        assertFalse(limiter.allow("ip:login"));
        assertTrue(limiter.allow("ip:register"));
        time.set(Duration.ofSeconds(60).toNanos());
        assertTrue(limiter.allow("ip:login"));
    }

    @Test void capacityDoesNotEvictActiveKeys() {
        AtomicLong time = new AtomicLong();
        var limiter = new AuthRateLimiter(1, Duration.ofSeconds(1), 1, time::get);
        assertTrue(limiter.allow("a"));
        assertFalse(limiter.allow("b"));
        assertFalse(limiter.allow("a"));
        time.set(Duration.ofSeconds(1).toNanos());
        assertTrue(limiter.allow("b"));
    }

    @Test void concurrentRequestsRespectLimit() {
        var limiter = new AuthRateLimiter(7, Duration.ofMinutes(1), 10);
        long admitted = IntStream.range(0, 100).parallel()
                .filter(i -> limiter.allow("one-peer")).count();
        assertEquals(7, admitted);
    }
}
