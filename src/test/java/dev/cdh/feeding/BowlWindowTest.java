package dev.cdh.feeding;

import dev.cdh.event.AsyncEvent;
import dev.cdh.resources.ResourcesLoader;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class BowlWindowTest {

    @Test
    void reusableTargetMatchesTheAllocatingVariant() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing window test needs a display");
        ResourcesLoader loader = new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());
        AsyncEvent<FoodAddedEvent> events = new AsyncEvent<>();
        AtomicReference<BowlWindow> windowRef = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            BowlWindow window = new BowlWindow(new FoodBowl(), loader, events);
            window.restoreLocation(300, 200);
            windowRef.set(window);
        });
        BowlWindow window = windowRef.get();
        try {
            Point reusable = new Point(-1, -1);
            assertSame(reusable, window.catTarget(reusable));
            assertEquals(window.catTarget(), reusable);
        } finally {
            SwingUtilities.invokeAndWait(window::dispose);
        }
    }

    @Test
    void oneLeftClickAddsExactlyOnePortionAndFullBowlIgnoresClicks() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing window test needs a display");
        ResourcesLoader loader = new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());
        FoodBowl bowl = new FoodBowl();
        AsyncEvent<FoodAddedEvent> foodAddedEvents = new AsyncEvent<>();
        CompletableFuture<FoodAddedEvent> firstNotification = new CompletableFuture<>();
        AtomicInteger callbacks = new AtomicInteger();
        AtomicReference<BowlWindow> windowRef = new AtomicReference<>();
        foodAddedEvents.subscribe(event -> {
            callbacks.incrementAndGet();
            firstNotification.complete(event);
        });

        SwingUtilities.invokeAndWait(() -> {
            windowRef.set(new BowlWindow(bowl, loader, foodAddedEvents));
        });
        BowlWindow window = windowRef.get();
        try {
            Component panel = findPanel(window.getContentPane() != null
                    ? window.getContentPane() : window);
            if (panel == null) {
                throw new IllegalStateException("Bowl panel not found");
            }
            SwingUtilities.invokeAndWait(() -> clickLeft(panel));
            FoodAddedEvent first = firstNotification.get(2, TimeUnit.SECONDS);
            assertEquals(1, first.portions());
            assertEquals(1, bowl.portions(), "one mouse click must add exactly one portion");
            assertEquals(1, callbacks.get());

            assertEquals(2, addFoodAndWait(window).portions());
            assertEquals(3, addFoodAndWait(window).portions());
            assertEquals(3, addFoodAndWait(window).portions(), "a click on a full bowl must not publish an event");
            assertEquals(FoodBowl.MAX_PORTIONS, bowl.portions());
            assertEquals(FoodBowl.MAX_PORTIONS, callbacks.get());
        } finally {
            SwingUtilities.invokeAndWait(window::dispose);
        }
    }

    private static FoodAddedEvent addFoodAndWait(BowlWindow window) throws Exception {
        AtomicReference<CompletableFuture<FoodAddedEvent>> completion = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> completion.set(window.addFood()));
        return completion.get().get(2, TimeUnit.SECONDS);
    }

    private static void clickLeft(Component component) {
        component.dispatchEvent(new MouseEvent(
                component, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0,
                32, 32, 1, false, MouseEvent.BUTTON1));
    }

    private static Component findPanel(Component component) {
        if (component instanceof JPanel panel && panel.getToolTipText() != null) {
            return component;
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                Component found = findPanel(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
