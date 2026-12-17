package dev.cdh.affiliate;

import java.awt.Point;
import java.io.IOException;

/**
 * Saves the pet state when a feeding event completes, periodically, and on shutdown.
 */
public final class PetStatePersister {
    private final PetStateStore stateStore;
    private final Satiety satiety;
    private final FoodBowl foodBowl;
    private final BowlWindow bowlWindow;
    private boolean saveErrorReported;

    public PetStatePersister(
            PetStateStore stateStore,
            Satiety satiety,
            FoodBowl foodBowl,
            BowlWindow bowlWindow) {
        this.stateStore = stateStore;
        this.satiety = satiety;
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
        long now = System.currentTimeMillis();
        satiety.update(now);
        Point bowlLocation = bowlWindow.getLocation();
        try {
            stateStore.save(new PetStateStore.State(
                    satiety.value(),
                    satiety.lastUpdatedAtMillis(),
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
