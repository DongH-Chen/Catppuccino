package dev.cdh.affiliate;

import dev.cdh.Movement;
import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Direction;
import dev.cdh.constants.State;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.random.RandomGenerator;

public final class Cat {
    private final CatWindow window;
    private final ResourcesLoader resourceLoader;
    private final RandomGenerator ran = RandomGenerator.getDefault();

    private Behave currentAction = Behave.SLEEP;
    private List<BufferedImage> currentFrames;
    private List<BufferedImage> currentBubbleFrames;
    private Direction layingDir = Direction.RIGHT;
    private State state = State.DEFAULT;
    private BubbleState bubbleState = BubbleState.NONE;
    private final Point wanderTarget = new Point(0, 0);
    private final AnimationState animationState = new AnimationState();

    // Reused for every tick instead of allocating a new Point ~30 times per second.
    private final Point scratchLocation = new Point();
    // Repaint only when something on screen actually changed.
    private boolean needsRepaint = true;

    public Cat(ResourcesLoader resourcesLoader) {
        this.resourceLoader = resourcesLoader;
        this.window = new CatWindow(this);
        loadFramesForAction(currentAction);
        loadBubbleFrames(bubbleState);
    }

    public void update() {
        handleFrames();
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
            if (shouldTransitionFromLaying()) {
                handleLayingTransition();
            } else if (shouldTransitionFromSitting()) {
                handleSittingTransition();
            } else {
                animationState.nextFrame();
                needsRepaint = true;
            }
        }

        if (animationState.frameNum() >= currentAction.frame()) {
            animationState.resetFrame();
            needsRepaint = true;
        }
    }

    private boolean shouldTransitionFromLaying() {
        return currentAction == Behave.LAYING && animationState.frameNum() == currentAction.frame() - 1;
    }

    private void handleLayingTransition() {
        // Switch after about 0.8 seconds (24 steps × 33ms), keeping in sync with the original rhythm
        if (animationState.animationSteps() - currentAction.delay() > 24) {
            animationState.reset();
            changeAction(ran.nextBoolean() ? Behave.CURLED : Behave.SLEEP);
        }
    }

    private boolean shouldTransitionFromSitting() {
        return currentAction == Behave.SITTING &&
                animationState.frameNum() == currentAction.frame() - 1;
    }

    private void handleSittingTransition() {
        changeAction(Behave.LICKING);
        animationState.reset();
    }

    private void manageBubbleState() {
        if (bubbleState != BubbleState.HEART) {
            updateBubbleStateBasedOnAction();
        }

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

    private void updateBubbleStateBasedOnAction() {
        if (currentAction == Behave.SLEEP || currentAction == Behave.CURLED) {
            setBubbleState(BubbleState.ZZZ);
        } else if (currentAction != Behave.SITTING) {
            setBubbleState(BubbleState.NONE);
        }
    }

    private void handleFrames() {
        if (currentAction == Behave.RISING) return;

        if (state == State.WANDER) {
            handleWandering();
        }

        handleMovementActions();
    }

    private void handleWandering() {
        window.getLocation(scratchLocation);
        if (wanderTarget.distance(scratchLocation) < 3) {
            // Reach the target: stop wandering and return to standby mode to avoid
            // getting stuck at the edge of the screen
            state = State.DEFAULT;
            if (isMovingAction(currentAction)) {
                changeAction(ran.nextBoolean() ? Behave.LAYING : Behave.SITTING);
                animationState.resetFrame();
            }
            return;
        }
        if (Math.abs(scratchLocation.x - wanderTarget.x) >= 3) {
            changeAction(scratchLocation.x > wanderTarget.x ? Behave.LEFT : Behave.RIGHT);
        } else {
            changeAction(scratchLocation.y > wanderTarget.y ? Behave.UP : Behave.DOWN);
        }
    }

    private static boolean isMovingAction(Behave behave) {
        return behave == Behave.LEFT || behave == Behave.RIGHT
                || behave == Behave.UP || behave == Behave.DOWN;
    }

    private void handleMovementActions() {
        boolean flag = false;
        switch (currentAction) {
            case LEFT -> layingDir = Direction.LEFT;
            case RIGHT -> layingDir = Direction.RIGHT;
            case Behave behave when state != State.WANDER &&
                    (behave == Behave.UP || behave == Behave.DOWN) ->
                    flag = ran.nextInt(3) >= 1
                            ? changeAction(Behave.LAYING) : changeAction(Behave.SITTING);
            default -> {
            }
        }
        if (flag) animationState.resetFrame();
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

    public void tryWandering() {
        if (ran.nextBoolean()) return;

        state = State.WANDER;
        window.getLocation(scratchLocation);
        Point target = Movement.generateRandomTarget(scratchLocation, window.getWidth(), window.getHeight());
        wanderTarget.setLocation(target);
    }

    /**
     * Cancel roaming mode (for example, when the user picks up the kitten).
     */
    public void stopWandering() {
        state = State.DEFAULT;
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

    // Getters
    public String catType() {
        return resourceLoader.catType();
    }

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

    public AnimationState animationState() {
        return animationState;
    }

    public CatWindow window() {
        return window;
    }
}
