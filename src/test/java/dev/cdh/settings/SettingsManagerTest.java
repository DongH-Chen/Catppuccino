package dev.cdh.settings;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsManagerTest {
    private static final List<String> SKINS = List.of("calico_cat", "orange_cat");
    private static final List<String> BOWLS = List.of("lavender", "mint");

    @TempDir
    Path tempDirectory;

    @Test
    void changesArePersistedAndDeliveredToSubscribers() {
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager manager = new SettingsManager(store, SKINS, AppSettings.DEFAULTS);
        List<AppSettings> notifications = new ArrayList<>();
        Runnable unsubscribe = manager.subscribe(notifications::add);

        manager.setSkin("orange_cat");
        manager.setAlwaysOnTop(false);
        manager.setDoNotDisturb(true);
        manager.setDoNotDisturb(true);

        AppSettings expected = new AppSettings("orange_cat", false, true);
        assertEquals(expected, manager.settings());
        assertEquals(expected, store.load(SKINS));
        assertEquals(List.of(
                new AppSettings("orange_cat", true, false),
                new AppSettings("orange_cat", false, false),
                expected), notifications);

        unsubscribe.run();
        manager.setAlwaysOnTop(true);
        assertEquals(3, notifications.size(), "unsubscribed listeners must not be called again");
    }

    @Test
    void rejectsUnknownSkinsAndInvalidInitialSettings() {
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager manager = new SettingsManager(store, SKINS, AppSettings.DEFAULTS);

        assertThrows(IllegalArgumentException.class, () -> manager.setSkin("unknown_cat"));
        assertEquals(AppSettings.DEFAULTS, manager.settings());
        assertThrows(IllegalArgumentException.class,
                () -> new SettingsManager(store, SKINS, new AppSettings("unknown_cat", true, false)));
    }

    @Test
    void followPointerChangesArePersistedAndDeliveredOnce() {
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager manager = new SettingsManager(store, SKINS, AppSettings.DEFAULTS);
        List<AppSettings> notifications = new ArrayList<>();
        manager.subscribe(notifications::add);

        manager.setFollowPointer(true);
        manager.setFollowPointer(true);

        AppSettings expected = new AppSettings(AppSettings.RANDOM_SKIN, true, false, true);
        assertEquals(expected, manager.settings());
        assertTrue(manager.settings().followPointer());
        assertEquals(expected, store.load(SKINS));
        assertEquals(List.of(expected), notifications);
    }

    @Test
    void bowlSkinChangesArePersistedValidatedAndDeliveredOnce() {
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager manager = new SettingsManager(store, SKINS, BOWLS, AppSettings.DEFAULTS);
        List<AppSettings> notifications = new ArrayList<>();
        manager.subscribe(notifications::add);

        manager.setBowlSkin("mint");
        manager.setBowlSkin("mint");

        AppSettings expected = new AppSettings(AppSettings.RANDOM_SKIN, true, false, false, "mint");
        assertEquals(expected, manager.settings());
        assertEquals(expected, store.load(SKINS, BOWLS));
        assertEquals(List.of(expected), notifications, "selecting the same bowl twice must notify only once");

        assertThrows(IllegalArgumentException.class, () -> manager.setBowlSkin("unknown_bowl"));
        assertEquals(expected, manager.settings());
        assertThrows(IllegalArgumentException.class,
                () -> new SettingsManager(store, SKINS, BOWLS,
                        new AppSettings(AppSettings.RANDOM_SKIN, true, false, false, "unknown_bowl")));
    }
}
