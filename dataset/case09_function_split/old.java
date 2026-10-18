public class Stats {

    public int sumPositive(int[] data) {
        int sum = 0;
        // keep only positive numbers
        int[] positives = new int[data.length];
        int n = 0;
        for (int v : data) {
            if (v > 0) {
                positives[n++] = v;
            }
        }
        for (int i = 0; i < n; i++) {
            sum += positives[i];
        }
        return sum;
    }

    public int count(int[] data) {
        return data.length;
    }
}
