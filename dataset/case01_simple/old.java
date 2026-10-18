public class Counter {
    private int count;

    public Counter() {
        count = 0;
    }

    public void increment() {
        count++;
    }

    public void reset() {
        count = 0;
        System.out.println("reset");
    }

    public int getCount() {
        return count;
    }
}
