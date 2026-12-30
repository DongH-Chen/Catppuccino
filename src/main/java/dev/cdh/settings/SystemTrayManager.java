package dev.cdh.settings;

import dev.cdh.resources.BowlSkins;
import dev.cdh.resources.CatSkins;
import java.awt.CheckboxMenuItem;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Menu;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.RenderingHints;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.imageio.ImageIO;

/**
 * Owns the tray icon and its menu. The menu mirrors {@link SettingsManager} so changes made in the settings dialog are
 * reflected in the tray, and changes made from the tray are saved and applied immediately.
 */
public final class SystemTrayManager {
    private static final String PROJECT_NAME = "Catppuccino";

    private final SettingsManager settingsManager;
    private final List<String> availableSkins;
    private final List<String> availableBowls;
    private final Runnable openSettings;
    private final Map<String, CheckboxMenuItem> skinItems = new LinkedHashMap<>();
    private final Map<String, CheckboxMenuItem> bowlSkinItems = new LinkedHashMap<>();
    private CheckboxMenuItem randomSkinItem;
    private CheckboxMenuItem randomBowlSkinItem;
    private CheckboxMenuItem alwaysOnTopItem;
    private CheckboxMenuItem doNotDisturbItem;
    private CheckboxMenuItem followPointerItem;
    private boolean syncing;

    public SystemTrayManager(SettingsManager settingsManager, List<String> availableSkins, Runnable openSettings) {
        this(settingsManager, availableSkins,
                Objects.requireNonNull(settingsManager, "settingsManager").availableBowls(), openSettings);
    }

    public SystemTrayManager(
            SettingsManager settingsManager,
            List<String> availableSkins,
            List<String> availableBowls,
            Runnable openSettings) {
        this.settingsManager = Objects.requireNonNull(settingsManager, "settingsManager");
        this.availableSkins = List.copyOf(Objects.requireNonNull(availableSkins, "availableSkins"));
        this.availableBowls = List.copyOf(Objects.requireNonNull(availableBowls, "availableBowls"));
        this.openSettings = Objects.requireNonNull(openSettings, "openSettings");
    }

    /** Adds the tray icon when the platform supports it. Double-clicking the icon opens the Settings window. */
    public void install() {
        if (!SystemTray.isSupported()) {
            return;
        }
        try {
            Dimension iconSize = SystemTray.getSystemTray().getTrayIconSize();
            PopupMenu menu = createPopupMenu();
            TrayIcon trayIcon = new TrayIcon(loadScaledIcon(iconSize.width, iconSize.height), PROJECT_NAME, menu);
            trayIcon.addActionListener(_ -> openSettings.run());
            syncControls(settingsManager.settings());
            SystemTray.getSystemTray().add(trayIcon);
            settingsManager.subscribe(this::syncControls);
        } catch (Exception e) {
            System.err.println("Failed to initialize system tray: " + e.getMessage());
        }
    }

    PopupMenu createPopupMenu() {
        PopupMenu menu = new PopupMenu();

        Menu skinMenu = new Menu("Cat skin");
        randomSkinItem = new CheckboxMenuItem("Random");
        randomSkinItem.addItemListener(_ -> {
            if (!syncing) {
                settingsManager.setSkin(AppSettings.RANDOM_SKIN);
                // AWT check-box items are not radio buttons: clicking the selected item would otherwise leave every
                // skin unchecked because no setting changed. Re-apply the mutually exclusive checked state.
                syncControls(settingsManager.settings());
            }
        });
        skinMenu.add(randomSkinItem);
        for (String skin : availableSkins) {
            CheckboxMenuItem skinItem = new CheckboxMenuItem(CatSkins.displayName(skin));
            skinItem.addItemListener(_ -> {
                if (!syncing) {
                    settingsManager.setSkin(skin);
                    syncControls(settingsManager.settings());
                }
            });
            skinItems.put(skin, skinItem);
            skinMenu.add(skinItem);
        }
        menu.add(skinMenu);

        Menu bowlSkinMenu = new Menu("Bowl skin");
        randomBowlSkinItem = new CheckboxMenuItem("Random");
        randomBowlSkinItem.addItemListener(_ -> {
            if (!syncing) {
                settingsManager.setBowlSkin(AppSettings.RANDOM_BOWL_SKIN);
                syncControls(settingsManager.settings());
            }
        });
        bowlSkinMenu.add(randomBowlSkinItem);
        for (String bowlSkin : availableBowls) {
            CheckboxMenuItem bowlSkinItem = new CheckboxMenuItem(BowlSkins.displayName(bowlSkin));
            bowlSkinItem.addItemListener(_ -> {
                if (!syncing) {
                    settingsManager.setBowlSkin(bowlSkin);
                    syncControls(settingsManager.settings());
                }
            });
            bowlSkinItems.put(bowlSkin, bowlSkinItem);
            bowlSkinMenu.add(bowlSkinItem);
        }
        menu.add(bowlSkinMenu);

        alwaysOnTopItem = new CheckboxMenuItem("Always on top");
        alwaysOnTopItem.addItemListener(_ -> {
            if (!syncing) {
                settingsManager.setAlwaysOnTop(alwaysOnTopItem.getState());
            }
        });
        menu.add(alwaysOnTopItem);

        doNotDisturbItem = new CheckboxMenuItem("Do not disturb");
        doNotDisturbItem.addItemListener(_ -> {
            if (!syncing) {
                settingsManager.setDoNotDisturb(doNotDisturbItem.getState());
            }
        });
        menu.add(doNotDisturbItem);

        followPointerItem = new CheckboxMenuItem("Follow pointer");
        followPointerItem.addItemListener(_ -> {
            if (!syncing) {
                settingsManager.setFollowPointer(followPointerItem.getState());
            }
        });
        menu.add(followPointerItem);
        menu.addSeparator();

        MenuItem exit = new MenuItem("Exit");
        exit.addActionListener(_ -> System.exit(0));
        menu.add(exit);
        return menu;
    }

    void syncControls(AppSettings current) {
        if (randomSkinItem == null) {
            return;
        }
        syncing = true;
        try {
            randomSkinItem.setState(current.skin().equals(AppSettings.RANDOM_SKIN));
            for (Map.Entry<String, CheckboxMenuItem> entry : skinItems.entrySet()) {
                entry.getValue().setState(entry.getKey().equals(current.skin()));
            }
            randomBowlSkinItem.setState(current.bowlSkin().equals(AppSettings.RANDOM_BOWL_SKIN));
            for (Map.Entry<String, CheckboxMenuItem> entry : bowlSkinItems.entrySet()) {
                entry.getValue().setState(entry.getKey().equals(current.bowlSkin()));
            }
            alwaysOnTopItem.setState(current.alwaysOnTop());
            doNotDisturbItem.setState(current.doNotDisturb());
            followPointerItem.setState(current.followPointer());
        } finally {
            syncing = false;
        }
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
}
