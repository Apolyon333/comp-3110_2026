public class Inventory {
    private int stock = 0;

    public void addItems(int n) {
        stock += n;
        logChange("add", n);
    }

    public void removeItems(int n) {
        stock -= n;
        logChange("remove", n);
    }

    private void logChange(String op, int n) {
        System.out.println(op + " " + n + " -> " + stock);
    }

    public int getStock() {
        return stock;
    }
}
