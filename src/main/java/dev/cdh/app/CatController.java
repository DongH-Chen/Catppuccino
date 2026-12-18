package dev.cdh.app;

import dev.cdh.cat.Cat;
import dev.cdh.cat.CatEventType;
import dev.cdh.constants.Behave;
import dev.cdh.feeding.BowlWindow;
import dev.cdh.persistence.PetStatePersister;
import java.time.LocalDateTime;
import javax.swing.*;

public final class CatController {
    /** Animation timer interval (milliseconds), about 30 FPS. */
    private static final int TICK_MS = 30;

    private final Cat cat;
    private final BowlWindow bowlWindow;
    private final PetStatePersister statePersister;
    private static final int SAVE_INTERVAL_TICKS = 1000; // about 30 seconds at TICK_MS
    private int wanderCount = 0;
    private int saveCount = 0;
    private final int wanderInterval;

    public CatController(Cat cat) {
        this(cat, null, null);
    }

    public CatController(Cat cat, BowlWindow bowlWindow, PetStatePersister statePersister) {
        this.cat = cat;
        this.bowlWindow = bowlWindow;
        this.statePersister = statePersister;
        int hour = LocalDateTime.now().getHour();
        // During the day (9 AM - 5 PM), tries to wander about every 12 seconds;
        // at night, about every 60 seconds
        this.wanderInterval = (hour < 18 && hour > 8) ? 360 : 1800;
    }

    public void start() {
        cat.window().setVisible(true);
        if (bowlWindow != null) {
            // Show the bowl after the cat so it stays above the cat's window when the cat settles behind it.
            bowlWindow.showBowl();
        }
        if (!cat.isDoNotDisturb()) {
            cat.changeAction(Behave.CURLED);
        }
        new Timer(TICK_MS, _ -> {
            cat.update();
            if (++wanderCount >= wanderInterval) {
                cat.fire(CatEventType.WANDER_TIMER);
                wanderCount = 0;
            }
            if (statePersister != null && ++saveCount >= SAVE_INTERVAL_TICKS) {
                statePersister.saveNow();
                saveCount = 0;
            }
        }).start();
    }
}
