package dev.cdh.settings;

import dev.cdh.cat.Cat;
import dev.cdh.feeding.BowlWindow;
import dev.cdh.resources.BowlSkins;
import dev.cdh.resources.CatSkins;
import dev.cdh.resources.ResourcesLoader;
import java.util.Objects;

/**
 * Applies settings to the live cat and windows, then listens for later changes from the tray menu or settings dialog.
 * Create it after the feeding behaviour is attached and before the controller shows the windows.
 */
public final class SettingsRuntime {
    private final SettingsManager settingsManager;
    private final ResourcesLoader resourcesLoader;
    private final Cat cat;
    private final BowlWindow bowlWindow;
    private AppSettings appliedSettings;

    public SettingsRuntime(
            SettingsManager settingsManager,
            ResourcesLoader resourcesLoader,
            Cat cat,
            BowlWindow bowlWindow) {
        this.settingsManager = Objects.requireNonNull(settingsManager, "settingsManager");
        this.resourcesLoader = Objects.requireNonNull(resourcesLoader, "resourcesLoader");
        this.cat = Objects.requireNonNull(cat, "cat");
        this.bowlWindow = Objects.requireNonNull(bowlWindow, "bowlWindow");
        appliedSettings = settingsManager.settings();
        applyInitialSettings(appliedSettings);
        settingsManager.subscribe(this::applyChangedSettings);
    }

    private void applyInitialSettings(AppSettings settings) {
        cat.window().setAlwaysOnTop(settings.alwaysOnTop());
        bowlWindow.setAlwaysOnTop(settings.alwaysOnTop());
        cat.setDoNotDisturb(settings.doNotDisturb());
        cat.setFollowPointer(settings.followPointer());
    }

    private void applyChangedSettings(AppSettings next) {
        AppSettings previous = appliedSettings;
        if (!next.skin().equals(previous.skin())) {
            String nextSkin = AppSettings.RANDOM_SKIN.equals(next.skin())
                    ? CatSkins.randomOtherThan(settingsManager.availableSkins(), resourcesLoader.selectedCatType())
                    : next.skin();
            resourcesLoader.selectCatType(nextSkin);
            cat.refreshSkin();
        }
        if (!next.bowlSkin().equals(previous.bowlSkin())) {
            String nextBowlSkin = AppSettings.RANDOM_BOWL_SKIN.equals(next.bowlSkin())
                    ? BowlSkins.randomOtherThan(settingsManager.availableBowls(), resourcesLoader.selectedBowlType())
                    : next.bowlSkin();
            resourcesLoader.selectBowlType(nextBowlSkin);
            bowlWindow.refreshSkin();
        }
        if (next.alwaysOnTop() != previous.alwaysOnTop()) {
            cat.window().setAlwaysOnTop(next.alwaysOnTop());
            bowlWindow.setAlwaysOnTop(next.alwaysOnTop());
        }
        if (next.doNotDisturb() != previous.doNotDisturb()) {
            cat.setDoNotDisturb(next.doNotDisturb());
        }
        if (next.followPointer() != previous.followPointer()) {
            cat.setFollowPointer(next.followPointer());
        }
        appliedSettings = next;
    }
}
