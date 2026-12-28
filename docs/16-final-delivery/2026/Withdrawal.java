public class Withdrawal {
    public static int remaining(int balance, int amount) {
        if (amount <= 0 || amount >= balance) {
            throw new IllegalArgumentException();
        }
        return balance - amount;
    }
}
