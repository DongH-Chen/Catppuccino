package dev.cdh.cat;

import java.time.Duration;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * The kitten's mood, an integer between 0 and 100.
 *
 * <p>A new kitten starts at 50. The mood loses one point for every completed two-minute interval and never falls
 * below zero. Because decay is computed from elapsed wall-clock time, it continues while the application is closed
 * and also catches up after a suspension. Small gains keep the fraction of the current two-minute interval, so
 * interacting does not postpone the next decrement.
 *
 * <p>Mood below {@value #LOW_MOOD_THRESHOLD} is low; everything from the threshold upwards is high. Serving a portion
 * of food, finishing a meal and interacting with the kitten restore mood, capped at 100.
 */
public final class CatMood {
    public static final int INITIAL = 50;
    public static final int MAX = 100;
    public static final int MIN = 0;
    public static final long DECAY_INTERVAL_MILLIS = Duration.ofMinutes(2).toMillis();
    public static final int DECAY_STEP = 1;

    /** Values below this threshold count as low, values at or above it count as high. */
    public static final int LOW_MOOD_THRESHOLD = 50;

    /** Mood restored by one left-click on the kitten (petting). */
    public static final int CLICK_GAIN = 5;
    /** Mood restored once when a drag-release actually moved the kitten. */
    public static final int DRAG_GAIN = 5;
    /** Mood restored when one portion is successfully added to the bowl. */
    public static final int FOOD_SERVED_GAIN = 10;
    /** Mood restored when the kitten has finished eating one portion. */
    public static final int MEAL_FINISHED_GAIN = 5;

    public enum MoodLevel {
        LOW,
        HIGH
    }

    /** A consistent pair of values for persistence, taken under one lock. */
    public record Snapshot(int value, long lastDecayAtMillis) {
    }

    private final LongSupplier clock;
    private int value;
    private long lastDecayAtMillis;

    /** Creates a fresh mood of 50 using the system clock. */
    public CatMood() {
        this(INITIAL, System::currentTimeMillis);
    }

    /** Creates a fresh mood of 50 using the supplied clock. */
    public CatMood(LongSupplier clock) {
        this(INITIAL, clock);
    }

    /** Creates a mood that starts its first decay interval at the current time of {@code clock}. */
    public CatMood(int initialValue, LongSupplier clock) {
        this(initialValue, Objects.requireNonNull(clock, "clock").getAsLong(), clock);
    }

    /**
     * Restores a mood from persisted values.
     *
     * @param value              mood between {@value #MIN} and {@value #MAX}
     * @param lastDecayAtMillis  wall-clock time from which elapsed decay should be measured
     * @param clock              source of the current time
     */
    public CatMood(int value, long lastDecayAtMillis, LongSupplier clock) {
        validateValue(value);
        if (lastDecayAtMillis < 0) {
            throw new IllegalArgumentException("Last decay time must not be negative");
        }
        this.clock = Objects.requireNonNull(clock, "clock");
        this.value = value;
        this.lastDecayAtMillis = lastDecayAtMillis;
    }

    /** Applies all decay that has become due by the clock's current time. */
    public synchronized void update() {
        update(clock.getAsLong());
    }

    /** Applies all decay that has become due at {@code now}. */
    public synchronized void update(long now) {
        if (now < lastDecayAtMillis) {
            // The wall clock moved backwards (for example, a manual clock change). Do not subtract mood for time
            // that has not actually passed; restart the interval from the new current time.
            lastDecayAtMillis = now;
            return;
        }
        long elapsed = now - lastDecayAtMillis;
        long intervals = elapsed / DECAY_INTERVAL_MILLIS;
        if (intervals <= 0) {
            return;
        }
        int decrement = (int) Math.min(value, intervals);
        value -= decrement;
        if (value == MIN) {
            // There is nothing left to decay. Anchor a future gain at the current time rather than at an interval
            // boundary that may be far in the past.
            lastDecayAtMillis = now;
        } else {
            // Keep the remainder so the next point is still lost exactly two minutes after the previous one.
            lastDecayAtMillis += intervals * DECAY_INTERVAL_MILLIS;
        }
    }

    /**
     * Restores mood without shifting the decay schedule.
     *
     * @param amount positive amount to add; the result is capped at {@value #MAX}
     */
    public synchronized void increase(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Mood gain must be positive: " + amount);
        }
        value = (int) Math.min(MAX, (long) value + amount);
    }

    public synchronized int value() {
        return value;
    }

    public synchronized MoodLevel level() {
        return value < LOW_MOOD_THRESHOLD ? MoodLevel.LOW : MoodLevel.HIGH;
    }

    public synchronized long lastDecayAtMillis() {
        return lastDecayAtMillis;
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(value, lastDecayAtMillis);
    }

    private static void validateValue(int value) {
        if (value < MIN || value > MAX) {
            throw new IllegalArgumentException("Mood must be between " + MIN + " and " + MAX + ": " + value);
        }
    }
}
