/**
 * Simple retry policy with linear backoff.
 */
public class Retry {
    private static final int MAX_ATTEMPTS = 3;
    private static final long BASE_DELAY_MS = 500L;

    private int attempts = 0;

    /** Returns true while more attempts are allowed. */
    public boolean shouldRetry() {
        return attempts < MAX_ATTEMPTS;
    }

    /** Delay before the next attempt, in milliseconds. */
    public long delayMillis() {
        return BASE_DELAY_MS * attempts;
    }

    public void recordAttempt() {
        attempts++;
    }
}
