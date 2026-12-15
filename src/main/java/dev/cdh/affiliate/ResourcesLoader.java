package dev.cdh.affiliate;

import dev.cdh.constants.Behave;
import dev.cdh.constants.BubbleState;
import dev.cdh.constants.Layout;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.function.Supplier;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * Loads and pre-scales the cat and bubble sprites from sprite sheets.
 *
 * <p>Each cat owns one sheet containing all of its animation frames. The available cats are discovered from the PNG
 * files in the cat sheet directory, so adding or removing a skin does not require changing this class. Frames shared by
 * every cat ({@code zzz}, {@code heart}) live in a separate common sheet. The sheet grid is described by
 * {@code sprites.properties}; row indices come from that manifest and frame counts come from {@link Behave} and
 * {@link BubbleState}.
 *
 * <p>Frame sets are kept in a small, access-ordered LRU cache instead of a static unbounded map. Only the animations
 * that are actually in use stay resident; anything older becomes eligible for garbage collection. The animation that
 * is currently displayed is also referenced by {@link Cat}, so evicting an entry can never remove the frame set that
 * is being painted. Decoded sheets stay referenced by this loader and are shared by all frame sets cut from them.
 */
public final class ResourcesLoader {
    private static final RandomGenerator RAN = RandomGenerator.getDefault();
    private static final String MANIFEST = "sprites.properties";
    private static final String PNG_SUFFIX = ".png";

    /**
     * Maximum number of pre-scaled frame sets (cat animations and bubbles) kept in memory. The current cat animation,
     * the current bubble plus the animations used by the standing/laying transitions fit comfortably.
     */
    private static final int MAX_CACHED_FRAME_SETS = 4;

    private final String selectedCatType;
    private final Properties layout;
    private final Map<String, List<BufferedImage>> frameCache =
            new LinkedHashMap<>(MAX_CACHED_FRAME_SETS + 1, 0.75f, true);
    private SpriteSheet catSheet;
    private SpriteSheet commonSheet;

    public ResourcesLoader() {
        this(loadManifest(), null);
    }

    /**
     * Selects a specific skin. Package-private so tests can exercise every sheet without relying on the random choice.
     */
    ResourcesLoader(String selectedCatType) {
        this(loadManifest(), selectedCatType);
    }

    private ResourcesLoader(Properties layout, String selectedCatType) {
        this.layout = layout;
        List<String> availableCatTypes = discoverCatTypes(layout);
        if (selectedCatType == null) {
            selectedCatType = availableCatTypes.get(RAN.nextInt(availableCatTypes.size()));
        } else if (!availableCatTypes.contains(selectedCatType)) {
            throw new IllegalArgumentException("Unknown cat type: " + selectedCatType);
        }
        this.selectedCatType = selectedCatType;
    }

    /**
     * Returns the cat types found in the cat sheet directory. Each PNG file name (without extension) is a cat type.
     */
    static List<String> availableCatTypes() {
        return discoverCatTypes(loadManifest());
    }

    public List<BufferedImage> loadFrames(Behave behave) {
        return cached("cat:" + behave.name(),
                () -> loadFramesFromSheet(catSheet(), "cat", behave.name(), behave.frame(), Layout.WINDOW_SIZE));
    }

