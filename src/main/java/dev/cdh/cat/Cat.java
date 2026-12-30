package dev.cdh.cat;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Direction;
import dev.cdh.constants.State;
import dev.cdh.resources.ResourcesLoader;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class Cat {
    private final CatWindow window;
    private final ResourcesLoader resourceLoader;
    private final EventRegistry<Cat> events;
    private final CatMood mood;
    private final CatFollower follower;

    private Behave currentAction = Behave.SLEEP;
    private List<BufferedImage> currentFrames;
    private List<BufferedImage> currentBubbleFrames;
    private Direction layingDir = Direction.RIGHT;
    private State state = State.DEFAULT;
    private BubbleState bubbleState = BubbleState.NONE;
    private final Point wanderTarget = new Point(0, 0);
    private final AnimationState animationState = new AnimationState();
    private CatFeeding feeding;
    private boolean dragging;
    private boolean doNotDisturb;
    private boolean followPointer;

    // Reused for every tick instead of allocating a new Point ~30 times per second.
    private final Point scratchLocation = new Point();
    // Repaint only when something on screen actually changed.
    private boolean needsRepaint = true;

    public Cat(ResourcesLoader resourcesLoader) {
        this(resourcesLoader, CatEvents.defaultRegistry(), new CatMood());
    }

    /**
     * Creates a cat driven by the given event registry. Pass a registry populated with
     * {@link CatEvents#registerDefaults(EventRegistry)} plus custom rules to extend the available behaviours.
     */
    public Cat(ResourcesLoader resourcesLoader, EventRegistry<Cat> events) {
        this(resourcesLoader, events, new CatMood());
    }

    /**
     * Creates a cat with a supplied mood, for example one restored from persisted state.
     */
    public Cat(ResourcesLoader resourcesLoader, EventRegistry<Cat> events, CatMood mood) {
        this(resourcesLoader, events, mood, CatFollower::currentPointerLocation, System::currentTimeMillis);
    }

    Cat(
            ResourcesLoader resourcesLoader,
            EventRegistry<Cat> events,
            CatMood mood,
            Supplier<Point> pointerLocation,
            LongSupplier clock) {
        this.resourceLoader = resourcesLoader;
        this.events = Objects.requireNonNull(events, "events");
        this.mood = Objects.requireNonNull(mood, "mood");
        this.follower = new CatFollower(this, pointerLocation, clock);
        this.window = new CatWindow(this);
        loadFramesForAction(currentAction);
        loadBubbleFrames(bubbleState);
    }

    public void update() {
        // Mood keeps ageing while do-not-disturb mode is on; the kitten still gets hungry for company later.
        mood.update();
        if (doNotDisturb) {
            // Keep the sleeping pose and let only the ZZZ bubble animate. Skipping events also ignores clicks, drags,
            // wandering timers and animation transitions while the cat is meant to stay asleep.
            updateAnimation();
            manageBubbleState();
            repaintIfNeeded();
            return;
        }
        if (feeding != null) {
            feeding.beforeTick();
        }
        follower.beforeTick();
        events.fire(CatEventType.TICK, this);
        performMovement();
        updateAnimation();
        manageBubbleState();
        repaintIfNeeded();
    }

    private void repaintIfNeeded() {
        if (needsRepaint) {
            // Repaint requests are asynchronous, so clear the flag only after the request has been made. Changes that
            // happen between timer ticks (mouse clicks, drags) therefore survive until the next repaint.
            window.repaint();
            needsRepaint = false;
        }
    }

    /**
     * Fires an event into the state machine. All matching registered rules run synchronously.
     */
    public void fire(CatEventType type) {
        if (doNotDisturb) {
            return;
        }
        switch (type) {
            case CatEventType.DRAG_START -> dragging = true;
            case CatEventType.DRAG_END -> dragging = false;
        }
        events.fire(type, this);
    }

    /**
     * Connects the optional feeding behaviour to this cat.
     */
    public void attachFeeding(CatFeeding feeding) {
        if (this.feeding != null) {
            throw new IllegalStateException("Feeding behaviour is already attached");
        }
        this.feeding = Objects.requireNonNull(feeding, "feeding");
    }

    public boolean changeAction(Behave behave) {
        if (doNotDisturb && behave != Behave.SLEEP) {
            return false;
        }
        if (currentAction != behave) {
            currentAction = behave;
            loadFramesForAction(behave);
            needsRepaint = true;
            return true;
        }
        return false;
    }

    private void loadFramesForAction(Behave behave) {
        currentFrames = resourceLoader.loadFrames(behave);
    }

    /**
     * Reloads the current animation after the skin used by the resource loader has changed.
     */
    public void refreshSkin() {
        loadFramesForAction(currentAction);
        needsRepaint = true;
    }

    private void loadBubbleFrames(BubbleState state) {
        currentBubbleFrames = resourceLoader.loadBubbleFrames(state);
    }

    private void updateAnimation() {
        // A single-frame animation has nothing to animate; skip the per-tick bookkeeping entirely.
        if (currentAction.frame() <= 1) {
            animationState.setAnimationSteps(0);
            return;
        }

        animationState.incrementAnimationSteps();

        if (animationState.animationSteps() >= currentAction.delay()) {
            // A matching rule owns the end of the animation (for example sitting -> licking or laying's hold), so do
            // not advance the frame loop when one fired.
            if (events.fire(CatEventType.ANIMATION_COMPLETE, this)) {
                return;
            }
            animationState.nextFrame();
            needsRepaint = true;
        }

        if (animationState.frameNum() >= currentAction.frame()) {
            animationState.resetFrame();
            needsRepaint = true;
        }
    }

    private void manageBubbleState() {
        events.fire(CatEventType.BUBBLE_SYNC, this);

        // Nothing to draw or animate while no bubble is shown.
        if (bubbleState == BubbleState.NONE) {
            return;
        }

        animationState.incrementBubbleSteps();

        if (animationState.bubbleSteps() >= bubbleState.delay()) {
            animationState.nextBubbleFrame();
            needsRepaint = true;
        }

        if (animationState.bubbleFrame() >= bubbleState.frame()) {
            animationState.resetBubbleFrame();
            needsRepaint = true;
            if (bubbleState == BubbleState.HEART || bubbleState == BubbleState.MESSY) {
                setBubbleState(BubbleState.NONE);
            }
        }
    }

    private void performMovement() {
        window.getLocation(scratchLocation);
        int previousX = scratchLocation.x;
        int previousY = scratchLocation.y;
        Movement.move(scratchLocation, currentAction);
        Movement.clampToScreen(scratchLocation, window.getWidth(), window.getHeight());
        // Only touch the native window when the position actually changed.
        if (scratchLocation.x != previousX || scratchLocation.y != previousY) {
            window.setLocation(scratchLocation.x, scratchLocation.y);
        }
    }

    /**
     * Cancel roaming mode (for example, when the user picks up the kitten).
     */
    public void stopWandering() {
        state = State.DEFAULT;
    }

    /**
     * Do-not-disturb mode keeps the kitten asleep: feeding, roaming, animation transitions and pointer reactions are
     * suspended until it is turned off. A meal that was already in progress is cancelled without consuming food.
     */
    public void setDoNotDisturb(boolean enabled) {
        if (doNotDisturb == enabled) {
            return;
        }
        doNotDisturb = enabled;
        if (enabled) {
            if (feeding != null) {
                feeding.cancelCurrentMeal();
            }
            dragging = false;
            state = State.DEFAULT;
            changeAction(Behave.SLEEP);
            animationState.reset();
            setBubbleState(BubbleState.ZZZ);
        } else {
            state = State.DEFAULT;
            animationState.reset();
            changeAction(Behave.SITTING);
            setBubbleState(BubbleState.NONE);
        }
        needsRepaint = true;
    }

    public boolean isDoNotDisturb() {
        return doNotDisturb;
    }

    /**
     * Enables or disables pointer-following. When enabled, the cat walks toward the pointer and settles once the
     * pointer stops. Feeding, dragging and do-not-disturb mode temporarily take precedence over following.
     */
    public void setFollowPointer(boolean enabled) {
        if (followPointer == enabled) {
            return;
        }
        followPointer = enabled;
        follower.setEnabled(enabled);
    }

    public boolean isFollowPointer() {
        return followPointer;
    }

    void startWandering(Point target) {
        state = State.WANDER;
        wanderTarget.setLocation(target);
    }

    void startSeekingFood() {
        state = State.SEEKING_FOOD;
    }

    void stopSeekingFood() {
        if (state == State.SEEKING_FOOD) {
            state = State.DEFAULT;
            changeAction(Behave.SITTING);
            animationState.resetFrame();
        }
    }

    void startFollowing() {
        state = State.FOLLOWING;
    }

    void stopFollowing() {
        if (state == State.FOLLOWING) {
            state = State.DEFAULT;
            changeAction(Behave.SITTING);
            animationState.resetFrame();
        }
    }

    void settleFollowingAtPointer() {
        state = State.DEFAULT;
        changeAction(Behave.LAYING);
        animationState.resetFrame();
    }

    void startEating() {
        state = State.EATING;
        changeAction(Behave.EATING);
        animationState.reset();
    }

    void finishEating() {
        if (state == State.EATING) {
            state = State.DEFAULT;
            changeAction(Behave.SITTING);
            animationState.resetFrame();
            mood.increase(CatMood.MEAL_FINISHED_GAIN);
            setBubbleState(mood.level() == CatMood.MoodLevel.HIGH ? BubbleState.HEART : BubbleState.NONE);
        }
    }

    /**
     * Reacts to a click with the bubble that matches the mood at the start of the click, then rewards the interaction.
     * Choosing before increasing lets a low kitten finish its "messy" reaction even if the click lifts it above the
     * low-mood threshold.
     */
    void reactToClick() {
        setBubbleState(mood.level() == CatMood.MoodLevel.LOW ? BubbleState.MESSY : BubbleState.HEART);
        mood.increase(CatMood.CLICK_GAIN);
    }

    // Setters
    public void setBubbleState(BubbleState state) {
        if (bubbleState != state) {
            bubbleState = state;
            loadBubbleFrames(state);
            animationState.resetBubbleFrame();
            animationState.setBubbleSteps(0);
            needsRepaint = true;
        }
    }

    void setLayingDir(Direction direction) {
        layingDir = direction;
    }

    // Getters
    public Behave currentAction() {
        return currentAction;
    }

    public List<BufferedImage> currentFrames() {
        return currentFrames;
    }

    public List<BufferedImage> currentBubbleFrames() {
        return currentBubbleFrames;
    }

    public Direction layingDir() {
        return layingDir;
    }

    public BubbleState bubbleState() {
        return bubbleState;
    }

    public State state() {
        return state;
    }

    public boolean isDragging() {
        return dragging;
    }

    public Point wanderTarget() {
        return wanderTarget;
    }

    public AnimationState animationState() {
        return animationState;
    }

    public CatWindow window() {
        return window;
    }

    public CatMood mood() {
        return mood;
    }
}
