package dev.cdh.cat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CatMoodTest {
    private static final long I = CatMood.DECAY_INTERVAL_MILLIS;

    @Test
    void freshMoodIsFiftyOutOfOneHundred() {
        CatMood mood = new CatMood(() -> 10_000L);

        assertEquals(50, mood.value());
        assertEquals(50, CatMood.INITIAL);
        assertEquals(100, CatMood.MAX);
        assertEquals(120_000, I);
        assertEquals(CatMood.MoodLevel.HIGH, mood.level());
    }

    @Test
    void losesExactlyOnePointEveryTwoMinutes() {
        CatMood mood = new CatMood(() -> 0L);

        mood.update(I - 1);
        assertEquals(50, mood.value(), "nothing is lost before the first full interval");
        mood.update(I);
        assertEquals(49, mood.value());
        assertEquals(CatMood.MoodLevel.LOW, mood.level(), "one point below the starting mood is already low");
        mood.update(3 * I + 5_000);
        assertEquals(47, mood.value(), "two more complete intervals passed");
        assertEquals(3 * I, mood.lastDecayAtMillis(), "the unfinished interval remainder is retained");
        mood.update(4 * I - 1);
        assertEquals(47, mood.value());
        mood.update(4 * I);
        assertEquals(46, mood.value());
    }

    @Test
    void thresholdSplitsLowAndHighWithoutAGap() {
        assertEquals(CatMood.MoodLevel.LOW, new CatMood(0, () -> 0L).level());
        assertEquals(CatMood.MoodLevel.LOW, new CatMood(49, () -> 0L).level());
        assertEquals(CatMood.MoodLevel.HIGH, new CatMood(50, () -> 0L).level());
        assertEquals(CatMood.MoodLevel.HIGH, new CatMood(100, () -> 0L).level());
    }

    @Test
    void decayCanAccountForSeveralMissedIntervalsAndStopsAtZero() {
        CatMood mood = new CatMood(5, () -> 0L);

        mood.update(10 * I + 123);
        assertEquals(0, mood.value());

        mood.update(200 * I);
        assertEquals(0, mood.value(), "mood must never fall below zero");

        mood.increase(3);
        mood.update(200 * I + I - 1);
        assertEquals(3, mood.value(), "a gain after hitting zero starts a fresh decay interval");
        mood.update(201 * I + 123);
        assertEquals(2, mood.value());
    }

    @Test
    void interactionsRaiseMoodAndDoNotResetTheDecayTimer() {
        CatMood mood = new CatMood(() -> 0L);

        mood.update(I - 1);
        mood.increase(CatMood.CLICK_GAIN);
        assertEquals(55, mood.value());
        assertEquals(0, mood.lastDecayAtMillis());
        mood.update(I);
        assertEquals(54, mood.value(), "a gain does not postpone the already running two-minute interval");
        mood.increase(CatMood.DRAG_GAIN);
        assertEquals(59, mood.value());
        mood.increase(CatMood.FOOD_SERVED_GAIN);
        assertEquals(69, mood.value());
        mood.increase(CatMood.MEAL_FINISHED_GAIN);
        assertEquals(74, mood.value());
    }

    @Test
    void increasesAreCappedAtOneHundred() {
        CatMood mood = new CatMood(98, () -> 0L);

        mood.increase(10);

        assertEquals(100, mood.value());
        mood.increase(1);
        assertEquals(100, mood.value());
    }

    @Test
    void restoredMoodDecaysOfflineTimeFromItsSavedAnchor() {
        long savedAt = 1_000_000;
        CatMood mood = new CatMood(60, savedAt, () -> savedAt + 7 * I + 1_000);

        mood.update();

        assertEquals(53, mood.value());
        assertEquals(savedAt + 7 * I, mood.lastDecayAtMillis());
    }

    @Test
    void clockMovingBackwardsRestartsTheIntervalWithoutRemovingMood() {
        CatMood mood = new CatMood(60, 10_000, () -> 5_000L);

        mood.update();
        assertEquals(60, mood.value());
        assertEquals(5_000, mood.lastDecayAtMillis());

        mood.update(5_000 + I);
        assertEquals(59, mood.value());
    }

    @Test
    void snapshotReportsValueAndAnchorTogether() {
        long start = 20_000;
        CatMood mood = new CatMood(70, start, () -> start + I + 900);
        mood.update();

        CatMood.Snapshot snapshot = mood.snapshot();

        assertEquals(69, snapshot.value());
        assertEquals(start + I, snapshot.lastDecayAtMillis());
    }

    @Test
    void rejectsInvalidValuesAndNonPositiveGains() {
        assertThrows(IllegalArgumentException.class, () -> new CatMood(-1, () -> 0L));
        assertThrows(IllegalArgumentException.class, () -> new CatMood(101, () -> 0L));
        assertThrows(IllegalArgumentException.class, () -> new CatMood(50, -1, () -> 0L));
        assertThrows(IllegalArgumentException.class, () -> new CatMood(50, () -> 0L).increase(0));
        assertThrows(IllegalArgumentException.class, () -> new CatMood(50, () -> 0L).increase(-5));
    }
}
