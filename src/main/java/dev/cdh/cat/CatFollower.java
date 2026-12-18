package dev.cdh.cat;

import dev.cdh.constants.Behave;
import dev.cdh.constants.State;
import java.awt.HeadlessException;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Moves the cat toward the mouse pointer while follow mode is enabled. Once the cat reaches a pointer that has stopped
 * moving, it lies down and the normal animation rules let it curl up or fall asleep.
 *
 * <p>Feeding and dragging temporarily own the cat. When they release it (or do-not-disturb mode is turned off), the
 * follower resumes automatically as long as follow mode remains enabled.
 */
final class CatFollower {
    static final int ARRIVAL_DISTANCE = 3;
    /** How long the pointer must stay still before the cat settles down at it. */
    static final long POINTER_STILL_MILLIS = 500;

    private final Cat cat;
    private final Supplier<Point> pointerLocation;
    private final LongSupplier clock;
    private final Point target = new Point();
    private final Point scratchLocation = new Point();
    private final Point lastPointer = new Point();
    private final Point settledPointer = new Point();
    private boolean enabled;
    private boolean hasPointer;
    private boolean hasSettledPointer;
    private boolean wasDragging;
    private long lastPointerMoveAt;

    CatFollower(Cat cat, Supplier<Point> pointerLocation, LongSupplier clock) {
        this.cat = Objects.requireNonNull(cat, "cat");
        this.pointerLocation = Objects.requireNonNull(pointerLocation, "pointerLocation");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    static Point currentPointerLocation() {
        try {
            PointerInfo pointer = MouseInfo.getPointerInfo();
            return pointer == null ? null : pointer.getLocation();
        } catch (HeadlessException e) {
            return null;
        }
    }

    void setEnabled(boolean enabled) {
        if (this.enabled == enabled) {
            return;
        }
        this.enabled = enabled;
        hasPointer = false;
        hasSettledPointer = false;
        wasDragging = false;
        if (!enabled) {
            cat.stopFollowing();
        }
    }

    void beforeTick() {
        if (!enabled) {
            return;
        }
        if (cat.isDragging()) {
            wasDragging = true;
            hasSettledPointer = false;
            return;
        }

        Point pointer = pointerLocation.get();
        if (pointer == null) {
            if (cat.state() == State.FOLLOWING) {
                cat.stopFollowing();
            }
            hasPointer = false;
            hasSettledPointer = false;
            wasDragging = false;
            return;
        }

        long now = clock.getAsLong();
        if (!hasPointer || pointer.x != lastPointer.x || pointer.y != lastPointer.y) {
            lastPointer.setLocation(pointer);
            lastPointerMoveAt = now;
            hasPointer = true;
            hasSettledPointer = false;
        }

        State state = cat.state();
        if (wasDragging) {
            wasDragging = false;
            if (state == State.SEEKING_FOOD || state == State.EATING) {
                hasSettledPointer = false;
                return;
            }
            // The cat was dropped at the pointer; keep it where the player placed it until the pointer moves again.
            settledPointer.setLocation(pointer);
            hasSettledPointer = true;
            return;
        }
        if (state == State.SEEKING_FOOD || state == State.EATING) {
            // Feeding owns the cat. Clear the settled marker so it walks back to the pointer once the meal is over.
            hasSettledPointer = false;
            return;
        }
        if (hasSettledPointer && pointer.equals(settledPointer) && isRestingAction(cat.currentAction())) {
            return;
        }

        target.setLocation(pointer);
        target.translate(-cat.window().getWidth() / 2, -cat.window().getHeight() / 2);
        Movement.clampToScreen(target, cat.window().getWidth(), cat.window().getHeight());
        cat.window().getLocation(scratchLocation);
        Behave nextMove = Movement.stepToward(scratchLocation, target, ARRIVAL_DISTANCE);
        if (nextMove != null) {
            if (cat.state() != State.FOLLOWING) {
                cat.startFollowing();
                cat.animationState().resetFrame();
            } else if (!isMovingAction(cat.currentAction())) {
                cat.animationState().resetFrame();
            }
            cat.changeAction(nextMove);
            hasSettledPointer = false;
            return;
        }

        if (cat.state() != State.FOLLOWING) {
            cat.startFollowing();
            cat.animationState().resetFrame();
        }
        if (now - lastPointerMoveAt < POINTER_STILL_MILLIS) {
            // Arrived, but wait for the pointer to stop before lying down. Sitting still avoids walking past it.
            if (cat.changeAction(Behave.SITTING)) {
                cat.animationState().resetFrame();
            }
            return;
        }
        cat.settleFollowingAtPointer();
        settledPointer.setLocation(pointer);
        hasSettledPointer = true;
    }

    private static boolean isMovingAction(Behave action) {
        return action == Behave.LEFT || action == Behave.RIGHT
                || action == Behave.UP || action == Behave.DOWN;
    }

    private static boolean isRestingAction(Behave action) {
        return action == Behave.LAYING || action == Behave.CURLED || action == Behave.SLEEP;
    }
}
