package dev.cdh.resources;

import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import javax.imageio.ImageIO;

/**
 * Loads the Catppuccino icon for Swing windows. The jpackage {@code --icon} option only covers the launcher executable;
 * windows created by the application must set their own icon.
 */
public final class ApplicationIcon {
    private static final String RESOURCE = "Catppuccino.png";

    private ApplicationIcon() {
    }

    /** Applies the application icon to a Swing window, leaving its current icon untouched if the resource is missing. */
    public static void applyTo(Window window) {
        Objects.requireNonNull(window, "window");
        BufferedImage icon = load();
        if (icon != null) {
            window.setIconImage(icon);
        }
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
