package vn.edu.hust.specguard.domain;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class BoundarySecurityTest {
    private static BigDecimal n(String value){return new BigDecimal(value);}
    private static JacocoReader.Counts parse(String xml){
        return JacocoReader.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }
    private final RuleBasedRiskStrategy risk=new RuleBasedRiskStrategy();
    @Test void thresholdsAreInclusive(){
        for(String[] item:new String[][]{{"29.9999","LOW"},{"30","MEDIUM"},{"60","HIGH"},{"85","CRITICAL"},{"100","CRITICAL"}})
            assertEquals(item[1],risk.calculate(Map.of("llm",BigDecimal.ONE),Map.of("llm",n(item[0])),n("30"),n("60"),n("85")).level());
    }
    @Test void invalidPolicyAndFeatureRejected(){
        assertThrows(IllegalArgumentException.class,()->risk.calculate(Map.of("llm",n(".5")),Map.of("llm",n("80")),n("30"),n("60"),n("85")));
        assertThrows(IllegalArgumentException.class,()->risk.calculate(Map.of("llm",BigDecimal.ONE),Map.of("llm",n("101")),n("30"),n("60"),n("85")));
    }
    @Test void missingUsableFeatureRejected(){
        assertThrows(IllegalArgumentException.class,()->risk.calculate(Map.of("llm",BigDecimal.ONE),Map.of(),n("30"),n("60"),n("85")));
    }
    @Test void legitimateJacocoExternalDtdDoesNotNeedNetwork(){
        var counts=parse("<!DOCTYPE report SYSTEM 'http://127.0.0.1:1/report.dtd'><report><counter type='LINE' missed='2' covered='8'/></report>");
        assertEquals(8,counts.lineCovered());assertEquals(2,counts.lineMissed());
    }
    @Test void internalDtdAndEntityRejected(){
        assertThrows(IllegalArgumentException.class,()->parse("<!DOCTYPE report [<!ENTITY x '8'>]><report><counter type='LINE' missed='2' covered='&x;'/></report>"));
    }
    @Test void malformedAndDuplicateCountersRejected(){
        assertThrows(IllegalArgumentException.class,()->parse("<report>"));
        assertThrows(IllegalArgumentException.class,()->parse("<report><counter type='LINE' missed='1' covered='4'/><counter type='LINE' missed='1' covered='4'/></report>"));
    }
}
