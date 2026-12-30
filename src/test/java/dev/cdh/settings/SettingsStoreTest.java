package dev.cdh.settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsStoreTest {
    private static final List<String> SKINS = List.of("calico_cat", "orange_cat", "white_cat");
    private static final List<String> BOWLS = List.of("lavender", "mint", "pumpkin", "sakura");

    @TempDir
    Path tempDirectory;

    @Test
    void roundTripsSkinTopMostAndDoNotDisturb() throws Exception {
        Path file = tempDirectory.resolve("nested").resolve("settings.properties");
        SettingsStore store = new SettingsStore(file);
        AppSettings expected = new AppSettings("orange_cat", false, true);

        store.save(expected);

        assertEquals(expected, store.load(SKINS));
    }

    @Test
    void missingSettingsUseRandomSkinTopMostOnAndDoNotDisturbOff() {
        SettingsStore store = new SettingsStore(tempDirectory.resolve("missing.properties"));

        assertEquals(AppSettings.DEFAULTS, store.load(SKINS));
        assertEquals(AppSettings.RANDOM_SKIN, store.load(SKINS).skin());
        assertTrue(store.load(SKINS).alwaysOnTop());
        assertFalse(store.load(SKINS).doNotDisturb());
    }

    @Test
    void invalidSkinAndFlagsFallBackIndividually() throws Exception {
        Path file = tempDirectory.resolve("settings.properties");
        Files.writeString(file, """
                skin=removed_cat
                alwaysOnTop=not-a-boolean
                doNotDisturb=true
                """);

        AppSettings loaded = new SettingsStore(file).load(SKINS);

        assertEquals(AppSettings.RANDOM_SKIN, loaded.skin());
        assertTrue(loaded.alwaysOnTop());
        assertTrue(loaded.doNotDisturb());
    }

    @Test
    void roundTripsFollowPointerAndDefaultsItOffForOlderOrInvalidFiles() throws Exception {
        Path file = tempDirectory.resolve("settings.properties");
        SettingsStore store = new SettingsStore(file);
        AppSettings expected = new AppSettings("orange_cat", false, true, true);

        store.save(expected);

        assertEquals(expected, store.load(SKINS));
        assertTrue(store.load(SKINS).followPointer());

        Files.writeString(file, """
                skin=orange_cat
                alwaysOnTop=false
                doNotDisturb=true
                """);
        assertFalse(store.load(SKINS).followPointer(), "older settings files should keep follow mode off");

        Files.writeString(file, """
                skin=orange_cat
                followPointer=not-a-boolean
                """);
        assertFalse(store.load(SKINS).followPointer(), "a corrupt follow flag should fall back to off");
    }

    @Test
    void roundTripsBowlSkinAndDefaultsItForOlderFiles() throws Exception {
        Path file = tempDirectory.resolve("settings.properties");
        SettingsStore store = new SettingsStore(file);
        AppSettings expected = new AppSettings("orange_cat", false, true, true, "sakura");

        store.save(expected);

        assertEquals(expected, store.load(SKINS, BOWLS));
        assertEquals("sakura", store.load(SKINS, BOWLS).bowlSkin());

        Files.writeString(file, """
                skin=orange_cat
                alwaysOnTop=false
                doNotDisturb=true
                followPointer=true
                """);
        AppSettings older = store.load(SKINS, BOWLS);
        assertEquals("orange_cat", older.skin());
        assertEquals(AppSettings.RANDOM_BOWL_SKIN, older.bowlSkin(), "older files should choose a random bowl");
        assertFalse(older.alwaysOnTop());
        assertTrue(older.doNotDisturb());
        assertTrue(older.followPointer());
    }

    @Test
    void invalidBowlSkinFallsBackWithoutDiscardingOtherSettings() throws Exception {
        Path file = tempDirectory.resolve("settings.properties");
        Files.writeString(file, """
                skin=orange_cat
                bowlSkin=removed_bowl
                alwaysOnTop=false
                """);

        AppSettings loaded = new SettingsStore(file).load(SKINS, BOWLS);

        assertEquals(AppSettings.RANDOM_BOWL_SKIN, loaded.bowlSkin());
        assertEquals("orange_cat", loaded.skin());
        assertFalse(loaded.alwaysOnTop());
    }
}
