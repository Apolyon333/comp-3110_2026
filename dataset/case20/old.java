public class Retry {
    private int attempts = 0;

    public boolean shouldRetry() {
        // System.out.println("attempt " + attempts);
        return attempts < 3;
    }

    public long delayMillis() {
        return 500L * attempts;
    }

    public void recordAttempt() {
        attempts++;
    }
}
