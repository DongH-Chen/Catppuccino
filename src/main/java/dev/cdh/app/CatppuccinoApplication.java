package dev.cdh.app;

import dev.cdh.cat.Cat;
import dev.cdh.cat.CatEvents;
import dev.cdh.cat.CatFeeding;
import dev.cdh.cat.CatMood;
import dev.cdh.cat.MoodReactions;
import dev.cdh.event.AsyncEvent;
import dev.cdh.feeding.BowlWindow;
import dev.cdh.feeding.FeedingSchedule;
import dev.cdh.feeding.FoodAddedEvent;
import dev.cdh.feeding.FoodBowl;
import dev.cdh.feeding.MealFinishedEvent;
import dev.cdh.persistence.PetStatePersister;
import dev.cdh.persistence.PetStateStore;
import dev.cdh.resources.ResourcesLoader;
import dev.cdh.settings.AppSettings;
import dev.cdh.settings.SettingsManager;
import dev.cdh.settings.SettingsRuntime;
import dev.cdh.settings.SettingsStore;
import dev.cdh.settings.SettingsWindow;
import dev.cdh.settings.SystemTrayManager;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/**
 * Composition root for the desktop application. It loads persisted state and settings, wires the cat, feeding,
 * persistence and settings components together, then hands control to the UI runtime.
 */
public final class CatppuccinoApplication {
    private CatppuccinoApplication() {
    }

    /** Prepares image loading and starts the application on the Swing event-dispatch thread. */
    public static void launch() {
        ImageIO.setUseCache(true);
        SwingUtilities.invokeLater(CatppuccinoApplication::start);
    }

    private static void start() {
        List<String> availableSkins = ResourcesLoader.availableCatTypes();
        List<String> availableBowls = ResourcesLoader.availableBowlTypes();
        SettingsStore settingsStore = SettingsStore.defaultStore();
        AppSettings loadedSettings = settingsStore.load(availableSkins, availableBowls);
        SettingsManager settingsManager =
                new SettingsManager(settingsStore, availableSkins, availableBowls, loadedSettings);
        String selectedCat = AppSettings.RANDOM_SKIN.equals(loadedSettings.skin()) ? null : loadedSettings.skin();
        String selectedBowl =
                AppSettings.RANDOM_BOWL_SKIN.equals(loadedSettings.bowlSkin()) ? null : loadedSettings.bowlSkin();
        ResourcesLoader resourcesLoader = new ResourcesLoader(selectedCat, selectedBowl);

        long now = System.currentTimeMillis();
        PetStateStore stateStore = PetStateStore.defaultStore();
        PetStateStore.State saved = stateStore.load(now);
        FeedingSchedule schedule = new FeedingSchedule(saved.lastMealAt());
        FoodBowl foodBowl = new FoodBowl(saved.foodPortions());
        CatMood mood = new CatMood(saved.mood(), saved.moodUpdatedAt(), System::currentTimeMillis);
        // Account for time spent closed before the first frame and first save.
        mood.update(now);
        Cat cat = new Cat(resourcesLoader, CatEvents.defaultRegistry(), mood);
        AsyncEvent<FoodAddedEvent> foodAddedEvents = new AsyncEvent<>();
        AsyncEvent<MealFinishedEvent> mealFinishedEvents = new AsyncEvent<>();
        BowlWindow bowlWindow = new BowlWindow(foodBowl, resourcesLoader, foodAddedEvents);
        if (saved.bowlX() != null && saved.bowlY() != null) {
            bowlWindow.restoreLocation(saved.bowlX(), saved.bowlY());
        } else {
            bowlWindow.placeNear(cat.window().getLocation());
        }
        MoodReactions moodReactions = new MoodReactions(cat);
        // Mood rewards run before the persister so a serving's saved snapshot already includes its mood gain.
        foodAddedEvents.subscribe(_ -> moodReactions.onFoodAdded());
        PetStatePersister persister = new PetStatePersister(
                stateStore, schedule, foodBowl, bowlWindow, mood);
        foodAddedEvents.subscribe(_ -> persister.onFoodAdded());
        mealFinishedEvents.subscribe(_ -> persister.onMealFinished());
        CatFeeding feeding = new CatFeeding(
                cat, schedule, bowlWindow, mealFinishedEvents, System::currentTimeMillis);
        cat.attachFeeding(feeding);
        new SettingsRuntime(settingsManager, resourcesLoader, cat, bowlWindow);
        Runtime.getRuntime().addShutdownHook(new Thread(persister::saveNow, "catppuccino-state-save"));
        persister.saveNow();

        SettingsWindow settingsWindow = new SettingsWindow(settingsManager, availableSkins, availableBowls);
        new SystemTrayManager(settingsManager, availableSkins, availableBowls, settingsWindow::open).install();

        new CatController(cat, bowlWindow, persister).start();
    }
}
