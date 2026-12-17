package dev.cdh.affiliate;

import dev.cdh.constants.Behave;
import dev.cdh.constants.State;

import java.awt.Point;
import java.time.Duration;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Drives the kitten's hunger behaviour. It wakes a resting or roaming kitten when its hidden fullness is low and the
 * bowl contains food, walks it to the bowl, lets it eat for one minute, then consumes exactly one portion.
 *
 * <p>If the bowl is dragged away during the meal, eating is paused and the kitten walks to the bowl's new position.
 * Only time actually spent at the bowl counts towards the one-minute meal, so moving the bowl never makes the kitten
 * eat thin air or restart the whole meal.
 *
 * <p>Feeding decisions run before the per-tick movement in {@link Cat#update()}, so the movement, direction facing and
 * animation machinery stays shared with normal wandering.
 */
public final class CatFeeding {
    /** One full minute of eating animation per portion. Time spent walking back to a moved bowl does not count. */
    public static final long EAT_DURATION_MILLIS = Duration.ofMinutes(1).toMillis();
    private static final int ARRIVAL_DISTANCE = 3;

    private final Cat cat;
    private final Satiety satiety;
    private final BowlWindow bowlWindow;
    private final LongSupplier clock;
    private final AsyncEvent<MealFinishedEvent> mealFinishedEvents;
    private long eatingStartedAtMillis;
    private long eatingElapsedMillis;

    public CatFeeding(
            Cat cat,
            Satiety satiety,
            BowlWindow bowlWindow,
            AsyncEvent<MealFinishedEvent> mealFinishedEvents,
            LongSupplier clock) {
        this.cat = Objects.requireNonNull(cat, "cat");
        this.satiety = Objects.requireNonNull(satiety, "satiety");
        this.bowlWindow = Objects.requireNonNull(bowlWindow, "bowlWindow");
        this.mealFinishedEvents = Objects.requireNonNull(mealFinishedEvents, "mealFinishedEvents");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void beforeTick() {
        beforeTick(clock.getAsLong());
    }

    /**
     * Applies time-based satiety decay and advances the feed-me state machine for this tick.
     */
    void beforeTick(long now) {
        satiety.update(now);

        State state = cat.state();
        if (state == State.EATING) {
            handleEating(now);
            return;
        }

        // A kitten being carried by the mouse must not start walking on its own in the middle of the drag.
        if (cat.isDragging()) {
            return;
        }

        FoodBowl bowl = bowlWindow.foodBowl();
        boolean shouldEat = satiety.isLow() && bowl.hasFood();
        if (!shouldEat) {
            if (state == State.SEEKING_FOOD) {
                cat.stopSeekingFood();
            }
            eatingElapsedMillis = 0;
            return;
        }

        if (state == State.DEFAULT || state == State.WANDER) {
            // A fresh approach starts a new one-minute meal. A return after a bowl move keeps its accumulated time.
            eatingElapsedMillis = 0;
            cat.startSeekingFood();
            state = State.SEEKING_FOOD;
        }
        if (state != State.SEEKING_FOOD) {
            return;
        }

        Behave nextMove = stepToward(cat.window().getLocation(), bowlWindow.catTarget());
        if (nextMove != null) {
            cat.changeAction(nextMove);
            return;
        }

        eatingStartedAtMillis = now;
        cat.startEating();
        bowlWindow.bringToFront();
    }

    /**
     * While eating, check that the bowl is still at the kitten's mouth. If it was dragged away, bank the time eaten so
     * far and walk after it; the meal resumes with the remaining time once the kitten reaches the bowl again.
     */
    private void handleEating(long now) {
        Point target = bowlWindow.catTarget();
        Behave nextMove = stepToward(cat.window().getLocation(), target);
        if (nextMove != null) {
            pauseEating(now);
            cat.startSeekingFood();
            cat.changeAction(nextMove);
            return;
        }

        long totalEatingMillis = eatingElapsedMillis + Math.max(0L, now - eatingStartedAtMillis);
        if (totalEatingMillis >= EAT_DURATION_MILLIS) {
            finishMeal();
        }
    }

    private void pauseEating(long now) {
        long segment = now - eatingStartedAtMillis;
        if (segment > 0) {
            eatingElapsedMillis = Math.min(EAT_DURATION_MILLIS, eatingElapsedMillis + segment);
        }
    }

    /**
     * Picks the next walking direction, preferring the larger horizontal or vertical distance.
     *
     * @return the direction to walk, or {@code null} when the kitten has arrived
     */
    static Behave stepToward(Point location, Point target) {
        int dx = target.x - location.x;
        int dy = target.y - location.y;
        if (Math.abs(dx) >= ARRIVAL_DISTANCE) {
            return dx > 0 ? Behave.RIGHT : Behave.LEFT;
        }
        if (Math.abs(dy) >= ARRIVAL_DISTANCE) {
            return dy > 0 ? Behave.DOWN : Behave.UP;
        }
        return null;
    }

    private void finishMeal() {
        if (bowlWindow.foodBowl().consumePortion()) {
            satiety.feed(Satiety.MEAL_RESTORE);
        }
        eatingElapsedMillis = 0;
        cat.finishEating();
        bowlWindow.refresh();
        mealFinishedEvents.publish(new MealFinishedEvent(satiety.value(), bowlWindow.foodBowl().portions()));
    }
}
