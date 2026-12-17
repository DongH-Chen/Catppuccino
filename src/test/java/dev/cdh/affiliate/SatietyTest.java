package dev.cdh.affiliate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SatietyTest {
    private static final long FIVE_MINUTES = Satiety.DECAY_INTERVAL_MILLIS;

    @Test
    void decaysExactlyOnePointPerFiveMinutes() {
        Satiety satiety = new Satiety(100, 0);

        assertEquals(100, satiety.update(FIVE_MINUTES - 1));
        assertEquals(99, satiety.update(FIVE_MINUTES));
        assertEquals(98, satiety.update(FIVE_MINUTES * 2));
        assertEquals(96, satiety.update(FIVE_MINUTES * 4));
    }

    @Test
    void keepsPartialIntervalProgressBetweenUpdates() {
        Satiety satiety = new Satiety(50, 0);

        assertEquals(50, satiety.update(4 * 60_000));
        assertEquals(49, satiety.update(6 * 60_000));
        assertEquals(49, satiety.update(10 * 60_000 - 1));
        assertEquals(48, satiety.update(10 * 60_000));
    }

    @Test
    void clampsAtZeroAndHandlesVeryLongAbsences() {
        Satiety satiety = new Satiety(3, 0);

        assertEquals(0, satiety.update(1_000_000_000_000L));
        assertEquals(0, satiety.update(2_000_000_000_000L));
        assertTrue(satiety.isLow());
    }

    @Test
    void ignoresBackwardsClockSoTimeIsNeverCountedTwice() {
        Satiety satiety = new Satiety(60, 1_000_000);

        assertEquals(60, satiety.update(900_000));
        assertEquals(1_000_000, satiety.lastUpdatedAtMillis());
    }

    @Test
    void lowThresholdIsInclusiveAndFeedClampsToMaximum() {
        Satiety satiety = new Satiety(30, 0);
        assertTrue(satiety.isLow());
        satiety.feed(Satiety.MEAL_RESTORE);
        assertEquals(65, satiety.value());
        assertFalse(satiety.isLow());

        satiety.feed(500);
        assertEquals(Satiety.MAX, satiety.value());
        assertThrows(IllegalArgumentException.class, () -> satiety.feed(0));
    }

    @Test
    void rejectsOutOfRangeInitialValue() {
        assertThrows(IllegalArgumentException.class, () -> new Satiety(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Satiety(101, 0));
    }
}
