package dev.cdh.feeding;

import dev.cdh.cat.Movement;
import dev.cdh.constants.Layout;
import dev.cdh.event.AsyncEvent;
import dev.cdh.resources.ResourcesLoader;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

/**
 * Desktop window holding the pixel-art cat bowl. Left-clicking adds one portion of kibble (up to three);
 * dragging moves the bowl independently of the kitten.
 */
public final class BowlWindow extends JWindow {
    /** How far the bowl is shifted right of the kitten before it has been positioned by the player. */
    private static final int INITIAL_OFFSET_X = 86;
    private static final int INITIAL_OFFSET_Y = 46;
    /** Offset that centres the bowl's food opening in front of the seated kitten while it eats. */
    public static final int EATING_OFFSET_X = 18;
    public static final int EATING_OFFSET_Y = 56;

    private final FoodBowl bowl;
    private final ResourcesLoader resourcesLoader;
    private List<BufferedImage> frames;
    private final AsyncEvent<FoodAddedEvent> foodAddedEvents;
    private final BowlPanel panel = new BowlPanel();

    public BowlWindow(
            FoodBowl bowl,
            ResourcesLoader resourcesLoader,
            AsyncEvent<FoodAddedEvent> foodAddedEvents) {
        this.bowl = Objects.requireNonNull(bowl, "bowl");
        this.resourcesLoader = Objects.requireNonNull(resourcesLoader, "resourcesLoader");
        this.frames = this.resourcesLoader.loadBowlFrames();
        this.foodAddedEvents = Objects.requireNonNull(foodAddedEvents, "foodAddedEvents");
        setupWindow();
        add(panel);
        setupMouseListeners();
    }

    private void setupWindow() {
        setType(Type.UTILITY);
        setSize(Layout.BOWL_SIZE, Layout.BOWL_WINDOW_HEIGHT);
        setAlwaysOnTop(true);
        setBackground(new Color(0, 0, 0, 0));
    }

    private void setupMouseListeners() {
        MouseAdapter adapter = new MouseAdapter() {
            private final Point dragOffset = new Point();

            @Override
            public void mousePressed(MouseEvent e) {
                dragOffset.setLocation(e.getPoint());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                setClampedLocation(
                        e.getLocationOnScreen().x - dragOffset.x,
                        e.getLocationOnScreen().y - dragOffset.y);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    addFood();
                }
            }
        };
        // The panel covers the whole window and receives the pointer events. Registering the adapter there only
        // avoids Swing bubbling a click to the window as well, which would add two portions for one click.
        panel.addMouseListener(adapter);
        panel.addMouseMotionListener(adapter);
    }

    /**
     * Adds one portion and asynchronously publishes a {@link FoodAddedEvent}. When the bowl is already full the click
     * is ignored and an already-completed future is returned without notifying subscribers.
     *
     * @return a future completed with the event on Swing's event-dispatch thread after subscribers run
     */
    public CompletableFuture<FoodAddedEvent> addFood() {
        if (bowl.addPortion()) {
            panel.repaint();
            return foodAddedEvents.publish(new FoodAddedEvent(bowl.portions()));
        }
        return CompletableFuture.completedFuture(new FoodAddedEvent(bowl.portions()));
    }

    public FoodBowl foodBowl() {
        return bowl;
    }

    /**
     * Top-left position the kitten window should reach to eat from the bowl's current location.
     * Clamped to the area the kitten can actually reach, even when the bowl is dragged to a screen edge.
     */
    public Point catTarget() {
        return catTarget(new Point());
    }

    /**
     * Writes the current eating target into {@code target} without allocating a new point. Callers on the animation
     * timer can reuse one point instead of creating garbage every tick.
     */
    public Point catTarget(Point target) {
        Objects.requireNonNull(target, "target");
        getLocation(target);
        target.translate(-EATING_OFFSET_X, -EATING_OFFSET_Y);
        Movement.clampToScreen(target, Layout.WINDOW_SIZE, Layout.WINDOW_SIZE);
        return target;
    }

    /** Places the bowl to the right of a freshly started kitten, fully inside the virtual desktop. */
    public void placeNear(Point catLocation) {
        setClampedLocation(catLocation.x + INITIAL_OFFSET_X, catLocation.y + INITIAL_OFFSET_Y);
    }

    /** Restores a saved position, clamping it back on-screen if monitor geometry changed. */
    public void restoreLocation(int x, int y) {
        setClampedLocation(x, y);
    }

    private void setClampedLocation(int x, int y) {
        Rectangle bounds = Movement.VIRTUAL_BOUNDS;
        int minX = bounds.x;
        int minY = bounds.y;
        int maxX = bounds.x + Math.max(0, bounds.width - Layout.BOWL_SIZE);
        int maxY = bounds.y + Math.max(0, bounds.height - Layout.BOWL_WINDOW_HEIGHT);
        setLocation(Math.clamp(x, minX, maxX), Math.clamp(y, minY, maxY));
    }

    /** Ensures the bowl is painted above the kitten as the kitten settles behind it to eat. */
    public void bringToFront() {
        toFront();
        panel.repaint();
    }

    public void showBowl() {
        setVisible(true);
        bringToFront();
    }

    public void refresh() {
        panel.repaint();
    }

    /** Reloads the selected bowl sheet and repaints the bowl without closing or moving its window. */
    public void refreshSkin() {
        frames = resourcesLoader.loadBowlFrames();
        panel.repaint();
    }

    private final class BowlPanel extends JPanel {
        private static final int PIP_SIZE = 5;
        private static final int PIP_GAP = 2;
        private static final int PIP_Y = Layout.BOWL_SIZE + 2;
        private static final Color PIP_BORDER = new Color(0x24, 0x2E, 0x3F);
        private static final Color PIP_FILL = new Color(0xF8, 0xC3, 0x6B);
        private static final Color PIP_SHINE = new Color(0xFF, 0xF0, 0xCC);

        private BowlPanel() {
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Click the cat bowl to add cat food");
            ToolTipManager.sharedInstance().registerComponent(this);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (frames.isEmpty()) {
                return;
            }
            // Swing supplies a disposable graphics context; reuse it rather than copying it on every repaint.
            Graphics2D g2d = (Graphics2D) g;
            // One drawing is used for any non-empty amount; the small gold pips show how many portions remain.
            int frameIndex = bowl.hasFood() ? Math.min(1, frames.size() - 1) : 0;
            g2d.drawImage(frames.get(frameIndex), 0, 0, null);
            paintFoodPips(g2d);
        }

        private void paintFoodPips(Graphics2D g2d) {
            int totalWidth = bowl.portions() * PIP_SIZE + (bowl.portions() - 1) * PIP_GAP;
            int startX = (Layout.BOWL_SIZE - totalWidth) / 2;
            for (int i = 0; i < bowl.portions(); i++) {
                int x = startX + i * (PIP_SIZE + PIP_GAP);
                g2d.setColor(PIP_BORDER);
                g2d.fillRect(x - 1, PIP_Y - 1, PIP_SIZE + 2, PIP_SIZE + 2);
                g2d.setColor(PIP_FILL);
                g2d.fillRect(x, PIP_Y, PIP_SIZE, PIP_SIZE);
                g2d.setColor(PIP_SHINE);
                g2d.fillRect(x, PIP_Y, 2, 1);
            }
        }
    }
}
