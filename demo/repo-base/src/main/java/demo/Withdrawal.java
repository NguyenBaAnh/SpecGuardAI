package demo;
public final class Withdrawal {
    private Withdrawal() {}
    public static int remaining(int balance, int amount) {
        if (balance < 0 || amount <= 0 || amount >= balance) {
            throw new IllegalArgumentException("Invalid withdrawal");
        }
        return balance - amount;
    }
}
