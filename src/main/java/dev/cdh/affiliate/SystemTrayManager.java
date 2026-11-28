package dev.cdh.affiliate;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

public final class SystemTrayManager {
    private static final String PROJECT_NAME = "Catppuccino";

    private SystemTrayManager() {
    }

    public static void initialize() {
        if (!SystemTray.isSupported()) return;
        try {
            SystemTray.getSystemTray().add(createTrayIcon());
        } catch (Exception e) {
            System.err.println("Failed to initialize system tray: " + e.getMessage());
        }
    }

    private static TrayIcon createTrayIcon() throws IOException {
        Dimension iconSize = SystemTray.getSystemTray().getTrayIconSize();
        Image image = loadScaledIcon(iconSize.width, iconSize.height);
        PopupMenu menu = createPopupMenu();
        return new TrayIcon(image, PROJECT_NAME, menu);
    }

    /**
     * Decodes the tray icon and scales it directly to the tray size. The decoded source is closed and flushed
     * afterwards, so only the small scaled icon stays in memory.
     */
    private static Image loadScaledIcon(int width, int height) throws IOException {
        String resource = PROJECT_NAME + ".png";
        try (InputStream stream = SystemTrayManager.class.getClassLoader().getResourceAsStream(resource)) {
            BufferedImage source = ImageIO.read(Objects.requireNonNull(stream, "Missing resource: " + resource));
            int targetWidth = Math.max(1, width);
            int targetHeight = Math.max(1, height);
            BufferedImage scaled = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2d = scaled.createGraphics();
            try {
                g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2d.drawImage(source, 0, 0, targetWidth, targetHeight, null);
            } finally {
                g2d.dispose();
                source.flush();
            }
            return scaled;
        }
    }

    private static PopupMenu createPopupMenu() {
        PopupMenu menu = new PopupMenu();
        MenuItem exit = new MenuItem("Exit");
        exit.addActionListener(_ -> System.exit(0));
        menu.add(exit);
        return menu;
    }
}
