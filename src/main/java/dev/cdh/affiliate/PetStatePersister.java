package dev.cdh.affiliate;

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
    private boolean saveErrorReported;

    public PetStatePersister(
            PetStateStore stateStore,
            FeedingSchedule schedule,
            FoodBowl foodBowl,
            BowlWindow bowlWindow) {
        this.stateStore = stateStore;
        this.schedule = schedule;
        this.foodBowl = foodBowl;
        this.bowlWindow = bowlWindow;
    }

    public void onFoodAdded(FoodAddedEvent event) {
        saveNow();
    }

    public void onMealFinished(MealFinishedEvent event) {
        saveNow();
    }

    public void saveNow() {
        Point bowlLocation = bowlWindow.getLocation();
        try {
            stateStore.save(new PetStateStore.State(
                    schedule.lastMealAtMillis(),
                    foodBowl.portions(),
                    bowlLocation.x,
                    bowlLocation.y));
        } catch (IOException e) {
            if (!saveErrorReported) {
                saveErrorReported = true;
                System.err.println("Failed to save Catppuccino pet state: " + e.getMessage());
            }
        }
    }
}
