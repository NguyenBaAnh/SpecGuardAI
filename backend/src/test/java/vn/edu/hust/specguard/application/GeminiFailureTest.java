package vn.edu.hust.specguard.application;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeminiFailureTest {
    @Test void onlyFiveUnavailableCallsCanBeCreditedPerDay(){
        assertEquals(3,GeminiEngine.remaining(20,20,3));
        assertEquals(0,GeminiEngine.remaining(20,25,6));
        assertEquals(0,GeminiEngine.remaining(0,0,0));
        assertEquals(20,GeminiEngine.remaining(20,0,0));
    }
    @Test void modelSelectorAllowsOnlyFlashLiteNames(){
        assertTrue(GeminiEngine.liteModel("gemini-3.1-flash-lite"));
        assertFalse(GeminiEngine.liteModel("gemini-3.1-pro"));
        assertFalse(GeminiEngine.liteModel("gemini-3.1-flash-lite/other"));
    }
    @Test void providerMessagesDoNotIncludeRequestsOrSecrets() {
        for (int status : new int[]{400,401,403,404,429,500,503}) {
            var failure = GeminiEngine.providerError(status,"private-code-123");
            assertEquals(status,failure.status);
            assertTrue(failure.getMessage().contains("HTTP "+status));
            assertFalse(failure.getMessage().contains("private-code-123"));
        }
    }

    @Test void distinguishesDailyLimitFromTemporaryUnavailability() {
        assertTrue(GeminiEngine.providerError(429,"GenerateRequestsPerDay").getMessage().contains("hạn mức ngày"));
        assertTrue(GeminiEngine.providerError(503,"").getMessage().contains("tạm thời"));
    }
}
