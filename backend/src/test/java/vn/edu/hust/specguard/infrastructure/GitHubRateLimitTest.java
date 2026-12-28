package vn.edu.hust.specguard.infrastructure;

import java.net.http.HttpHeaders;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GitHubRateLimitTest {
    @Test void reportsVietnamTimeWhenOutOfRequests(){
        var headers=HttpHeaders.of(Map.of("X-RateLimit-Remaining",List.of("0"),
            "X-RateLimit-Reset",List.of("1798399180")),(k,v)->true);
        var error=GitHubAdapter.accessError(403,headers);
        assertEquals(429,error.status);
        assertTrue(error.getMessage().contains("02:19:40 28/12/2026"));
    }
    @Test void distinguishesAccessDeniedFromThrottling(){
        var empty=HttpHeaders.of(Map.of(),(k,v)->true);
        assertEquals(503,GitHubAdapter.accessError(403,empty).status);
        assertEquals(429,GitHubAdapter.accessError(429,empty).status);
    }
}
