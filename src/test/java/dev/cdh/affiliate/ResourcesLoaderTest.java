package dev.cdh.affiliate;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Layout;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourcesLoaderTest {
    private static final Set<String> EXPECTED_CAT_TYPES =
            Set.of("calico_cat", "grey_tabby_cat", "orange_cat", "white_cat");

    @Test
    void catTypesAreDiscoveredFromSheetFiles() {
        List<String> catTypes = ResourcesLoader.availableCatTypes();
        assertEquals(EXPECTED_CAT_TYPES, Set.copyOf(catTypes));
        assertEquals(List.copyOf(new java.util.TreeSet<>(catTypes)), catTypes);
    }

    @Test
    void catSheetContainsEveryBehaveFrameForEverySkin() {
        for (String catType : ResourcesLoader.availableCatTypes()) {
            ResourcesLoader loader = new ResourcesLoader(catType);
            for (Behave behave : Behave.values()) {
                List<BufferedImage> frames = loader.loadFrames(behave);
                String context = catType + "/" + behave;
                assertEquals(behave.frame(), frames.size(), context);
                for (BufferedImage frame : frames) {
                    assertNotNull(frame, context);
                    assertEquals(Layout.WINDOW_SIZE, frame.getWidth(), context);
                    assertEquals(Layout.WINDOW_SIZE, frame.getHeight(), context);
                    assertEquals(BufferedImage.TYPE_INT_ARGB, frame.getType(), context);
                }
                assertTrue(containsOpaquePixel(frames.getFirst()), "empty frame: " + context);
            }
        }
    }

    @Test
    void commonSheetServesIdenticalBubblesToEverySkin() {
        for (BubbleState state : List.of(BubbleState.ZZZ, BubbleState.HEART)) {
            List<BufferedImage> expected = null;
            for (String catType : ResourcesLoader.availableCatTypes()) {
                ResourcesLoader loader = new ResourcesLoader(catType);
                List<BufferedImage> frames = loader.loadBubbleFrames(state);
                assertEquals(state.frame(), frames.size(), catType + "/" + state);
                for (BufferedImage frame : frames) {
                    assertEquals(Layout.BUBBLE_SIZE, frame.getWidth(), catType + "/" + state);
                    assertEquals(Layout.BUBBLE_SIZE, frame.getHeight(), catType + "/" + state);
                    assertEquals(BufferedImage.TYPE_INT_ARGB, frame.getType(), catType + "/" + state);
                }
                int[][] pixels = frames.stream().map(ResourcesLoaderTest::pixels).toArray(int[][]::new);
                if (expected == null) {
                    expected = frames;
                    continue;
                }
                for (int i = 0; i < frames.size(); i++) {
                    assertArrayEquals(pixels(expected.get(i)), pixels[i], catType + "/" + state + " frame " + i);
                }
            }
        }
        assertTrue(new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst())
                .loadBubbleFrames(BubbleState.NONE).isEmpty());
    }

    @Test
    void frameSetsAreReusedFromTheCache() {
        ResourcesLoader loader = new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());
        assertSame(loader.loadFrames(Behave.UP), loader.loadFrames(Behave.UP));
        assertSame(loader.loadBubbleFrames(BubbleState.ZZZ), loader.loadBubbleFrames(BubbleState.ZZZ));
        assertSame(loader.loadBowlFrames(), loader.loadBowlFrames());
    }

    @Test
    void bowlSheetHasDistinctEmptyAndFilledFrames() {
        ResourcesLoader loader = new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());
        List<BufferedImage> frames = loader.loadBowlFrames();

        assertEquals(2, frames.size());
        for (BufferedImage frame : frames) {
            assertEquals(Layout.BOWL_SIZE, frame.getWidth());
            assertEquals(Layout.BOWL_SIZE, frame.getHeight());
            assertEquals(BufferedImage.TYPE_INT_ARGB, frame.getType());
            assertTrue(containsOpaquePixel(frame));
        }
        assertTrue(!Arrays.equals(pixels(frames.get(0)), pixels(frames.get(1))),
                "empty and filled bowl frames should differ");
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static boolean containsOpaquePixel(BufferedImage image) {
        for (int argb : pixels(image)) {
            if ((argb >>> 24) != 0) {
                return true;
            }
        }
        return false;
    }
}
