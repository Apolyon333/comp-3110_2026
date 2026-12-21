public class Invoice {
    private double subtotal;
    private double taxRate;

    public double total() {
        return subtotal + subtotal * taxRate;
    }

    public String label(String customer) {
        String name = customer.trim().toUpperCase();
        return "Invoice for " + name + ": " + total();
    }

    public boolean isLarge() {
        return total() > 1000;
    }
}
