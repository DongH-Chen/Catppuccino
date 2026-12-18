package dev.cdh.cat;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.event.AsyncEvent;
import dev.cdh.feeding.FoodAddedEvent;
import dev.cdh.resources.ResourcesLoader;
import java.awt.GraphicsEnvironment;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CatMoodInteractionTest {
    private static final ResourcesLoader LOADER =
            new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());

    private static void assumeDisplay() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing cat test needs a display");
    }

    @Test
    void clickShowsHeartAtTheInitialHighMoodAndGainsFive() {
        assumeDisplay();
        AtomicLong now = new AtomicLong(1_000_000);
        CatMood mood = new CatMood(now::get);
        Cat cat = new Cat(LOADER, CatEvents.defaultRegistry(), mood);
        try {
            cat.fire(CatEventType.CLICK);

            assertEquals(55, mood.value());
            assertEquals(BubbleState.HEART, cat.bubbleState());

            // The normal sleeping bubble must not replace the click reaction.
            cat.update();
            assertEquals(BubbleState.HEART, cat.bubbleState());
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void lowMoodClickShowsMessyUsingTheMoodBeforeTheGain() {
        assumeDisplay();
        AtomicLong now = new AtomicLong(1_000_000);
        CatMood mood = new CatMood(49, now::get);
        Cat cat = new Cat(LOADER, CatEvents.defaultRegistry(), mood);
        try {
            cat.fire(CatEventType.CLICK);

            assertEquals(BubbleState.MESSY, cat.bubbleState(), "a low click reacts with the messy bubble");
            assertEquals(54, mood.value(), "that same click restores five mood afterwards");

            cat.fire(CatEventType.CLICK);
            assertEquals(BubbleState.HEART, cat.bubbleState(), "the next click finds the mood high again");
            assertEquals(59, mood.value());
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void tickDecayTurnsTheCatLowAndTheNextClickReactsWithMessy() {
        assumeDisplay();
        AtomicLong now = new AtomicLong(1_000_000);
        CatMood mood = new CatMood(now::get);
        Cat cat = new Cat(LOADER, CatEvents.defaultRegistry(), mood);
        try {
            cat.update();
            assertEquals(50, mood.value());

            now.addAndGet(CatMood.DECAY_INTERVAL_MILLIS - 1);
            cat.update();
            assertEquals(50, mood.value());

            now.incrementAndGet();
            cat.update();
            assertEquals(49, mood.value());
            assertEquals(CatMood.MoodLevel.LOW, mood.level());

            cat.fire(CatEventType.CLICK);
            assertEquals(BubbleState.MESSY, cat.bubbleState());
            assertEquals(54, mood.value());
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void messyBubbleStaysThroughBubbleSyncAndClearsAfterItsFullAnimation() {
        assumeDisplay();
        AtomicLong now = new AtomicLong(1_000_000);
        CatMood mood = new CatMood(49, now::get);
        Cat cat = new Cat(LOADER, CatEvents.defaultRegistry(), mood);
        try {
            cat.fire(CatEventType.CLICK);
            assertEquals(BubbleState.MESSY, cat.bubbleState());

            int frameDelay = BubbleState.MESSY.delay();
            int totalTicks = BubbleState.MESSY.frame() * frameDelay;
            for (int tick = 1; tick <= totalTicks; tick++) {
                cat.update();
                if (tick == totalTicks) {
                    assertEquals(BubbleState.NONE, cat.bubbleState(),
                            "the mood bubble clears after its full four-frame display time");
                } else {
                    assertEquals(BubbleState.MESSY, cat.bubbleState(),
                            "sleep-bubble sync must not hide frame " + tick / frameDelay);
                    assertEquals(tick / frameDelay, cat.animationState().bubbleFrame(),
                            "the next wobble frame appears after its delay");
                }
            }
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void finishingAMealGainsFiveAndOnlyShowsAHeartWhenMoodIsHigh() {
        assumeDisplay();
        AtomicLong now = new AtomicLong(1_000_000);

        Cat highCat = new Cat(LOADER, CatEvents.defaultRegistry(), new CatMood(50, now::get));
        try {
            highCat.startEating();
            highCat.finishEating();
            assertEquals(55, highCat.mood().value());
            assertEquals(BubbleState.HEART, highCat.bubbleState());
        } finally {
            highCat.window().dispose();
        }

        Cat lowCat = new Cat(LOADER, CatEvents.defaultRegistry(), new CatMood(40, now::get));
        try {
            lowCat.startEating();
            lowCat.finishEating();
            assertEquals(45, lowCat.mood().value());
            assertEquals(BubbleState.NONE, lowCat.bubbleState(), "a low cat does not show the high-mood heart");
        } finally {
            lowCat.window().dispose();
        }
    }

    @Test
    void actualDragGainsFiveOnceOnReleaseButDoesNotReplaceTheBubble() {
        assumeDisplay();
        AtomicLong now = new AtomicLong(1_000_000);
        CatMood mood = new CatMood(now::get);
        Cat cat = new Cat(LOADER, CatEvents.defaultRegistry(), mood);
        try {
            cat.fire(CatEventType.DRAG_START);
            cat.fire(CatEventType.DRAG);
            assertEquals(Behave.RISING, cat.currentAction());
            assertEquals(50, mood.value(), "the reward is granted when the drag completes");

            cat.fire(CatEventType.DRAG_END);
            assertEquals(55, mood.value());
            assertEquals(Behave.LAYING, cat.currentAction(), "the existing lay-down reaction is preserved");
            assertEquals(BubbleState.NONE, cat.bubbleState());

            cat.fire(CatEventType.DRAG_END);
            assertEquals(55, mood.value(), "a release without a drag must not grant another reward");
        } finally {
            cat.window().dispose();
        }
    }

    @Test
    void addingFoodRestoresTenMoodOnDeliveryWhileRestingIgnoresIt() throws Exception {
        assumeDisplay();
        AtomicLong now = new AtomicLong(1_000_000);
        CatMood mood = new CatMood(now::get);
        Cat cat = new Cat(LOADER, CatEvents.defaultRegistry(), mood);
        AsyncEvent<FoodAddedEvent> foodAddedEvents = new AsyncEvent<>();
        MoodReactions reactions = new MoodReactions(cat);
        foodAddedEvents.subscribe(_ -> reactions.onFoodAdded());
        try {
            foodAddedEvents.publish(new FoodAddedEvent(1)).get(2, TimeUnit.SECONDS);
            assertEquals(60, mood.value());

            cat.setDoNotDisturb(true);
            foodAddedEvents.publish(new FoodAddedEvent(2)).get(2, TimeUnit.SECONDS);
            assertEquals(60, mood.value(), "do-not-disturb ignores feeding just like pointer interactions");

            cat.setDoNotDisturb(false);
            cat.fire(CatEventType.CLICK);
            assertEquals(BubbleState.HEART, cat.bubbleState());
            assertEquals(65, mood.value());
            assertFalse(cat.isDoNotDisturb());
        } finally {
            cat.window().dispose();
        }
    }
}
