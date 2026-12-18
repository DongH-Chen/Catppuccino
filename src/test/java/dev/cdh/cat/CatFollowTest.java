package dev.cdh.cat;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Layout;
import dev.cdh.constants.State;
import dev.cdh.event.AsyncEvent;
import dev.cdh.feeding.BowlWindow;
import dev.cdh.feeding.FeedingSchedule;
import dev.cdh.feeding.FoodAddedEvent;
import dev.cdh.feeding.FoodBowl;
import dev.cdh.feeding.MealFinishedEvent;
import dev.cdh.resources.ResourcesLoader;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatFollowTest {
    private static final ResourcesLoader LOADER =
            new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());
    private static final int TICK_MS = 30;

    @Test
    void walksToThePointerAndSettlesIntoRest() {
        assumeDisplay();
        int startX = startX();
        int startY = startY();
        Point pointer = pointerCenteredAt(startX + 70, startY);
        AtomicReference<Point> pointerRef = new AtomicReference<>(pointer);
        AtomicLong now = new AtomicLong(1_000_000);
        Cat cat = newCat(pointerRef, now);
        try {
            cat.window().setLocation(startX, startY);
            cat.setFollowPointer(true);

            tick(cat, now);
            assertEquals(State.FOLLOWING, cat.state());
            assertEquals(Behave.RIGHT, cat.currentAction());
            assertEquals(startX + 1, cat.window().getX(), "the first follow tick should already move toward the pointer");

            tickUntil(cat, now, () -> cat.state() == State.DEFAULT);
            assertEquals(Behave.LAYING, cat.currentAction(), "the cat should lie down after reaching the pointer");
            assertTrue(Math.abs(cat.window().getX() - (startX + 70)) < CatFollower.ARRIVAL_DISTANCE);
            assertTrue(Math.abs(cat.window().getY() - startY) < CatFollower.ARRIVAL_DISTANCE);

            int restingX = cat.window().getX();
            tickUntil(cat, now, () -> cat.currentAction() == Behave.CURLED
                    || cat.currentAction() == Behave.SLEEP);
            assertEquals(BubbleState.ZZZ, cat.bubbleState(), "the settled cat should show its sleeping bubble");

            for (int i = 0; i < 20; i++) {
                cat.fire(CatEventType.WANDER_TIMER);
                tick(cat, now);
            }
            assertTrue(cat.currentAction() == Behave.CURLED || cat.currentAction() == Behave.SLEEP);
            assertEquals(restingX, cat.window().getX(), "follow mode must suppress wandering while resting");
            assertEquals(State.DEFAULT, cat.state());
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void waitsForThePointerToStopThenWakesWhenItMovesAgain() {
        assumeDisplay();
        int startX = startX();
        int startY = startY();
        Point pointer = pointerCenteredAt(startX, startY);
        AtomicReference<Point> pointerRef = new AtomicReference<>(pointer);
        AtomicLong now = new AtomicLong(1_000_000);
        Cat cat = newCat(pointerRef, now);
        try {
            cat.window().setLocation(startX, startY);
            cat.setFollowPointer(true);

            tick(cat, now);
            assertEquals(State.FOLLOWING, cat.state());
            assertEquals(Behave.SITTING, cat.currentAction(), "it should wait rather than walk past a moving pointer");
            for (int i = 0; i < 10; i++) {
                tick(cat, now);
            }
            assertEquals(State.FOLLOWING, cat.state(), "half a second of stillness is required before settling");
            assertEquals(Behave.SITTING, cat.currentAction());

            tickUntil(cat, now, () -> cat.state() == State.DEFAULT);
            assertEquals(Behave.LAYING, cat.currentAction());

            pointerRef.set(new Point(pointer.x + 100, pointer.y));
            tick(cat, now);
            assertEquals(State.FOLLOWING, cat.state(), "moving the pointer should wake the cat");
            assertEquals(Behave.RIGHT, cat.currentAction());
            assertEquals(startX + 1, cat.window().getX());

            tickUntil(cat, now, () -> cat.state() == State.DEFAULT);
            assertEquals(Behave.LAYING, cat.currentAction());
            assertTrue(Math.abs(cat.window().getX() - (startX + 100)) < CatFollower.ARRIVAL_DISTANCE);
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void draggingTakesPrecedenceAndLeavesTheCatWhereItWasDropped() {
        assumeDisplay();
        int startX = startX();
        int startY = startY();
        Point pointer = pointerCenteredAt(startX + 150, startY);
        AtomicReference<Point> pointerRef = new AtomicReference<>(pointer);
        AtomicLong now = new AtomicLong(1_000_000);
        Cat cat = newCat(pointerRef, now);
        try {
            cat.window().setLocation(startX, startY);
            cat.setFollowPointer(true);
            tick(cat, now);
            assertEquals(State.FOLLOWING, cat.state());

            Point droppedPointer = pointerCenteredAt(startX + 100, startY + 40);
            pointerRef.set(droppedPointer);
            cat.fire(CatEventType.DRAG_START);
            cat.fire(CatEventType.DRAG);
            tick(cat, now);
            assertEquals(State.DEFAULT, cat.state());
            assertEquals(Behave.RISING, cat.currentAction(), "follow mode must not steer the cat while it is carried");

            int droppedX = cat.window().getX();
            cat.fire(CatEventType.DRAG_END);
            for (int i = 0; i < 30; i++) {
                tick(cat, now);
            }
            assertEquals(droppedX, cat.window().getX(), "the cat should stay where the player dropped it");
            assertEquals(Behave.LAYING, cat.currentAction());

            pointerRef.set(new Point(droppedPointer.x + 80, droppedPointer.y));
            tick(cat, now);
            assertEquals(State.FOLLOWING, cat.state(), "moving the pointer again resumes following after a drag");
            assertEquals(Behave.RIGHT, cat.currentAction());
            assertEquals(droppedX + 1, cat.window().getX());
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void doNotDisturbSuspendsFollowingUntilDisabled() {
        assumeDisplay();
        int startX = startX();
        int startY = startY();
        Point pointer = pointerCenteredAt(startX + 80, startY);
        AtomicReference<Point> pointerRef = new AtomicReference<>(pointer);
        AtomicLong now = new AtomicLong(1_000_000);
        Cat cat = newCat(pointerRef, now);
        try {
            cat.window().setLocation(startX, startY);
            cat.setFollowPointer(true);
            tick(cat, now);
            assertEquals(State.FOLLOWING, cat.state());
            int locationWhileFollowing = cat.window().getX();

            cat.setDoNotDisturb(true);
            pointerRef.set(pointerCenteredAt(startX + 130, startY));
            tick(cat, now);
            assertEquals(Behave.SLEEP, cat.currentAction());
            assertEquals(BubbleState.ZZZ, cat.bubbleState());
            assertEquals(locationWhileFollowing, cat.window().getX());
            assertTrue(cat.isFollowPointer(), "do-not-disturb pauses following without changing the saved preference");

            cat.setDoNotDisturb(false);
            tick(cat, now);
            assertEquals(State.FOLLOWING, cat.state(), "following should resume when do-not-disturb is turned off");
            assertEquals(Behave.RIGHT, cat.currentAction());
            assertEquals(locationWhileFollowing + 1, cat.window().getX());
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void disablingFollowStopsAnActiveChase() {
        assumeDisplay();
        int startX = startX();
        int startY = startY();
        AtomicReference<Point> pointerRef = new AtomicReference<>(pointerCenteredAt(startX + 120, startY));
        AtomicLong now = new AtomicLong(1_000_000);
        Cat cat = newCat(pointerRef, now);
        try {
            cat.window().setLocation(startX, startY);
            cat.setFollowPointer(true);
            tick(cat, now);
            assertEquals(State.FOLLOWING, cat.state());

            cat.setFollowPointer(false);
            assertEquals(State.DEFAULT, cat.state());
            assertEquals(Behave.SITTING, cat.currentAction());
            int stoppedX = cat.window().getX();
            for (int i = 0; i < 10; i++) {
                tick(cat, now);
            }
            assertEquals(stoppedX, cat.window().getX(), "a disabled follow mode must not keep chasing the pointer");
            assertFalse(cat.isFollowPointer());
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void feedingInterruptsFollowingAndFollowResumesAfterTheMeal() {
        assumeDisplay();
        int startX = startX();
        int startY = startY();
        AtomicReference<Point> pointerRef = new AtomicReference<>(pointerCenteredAt(startX + 130, startY));
        AtomicLong now = new AtomicLong(1_000_000);
        Cat cat = newCat(pointerRef, now);
        FoodBowl foodBowl = new FoodBowl(1);
        AsyncEvent<FoodAddedEvent> foodAddedEvents = new AsyncEvent<>();
        AsyncEvent<MealFinishedEvent> mealFinishedEvents = new AsyncEvent<>();
        BowlWindow bowlWindow = new BowlWindow(foodBowl, LOADER, foodAddedEvents);
        try {
            cat.window().setLocation(startX, startY);
            bowlWindow.restoreLocation(
                    startX + BowlWindow.EATING_OFFSET_X, startY + BowlWindow.EATING_OFFSET_Y);
            FeedingSchedule schedule = new FeedingSchedule(now.get());
            cat.attachFeeding(new CatFeeding(cat, schedule, bowlWindow, mealFinishedEvents, now::get));
            cat.setFollowPointer(true);
            tick(cat, now);
            assertEquals(State.FOLLOWING, cat.state());
            for (int i = 0; i < 10; i++) {
                tick(cat, now);
            }

            now.addAndGet(FeedingSchedule.INTERVAL_MILLIS);
            cat.update();
            assertEquals(State.SEEKING_FOOD, cat.state(), "a due meal should interrupt pointer following");

            tickUntil(cat, now, () -> cat.state() == State.EATING);
            now.addAndGet(CatFeeding.EAT_DURATION_MILLIS);
            cat.update();

            assertEquals(State.FOLLOWING, cat.state(), "following should resume after the meal finishes");
            assertEquals(Behave.RIGHT, cat.currentAction());
            assertEquals(0, foodBowl.portions());
        } finally {
            bowlWindow.dispose();
            cat.window().dispose();
        }
    }

    private static Cat newCat(AtomicReference<Point> pointer, AtomicLong clock) {
        return new Cat(LOADER, CatEvents.defaultRegistry(), new CatMood(clock::get), pointer::get, clock::get);
    }

    private static Point pointerCenteredAt(int catX, int catY) {
        return new Point(catX + Layout.WINDOW_SIZE / 2, catY + Layout.WINDOW_SIZE / 2);
    }

    private static int startX() {
        return Movement.VIRTUAL_BOUNDS.x + 40;
    }

    private static int startY() {
        return Movement.VIRTUAL_BOUNDS.y + 40;
    }

    private static void tick(Cat cat, AtomicLong now) {
        now.addAndGet(TICK_MS);
        cat.update();
    }

    private static void tickUntil(Cat cat, AtomicLong now, BooleanSupplier condition) {
        int guard = 0;
        while (!condition.getAsBoolean() && guard++ < 500) {
            tick(cat, now);
        }
        assertTrue(condition.getAsBoolean(), "condition was not reached within " + guard + " ticks");
    }

    private static void assumeDisplay() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing cat test needs a display");
    }
}
