package vn.edu.hust.specguard.api;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JunitSummaryTest {
    private static final String PR="""
        └─ SpecGuardGeneratedTest ✔
           ├─ partialWithdrawal() ✔
           ├─ overdraw() ✔
           └─ fullWithdrawal() ✘ Invalid withdrawal
        Test run finished after 218 ms
        [  2 containers successful ]
        [  3 tests found ]
        [  0 tests skipped ]
        [  3 tests started ]
        [  0 tests aborted ]
        [  2 tests successful ]
        [  1 tests failed ]
        """;
    private Map<String,Object> row(String status,String log){
        return new LinkedHashMap<>(Map.of("status",status,"details",log));
    }
    @Test void mixedMethodsInOneApprovedCandidate(){
        var report=JunitSummary.report(Map.of("total",1),List.of(row("FAIL",PR)));
        assertEquals(3,report.get("total"));
        assertEquals(1,report.get("candidateTotal"));
        assertEquals(2,report.get("pass"));
        assertEquals(1,report.get("fail"));
        assertEquals(66.7,report.get("successPercent"));
        assertEquals(new JunitSummary.Method("fullWithdrawal()","FAIL"),JunitSummary.read("FAIL",PR).methods().getLast());
    }
    @Test void displayNamesAndMultipleCandidates(){
        var two=PR.replace("   └─ fullWithdrawal() ✘ Invalid withdrawal","")
            .replace("3 tests","2 tests").replace("1 tests failed","0 tests failed")
            .replace("partialWithdrawal()","Rút một phần");
        var four=PR.replace("   └─ fullWithdrawal()", "   ├─ secondFailure() ✘ Error\n   └─ fullWithdrawal()")
            .replace("3 tests","4 tests").replace("1 tests failed","2 tests failed");
        var report=JunitSummary.report(Map.of("total",3),List.of(row("PASS",two),row("FAIL",PR),row("FAIL",four)));
        assertEquals(9,report.get("total"));
        assertEquals(6,report.get("pass"));
        assertEquals(3,report.get("fail"));
        assertEquals(66.7,report.get("successPercent"));
        assertEquals("Rút một phần",JunitSummary.read("PASS",two).methods().getFirst().name());
    }
    @Test void aggregatesCountsInsteadOfAveragingRates(){
        String other=PR.replace("3 tests started","2 tests started").replace("2 tests successful","1 tests successful")
            .replace("1 tests failed","0 tests failed").replace("0 tests skipped","1 tests skipped").replace("0 tests aborted","1 tests aborted");
        var report=JunitSummary.report(Map.of("total",3),List.of(row("FAIL",PR),row("PASS",other),row("TIMEOUT","")));
        assertEquals(75.0,report.get("successPercent"));
        assertEquals(1,report.get("errors"));
        assertEquals(1,report.get("aborted"));
        assertEquals(1,report.get("skipped"));
    }
    @Test void neverGuessesMethodCountsFromBrokenLogs(){
        var report=JunitSummary.report(Map.of("total",2),List.of(row("COMPILE_ERROR","invalid"),row("PASS",PR.substring(0,100))));
        assertEquals(2,report.get("errors"));
        assertEquals(0,report.get("total"));
        assertNull(report.get("successPercent"));
    }
}