    public List<BufferedImage> loadBubbleFrames(BubbleState state) {
        if (state == BubbleState.NONE) {
            return Collections.emptyList();
        }
        // Bubbles are shared by every cat: one cache entry and one common sheet serve all skins.
        return cached("common:" + state.name(),
                () -> loadFramesFromSheet(commonSheet(), "common", state.name(), state.frame(), Layout.BUBBLE_SIZE));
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

    private SpriteSheet catSheet() {
        if (catSheet == null) {
            catSheet = loadSheet(joinPath(stringValue("cat.dir"), selectedCatType + PNG_SUFFIX), "cat");
        }
        return catSheet;
    }

    private SpriteSheet commonSheet() {
        if (commonSheet == null) {
            commonSheet = loadSheet(stringValue("common.sheet"), "common");
        }
        return commonSheet;
    }

    private SpriteSheet loadSheet(String resourcePath, String section) {
        return SpriteSheet.load(resourcePath,
                intValue(section + ".frameSize"), intValue(section + ".columns"));
    }

    private List<BufferedImage> loadFramesFromSheet(
            SpriteSheet sheet, String section, String name, int frameCount, int targetSize) {
        int row = intValue(section + ".row." + name);
        List<BufferedImage> frames = new ArrayList<>(frameCount);
        for (int column = 0; column < frameCount; column++) {
            frames.add(prepareImage(sheet.frame(row, column), targetSize));
        }
        return List.copyOf(frames);
    }

    /*
     * Convert everything to ARGB and pre-scale to the target size, so you don't have to rescale every frame when
     * drawing. Use nearest-neighbor interpolation to keep the original pixel style. The sheet itself stays cached, so
     * only the scaled copy is retained by the frame set.
     */
    private BufferedImage prepareImage(BufferedImage source, int targetSize) {
        if (source.getType() == BufferedImage.TYPE_INT_ARGB
                && source.getWidth() == targetSize
                && source.getHeight() == targetSize) {
            return source;
        }
        BufferedImage prepared = new BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = prepared.createGraphics();
        try {
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g2d.drawImage(source, 0, 0, targetSize, targetSize, null);
        } finally {
            g2d.dispose();
        }
        return prepared;
    }

    private static List<String> discoverCatTypes(Properties layout) {
        String directory = stringValue(layout, "cat.dir").replace('\\', '/');
        while (directory.startsWith("/")) {
            directory = directory.substring(1);
        }
        while (directory.endsWith("/")) {
            directory = directory.substring(0, directory.length() - 1);
        }
        if (directory.isEmpty()) {
            throw new IllegalStateException("Invalid cat.dir in " + MANIFEST);
        }

        String prefix = directory + "/";
        TreeSet<String> catTypes = new TreeSet<>();
        try {
            Enumeration<URL> manifests = ResourcesLoader.class.getClassLoader().getResources(MANIFEST);
            while (manifests.hasMoreElements()) {
                URL manifestUrl = manifests.nextElement();
                switch (manifestUrl.getProtocol()) {
                    case "file" -> scanDirectory(
                            Paths.get(manifestUrl.toURI()).getParent().resolve(directory), catTypes);
                    case "jar" -> scanJar(manifestUrl, prefix, catTypes);
                    default -> throw new IllegalStateException(
                            "Unsupported resource protocol for " + MANIFEST + ": " + manifestUrl.getProtocol());
                }
            }
        } catch (IOException | URISyntaxException e) {
            throw new IllegalStateException("Failed to discover cat sprite sheets in " + directory, e);
        }
        if (catTypes.isEmpty()) {
            throw new IllegalStateException("No cat sprite sheets found in " + directory);
        }
        return List.copyOf(catTypes);
    }

    private static void scanDirectory(Path directory, TreeSet<String> catTypes) throws IOException {
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(PNG_SUFFIX))
                    .map(name -> name.substring(0, name.length() - PNG_SUFFIX.length()))
                    .forEach(catTypes::add);
        }
    }

    private static void scanJar(URL manifestUrl, String prefix, TreeSet<String> catTypes) throws IOException {
        JarURLConnection connection = (JarURLConnection) manifestUrl.openConnection();
        connection.setUseCaches(false);
        try (JarFile jarFile = connection.getJarFile()) {
            Enumeration<JarEntry> entries = jarFile.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (!name.startsWith(prefix) || !name.endsWith(PNG_SUFFIX)) {
                    continue;
                }
                String fileName = name.substring(prefix.length(),
                        name.length() - PNG_SUFFIX.length());
                if (fileName.indexOf('/') < 0) {
                    catTypes.add(fileName);
                }
            }
        }
    }

    private static String joinPath(String directory, String fileName) {
        return directory.endsWith("/") ? directory + fileName : directory + "/" + fileName;
    }

    private static Properties loadManifest() {
        try (InputStream stream = ResourcesLoader.class.getClassLoader().getResourceAsStream(MANIFEST)) {
            if (stream == null) {
                throw new IllegalStateException("Missing resource: " + MANIFEST);
            }
            Properties manifest = new Properties();
            manifest.load(stream);
            return manifest;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load: " + MANIFEST, e);
        }
    }

    private String stringValue(String key) {
        return stringValue(layout, key);
    }

    private static String stringValue(Properties manifest, String key) {
        String value = manifest.getProperty(key);
        if (value == null) {
            throw new IllegalStateException("Missing key in " + MANIFEST + ": " + key);
        }
        return value;
    }

    private int intValue(String key) {
        try {
            return Integer.parseInt(stringValue(key));
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Invalid integer in " + MANIFEST + ": " + key, e);
        }
    }

    /**
     * A decoded sheet of equally sized frames laid out in a grid. Frames are views into the sheet's raster, so cutting a
     * frame does not copy pixels; callers that need an independent image must copy it themselves.
     */
    private record SpriteSheet(BufferedImage image, int frameSize, int columns) {
        private SpriteSheet {
            if (frameSize <= 0 || columns <= 0) {
                throw new IllegalArgumentException("Frame size and column count must be positive");
            }
            if (image.getWidth() != frameSize * columns || image.getHeight() < frameSize || image.getHeight() % frameSize != 0) {
                throw new IllegalArgumentException("Sheet is not a grid of %dpx frames: %dx%d".formatted(frameSize, image.getWidth(), image.getHeight()));
            }
        }

        private static SpriteSheet load(String resourcePath, int frameSize, int columns) {
            try (InputStream stream = SpriteSheet.class.getClassLoader().getResourceAsStream(resourcePath)) {
                BufferedImage image = ImageIO.read(Objects.requireNonNull(stream, "Missing resource: " + resourcePath));
                if (image == null) {
                    throw new IOException("Unsupported image format");
                }
                return new SpriteSheet(image, frameSize, columns);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to load sprite sheet: " + resourcePath, e);
            }
        }

        private BufferedImage frame(int row, int column) {
            int rows = image.getHeight() / frameSize;
            if (row < 0 || row >= rows) {
                throw new IndexOutOfBoundsException("Row " + row + " is outside 0.." + (rows - 1));
            }
            if (column < 0 || column >= columns) {
                throw new IndexOutOfBoundsException("Column " + column + " is outside 0.." + (columns - 1));
            }
            return image.getSubimage(column * frameSize, row * frameSize, frameSize, frameSize);
        }
    }
}
