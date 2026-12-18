package dev.cdh.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;

/**
 * Resolves and prepares the per-user directory for mutable Catppuccino files.
 *
 * <p>On Windows this is {@code %LOCALAPPDATA%\Catppuccino}, outside the jpackage application image, so saving state
 * and settings never relies on permissions inside the installed application or the default temporary directory. When
 * {@code LOCALAPPDATA} is unavailable the legacy {@code ~/.catppuccino} directory is used instead. Data is also moved
 * from that legacy directory to the new location the first time the new directory is prepared.
 */
public final class AppDataDirectory {
    private static final String APPLICATION_DIRECTORY = "Catppuccino";
    private static final String LEGACY_DIRECTORY = ".catppuccino";
    private static final String STATE_FILE = "state.properties";
    private static final String SETTINGS_FILE = "settings.properties";
    private static final String IMAGE_CACHE_DIRECTORY = "cache";
    private static final List<String> PERSISTENT_FILES = List.of(STATE_FILE, SETTINGS_FILE);

    private final Path root;

    private AppDataDirectory(Path root) {
        this.root = Objects.requireNonNull(root, "root");
    }

    /** Returns the prepared application data directory, falling back to the legacy location when necessary. */
    public static AppDataDirectory defaultDirectory() {
        String userHome = System.getProperty("user.home", "");
        if (userHome.isBlank()) {
            throw new IllegalStateException("user.home is not set");
        }
        Path legacy = Path.of(userHome, LEGACY_DIRECTORY);
        return prepare(preferredDirectory(System.getenv("LOCALAPPDATA"), userHome), legacy);
    }

    /**
     * Uses {@code %LOCALAPPDATA%\Catppuccino} when the Windows environment variable is present, otherwise keeps the
     * legacy {@code ~/.catppuccino} location used on other platforms.
     */
    static Path preferredDirectory(String localAppData, String userHome) {
        if (localAppData == null || localAppData.isBlank()) {
            return Path.of(userHome, LEGACY_DIRECTORY).toAbsolutePath().normalize();
        }
        return Path.of(localAppData, APPLICATION_DIRECTORY).toAbsolutePath().normalize();
    }

    static AppDataDirectory prepare(Path preferredRoot, Path legacyRoot) {
        Objects.requireNonNull(preferredRoot, "preferredRoot");
        Objects.requireNonNull(legacyRoot, "legacyRoot");
        Path preferred = preferredRoot.toAbsolutePath().normalize();
        Path legacy = legacyRoot.toAbsolutePath().normalize();
        try {
            Path writable = prepareWritableDirectory(preferred);
            if (!writable.equals(legacy)) {
                migrateLegacyFiles(legacy, writable);
            }
            return new AppDataDirectory(writable);
        } catch (IOException | RuntimeException primaryError) {
            if (preferred.equals(legacy)) {
                System.err.println("Catppuccino data directory is not writable: " + preferred
                        + " (" + primaryError.getMessage() + ")");
                return new AppDataDirectory(preferred);
            }
            System.err.println("Catppuccino could not use data directory " + preferred + ": "
                    + primaryError.getMessage() + "; falling back to " + legacy);
            try {
                return new AppDataDirectory(prepareWritableDirectory(legacy));
            } catch (IOException | RuntimeException legacyError) {
                System.err.println("Catppuccino data directory is not writable: " + legacy
                        + " (" + legacyError.getMessage() + ")");
                return new AppDataDirectory(legacy);
            }
        }
    }

    public Path root() {
        return root;
    }

    public Path stateFile() {
        return root.resolve(STATE_FILE);
    }

    public Path settingsFile() {
        return root.resolve(SETTINGS_FILE);
    }

    /** Directory handed to ImageIO for its optional temporary decode cache. */
    public Path imageCacheDirectory() {
        return root.resolve(IMAGE_CACHE_DIRECTORY);
    }

    private static Path prepareWritableDirectory(Path directory) throws IOException {
        Files.createDirectories(directory);
        // Creating directories alone does not prove that the existing directory is writable.
        Path probe = Files.createTempFile(directory, ".catppuccino-write-test-", ".tmp");
        Files.delete(probe);
        return directory;
    }

    private static void migrateLegacyFiles(Path legacyDirectory, Path destination) {
        if (!Files.isDirectory(legacyDirectory)) {
            return;
        }
        for (String fileName : PERSISTENT_FILES) {
            Path source = legacyDirectory.resolve(fileName);
            Path target = destination.resolve(fileName);
            if (!Files.isRegularFile(source) || Files.exists(target)) {
                continue;
            }
            Path temporary = null;
            try {
                temporary = Files.createTempFile(destination, "." + fileName + "-", ".tmp");
                Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException atomicMoveUnsupported) {
                    Files.move(temporary, target);
                }
                Files.deleteIfExists(source);
            } catch (IOException e) {
                System.err.println("Failed to migrate Catppuccino file " + source + " to " + target + ": "
                        + e.getMessage());
            } finally {
                if (temporary != null) {
                    try {
                        Files.deleteIfExists(temporary);
                    } catch (IOException ignored) {
                        // The legacy file is still intact; a leftover temporary file must not block startup.
                    }
                }
            }
        }
        try (var remaining = Files.list(legacyDirectory)) {
            if (remaining.findAny().isEmpty()) {
                Files.deleteIfExists(legacyDirectory);
            }
        } catch (IOException ignored) {
            // Leaving an empty legacy directory behind is harmless.
        }
    }
}
