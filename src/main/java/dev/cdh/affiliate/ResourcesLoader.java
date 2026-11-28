package dev.cdh.affiliate;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Layout;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Loads and pre-scales the cat and bubble sprites.
 *
 * <p>Frame sets are kept in a small, access-ordered LRU cache instead of a static unbounded map. Only the animations
 * that are actually in use stay resident; anything older becomes eligible for garbage collection. The animation that
 * is currently displayed is also referenced by {@link Cat}, so evicting an entry can never remove the frame set that
 * is being painted.
 */
public final class ResourcesLoader {
    private static final List<String> CAT_TYPES = List.of("calico_cat", "grey_tabby_cat", "orange_cat", "white_cat");
    private static final RandomGenerator RAN = RandomGenerator.getDefault();

    /**
     * Maximum number of pre-scaled frame sets (cat animations and bubbles) kept in memory. The current cat animation,
     * the current bubble plus the animations used by the standing/laying transitions fit comfortably.
     */
    private static final int MAX_CACHED_FRAME_SETS = 4;

    private final String selectedCatType;
    private final Map<String, List<BufferedImage>> frameCache =
            new LinkedHashMap<>(MAX_CACHED_FRAME_SETS + 1, 0.75f, true);

    public ResourcesLoader() {
        this.selectedCatType = CAT_TYPES.get(RAN.nextInt(CAT_TYPES.size()));
    }

    public String catType() {
        return selectedCatType;
    }

    public List<BufferedImage> loadFrames(Behave behave) {
        String cacheKey = selectedCatType + ':' + behave.name();
        return cached(cacheKey,
                () -> loadFramesInternal(behave.name().toLowerCase(Locale.ROOT), behave.frame(), Layout.WINDOW_SIZE));
    }

    public List<BufferedImage> loadBubbleFrames(BubbleState state) {
        if (state == BubbleState.NONE) {
            return Collections.emptyList();
        }
        String cacheKey = selectedCatType + ":bubble:" + state.name();
        return cached(cacheKey,
                () -> loadFramesInternal(state.name().toLowerCase(Locale.ROOT), state.frame(), Layout.BUBBLE_SIZE));
    }

    private List<BufferedImage> cached(String cacheKey, Supplier<List<BufferedImage>> loader) {
        // get() on the access-ordered map also refreshes the entry's position, making it the most recently used one.
        List<BufferedImage> frames = frameCache.get(cacheKey);
        if (frames != null) {
            return frames;
        }
        frames = loader.get();
        frameCache.put(cacheKey, frames);
        evictOldestEntries();
        return frames;
    }

    private void evictOldestEntries() {
        Iterator<String> iterator = frameCache.keySet().iterator();
        while (frameCache.size() > MAX_CACHED_FRAME_SETS && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    private List<BufferedImage> loadFramesInternal(String actionName, int frameCount, int targetSize) {
        List<BufferedImage> frames = new ArrayList<>(frameCount);
        String basePath = selectedCatType + "/" + actionName;
        for (int i = 1; i <= frameCount; i++) {
            String path = String.format(Locale.ROOT, "%s/%s_%d.png", basePath, actionName, i);
            frames.add(prepareImage(loadImage(path), targetSize));
        }
        return List.copyOf(frames);
    }

    /*
     * Convert everything to ARGB and pre-scale to the target size, so you don't have to rescale every frame when
     * drawing. Use nearest-neighbor interpolation to keep the original pixel style.
     */
    private BufferedImage prepareImage(BufferedImage image, int targetSize) {
        if (image.getType() == BufferedImage.TYPE_INT_ARGB
                && image.getWidth() == targetSize
                && image.getHeight() == targetSize) {
            return image;
        }
        BufferedImage prepared = new BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = prepared.createGraphics();
        try {
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g2d.drawImage(image, 0, 0, targetSize, targetSize, null);
        } finally {
            g2d.dispose();
        }
        // The decoded source image is no longer needed once it has been copied into the pre-scaled ARGB image.
        image.flush();
        return prepared;
    }

    private BufferedImage loadImage(String path) {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            return ImageIO.read(Objects.requireNonNull(stream, "Missing resource: " + path));
        } catch (IOException e) {
            throw new RuntimeException("Failed to load: " + path, e);
        }
    }
}
