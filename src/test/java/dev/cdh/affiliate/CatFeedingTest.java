package dev.cdh.affiliate;

import dev.cdh.constants.Behave;
import dev.cdh.constants.State;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.awt.GraphicsEnvironment;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatFeedingTest {

    @Test
    void walksHorizontallyFirstThenVertically() {
        assertEquals(Behave.RIGHT, CatFeeding.stepToward(new Point(10, 10), new Point(30, 100)));
        assertEquals(Behave.LEFT, CatFeeding.stepToward(new Point(50, 10), new Point(0, 100)));
        assertEquals(Behave.DOWN, CatFeeding.stepToward(new Point(10, 10), new Point(12, 30)));
        assertEquals(Behave.UP, CatFeeding.stepToward(new Point(10, 50), new Point(8, 0)));
    }

    @Test
    void arrivesWhenBothAxesAreWithinTheArrivalDistance() {
        assertNull(CatFeeding.stepToward(new Point(50, 50), new Point(52, 48)));
        assertEquals(Behave.RIGHT, CatFeeding.stepToward(new Point(50, 50), new Point(53, 50)));
        assertEquals(Behave.UP, CatFeeding.stepToward(new Point(50, 50), new Point(51, 47)));
    }

    @Test
    void oneMealRestoresMoreThanTheLowThreshold() {
        assertTrue(Satiety.MEAL_RESTORE > Satiety.LOW_THRESHOLD);
        assertEquals(300_000, Satiety.DECAY_INTERVAL_MILLIS);
        assertEquals(60_000, CatFeeding.EAT_DURATION_MILLIS);
    }

    @Test
    void hungryCatEatsForAFullMinuteBeforeConsumingOnePortion() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing cat test needs a display");
        ResourcesLoader loader = new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());
        Cat cat = new Cat(loader);
        FoodBowl foodBowl = new FoodBowl(2);
        AsyncEvent<FoodAddedEvent> foodAddedEvents = new AsyncEvent<>();
        AsyncEvent<MealFinishedEvent> mealFinishedEvents = new AsyncEvent<>();
        BowlWindow bowlWindow = new BowlWindow(foodBowl, loader, foodAddedEvents);
        AtomicLong now = new AtomicLong(1_000_000);
        var meals = new java.util.concurrent.atomic.AtomicInteger();
        CompletableFuture<MealFinishedEvent> mealDelivered = new CompletableFuture<>();
        mealFinishedEvents.subscribe(event -> {
            meals.incrementAndGet();
            mealDelivered.complete(event);
        });
        try {
            // Put the bowl where this sitting cat can reach it immediately, so the test is deterministic.
            Point catLocation = cat.window().getLocation();
            bowlWindow.restoreLocation(
                    catLocation.x + BowlWindow.EATING_OFFSET_X,
                    catLocation.y + BowlWindow.EATING_OFFSET_Y);
            Satiety satiety = new Satiety(20, now.get());
            CatFeeding feeding = new CatFeeding(cat, satiety, bowlWindow, mealFinishedEvents, now::get);
            cat.attachFeeding(feeding);

            cat.update();
            assertEquals(State.EATING, cat.state());
            assertEquals(Behave.EATING, cat.currentAction());
            assertEquals(Behave.EATING.frame(), cat.currentFrames().size());

            // A wander tick while eating must not pull the cat away from its meal.
            cat.fire(CatEventType.WANDER_TIMER);
            assertEquals(State.EATING, cat.state());

            now.addAndGet(CatFeeding.EAT_DURATION_MILLIS - 1);
            cat.update();
            assertEquals(State.EATING, cat.state(), "the meal must still be running just before one minute");
            assertEquals(2, foodBowl.portions(), "no portion is consumed early");
            assertEquals(0, meals.get());

            now.incrementAndGet();
            cat.update();
            MealFinishedEvent mealEvent = mealDelivered.get(2, TimeUnit.SECONDS);
            assertEquals(State.DEFAULT, cat.state());
            assertEquals(55, satiety.value());
            assertEquals(1, foodBowl.portions(), "exactly one portion should be consumed");
            assertEquals(1, meals.get());
            assertEquals(55, mealEvent.satiety());
            assertEquals(1, mealEvent.remainingPortions());
        } finally {
            bowlWindow.dispose();
            cat.window().dispose();
        }
    }

    @Test
    void draggingBowlDuringMealPausesTimerChasesItAndThenResumesEating() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing cat test needs a display");
        ResourcesLoader loader = new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());
        Cat cat = new Cat(loader);
        FoodBowl foodBowl = new FoodBowl(2);
        AsyncEvent<FoodAddedEvent> foodAddedEvents = new AsyncEvent<>();
        AsyncEvent<MealFinishedEvent> mealFinishedEvents = new AsyncEvent<>();
        BowlWindow bowlWindow = new BowlWindow(foodBowl, loader, foodAddedEvents);
        AtomicLong now = new AtomicLong(1_000_000);
        var meals = new java.util.concurrent.atomic.AtomicInteger();
        CompletableFuture<MealFinishedEvent> mealDelivered = new CompletableFuture<>();
        mealFinishedEvents.subscribe(event -> {
            meals.incrementAndGet();
            mealDelivered.complete(event);
        });
        try {
            Point catLocation = cat.window().getLocation();
            bowlWindow.restoreLocation(
                    catLocation.x + BowlWindow.EATING_OFFSET_X,
                    catLocation.y + BowlWindow.EATING_OFFSET_Y);
            Satiety satiety = new Satiety(20, now.get());
            CatFeeding feeding = new CatFeeding(cat, satiety, bowlWindow, mealFinishedEvents, now::get);
            cat.attachFeeding(feeding);

            long mealStartedAt = now.get();
            cat.update();
            assertEquals(State.EATING, cat.state());

            now.addAndGet(30_000);
            cat.update();
            assertEquals(State.EATING, cat.state());
            assertEquals(20, satiety.value());

            // Drag the bowl away mid-meal. The cat must stop eating there and walk after it.
            Point oldBowlLocation = bowlWindow.getLocation();
            bowlWindow.restoreLocation(oldBowlLocation.x + 120, oldBowlLocation.y);
            now.addAndGet(100);
            cat.update();
            assertEquals(State.SEEKING_FOOD, cat.state());
            assertEquals(Behave.RIGHT, cat.currentAction());
            assertEquals(2, foodBowl.portions(), "the meal must not complete while the cat is not at the bowl");
            assertEquals(0, meals.get());

            int guardTicks = 0;
            while (cat.state() != State.EATING && guardTicks++ < 200) {
                now.addAndGet(30);
                cat.update();
                assertEquals(0, meals.get(), "walking after the bowl must not consume the meal");
            }
            assertEquals(State.EATING, cat.state(), "cat should catch the moved bowl and resume eating");
            Point target = bowlWindow.catTarget();
            Point reached = cat.window().getLocation();
            assertTrue(Math.abs(target.x - reached.x) < 3 && Math.abs(target.y - reached.y) < 3,
                    "cat must be at the moved bowl when it resumes");

            // 30,100 ms of eating was banked. Walking does not count; 29,899 ms remain.
            now.addAndGet(29_899);
            cat.update();
            assertEquals(State.EATING, cat.state());
            assertEquals(20, satiety.value());
            assertEquals(2, foodBowl.portions());

            now.incrementAndGet();
            cat.update();
            MealFinishedEvent mealEvent = mealDelivered.get(2, TimeUnit.SECONDS);
            assertEquals(State.DEFAULT, cat.state());
            assertEquals(55, satiety.value());
            assertEquals(1, foodBowl.portions());
            assertEquals(1, meals.get());
            assertEquals(55, mealEvent.satiety());
            assertEquals(1, mealEvent.remainingPortions());
            assertTrue(now.get() - mealStartedAt > CatFeeding.EAT_DURATION_MILLIS,
                    "walking time extends wall-clock mealtime without shortening the eating animation");
        } finally {
            bowlWindow.dispose();
            cat.window().dispose();
        }
    }
}
