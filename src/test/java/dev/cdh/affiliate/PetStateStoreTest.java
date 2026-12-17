package dev.cdh.affiliate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PetStateStoreTest {
    @TempDir
    Path tempDirectory;

    @Test
    void roundTripsHiddenSatietyFoodAndBowlPosition() throws Exception {
        Path file = tempDirectory.resolve("nested").resolve("state.properties");
        PetStateStore store = new PetStateStore(file);
        PetStateStore.State expected = new PetStateStore.State(64, 12_000, 2, -120, 340);

        store.save(expected);

        assertEquals(expected, store.load(20_000));
    }

    @Test
    void missingStateStartsFullWithAnEmptyBowl() {
        PetStateStore store = new PetStateStore(tempDirectory.resolve("missing.properties"));

        assertEquals(PetStateStore.State.fresh(50_000), store.load(50_000));
    }

    @Test
    void corruptFieldsFallBackIndividually() throws Exception {
        Path file = tempDirectory.resolve("state.properties");
        Files.writeString(file, """
                satiety=999
                satiety.updatedAt=1500
                food.portions=not-a-number
                bowl.x=not-a-number
                bowl.y=400
                """);

        PetStateStore.State loaded = new PetStateStore(file).load(2000);

        assertEquals(100, loaded.satiety());
        assertEquals(1500, loaded.satietyUpdatedAt());
        assertEquals(0, loaded.foodPortions());
        assertNull(loaded.bowlX());
        assertNull(loaded.bowlY());
    }

    @Test
    void savedUpdateTimeDecaysWhileAppWasClosed() {
        // Simulate a state saved two full intervals ago.
        PetStateStore.State old = new PetStateStore.State(80, 1_000_000, 0, null, null);
        long reopenedAt = 1_000_000 + 2 * Satiety.DECAY_INTERVAL_MILLIS + 1;

        Satiety satiety = new Satiety(old.satiety(), old.satietyUpdatedAt());
        assertEquals(78, satiety.update(reopenedAt));
    }
}
