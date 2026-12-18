package dev.cdh.settings;

import dev.cdh.resources.ResourcesLoader;
import java.util.Objects;

/**
 * User preferences that apply to the whole application.
 *
 * @param skin {@link #RANDOM_SKIN} or one of {@link ResourcesLoader#availableCatTypes()}
 * @param alwaysOnTop whether the cat window stays above ordinary windows
 * @param doNotDisturb whether the cat stays asleep and ignores feeding and interactions
 * @param followPointer whether the cat walks after the mouse pointer and settles when it stops
 */
public record AppSettings(String skin, boolean alwaysOnTop, boolean doNotDisturb, boolean followPointer) {
    /** Pick a new random skin each launch, preserving the original default. */
    public static final String RANDOM_SKIN = "random";
    public static final AppSettings DEFAULTS = new AppSettings(RANDOM_SKIN, true, false, false);

    /** Creates settings with follow mode off, matching settings files written by older versions. */
    public AppSettings(String skin, boolean alwaysOnTop, boolean doNotDisturb) {
        this(skin, alwaysOnTop, doNotDisturb, false);
    }

    public AppSettings {
        Objects.requireNonNull(skin, "skin");
        if (skin.isBlank()) {
            throw new IllegalArgumentException("Skin selection must not be blank");
        }
    }

    public AppSettings withSkin(String skin) {
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer);
    }

    public AppSettings withAlwaysOnTop(boolean alwaysOnTop) {
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer);
    }

    public AppSettings withDoNotDisturb(boolean doNotDisturb) {
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer);
    }

    public AppSettings withFollowPointer(boolean followPointer) {
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer);
    }
}
