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
 * @param bowlSkin {@link #RANDOM_BOWL_SKIN} or one of {@link ResourcesLoader#availableBowlTypes()}
 */
public record AppSettings(
        String skin, boolean alwaysOnTop, boolean doNotDisturb, boolean followPointer, String bowlSkin) {
    /** Pick a new random skin each launch, preserving the original default. */
    public static final String RANDOM_SKIN = "random";
    /** Pick a new random bowl skin each launch. */
    public static final String RANDOM_BOWL_SKIN = "random";
    public static final AppSettings DEFAULTS = new AppSettings(RANDOM_SKIN, true, false, false, RANDOM_BOWL_SKIN);

    /** Creates settings with follow mode off and a random bowl skin, matching older settings files. */
    public AppSettings(String skin, boolean alwaysOnTop, boolean doNotDisturb) {
        this(skin, alwaysOnTop, doNotDisturb, false, RANDOM_BOWL_SKIN);
    }

    /** Creates settings with a random bowl skin, matching settings files written before bowl skins. */
    public AppSettings(String skin, boolean alwaysOnTop, boolean doNotDisturb, boolean followPointer) {
        this(skin, alwaysOnTop, doNotDisturb, followPointer, RANDOM_BOWL_SKIN);
    }

    public AppSettings {
        Objects.requireNonNull(skin, "skin");
        if (skin.isBlank()) {
            throw new IllegalArgumentException("Skin selection must not be blank");
        }
        Objects.requireNonNull(bowlSkin, "bowlSkin");
        if (bowlSkin.isBlank()) {
            throw new IllegalArgumentException("Bowl skin selection must not be blank");
        }
    }

    public AppSettings withSkin(String skin) {
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer, bowlSkin);
    }

    public AppSettings withBowlSkin(String bowlSkin) {
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer, bowlSkin);
    }

    public AppSettings withAlwaysOnTop(boolean alwaysOnTop) {
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer, bowlSkin);
    }

    public AppSettings withDoNotDisturb(boolean doNotDisturb) {
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer, bowlSkin);
    }

    public AppSettings withFollowPointer(boolean followPointer) {
        return new AppSettings(skin, alwaysOnTop, doNotDisturb, followPointer, bowlSkin);
    }
}
