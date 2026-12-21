public class Account {
    private double balance;
    private int transactions;

    public void deposit(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        balance += amount;
        transactions++;
    }

    public void withdraw(double amount) {
        if (amount > balance) {
            throw new IllegalStateException("insufficient funds");
        }
        balance -= amount;
        transactions++;
    }

    public int getTransactions() {
        return transactions;
    }

    public double getBalance() {
        return balance;
    }
}
