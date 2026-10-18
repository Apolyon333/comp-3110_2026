public class Counter {
    private int count;
    private String name = "counter";

    public Counter() {
        count = 0;
    }

    public void increment() {
        count += 1;
    }

    public void reset() {
        count = 0;
    }

    public int getCount() {
        return count;
    }

    public String getName() {
        return name;
    }
}
