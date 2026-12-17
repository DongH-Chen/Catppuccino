package dev.cdh;

import dev.cdh.affiliate.Cat;
import dev.cdh.affiliate.CatController;
import dev.cdh.affiliate.CatFeeding;
import dev.cdh.affiliate.AsyncEvent;
import dev.cdh.affiliate.BowlWindow;
import dev.cdh.affiliate.FoodAddedEvent;
import dev.cdh.affiliate.FoodBowl;
import dev.cdh.affiliate.MealFinishedEvent;
import dev.cdh.affiliate.PetStatePersister;
import dev.cdh.affiliate.PetStateStore;
import dev.cdh.affiliate.ResourcesLoader;
import dev.cdh.affiliate.Satiety;
import dev.cdh.affiliate.SystemTrayManager;

import javax.imageio.ImageIO;
import javax.swing.*;

public final class Main {

    static void main() {
        ImageIO.setUseCache(true);
        SwingUtilities.invokeLater(() -> {
            SystemTrayManager.initialize();
            ResourcesLoader resourcesLoader = new ResourcesLoader();
            long now = System.currentTimeMillis();
            PetStateStore stateStore = PetStateStore.defaultStore();
            PetStateStore.State saved = stateStore.load(now);
            Satiety satiety = new Satiety(saved.satiety(), saved.satietyUpdatedAt());
            // Account for time spent closed as well as the current session.
            satiety.update(now);
            FoodBowl foodBowl = new FoodBowl(saved.foodPortions());
            Cat cat = new Cat(resourcesLoader);
            AsyncEvent<FoodAddedEvent> foodAddedEvents = new AsyncEvent<>();
            AsyncEvent<MealFinishedEvent> mealFinishedEvents = new AsyncEvent<>();
            BowlWindow bowlWindow = new BowlWindow(foodBowl, resourcesLoader, foodAddedEvents);
            if (saved.bowlX() != null && saved.bowlY() != null) {
                bowlWindow.restoreLocation(saved.bowlX(), saved.bowlY());
            } else {
                bowlWindow.placeNear(cat.window().getLocation());
            }

            PetStatePersister persister = new PetStatePersister(stateStore, satiety, foodBowl, bowlWindow);
            foodAddedEvents.subscribe(persister::onFoodAdded);
            mealFinishedEvents.subscribe(persister::onMealFinished);
            CatFeeding feeding = new CatFeeding(
                    cat, satiety, bowlWindow, mealFinishedEvents, System::currentTimeMillis);
            cat.attachFeeding(feeding);
            Runtime.getRuntime().addShutdownHook(new Thread(persister::saveNow, "catppuccino-state-save"));
            persister.saveNow();

            CatController controller = new CatController(cat, bowlWindow, persister);
            controller.start();
        });
    }
}
