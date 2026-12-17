package dev.cdh.affiliate;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Direction;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;

public final class Stage extends JPanel {
    private static final int BASE_X = 30, BASE_Y = 40;

    // Bubble anchors. Shared read-only points avoid allocating a new Point on every repaint.
    private static final Point BUBBLE_BOTTOM_RIGHT = new Point(BASE_X + 30, BASE_Y);
    private static final Point BUBBLE_BOTTOM_LEFT = new Point(0, BASE_Y);
    private static final Point BUBBLE_TOP = new Point(BASE_X, BASE_Y - 25);
    private static final Point BUBBLE_DEFAULT = new Point(BASE_X, BASE_Y);

    private final Cat cat;

    public Stage(Cat cat) {
        this.cat = cat;
        setDoubleBuffered(true);
        setOpaque(false);
    }

    private boolean needsFlipping() {
        Behave action = cat.currentAction();
        Direction direction = cat.layingDir();
        return ((action == Behave.LAYING || action == Behave.RISING || action == Behave.SLEEP)
                && direction == Direction.LEFT)
                || (action == Behave.CURLED && direction == Direction.RIGHT);
    }

    private Point bubblePosition() {
        return switch (cat.currentAction()) {
            case SLEEP, LAYING, LEFT, RIGHT -> cat.layingDir() == Direction.LEFT
                    ? BUBBLE_BOTTOM_LEFT
                    : BUBBLE_BOTTOM_RIGHT;
            case UP, LICKING, SITTING -> BUBBLE_TOP;
            default -> BUBBLE_DEFAULT;
        };
    }

    @Override
    protected void paintComponent(Graphics g) {
        // Swing already hands paintComponent a disposable graphics context. Drawing through it directly avoids a
        // fresh Graphics2D copy on every animation frame; this panel does not change any of its rendering state.
        Graphics2D g2d = (Graphics2D) g;
        paintCat(g2d);
        paintBubbleIfNeeded(g2d);
    }

    private void paintCat(Graphics2D g2d) {
        List<BufferedImage> frames = cat.currentFrames();
        if (frames == null || frames.isEmpty()) return;
        int index = Math.min(cat.animationState().frameNum(), frames.size() - 1);
        BufferedImage frame = frames.get(index);
        if (needsFlipping()) {
            // Mirror the frame while drawing instead of allocating and caching a second BufferedImage per frame.
            int width = frame.getWidth();
            g2d.drawImage(frame, width, 0, -width, frame.getHeight(), null);
        } else {
            // The frame has already been pre-scaled to the window size during loading, so it's drawn 1:1 here.
            g2d.drawImage(frame, 0, 0, null);
        }
    }

    private void paintBubbleIfNeeded(Graphics2D g2d) {
        if (cat.bubbleState() == BubbleState.NONE) return;
        List<BufferedImage> frames = cat.currentBubbleFrames();
        if (frames == null || frames.isEmpty()) return;
        int index = Math.min(cat.animationState().bubbleFrame(), frames.size() - 1);
        BufferedImage bubble = frames.get(index);
        Point position = bubblePosition();
        // The bubble frame has been pre-scaled to the bubble size during loading
        g2d.drawImage(bubble, position.x, position.y, null);
    }
}
