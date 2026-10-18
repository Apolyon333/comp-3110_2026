public class MathUtils {
    private int calls = 0;

    public int add(int first, int sec) {
        calls++;
        int tot = 0;
        tot = first + sec;
        return tot;
    }

    public int multiply(int first, int sec) {
        calls++;
        int tot = 1;
        tot = first * sec;
        return tot;
    }

    public int subtract(int first, int sec) {
        calls++;
        return first - sec;
    }

    public int getCalls() {
        return calls;
    }
}
