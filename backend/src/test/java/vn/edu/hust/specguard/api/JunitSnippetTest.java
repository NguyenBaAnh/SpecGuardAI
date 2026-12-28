package vn.edu.hust.specguard.api;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JunitSnippetTest {
    @Test void wrapsStandaloneAssertionOnly() {
        String statement="assertEquals(0, WalletDemo.remaining(100, 100));";
        String wrapped=JunitController.wrapSnippet(statement);
        assertTrue(wrapped.contains("@Test void generatedAssertion()"));
        assertTrue(wrapped.contains(statement));
        String method="@Test void withdraw(){"+statement+"}";
        assertEquals("class SpecGuardGeneratedTest {\n"+method+"\n}",JunitController.wrapSnippet(method));
    }
}
