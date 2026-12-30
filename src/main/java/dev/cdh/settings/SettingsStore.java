package dev.cdh.settings;

import dev.cdh.resources.ResourcesLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Objects;
import java.util.Properties;

/**
 * Persists the user's settings in {@code ~/.catppuccino/settings.properties}.
 */
public final class SettingsStore {
    private static final String KEY_SKIN = "skin";
    private static final String KEY_ALWAYS_ON_TOP = "alwaysOnTop";
    private static final String KEY_DO_NOT_DISTURB = "doNotDisturb";
    private static final String KEY_FOLLOW_POINTER = "followPointer";
    private static final String KEY_BOWL_SKIN = "bowlSkin";

    private final Path file;

    public SettingsStore(Path file) {
        this.file = Objects.requireNonNull(file, "file");
    }

    public static SettingsStore defaultStore() {
        return new SettingsStore(Path.of(System.getProperty("user.home"), ".catppuccino", "settings.properties"));
    }

    /**
     * Loads saved preferences. Missing or corrupt fields fall back to {@link AppSettings#DEFAULTS}; a skin that is no
     * longer present in the resources falls back to the random choice.
     */
    public synchronized AppSettings load(Collection<String> availableSkins) {
        return load(availableSkins, ResourcesLoader.availableBowlTypes());
    }

    /**
     * Loads saved preferences and validates the bowl skin against the supplied choices. Older settings files without
     * a bowl skin, or files naming a bowl that is no longer available, use the random bowl choice.
     */
    public synchronized AppSettings load(Collection<String> availableSkins, Collection<String> availableBowls) {
        Objects.requireNonNull(availableSkins, "availableSkins");
        Objects.requireNonNull(availableBowls, "availableBowls");
        AppSettings defaults = AppSettings.DEFAULTS;
        if (!Files.isRegularFile(file)) {
            return defaults;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
        } catch (IOException | IllegalArgumentException e) {
            return defaults;
        }

        String skin = properties.getProperty(KEY_SKIN, defaults.skin()).trim();
        if (!skin.equals(AppSettings.RANDOM_SKIN) && !availableSkins.contains(skin)) {
            skin = defaults.skin();
        }
        boolean alwaysOnTop = readBoolean(properties, KEY_ALWAYS_ON_TOP, defaults.alwaysOnTop());
        boolean doNotDisturb = readBoolean(properties, KEY_DO_NOT_DISTURB, defaults.doNotDisturb());
        boolean followPointer = readBoolean(properties, KEY_FOLLOW_POINTER, defaults.followPointer());
        String bowlSkin = properties.getProperty(KEY_BOWL_SKIN, defaults.bowlSkin()).trim();
        if (!bowlSkin.equals(AppSettings.RANDOM_BOWL_SKIN) && !availableBowls.contains(bowlSkin)) {
            bowlSkin = defaults.bowlSkin();
        }
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer, bowlSkin);
    }

    /**
     * Saves the settings through a sibling temporary file so an interrupted write cannot corrupt the last good state.
     */
    public synchronized void save(AppSettings settings) throws IOException {
        Objects.requireNonNull(settings, "settings");
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Properties properties = new Properties();
        properties.setProperty(KEY_SKIN, settings.skin());
        properties.setProperty(KEY_ALWAYS_ON_TOP, Boolean.toString(settings.alwaysOnTop()));
        properties.setProperty(KEY_DO_NOT_DISTURB, Boolean.toString(settings.doNotDisturb()));
        properties.setProperty(KEY_FOLLOW_POINTER, Boolean.toString(settings.followPointer()));
        properties.setProperty(KEY_BOWL_SKIN, settings.bowlSkin());

        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try (var output = Files.newOutputStream(temp)) {
            properties.store(output, "Catppuccino settings");
        }
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicMoveUnsupported) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static boolean readBoolean(Properties properties, String key, boolean fallback) {
        return switch (properties.getProperty(key, "").trim()) {
            case String value when value.equalsIgnoreCase("true") -> true;
            case String value when value.equalsIgnoreCase("false") -> false;
            default -> fallback;
        };
    }
}
