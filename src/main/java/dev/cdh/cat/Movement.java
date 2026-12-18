package dev.cdh.cat;

import dev.cdh.constants.Behave;
import java.awt.*;
import java.util.random.RandomGenerator;

public final class Movement {
    // The virtual desktop boundaries made up of all monitors .
    public static final Rectangle VIRTUAL_BOUNDS = calculateVirtualScreenBounds();
    private static final RandomGenerator RANDOM = RandomGenerator.getDefault();

    // The cat is allowed to peek out a bit past the edge of the screen .
    private static final int EDGE_OVERFLOW_X = 10;
    private static final int EDGE_OVERFLOW_Y = 35;

    // The minimum distance difference between a random target and the current position.
    private static final int MIN_TARGET_DISTANCE = 400;
    // The maximum number of attempts to generate a random target, to avoid an infinite loop on small screens.
    private static final int MAX_TARGET_ATTEMPTS = 100;

    private Movement() {
    }

    private static Rectangle calculateVirtualScreenBounds() {
        Rectangle virtualBounds = new Rectangle();
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        GraphicsDevice[] screens = ge.getScreenDevices();
        for (GraphicsDevice screen : screens) {
            GraphicsConfiguration config = screen.getDefaultConfiguration();
            virtualBounds = virtualBounds.union(config.getBounds());
        }
        if (virtualBounds.isEmpty()) {
            // Fallback value when display info can't be retrieved (like in a headless environment)
            virtualBounds.setSize(1920, 1080);
        }
        return virtualBounds;
    }

    public static void move(Point location, Behave action) {
        switch (action) {
            case RIGHT -> location.translate(1, 0);
            case LEFT -> location.translate(-1, 0);
            case UP -> location.translate(0, -1);
            case DOWN -> location.translate(0, 1);
            default -> {
            }
        }
    }

    public static void clampToScreen(Point location, int windowWidth, int windowHeight) {
        int minX = VIRTUAL_BOUNDS.x;
        int minY = VIRTUAL_BOUNDS.y;
        int maxX = VIRTUAL_BOUNDS.x + VIRTUAL_BOUNDS.width - windowWidth;
        int maxY = VIRTUAL_BOUNDS.y + VIRTUAL_BOUNDS.height - windowHeight;

        if (location.x > maxX) {
            location.x = maxX;
        }
        if (location.x < minX - EDGE_OVERFLOW_X) {
            location.x = minX - EDGE_OVERFLOW_X;
        }
        if (location.y > maxY) {
            location.y = maxY;
        }
        if (location.y < minY - EDGE_OVERFLOW_Y) {
            location.y = minY - EDGE_OVERFLOW_Y;
        }
    }

    /**
     * Picks the next walking direction toward {@code target}, preferring the horizontal axis while it is farther
     * than {@code arrivalDistance}.
     *
     * @return the direction to walk, or {@code null} when both axes are within the arrival distance
     */
    public static Behave stepToward(Point location, Point target, int arrivalDistance) {
        int dx = target.x - location.x;
        int dy = target.y - location.y;
        if (Math.abs(dx) >= arrivalDistance) {
            return dx > 0 ? Behave.RIGHT : Behave.LEFT;
        }
        if (Math.abs(dy) >= arrivalDistance) {
            return dy > 0 ? Behave.DOWN : Behave.UP;
        }
        return null;
    }

    public static Point generateRandomTarget(Point currentPos, int windowWidth, int windowHeight) {
        // Prevent nextInt from having a negative bound due to tiny screens or unusual window sizes
        int width = Math.max(1, VIRTUAL_BOUNDS.width - windowWidth - 20);
        int height = Math.max(1, VIRTUAL_BOUNDS.height - windowHeight - 20);

        Point target;
        int attempts = 0;
        do {
            target = new Point(
                    VIRTUAL_BOUNDS.x + RANDOM.nextInt(width) + 10,
                    VIRTUAL_BOUNDS.y + RANDOM.nextInt(height) + 10
            );
            attempts++;
        } while (attempts < MAX_TARGET_ATTEMPTS
                && Math.abs(currentPos.y - target.y) <= MIN_TARGET_DISTANCE
                && Math.abs(currentPos.x - target.x) <= MIN_TARGET_DISTANCE);

        return target;
    }
}
