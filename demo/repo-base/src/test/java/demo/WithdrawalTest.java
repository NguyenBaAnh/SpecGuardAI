package demo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WithdrawalTest {
    @Test void partialWithdrawal() { assertEquals(40, Withdrawal.remaining(100,60)); }
    @Test void excessWithdrawal() { assertThrows(IllegalArgumentException.class, () -> Withdrawal.remaining(100,101)); }
    @Test void zeroWithdrawal() { assertThrows(IllegalArgumentException.class, () -> Withdrawal.remaining(100,0)); }
}
