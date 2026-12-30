package dev.cdh.settings;

import dev.cdh.cat.Cat;
import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.event.AsyncEvent;
import dev.cdh.feeding.BowlWindow;
import dev.cdh.feeding.FoodBowl;
import dev.cdh.resources.ResourcesLoader;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsRuntimeTest {
    private static final List<String> SKINS = List.of("calico_cat", "orange_cat", "white_cat");
    private static final List<String> BOWLS = List.of("lavender", "mint", "pumpkin", "sakura");

    @TempDir
    Path tempDirectory;

    @Test
    void appliesSavedSettingsAndLaterChangesToTheLiveCatAndWindows() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing runtime test needs a display");
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager manager = new SettingsManager(
                store, SKINS, new AppSettings("calico_cat", false, true));
        ResourcesLoader loader = new ResourcesLoader("calico_cat");
        AtomicReference<Cat> catRef = new AtomicReference<>();
        AtomicReference<BowlWindow> bowlRef = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            Cat cat = new Cat(loader);
            catRef.set(cat);
            BowlWindow bowl = new BowlWindow(new FoodBowl(), loader, new AsyncEvent<>());
            bowlRef.set(bowl);
            new SettingsRuntime(manager, loader, cat, bowl);
        });
        Cat cat = catRef.get();
        BowlWindow bowlWindow = bowlRef.get();
        try {
            assertFalse(cat.window().isAlwaysOnTop());
            assertFalse(bowlWindow.isAlwaysOnTop());
            assertEquals(Behave.SLEEP, cat.currentAction());
            assertEquals(BubbleState.ZZZ, cat.bubbleState());

            SwingUtilities.invokeAndWait(() -> manager.setFollowPointer(true));
            assertTrue(cat.isFollowPointer());

            SwingUtilities.invokeAndWait(() -> {
                manager.setAlwaysOnTop(true);
                manager.setDoNotDisturb(false);
                manager.setSkin("orange_cat");
            });
            assertTrue(cat.window().isAlwaysOnTop());
            assertTrue(bowlWindow.isAlwaysOnTop());
            assertEquals(Behave.SITTING, cat.currentAction());
            assertEquals(BubbleState.NONE, cat.bubbleState());
            assertEquals("orange_cat", loader.selectedCatType());
            assertTrue(cat.isFollowPointer());

            String previousSkin = loader.selectedCatType();
            SwingUtilities.invokeAndWait(() -> manager.setSkin(AppSettings.RANDOM_SKIN));
            assertNotEquals(previousSkin, loader.selectedCatType(), "Random should pick a different skin immediately");
            assertEquals(AppSettings.RANDOM_SKIN, manager.settings().skin());

            SwingUtilities.invokeAndWait(() -> manager.setFollowPointer(false));
            assertFalse(cat.isFollowPointer());
            SwingUtilities.invokeAndWait(() -> manager.setFollowPointer(true));
            assertTrue(cat.isFollowPointer());

            SwingUtilities.invokeAndWait(() -> manager.setDoNotDisturb(true));
            assertEquals(Behave.SLEEP, cat.currentAction());
            assertEquals(BubbleState.ZZZ, cat.bubbleState());
            assertTrue(cat.isFollowPointer(), "do-not-disturb suspends following without clearing the setting");
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                bowlWindow.dispose();
                cat.window().dispose();
            });
        }
    }

    @Test
    void appliesSavedFollowPointerPreferenceDuringStartup() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing runtime test needs a display");
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager manager = new SettingsManager(
                store, SKINS, new AppSettings("calico_cat", true, false, true));
        ResourcesLoader loader = new ResourcesLoader("calico_cat");
        AtomicReference<Cat> catRef = new AtomicReference<>();
        AtomicReference<BowlWindow> bowlRef = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            Cat cat = new Cat(loader);
            catRef.set(cat);
            BowlWindow bowl = new BowlWindow(new FoodBowl(), loader, new AsyncEvent<>());
            bowlRef.set(bowl);
            new SettingsRuntime(manager, loader, cat, bowl);
        });
        try {
            assertTrue(catRef.get().isFollowPointer());
            assertFalse(catRef.get().isDoNotDisturb());
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                bowlRef.get().dispose();
                catRef.get().window().dispose();
            });
        }
    }

    @Test
    void appliesBowlSkinChangesToTheLiveBowlWindowAndSupportsRandom() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing runtime test needs a display");
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager manager = new SettingsManager(
                store, SKINS, BOWLS, new AppSettings("calico_cat", true, false, false, "lavender"));
        ResourcesLoader loader = new ResourcesLoader("calico_cat", "lavender");
        AtomicReference<Cat> catRef = new AtomicReference<>();
        AtomicReference<BowlWindow> bowlRef = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            Cat cat = new Cat(loader);
            catRef.set(cat);
            BowlWindow bowl = new BowlWindow(new FoodBowl(), loader, new AsyncEvent<>());
            bowlRef.set(bowl);
            new SettingsRuntime(manager, loader, cat, bowl);
        });
        Cat cat = catRef.get();
        BowlWindow bowlWindow = bowlRef.get();
        try {
            assertEquals("lavender", loader.selectedBowlType());
            int[] lavenderBowl = renderBowl(bowlWindow);

            SwingUtilities.invokeAndWait(() -> manager.setBowlSkin("mint"));
            assertEquals("mint", loader.selectedBowlType());
            assertEquals("mint", store.load(SKINS, BOWLS).bowlSkin());
            int[] mintBowl = renderBowl(bowlWindow);
            assertFalse(Arrays.equals(lavenderBowl, mintBowl), "the live bowl window should repaint with the new skin");

            SwingUtilities.invokeAndWait(() -> manager.setBowlSkin(AppSettings.RANDOM_BOWL_SKIN));
            assertNotEquals("mint", loader.selectedBowlType(), "Random should pick a different bowl immediately");
            assertEquals(AppSettings.RANDOM_BOWL_SKIN, manager.settings().bowlSkin());
            int[] randomBowl = renderBowl(bowlWindow);
            assertFalse(Arrays.equals(mintBowl, randomBowl), "a random bowl should repaint the live window too");
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                bowlWindow.dispose();
                cat.window().dispose();
            });
        }
    }

    private static int[] renderBowl(BowlWindow window) throws Exception {
        BufferedImage image = new BufferedImage(window.getWidth(), window.getHeight(), BufferedImage.TYPE_INT_ARGB);
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D graphics = image.createGraphics();
            try {
                // The window stays hidden in tests, so lay out its content pane explicitly before painting.
                var content = window.getContentPane();
                content.setSize(window.getWidth(), window.getHeight());
                content.doLayout();
                content.paint(graphics);
            } finally {
                graphics.dispose();
            }
        });
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }
}
