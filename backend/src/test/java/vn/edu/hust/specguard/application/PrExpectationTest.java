package vn.edu.hust.specguard.application;

import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.TextNode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PrExpectationTest {
    @Test void withdrawalExpectations() {
        var name=TextNode.valueOf("IllegalArgumentException");
        String code="assertThrows(IllegalArgumentException.class, () -> demo.Withdrawal.remaining(100,101));";
        assertEquals(name.asText(),WorkerTransactions.expectedException(code,name));
        assertNull(WorkerTransactions.expectedException(code,IntNode.valueOf(0)));
        assertNull(WorkerTransactions.expectedException(code,TextNode.valueOf("OtherException")));
        assertNull(WorkerTransactions.expectedException("assertEquals(\"IllegalArgumentException\", result);",name));
    }
}
