public class WalletDemo {
    public static int remaining(int balance, int amount) {
        if (balance < 0 || amount <= 0 || amount > balance) {
            throw new IllegalArgumentException("Invalid withdrawal");
        }
        return balance - amount;
    }

    private static void check(int balance, int amount, String expected) {
        String actual;
        try {
            actual = Integer.toString(remaining(balance, amount));
        } catch (IllegalArgumentException ex) {
            actual = "REJECT";
        }
        System.out.printf("%s | balance=%d amount=%d | expected=%s actual=%s%n",
                expected.equals(actual) ? "PASS" : "FAIL", balance, amount, expected, actual);
    }

    public static void main(String[] args) {
        check(100, 60, "40");
        check(100, 100, "0");
        check(100, 101, "REJECT");
        check(100, 0, "REJECT");
        check(100, -1, "REJECT");
        check(-1, 1, "REJECT");
    }
}
