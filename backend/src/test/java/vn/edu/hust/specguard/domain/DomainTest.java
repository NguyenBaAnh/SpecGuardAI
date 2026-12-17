package vn.edu.hust.specguard.domain;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.Map;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;
class DomainTest {
    @Test void missingFeaturesAreNotZero(){
        var r=new RuleBasedRiskStrategy().calculate(Map.of("size",new BigDecimal("0.5"),"llm",new BigDecimal("0.5")),Map.of("size",new BigDecimal("80")),new BigDecimal("30"),new BigDecimal("60"),new BigDecimal("80"));
        assertEquals("CRITICAL",r.level());
        assertEquals(0,new BigDecimal("80").compareTo(r.score()));
        assertFalse(r.featureMask().contains("llm"));
    }
    @Test void validatesPatchCountsAndEvidence(){
        String p="@@ -1,2 +1,2 @@\n-old\n+new\n context";
        assertTrue(DiffInspector.inspect(p).complete());
        assertTrue(DiffInspector.hasLine(p,"HEAD",1));
        assertFalse(DiffInspector.hasLine(p,"HEAD",3));
        assertFalse(DiffInspector.inspect("@@ -1,2 +1,2 @@\n-old\n+new").complete());
    }
    @Test void jacocoRejectsNegativeCounters(){
        assertThrows(IllegalArgumentException.class,()->JacocoReader.parse(new ByteArrayInputStream("<report><counter type='LINE' missed='-1' covered='3'/></report>".getBytes(StandardCharsets.UTF_8))));
    }
}
