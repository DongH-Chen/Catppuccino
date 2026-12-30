package dev.cdh.settings;

import dev.cdh.resources.ResourcesLoader;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Holds the current settings, persists each change and notifies UI/runtime listeners on the Swing event thread.
 */
public final class SettingsManager {
    private final SettingsStore store;
    private final List<String> availableSkins;
    private final List<String> availableBowls;
    private final List<Consumer<AppSettings>> listeners = new CopyOnWriteArrayList<>();
    private AppSettings settings;
    private boolean saveErrorReported;

    public SettingsManager(SettingsStore store, Collection<String> availableSkins, AppSettings initial) {
        this(store, availableSkins, ResourcesLoader.availableBowlTypes(), initial);
    }

    public SettingsManager(
            SettingsStore store,
            Collection<String> availableSkins,
            Collection<String> availableBowls,
            AppSettings initial) {
        this.store = Objects.requireNonNull(store, "store");
        Objects.requireNonNull(availableSkins, "availableSkins");
        Objects.requireNonNull(availableBowls, "availableBowls");
        this.availableSkins = List.copyOf(availableSkins);
        this.availableBowls = List.copyOf(availableBowls);
        this.settings = Objects.requireNonNull(initial, "initial");
        if (!isValidSkin(initial.skin())) {
            throw new IllegalArgumentException("Unknown cat skin: " + initial.skin());
        }
        if (!isValidBowlSkin(initial.bowlSkin())) {
            throw new IllegalArgumentException("Unknown bowl skin: " + initial.bowlSkin());
        }
    }

    public AppSettings settings() {
        return settings;
    }

    public List<String> availableSkins() {
        return availableSkins;
    }

    public List<String> availableBowls() {
        return availableBowls;
    }

    public void setSkin(String skin) {
        Objects.requireNonNull(skin, "skin");
        if (!isValidSkin(skin)) {
            throw new IllegalArgumentException("Unknown cat skin: " + skin);
        }
        update(settings.withSkin(skin));
    }

    public void setBowlSkin(String bowlSkin) {
        Objects.requireNonNull(bowlSkin, "bowlSkin");
        if (!isValidBowlSkin(bowlSkin)) {
            throw new IllegalArgumentException("Unknown bowl skin: " + bowlSkin);
        }
        update(settings.withBowlSkin(bowlSkin));
    }

    public void setAlwaysOnTop(boolean alwaysOnTop) {
        update(settings.withAlwaysOnTop(alwaysOnTop));
    }

    public void setDoNotDisturb(boolean doNotDisturb) {
        update(settings.withDoNotDisturb(doNotDisturb));
    }

    public void setFollowPointer(boolean followPointer) {
        update(settings.withFollowPointer(followPointer));
    }

    /**
     * Adds a listener for future changes and returns a handle that removes it again.
     * The initial settings are available from {@link #settings()}.
     */
    public Runnable subscribe(Consumer<AppSettings> listener) {
        Objects.requireNonNull(listener, "listener");
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    private boolean isValidSkin(String skin) {
        return AppSettings.RANDOM_SKIN.equals(skin) || availableSkins.contains(skin);
    }

    private boolean isValidBowlSkin(String bowlSkin) {
        return AppSettings.RANDOM_BOWL_SKIN.equals(bowlSkin) || availableBowls.contains(bowlSkin);
    }

    private void update(AppSettings next) {
        if (next.equals(settings)) {
            return;
        }
        settings = next;
        try {
            store.save(settings);
        } catch (IOException e) {
            if (!saveErrorReported) {
                saveErrorReported = true;
                System.err.println("Failed to save Catppuccino settings: " + e.getMessage());
            }
        }
        for (Consumer<AppSettings> listener : listeners) {
            listener.accept(settings);
        }
    }
}
