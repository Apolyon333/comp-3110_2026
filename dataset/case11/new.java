public class Inventory {
    private int stock = 0;

    public void restock(int n) {
        stock += n;
        audit("add", n);
    }

    public void withdraw(int n) {
        stock -= n;
        audit("remove", n);
    }

    private void audit(String op, int n) {
        System.out.println(op + " " + n + " -> " + stock);
    }

    public int currentStock() {
        return stock;
    }
}
