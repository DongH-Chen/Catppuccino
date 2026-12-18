package dev.cdh.cat;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Direction;
import dev.cdh.constants.State;
import java.awt.Point;
import java.util.random.RandomGenerator;

/**
 * All built-in cat behaviours, registered as event rules.
 *
 * <p>To add behaviour for a new action, add its {@link Behave} constant and sprite row, then register an
 * {@link EventRule} here (or on a registry created with {@link #defaultRegistry()} before constructing a {@link Cat}).
 * The animation loop in {@link Cat} does not need to change.
 */
public final class CatEvents {
    private static final RandomGenerator RANDOM = RandomGenerator.getDefault();
    private static final int LAYING_HOLD_STEPS = 24;

    private CatEvents() {
    }

    public static EventRegistry<Cat> defaultRegistry() {
        EventRegistry<Cat> registry = new EventRegistry<>();
        registerDefaults(registry);
        return registry;
    }

    public static void registerDefaults(EventRegistry<Cat> registry) {
        registerMovement(registry);
        registerAnimationTransitions(registry);
        registerBubbleTransitions(registry);
        registerPointerEvents(registry);
        registerWandering(registry);
    }

    private static void registerMovement(EventRegistry<Cat> registry) {
        // Walking toward the current wander target. Runs before direction tracking so the facing direction is updated
        // in the same tick.
        registry.register(new EventRule<>(CatEventType.TICK, "wander-move", 50,
                cat -> cat.state() == State.WANDER && cat.currentAction() != Behave.RISING,
                CatEvents::moveTowardWanderTarget));

        // While roaming vertically, let the cat settle down now and then.
        registry.register(new EventRule<>(CatEventType.TICK, "vertical-settle", 50,
                cat -> cat.state() == State.DEFAULT
                        && (cat.currentAction() == Behave.UP || cat.currentAction() == Behave.DOWN),
                cat -> {
                    cat.changeAction(RANDOM.nextInt(3) >= 1 ? Behave.LAYING : Behave.SITTING);
                    cat.animationState().resetFrame();
                }));

        // Remember which way a horizontal walk is heading; Stage mirrors the sprites from it.
        registry.register(new EventRule<>(CatEventType.TICK, "direction-tracking", 10,
                cat -> cat.currentAction() == Behave.LEFT || cat.currentAction() == Behave.RIGHT,
                cat -> cat.setLayingDir(cat.currentAction() == Behave.LEFT ? Direction.LEFT : Direction.RIGHT)));
    }

    private static void moveTowardWanderTarget(Cat cat) {
        Point location = cat.window().getLocation();
        Point target = cat.wanderTarget();
        if (target.distance(location) < 3) {
            // Reach the target: stop wandering and return to standby mode to avoid getting stuck at the screen edge.
            cat.stopWandering();
            if (isMovingAction(cat.currentAction())) {
                cat.changeAction(RANDOM.nextBoolean() ? Behave.LAYING : Behave.SITTING);
                cat.animationState().resetFrame();
            }
            return;
        }
        if (Math.abs(location.x - target.x) >= 3) {
            cat.changeAction(location.x > target.x ? Behave.LEFT : Behave.RIGHT);
        } else {
            cat.changeAction(location.y > target.y ? Behave.UP : Behave.DOWN);
        }
    }

    private static void registerAnimationTransitions(EventRegistry<Cat> registry) {
        // A rule for ANIMATION_COMPLETE takes over the end of the animation: the loop will not advance to the next
        // frame on its own when a rule matches.
        registry.register(EventRule.of(CatEventType.ANIMATION_COMPLETE, "sitting-to-licking",
                cat -> cat.currentAction() == Behave.SITTING
                        && cat.animationState().frameNum() == Behave.SITTING.frame() - 1,
                cat -> {
                    cat.changeAction(Behave.LICKING);
                    cat.animationState().reset();
                }));

        // Laying holds its last frame for a short pause before curling up or falling asleep.
        registry.register(EventRule.of(CatEventType.ANIMATION_COMPLETE, "laying-rest",
                cat -> cat.currentAction() == Behave.LAYING
                        && cat.animationState().frameNum() == Behave.LAYING.frame() - 1,
                cat -> {
                    if (cat.animationState().animationSteps() - Behave.LAYING.delay() > LAYING_HOLD_STEPS) {
                        Behave next = RANDOM.nextBoolean() ? Behave.CURLED : Behave.SLEEP;
                        cat.animationState().reset();
                        cat.changeAction(next);
                    }
                }));
    }

    private static void registerBubbleTransitions(EventRegistry<Cat> registry) {
        registry.register(EventRule.of(CatEventType.BUBBLE_SYNC, "sleep-bubble",
                cat -> !isMoodBubble(cat.bubbleState())
                        && (cat.currentAction() == Behave.SLEEP || cat.currentAction() == Behave.CURLED),
                cat -> cat.setBubbleState(BubbleState.ZZZ)));

        registry.register(EventRule.of(CatEventType.BUBBLE_SYNC, "clear-bubble",
                cat -> !isMoodBubble(cat.bubbleState())
                        && cat.currentAction() != Behave.SLEEP
                        && cat.currentAction() != Behave.CURLED
                        && cat.currentAction() != Behave.SITTING,
                cat -> cat.setBubbleState(BubbleState.NONE)));
    }

    private static void registerPointerEvents(EventRegistry<Cat> registry) {
        // A click is a mood-driven reaction: low mood shows the messy bubble, otherwise the heart, before the
        // interaction itself restores some mood.
        registry.register(EventRule.of(CatEventType.CLICK, "mood-bubble-on-click",
                _ -> true,
                Cat::reactToClick));

        registry.register(EventRule.of(CatEventType.DRAG_START, "stop-wandering-on-drag",
                _ -> true,
                Cat::stopWandering));

        registry.register(EventRule.of(CatEventType.DRAG, "rising-while-dragged",
                _ -> true,
                cat -> {
                    if (cat.changeAction(Behave.RISING)) {
                        cat.animationState().resetFrame();
                    }
                }));

        // Runs before lay-down-on-release, which changes the action and would hide the fact that a drag happened.
        registry.register(new EventRule<>(CatEventType.DRAG_END, "mood-on-drag", 10,
                cat -> cat.currentAction() == Behave.RISING,
                cat -> cat.mood().increase(CatMood.DRAG_GAIN)));

        registry.register(EventRule.of(CatEventType.DRAG_END, "lay-down-on-release",
                cat -> cat.currentAction() == Behave.RISING,
                cat -> {
                    cat.changeAction(Behave.LAYING);
                    cat.animationState().resetFrame();
                }));
    }

    private static void registerWandering(EventRegistry<Cat> registry) {
        registry.register(EventRule.of(CatEventType.WANDER_TIMER, "start-wandering",
                // Never interrupt a walk to the bowl or a meal, and never wander while carried or following the pointer.
                cat -> cat.state() == State.DEFAULT && !cat.isDragging() && !cat.isFollowPointer(),
                cat -> {
                    if (RANDOM.nextBoolean()) {
                        return;
                    }
                    Point location = cat.window().getLocation();
                    Point target = Movement.generateRandomTarget(
                            location, cat.window().getWidth(), cat.window().getHeight());
                    cat.startWandering(target);
                }));
    }

    private static boolean isMovingAction(Behave behave) {
        return behave == Behave.LEFT || behave == Behave.RIGHT
                || behave == Behave.UP || behave == Behave.DOWN;
    }

    private static boolean isMoodBubble(BubbleState state) {
        return state == BubbleState.HEART || state == BubbleState.MESSY;
    }
}
