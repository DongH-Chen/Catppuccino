package dev.cdh.cat;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatDoNotDisturbTest {

    @Test
    void doNotDisturbKeepsTheCatAsleepAndIgnoresInputAndWanderEvents() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing cat test needs a display");
        Cat cat = new Cat(new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst()));
        try {
            cat.setDoNotDisturb(true);

            assertTrue(cat.isDoNotDisturb());
            assertEquals(Behave.SLEEP, cat.currentAction());
            assertEquals(BubbleState.ZZZ, cat.bubbleState());
            assertEquals(State.DEFAULT, cat.state());

            cat.fire(CatEventType.CLICK);
            cat.fire(CatEventType.WANDER_TIMER);
            assertFalse(cat.changeAction(Behave.RIGHT));
            for (int i = 0; i < 100; i++) {
                cat.update();
            }

            assertEquals(Behave.SLEEP, cat.currentAction());
            assertEquals(BubbleState.ZZZ, cat.bubbleState());
            assertEquals(State.DEFAULT, cat.state());
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void turningDoNotDisturbOffWakesTheCatForNormalBehaviour() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing cat test needs a display");
        Cat cat = new Cat(new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst()));
        try {
            cat.setDoNotDisturb(true);

            cat.setDoNotDisturb(false);

            assertFalse(cat.isDoNotDisturb());
            assertEquals(Behave.SITTING, cat.currentAction());
            assertEquals(BubbleState.NONE, cat.bubbleState());
            assertTrue(cat.changeAction(Behave.RIGHT));
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void enablingDoNotDisturbDuringAMealCancelsItWithoutConsumingFood() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing cat test needs a display");
        ResourcesLoader loader = new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());
        Cat cat = new Cat(loader);
        FoodBowl foodBowl = new FoodBowl(2);
        AsyncEvent<FoodAddedEvent> foodAddedEvents = new AsyncEvent<>();
        AsyncEvent<MealFinishedEvent> mealFinishedEvents = new AsyncEvent<>();
        BowlWindow bowlWindow = new BowlWindow(foodBowl, loader, foodAddedEvents);
        AtomicLong now = new AtomicLong(1_000_000);
        AtomicInteger meals = new AtomicInteger();
        mealFinishedEvents.subscribe(_ -> meals.incrementAndGet());
        try {
            Point catLocation = cat.window().getLocation();
            bowlWindow.restoreLocation(
                    catLocation.x + BowlWindow.EATING_OFFSET_X,
                    catLocation.y + BowlWindow.EATING_OFFSET_Y);
            FeedingSchedule schedule = new FeedingSchedule(now.get() - FeedingSchedule.INTERVAL_MILLIS);
            cat.attachFeeding(new CatFeeding(cat, schedule, bowlWindow, mealFinishedEvents, now::get));

            cat.update();
            assertEquals(State.EATING, cat.state());
            now.addAndGet(CatFeeding.EAT_DURATION_MILLIS / 2);
            cat.update();
            assertEquals(State.EATING, cat.state());

            cat.setDoNotDisturb(true);
            now.addAndGet(CatFeeding.EAT_DURATION_MILLIS * 2);
            for (int i = 0; i < 10; i++) {
                cat.update();
            }

            assertEquals(Behave.SLEEP, cat.currentAction());
            assertEquals(State.DEFAULT, cat.state());
            assertEquals(2, foodBowl.portions(), "the interrupted meal must not consume food");
            assertEquals(0, meals.get(), "the interrupted meal must not publish a finished event");

            cat.setDoNotDisturb(false);
            cat.update();
            assertEquals(State.DEFAULT, cat.state(), "the cancelled meal must not resume after waking");
            assertEquals(2, foodBowl.portions());
        } finally {
            bowlWindow.dispose();
            cat.window().dispose();
        }
    }
}
