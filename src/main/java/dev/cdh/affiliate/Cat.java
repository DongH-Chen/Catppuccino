package dev.cdh.affiliate;

import dev.cdh.Movement;
import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Direction;
import dev.cdh.constants.State;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Objects;

public final class Cat {
    private final CatWindow window;
    private final ResourcesLoader resourceLoader;
    private final EventRegistry<Cat> events;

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

    // Reused for every tick instead of allocating a new Point ~30 times per second.
    private final Point scratchLocation = new Point();
    // Repaint only when something on screen actually changed.
    private boolean needsRepaint = true;

    public Cat(ResourcesLoader resourcesLoader) {
        this(resourcesLoader, CatEvents.defaultRegistry());
    }

    /**
     * Creates a cat driven by the given event registry. Pass a registry populated with
     * {@link CatEvents#registerDefaults(EventRegistry)} plus custom rules to extend the available behaviours.
     */
    public Cat(ResourcesLoader resourcesLoader, EventRegistry<Cat> events) {
        this.resourceLoader = resourcesLoader;
        this.events = Objects.requireNonNull(events, "events");
        this.window = new CatWindow(this);
        loadFramesForAction(currentAction);
        loadBubbleFrames(bubbleState);
    }

    public void update() {
        if (feeding != null) {
            feeding.beforeTick();
        }
        events.fire(CatEventType.TICK, this);
        performMovement();
        updateAnimation();
        manageBubbleState();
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
        if (type == CatEventType.DRAG_START) {
            dragging = true;
        } else if (type == CatEventType.DRAG_END) {
            dragging = false;
        }
        events.fire(type, this);
    }

    /** Connects the optional feeding behaviour to this cat. */
    public void attachFeeding(CatFeeding feeding) {
        if (this.feeding != null) {
            throw new IllegalStateException("Feeding behaviour is already attached");
        }
        this.feeding = Objects.requireNonNull(feeding, "feeding");
    }

    public boolean changeAction(Behave behave) {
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
            if (bubbleState == BubbleState.HEART) {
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
            setBubbleState(BubbleState.HEART);
        }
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
}
