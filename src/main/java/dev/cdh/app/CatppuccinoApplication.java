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
        StartupSettings settings = loadStartupSettings();
        PetRuntime pet = createPetRuntime(settings.resourcesLoader(), System.currentTimeMillis());

        new SettingsRuntime(settings.settingsManager(), settings.resourcesLoader(), pet.cat(), pet.bowlWindow());
        registerStatePersistence(pet.persister());
        installTray(settings);

        new CatController(pet.cat(), pet.bowlWindow(), pet.persister()).start();
    }

    /** Discovers the available skins and prepares the settings and image resources selected by the user. */
    private static StartupSettings loadStartupSettings() {
        List<String> availableSkins = ResourcesLoader.availableCatTypes();
        List<String> availableBowls = ResourcesLoader.availableBowlTypes();
        SettingsStore settingsStore = SettingsStore.defaultStore();
        AppSettings loadedSettings = settingsStore.load(availableSkins, availableBowls);
        SettingsManager settingsManager =
                new SettingsManager(settingsStore, availableSkins, availableBowls, loadedSettings);
        ResourcesLoader resourcesLoader = new ResourcesLoader(
                resolveSkinChoice(loadedSettings.skin(), AppSettings.RANDOM_SKIN),
                resolveSkinChoice(loadedSettings.bowlSkin(), AppSettings.RANDOM_BOWL_SKIN));
        return new StartupSettings(settingsManager, resourcesLoader, availableSkins, availableBowls);
    }

    /** ResourcesLoader treats {@code null} as a request for a random skin. */
    private static String resolveSkinChoice(String savedChoice, String randomChoice) {
        return randomChoice.equals(savedChoice) ? null : savedChoice;
    }

    /** Restores the pet and connects its feeding, mood and persistence behaviour before the UI starts. */
    private static PetRuntime createPetRuntime(ResourcesLoader resourcesLoader, long now) {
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
        BowlWindow bowlWindow = createBowlWindow(foodBowl, resourcesLoader, foodAddedEvents, saved, cat);
        PetStatePersister persister = new PetStatePersister(stateStore, schedule, foodBowl, bowlWindow, mood);

        attachMoodRewards(cat, foodAddedEvents);
        attachPersistence(persister, foodAddedEvents, mealFinishedEvents);
        attachFeeding(cat, schedule, bowlWindow, mealFinishedEvents);
        return new PetRuntime(cat, bowlWindow, persister);
    }

    private static BowlWindow createBowlWindow(
            FoodBowl foodBowl,
            ResourcesLoader resourcesLoader,
            AsyncEvent<FoodAddedEvent> foodAddedEvents,
            PetStateStore.State saved,
            Cat cat) {
        BowlWindow bowlWindow = new BowlWindow(foodBowl, resourcesLoader, foodAddedEvents);
        if (saved.bowlX() != null && saved.bowlY() != null) {
            bowlWindow.restoreLocation(saved.bowlX(), saved.bowlY());
        } else {
            bowlWindow.placeNear(cat.window().getLocation());
        }
        return bowlWindow;
    }

    private static void attachMoodRewards(Cat cat, AsyncEvent<FoodAddedEvent> foodAddedEvents) {
        MoodReactions moodReactions = new MoodReactions(cat);
        // Mood rewards run before the persister so a serving's saved snapshot already includes its mood gain.
        foodAddedEvents.subscribe(_ -> moodReactions.onFoodAdded());
    }

    private static void attachPersistence(
            PetStatePersister persister,
            AsyncEvent<FoodAddedEvent> foodAddedEvents,
            AsyncEvent<MealFinishedEvent> mealFinishedEvents) {
        foodAddedEvents.subscribe(_ -> persister.onFoodAdded());
        mealFinishedEvents.subscribe(_ -> persister.onMealFinished());
    }

    private static void attachFeeding(
            Cat cat,
            FeedingSchedule schedule,
            BowlWindow bowlWindow,
            AsyncEvent<MealFinishedEvent> mealFinishedEvents) {
        CatFeeding feeding = new CatFeeding(
                cat, schedule, bowlWindow, mealFinishedEvents, System::currentTimeMillis);
        cat.attachFeeding(feeding);
    }

    private static void registerStatePersistence(PetStatePersister persister) {
        Runtime.getRuntime().addShutdownHook(new Thread(persister::saveNow, "catppuccino-state-save"));
        // Save the restored state immediately instead of waiting for the first periodic save.
        persister.saveNow();
    }

    private static void installTray(StartupSettings settings) {
        SettingsManager settingsManager = settings.settingsManager();
        List<String> availableSkins = settings.availableSkins();
        List<String> availableBowls = settings.availableBowls();
        SettingsWindow settingsWindow = new SettingsWindow(settingsManager, availableSkins, availableBowls);
        new SystemTrayManager(settingsManager, availableSkins, availableBowls, settingsWindow::open).install();
    }

    private record StartupSettings(
            SettingsManager settingsManager,
            ResourcesLoader resourcesLoader,
            List<String> availableSkins,
            List<String> availableBowls) {
    }

    private record PetRuntime(Cat cat, BowlWindow bowlWindow, PetStatePersister persister) {
    }
}
