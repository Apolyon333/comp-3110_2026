public class Invoice {
    private double subtotal;
    private double taxRate;

    public double total() {
        double tax = subtotal * taxRate;
        double result = subtotal + tax;
        return result;
    }

    public String label(String customer) {
        return "Invoice for " + customer.trim().toUpperCase() + ": " + total();
    }

    public boolean isLarge() {
        return total() > 1000;
    }
}
