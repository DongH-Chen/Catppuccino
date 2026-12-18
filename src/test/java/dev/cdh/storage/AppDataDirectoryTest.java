package dev.cdh.storage;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppDataDirectoryTest {
    @TempDir
    Path tempDirectory;

    @Test
    void prefersLocalAppDataAndFallsBackToTheLegacyHomeDirectory() {
        Path home = tempDirectory.resolve("home");
        Path localAppData = tempDirectory.resolve("local");

        assertEquals(localAppData.resolve("Catppuccino").toAbsolutePath().normalize(),
                AppDataDirectory.preferredDirectory(localAppData.toString(), home.toString()));
        assertEquals(home.resolve(".catppuccino").toAbsolutePath().normalize(),
                AppDataDirectory.preferredDirectory(null, home.toString()));
        assertEquals(home.resolve(".catppuccino").toAbsolutePath().normalize(),
                AppDataDirectory.preferredDirectory("  ", home.toString()));
    }

    @Test
    void preparesWritableDirectoryAndExposesStateSettingsAndCachePaths() {
        Path preferred = tempDirectory.resolve("local").resolve("Catppuccino");
        Path legacy = tempDirectory.resolve("home").resolve(".catppuccino");

        AppDataDirectory data = AppDataDirectory.prepare(preferred, legacy);

        assertEquals(preferred.toAbsolutePath().normalize(), data.root());
        assertTrue(Files.isDirectory(data.root()));
        assertEquals(data.root().resolve("state.properties"), data.stateFile());
        assertEquals(data.root().resolve("settings.properties"), data.settingsFile());
        assertEquals(data.root().resolve("cache"), data.imageCacheDirectory());
    }

    @Test
    void movesLegacyFilesAndRemovesTheEmptyLegacyDirectory() throws Exception {
        Path preferred = tempDirectory.resolve("local").resolve("Catppuccino");
        Path legacy = tempDirectory.resolve("home").resolve(".catppuccino");
        Files.createDirectories(legacy);
        Files.writeString(legacy.resolve("state.properties"), "lastMealAt=1500\n");
        Files.writeString(legacy.resolve("settings.properties"), "skin=orange_cat\n");

        AppDataDirectory data = AppDataDirectory.prepare(preferred, legacy);

        assertEquals("lastMealAt=1500\n", Files.readString(data.stateFile()));
        assertEquals("skin=orange_cat\n", Files.readString(data.settingsFile()));
        assertFalse(Files.exists(legacy.resolve("state.properties")), "moved state should not remain in the old folder");
        assertFalse(Files.exists(legacy.resolve("settings.properties")), "moved settings should not remain in the old folder");
        assertFalse(Files.exists(legacy), "an emptied legacy directory should be removed");
    }

    @Test
    void doesNotOverwriteExistingDataAndKeepsUnrelatedLegacyFiles() throws Exception {
        Path preferred = tempDirectory.resolve("local").resolve("Catppuccino");
        Path legacy = tempDirectory.resolve("home").resolve(".catppuccino");
        Files.createDirectories(preferred);
        Files.createDirectories(legacy);
        Files.writeString(preferred.resolve("state.properties"), "lastMealAt=9000\n");
        Files.writeString(legacy.resolve("state.properties"), "lastMealAt=1500\n");
        Files.writeString(legacy.resolve("settings.properties"), "skin=orange_cat\n");
        Files.writeString(legacy.resolve("notes.txt"), "keep me\n");

        AppDataDirectory data = AppDataDirectory.prepare(preferred, legacy);

        assertEquals("lastMealAt=9000\n", Files.readString(data.stateFile()), "existing new state must win");
        assertEquals("skin=orange_cat\n", Files.readString(data.settingsFile()));
        assertTrue(Files.exists(legacy.resolve("state.properties")), "an unmigrated legacy state must be left intact");
        assertFalse(Files.exists(legacy.resolve("settings.properties")));
        assertTrue(Files.exists(legacy.resolve("notes.txt")), "unrelated files must never be removed");
        assertTrue(Files.isDirectory(legacy), "a legacy directory containing other files must be kept");
    }

    @Test
    void usesTheLegacyDirectoryWhenThePreferredDirectoryCannotBePrepared() throws Exception {
        Path blockingFile = tempDirectory.resolve("blocked");
        Files.writeString(blockingFile, "not a directory");
        Path preferred = blockingFile.resolve("Catppuccino");
        Path legacy = tempDirectory.resolve("home").resolve(".catppuccino");

        AppDataDirectory data = AppDataDirectory.prepare(preferred, legacy);

        assertEquals(legacy.toAbsolutePath().normalize(), data.root());
        assertTrue(Files.isDirectory(data.root()));
    }
}
