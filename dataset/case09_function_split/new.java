public class Stats {

    public int sumPositive(int[] data) {
        int sum = 0;
        int[] positives = filterPositive(data);
        for (int i = 0; i < positives.length; i++) {
            sum += positives[i];
        }
        return sum;
    }

    private int[] filterPositive(int[] data) {
        // keep only positive numbers
        int[] positives = new int[data.length];
        int n = 0;
        for (int v : data) {
            if (v > 0) {
                positives[n++] = v;
            }
        }
        return java.util.Arrays.copyOf(positives, n);
    }

    public int count(int[] data) {
        return data.length;
    }
}
