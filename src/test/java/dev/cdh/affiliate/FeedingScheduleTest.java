package dev.cdh.affiliate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeedingScheduleTest {
    private static final long FIFTEEN_MINUTES = FeedingSchedule.INTERVAL_MILLIS;

    @Test
    void mealBecomesDueExactlyFifteenMinutesAfterTheLastOne() {
        FeedingSchedule schedule = new FeedingSchedule(10_000);

        assertEquals(900_000, FIFTEEN_MINUTES);
        assertFalse(schedule.isMealDue(10_000 + FIFTEEN_MINUTES - 1));
        assertTrue(schedule.isMealDue(10_000 + FIFTEEN_MINUTES));
        assertTrue(schedule.isMealDue(10_000 + FIFTEEN_MINUTES * 5));
    }

    @Test
    void recordingAMealStartsAFreshFifteenMinuteInterval() {
        FeedingSchedule schedule = new FeedingSchedule(10_000);
        long completedAt = 10_000 + FIFTEEN_MINUTES + 60_000;

        schedule.recordMeal(completedAt);

        assertEquals(completedAt, schedule.lastMealAtMillis());
        assertFalse(schedule.isMealDue(completedAt + FIFTEEN_MINUTES - 1));
        assertTrue(schedule.isMealDue(completedAt + FIFTEEN_MINUTES));
    }

    @Test
    void rejectsNegativeTimestamps() {
        FeedingSchedule schedule = new FeedingSchedule(0);

        assertThrows(IllegalArgumentException.class, () -> new FeedingSchedule(-1));
        assertThrows(IllegalArgumentException.class, () -> schedule.recordMeal(-1));
    }
}
