package dev.cdh.cat;

import dev.cdh.constants.Behave;
import dev.cdh.resources.ResourcesLoader;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class CatSkinSwitchTest {

    @Test
    void refreshSkinReplacesTheCurrentAnimationWithFramesFromTheNewSkin() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing cat test needs a display");
        List<String> cats = ResourcesLoader.availableCatTypes();
        String firstSkin = cats.getFirst();
        String secondSkin = cats.get(1);
        ResourcesLoader loader = new ResourcesLoader(firstSkin);
        Cat cat = new Cat(loader);
        try {
            cat.changeAction(Behave.UP);
            BufferedImage oldFrame = cat.currentFrames().getFirst();

            loader.selectCatType(secondSkin);
            cat.refreshSkin();

            BufferedImage newFrame = cat.currentFrames().getFirst();
            BufferedImage expected = new ResourcesLoader(secondSkin).loadFrames(Behave.UP).getFirst();
            assertNotSame(oldFrame, newFrame);
            assertArrayEquals(pixels(expected), pixels(newFrame));
        } finally {
            cat.window().dispose();
        }
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }
}
