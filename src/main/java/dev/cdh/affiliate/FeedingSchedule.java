package dev.cdh.affiliate;

import java.time.Duration;

/**
 * Tracks when the kitten is due for its next meal by elapsed time rather than by a fullness score.
 *
 * <p>A meal becomes due once {@value #INTERVAL_MILLIS} milliseconds have passed since the previous meal began. The
 * last-meal timestamp is saved with the rest of the pet state, so the schedule also advances while the app is closed.
 * Being due does not consume food on its own: if the bowl is empty, the kitten stays due until food is added.
 */
public final class FeedingSchedule {
    /** Time between the starts of consecutive meals. */
    public static final long INTERVAL_MILLIS = Duration.ofMinutes(15).toMillis();

    private long lastMealAtMillis;

    /**
     * @param lastMealAtMillis wall-clock time at which the last meal began, or the launch time for a fresh pet
     */
    public FeedingSchedule(long lastMealAtMillis) {
        if (lastMealAtMillis < 0) {
            throw new IllegalArgumentException("Last meal time must not be negative");
        }
        this.lastMealAtMillis = lastMealAtMillis;
    }

    /** Whether at least 15 minutes have passed since the last meal began. */
    public boolean isMealDue(long now) {
        return now - lastMealAtMillis >= INTERVAL_MILLIS;
    }

    /** Records that a meal has begun and starts the next 15-minute interval. */
    public void recordMeal(long now) {
        if (now < 0) {
            throw new IllegalArgumentException("Meal time must not be negative");
        }
        lastMealAtMillis = now;
    }

    public long lastMealAtMillis() {
        return lastMealAtMillis;
    }
}
