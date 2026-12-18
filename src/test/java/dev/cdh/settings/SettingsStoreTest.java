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
}
