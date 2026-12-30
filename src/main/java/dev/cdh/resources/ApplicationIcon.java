package dev.cdh.resources;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

/**
 * Loads the Catppuccino icon for Swing windows. The jpackage {@code --icon} option only covers the launcher executable;
 * windows created by the application must set their own icon.
 */
public final class ApplicationIcon {
    private static final String RESOURCE = "Catppuccino.png";

    private ApplicationIcon() {
    }

    static BufferedImage load() {
        try (InputStream stream = ApplicationIcon.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                return null;
            }
            return ImageIO.read(stream);
        } catch (IOException e) {
            System.err.println("Failed to load the application icon: " + e.getMessage());
            return null;
        }
    }
}
