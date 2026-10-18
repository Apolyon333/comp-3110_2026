public class Setup {
    private final java.util.List<String> names = new java.util.ArrayList<>();
    private int total = 0;

    public void init() {
        printHeader();
        loadNames();
        resetTotal();
    }

    private void printHeader() {
        System.out.println("Setup ready");
    }

    private void resetTotal() {
        total = 0;
    }

    private void loadNames() {
        names.add("alice");
        names.add("bob");
    }
}
