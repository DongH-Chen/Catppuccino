package dev.cdh.persistence;

import dev.cdh.cat.CatMood;
import dev.cdh.feeding.BowlWindow;
import dev.cdh.feeding.FeedingSchedule;
import dev.cdh.feeding.FoodAddedEvent;
import dev.cdh.feeding.FoodBowl;
import dev.cdh.feeding.MealFinishedEvent;
import java.awt.Point;
import java.io.IOException;

/**
 * Saves the pet state when a feeding event completes, periodically, and on shutdown.
 */
public final class PetStatePersister {
    private final PetStateStore stateStore;
    private final FeedingSchedule schedule;
    private final FoodBowl foodBowl;
    private final BowlWindow bowlWindow;
    private final CatMood mood;
    private boolean saveErrorReported;

    public PetStatePersister(
            PetStateStore stateStore,
            FeedingSchedule schedule,
            FoodBowl foodBowl,
            BowlWindow bowlWindow,
            CatMood mood) {
        this.stateStore = stateStore;
        this.schedule = schedule;
        this.foodBowl = foodBowl;
        this.bowlWindow = bowlWindow;
        this.mood = mood;
    }

    public void onFoodAdded(FoodAddedEvent event) {
        saveNow();
    }

    public void onMealFinished(MealFinishedEvent event) {
        saveNow();
    }

    public void saveNow() {
        Point bowlLocation = bowlWindow.getLocation();
        CatMood.Snapshot moodSnapshot = mood.snapshot();
        try {
            stateStore.save(new PetStateStore.State(
                    schedule.lastMealAtMillis(),
                    foodBowl.portions(),
                    bowlLocation.x,
                    bowlLocation.y,
                    moodSnapshot.value(),
                    moodSnapshot.lastDecayAtMillis()));
        } catch (IOException e) {
            if (!saveErrorReported) {
                saveErrorReported = true;
                System.err.println("Failed to save Catppuccino pet state: " + e.getMessage());
            }
        }
    }
}
