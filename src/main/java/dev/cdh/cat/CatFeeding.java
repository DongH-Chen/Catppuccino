package dev.cdh.cat;

import dev.cdh.constants.Behave;
import dev.cdh.constants.State;
import dev.cdh.event.AsyncEvent;
import dev.cdh.feeding.BowlWindow;
import dev.cdh.feeding.FeedingSchedule;
import dev.cdh.feeding.FoodBowl;
import dev.cdh.feeding.MealFinishedEvent;
import java.awt.Point;
import java.time.Duration;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Drives the kitten's scheduled feeding. A meal starts every 15 minutes: the kitten walks to a filled bowl, eats for
 * the full meal duration, then consumes exactly one portion. If the bowl is empty when a meal becomes due, the kitten
 * stays due and starts eating as soon as food is added.
 *
 * <p>If the bowl is dragged away during the meal, eating is paused and the kitten walks to the bowl's new position.
 * Only time actually spent at the bowl counts towards the meal, so moving the bowl never makes the kitten
 * eat thin air or restart the whole meal.
 *
 * <p>Feeding decisions run before the per-tick movement in {@link Cat#update()}, so the movement, direction facing and
 * animation machinery stays shared with normal wandering.
 */
public final class CatFeeding {
    /** Full eating-animation duration per portion. Time spent walking back to a moved bowl does not count. */
    public static final long EAT_DURATION_MILLIS = Duration.ofSeconds(30).toMillis();
    private static final int ARRIVAL_DISTANCE = 3;

    private final Cat cat;
    private final FeedingSchedule schedule;
    private final BowlWindow bowlWindow;
    private final LongSupplier clock;
    private final AsyncEvent<MealFinishedEvent> mealFinishedEvents;
    private long eatingStartedAtMillis;
    private long eatingElapsedMillis;
    private boolean mealInProgress;
    // Reused by every feeding tick instead of allocating two Point objects about 30 times per second.
    private final Point scratchCatLocation = new Point();
    private final Point scratchBowlTarget = new Point();

    public CatFeeding(
            Cat cat,
            FeedingSchedule schedule,
            BowlWindow bowlWindow,
            AsyncEvent<MealFinishedEvent> mealFinishedEvents,
            LongSupplier clock) {
        this.cat = Objects.requireNonNull(cat, "cat");
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.bowlWindow = Objects.requireNonNull(bowlWindow, "bowlWindow");
        this.mealFinishedEvents = Objects.requireNonNull(mealFinishedEvents, "mealFinishedEvents");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void beforeTick() {
        beforeTick(clock.getAsLong());
    }

    /** Drops an in-progress approach or meal, for example when do-not-disturb mode starts. */
    void cancelCurrentMeal() {
        mealInProgress = false;
        eatingElapsedMillis = 0;
    }

    /** Advances the scheduled-feeding state machine for this tick. */
    void beforeTick(long now) {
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
        // Once a due meal has started, it must finish even though recording it at its start clears the due flag.
        // This also keeps the kitten chasing a bowl that is moved mid-meal.
        boolean shouldEat = bowl.hasFood() && (schedule.isMealDue(now) || mealInProgress);
        if (!shouldEat) {
            if (state == State.SEEKING_FOOD) {
                cat.stopSeekingFood();
            }
            eatingElapsedMillis = 0;
            mealInProgress = false;
            return;
        }

        if (state == State.DEFAULT || state == State.WANDER) {
            // A fresh approach starts a new meal. A return after a bowl move keeps its accumulated time.
            eatingElapsedMillis = 0;
            if (!mealInProgress) {
                mealInProgress = true;
                schedule.recordMeal(now);
            }
            cat.startSeekingFood();
            state = State.SEEKING_FOOD;
        }
        if (state != State.SEEKING_FOOD) {
            return;
        }

        Behave nextMove = nextStepTowardBowl();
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
        Behave nextMove = nextStepTowardBowl();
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

    private Behave nextStepTowardBowl() {
        cat.window().getLocation(scratchCatLocation);
        bowlWindow.catTarget(scratchBowlTarget);
        return stepToward(scratchCatLocation, scratchBowlTarget);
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
        bowlWindow.foodBowl().consumePortion();
        eatingElapsedMillis = 0;
        mealInProgress = false;
        cat.finishEating();
        bowlWindow.refresh();
        mealFinishedEvents.publish(new MealFinishedEvent(bowlWindow.foodBowl().portions()));
    }
}
