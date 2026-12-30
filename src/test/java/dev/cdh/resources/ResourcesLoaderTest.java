package dev.cdh.resources;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Layout;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResourcesLoaderTest {
    private static final Set<String> EXPECTED_CAT_TYPES =
            Set.of("calico_cat", "grey_tabby_cat", "orange_cat", "white_cat");
    private static final Set<String> EXPECTED_BOWL_TYPES =
            Set.of("lavender", "mint", "pumpkin", "sakura");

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
        for (BubbleState state : List.of(BubbleState.ZZZ, BubbleState.HEART, BubbleState.MESSY)) {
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
        assertSame(loader.loadBubbleFrames(BubbleState.MESSY), loader.loadBubbleFrames(BubbleState.MESSY));
        assertSame(loader.loadBowlFrames(), loader.loadBowlFrames());
    }

    @Test
    void messyBubbleHasFourDistinctTousledFramesWithItsOwnPurpleScribble() {
        ResourcesLoader loader = new ResourcesLoader(ResourcesLoader.availableCatTypes().getFirst());
        List<BufferedImage> messy = loader.loadBubbleFrames(BubbleState.MESSY);

        assertEquals(4, messy.size(), "messy must animate with the same four-frame layout as HEART and ZZZ");
        assertEquals(BubbleState.MESSY.frame(), messy.size());
        assertTrue(BubbleState.MESSY.delay() > 0);
        long distinctFrames = messy.stream()
                .map(frame -> Arrays.hashCode(pixels(frame)))
                .distinct()
                .count();
        assertEquals(4, distinctFrames, "each wobble frame must have different pixels");

        // The violet tangle uses two distinct accent colours, unlike the grey ZZZ and coral heart bubbles.
        for (int i = 0; i < messy.size(); i++) {
            BufferedImage frame = messy.get(i);
            assertEquals(Layout.BUBBLE_SIZE, frame.getWidth(), "frame " + i);
            assertEquals(Layout.BUBBLE_SIZE, frame.getHeight(), "frame " + i);
            assertTrue(containsOpaquePixel(frame), "empty messy frame " + i);
            long violetPixels = Arrays.stream(pixels(frame))
                    .filter(argb -> (argb >>> 24) != 0
                            && (argb & 0xFF) > (argb >>> 16 & 0xFF)
                            && (argb & 0xFF) > (argb >>> 8 & 0xFF))
                    .count();
            assertTrue(violetPixels >= 20,
                    "expected a visible violet tangle in frame " + i + ", got " + violetPixels + " accent pixels");
        }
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
        assertFalse(Arrays.equals(pixels(frames.get(0)), pixels(frames.get(1))), "empty and filled bowl frames should differ");
    }

    @Test
    void bowlTypesAreDiscoveredFromSheetFiles() {
        List<String> bowlTypes = ResourcesLoader.availableBowlTypes();
        assertEquals(EXPECTED_BOWL_TYPES, Set.copyOf(bowlTypes));
        assertEquals(List.copyOf(new java.util.TreeSet<>(bowlTypes)), bowlTypes);
    }

    @Test
    void everyBowlSkinHasTwoFramesAndLooksDifferentFromTheOthers() {
        String catType = ResourcesLoader.availableCatTypes().getFirst();
        Set<Integer> signatures = new java.util.HashSet<>();
        for (String bowlType : ResourcesLoader.availableBowlTypes()) {
            ResourcesLoader loader = new ResourcesLoader(catType, bowlType);
            assertEquals(bowlType, loader.selectedBowlType());
            List<BufferedImage> frames = loader.loadBowlFrames();
            assertEquals(2, frames.size(), bowlType);
            for (BufferedImage frame : frames) {
                assertEquals(Layout.BOWL_SIZE, frame.getWidth(), bowlType);
                assertEquals(Layout.BOWL_SIZE, frame.getHeight(), bowlType);
                assertEquals(BufferedImage.TYPE_INT_ARGB, frame.getType(), bowlType);
                assertTrue(containsOpaquePixel(frame), bowlType);
            }
            assertFalse(Arrays.equals(pixels(frames.get(0)), pixels(frames.get(1))), bowlType);
            int signature = 31 * Arrays.hashCode(pixels(frames.get(0))) + Arrays.hashCode(pixels(frames.get(1)));
            assertTrue(signatures.add(signature), "bowl skin should be visually distinct: " + bowlType);
        }
    }

    @Test
    void selectingAnotherBowlSkinEvictsOldFramesAndLoadsTheNewSheet() {
        String catType = ResourcesLoader.availableCatTypes().getFirst();
        ResourcesLoader loader = new ResourcesLoader(catType, "lavender");
        List<BufferedImage> oldFrames = loader.loadBowlFrames();

        loader.selectBowlType("mint");

        assertEquals("mint", loader.selectedBowlType());
        List<BufferedImage> newFrames = loader.loadBowlFrames();
        assertNotSame(oldFrames, newFrames);
        List<BufferedImage> expected = new ResourcesLoader(catType, "mint").loadBowlFrames();
        for (int i = 0; i < expected.size(); i++) {
            assertArrayEquals(pixels(expected.get(i)), pixels(newFrames.get(i)), "frame " + i);
        }
        assertSame(newFrames, loader.loadBowlFrames(), "the newly selected bowl should stay cached");
        assertThrows(IllegalArgumentException.class, () -> loader.selectBowlType("missing_bowl"));
        assertThrows(IllegalArgumentException.class, () -> new ResourcesLoader(catType, "missing_bowl"));
    }

    @Test
    void selectingAnotherSkinEvictsOldFramesAndLoadsTheNewSheet() {
        List<String> cats = ResourcesLoader.availableCatTypes();
        String firstSkin = cats.getFirst();
        String secondSkin = cats.get(1);
        ResourcesLoader loader = new ResourcesLoader(firstSkin);
        List<BufferedImage> oldFrames = loader.loadFrames(Behave.UP);

        loader.selectCatType(secondSkin);

        assertEquals(secondSkin, loader.selectedCatType());
        List<BufferedImage> newFrames = loader.loadFrames(Behave.UP);
        assertNotSame(oldFrames, newFrames);
        List<BufferedImage> expected = new ResourcesLoader(secondSkin).loadFrames(Behave.UP);
        for (int i = 0; i < expected.size(); i++) {
            assertArrayEquals(pixels(expected.get(i)), pixels(newFrames.get(i)), "frame " + i);
        }

        loader.selectCatType(firstSkin);
        List<BufferedImage> reloadedOldFrames = loader.loadFrames(Behave.UP);
        assertNotSame(oldFrames, reloadedOldFrames);
        for (int i = 0; i < oldFrames.size(); i++) {
            assertArrayEquals(pixels(oldFrames.get(i)), pixels(reloadedOldFrames.get(i)), "frame " + i);
        }
        assertThrows(IllegalArgumentException.class, () -> loader.selectCatType("missing_cat"));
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
