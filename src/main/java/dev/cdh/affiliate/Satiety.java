package dev.cdh.affiliate;

import java.time.Duration;

/**
 * The kitten's hidden fullness value.
 *
 * <p>The value starts at {@value #MAX}, is clamped to {@code 0..MAX}, and loses one point for every complete
 * {@link #DECAY_INTERVAL_MILLIS} that passes. The remaining fraction of an interval is kept, so repeated updates do
 * not make the value decay faster. The value is intentionally never shown in the UI.
 */
public final class Satiety {
    public static final int MAX = 100;
    /** At or below this hidden value the kitten leaves for the food bowl when it has food. */
    public static final int LOW_THRESHOLD = 30;
    /** Fullness restored by one portion of kibble. */
    public static final int MEAL_RESTORE = 35;
    public static final long DECAY_INTERVAL_MILLIS = Duration.ofMinutes(5).toMillis();

    private int value;
    private long lastUpdatedAtMillis;

    /**
     * @param value current hidden fullness, in {@code 0..MAX}
     * @param lastUpdatedAtMillis wall-clock time at which decay accounting last stopped
     */
    public Satiety(int value, long lastUpdatedAtMillis) {
        if (value < 0 || value > MAX) {
            throw new IllegalArgumentException("Satiety must be between 0 and " + MAX + ": " + value);
        }
        if (lastUpdatedAtMillis < 0) {
            throw new IllegalArgumentException("Last update time must not be negative");
        }
        this.value = value;
        this.lastUpdatedAtMillis = lastUpdatedAtMillis;
    }

    /**
     * Applies all complete five-minute decay intervals between the last update and {@code now}.
     *
     * <p>A clock that moves backwards is ignored; time is only counted once it moves beyond the previous update.
     *
     * @return the fullness after applying the decay, clamped to {@code 0..MAX}
     */
    public int update(long now) {
        if (now <= lastUpdatedAtMillis) {
            return value;
        }
        long elapsed = now - lastUpdatedAtMillis;
        long intervals = elapsed / DECAY_INTERVAL_MILLIS;
        if (intervals == 0) {
            return value;
        }
        value = (int) Math.max(0L, value - intervals);
        lastUpdatedAtMillis += intervals * DECAY_INTERVAL_MILLIS;
        return value;
    }

    /** Adds the fullness from a meal and clamps it to {@link #MAX}. */
    public void feed(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Meal amount must be positive");
        }
        value = Math.min(MAX, value + amount);
    }

    public int value() {
        return value;
    }

    public long lastUpdatedAtMillis() {
        return lastUpdatedAtMillis;
    }

    /** Whether the kitten is hungry enough to walk to a filled bowl on its own. */
    public boolean isLow() {
        return value <= LOW_THRESHOLD;
    }
}
