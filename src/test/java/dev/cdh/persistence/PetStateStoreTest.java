package dev.cdh.persistence;

import dev.cdh.cat.CatMood;
import dev.cdh.feeding.FeedingSchedule;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PetStateStoreTest {
    @TempDir
    Path tempDirectory;

    @Test
    void roundTripsLastMealFoodAndBowlPosition() throws Exception {
        Path file = tempDirectory.resolve("nested").resolve("state.properties");
        PetStateStore store = new PetStateStore(file);
        PetStateStore.State expected = new PetStateStore.State(12_000, 2, -120, 340, 63, 18_000);

        store.save(expected);

        assertEquals(expected, store.load(20_000));
    }

    @Test
    void missingStateStartsAFreshScheduleWithAnEmptyBowl() {
        PetStateStore store = new PetStateStore(tempDirectory.resolve("missing.properties"));

        assertEquals(PetStateStore.State.fresh(50_000), store.load(50_000));
    }

    @Test
    void corruptFieldsFallBackIndividually() throws Exception {
        Path file = tempDirectory.resolve("state.properties");
        Files.writeString(file, """
                lastMealAt=1500
                food.portions=not-a-number
                bowl.x=not-a-number
                bowl.y=400
                """);

        PetStateStore.State loaded = new PetStateStore(file).load(2000);

        assertEquals(1500, loaded.lastMealAt());
        assertEquals(0, loaded.foodPortions());
        assertNull(loaded.bowlX());
        assertNull(loaded.bowlY());
        assertEquals(CatMood.INITIAL, loaded.mood());
        assertEquals(2000, loaded.moodUpdatedAt(), "legacy files start a fresh mood interval at load time");
    }

    @Test
    void legacySatietyFieldsAreIgnoredAndStartAFreshSchedule() throws Exception {
        Path file = tempDirectory.resolve("state.properties");
        Files.writeString(file, """
                satiety=100
                satiety.updatedAt=1500
                food.portions=2
                """);

        PetStateStore.State loaded = new PetStateStore(file).load(2000);

        assertEquals(2000, loaded.lastMealAt());
        assertEquals(2, loaded.foodPortions());
        assertEquals(CatMood.INITIAL, loaded.mood());
        assertEquals(2000, loaded.moodUpdatedAt());
    }

    @Test
    void futureLastMealTimeIsResetToNow() throws Exception {
        Path file = tempDirectory.resolve("state.properties");
        Files.writeString(file, "lastMealAt=9000\n");

        assertEquals(2000, new PetStateStore(file).load(2000).lastMealAt());
    }

    @Test
    void savedMealTimeLetsTheScheduleAdvanceWhileAppWasClosed() {
        PetStateStore.State old = new PetStateStore.State(
                1_000_000, 0, null, null, CatMood.INITIAL, 1_000_000);
        long reopenedAt = 1_000_000 + FeedingSchedule.INTERVAL_MILLIS;

        assertTrue(new FeedingSchedule(old.lastMealAt()).isMealDue(reopenedAt));
    }

    @Test
    void savedMoodAnchorLetsOfflineTimeCountTowardsDecay() throws Exception {
        Path file = tempDirectory.resolve("state.properties");
        PetStateStore store = new PetStateStore(file);
        long savedAt = 1_000_000;
        store.save(new PetStateStore.State(savedAt, 0, null, null, 64, savedAt));

        long reopenedAt = savedAt + 5 * CatMood.DECAY_INTERVAL_MILLIS + 1;
        PetStateStore.State loaded = store.load(reopenedAt);
        CatMood mood = new CatMood(loaded.mood(), loaded.moodUpdatedAt(), () -> reopenedAt);
        mood.update();

        assertEquals(59, mood.value(), "five full intervals elapsed while the application was closed");
    }

    @Test
    void corruptMoodPairFallsBackToAFreshMoodAtLoadTime() throws Exception {
        Path file = tempDirectory.resolve("state.properties");
        Files.writeString(file, """
                lastMealAt=1500
                mood.value=150
                mood.updatedAt=1000
                """);

        PetStateStore.State loaded = new PetStateStore(file).load(2000);

        assertEquals(CatMood.INITIAL, loaded.mood());
        assertEquals(2000, loaded.moodUpdatedAt());
    }

    @Test
    void futureMoodTimestampIsClampedWithoutResettingTheSavedValue() throws Exception {
        Path file = tempDirectory.resolve("state.properties");
        Files.writeString(file, """
                lastMealAt=1500
                mood.value=72
                mood.updatedAt=9000
                """);

        PetStateStore.State loaded = new PetStateStore(file).load(2000);

        assertEquals(72, loaded.mood());
        assertEquals(2000, loaded.moodUpdatedAt());
    }
}
