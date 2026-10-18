public class MathUtils {
    private int calls = 0;

    public int add(int first, int second) {
        calls++;
        int sum = 0;
        sum = first + second;
        return sum;
    }

    public int multiply(int first, int second) {
        calls++;
        int sum = 1;
        sum = first * second;
        return sum;
    }

    public int subtract(int first, int second) {
        calls++;
        return first - second;
    }

    public int getCalls() {
        return calls;
    }
}
