package dev.cdh.settings;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsWindowTest {
    private static final List<String> SKINS = List.of("calico_cat", "orange_cat", "white_cat");
    private static final List<String> BOWLS = List.of("lavender", "mint", "pumpkin", "sakura");

    @TempDir
    Path tempDirectory;

    @Test
    void controlsApplyAndMirrorSavedSettings() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing dialog test needs a display");
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager manager = new SettingsManager(store, SKINS, BOWLS, AppSettings.DEFAULTS);
        SettingsWindow settingsWindow = new SettingsWindow(manager, SKINS, BOWLS);
        AtomicReference<JDialog> dialogRef = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            settingsWindow.open();
            dialogRef.set(Arrays.stream(Window.getWindows())
                    .filter(window -> window instanceof JDialog dialog
                            && dialog.isVisible()
                            && dialog.getTitle().equals("Catppuccino Settings"))
                    .map(JDialog.class::cast)
                    .findFirst()
                    .orElseThrow());
        });
        JDialog dialog = dialogRef.get();
        try {
            Container content = dialog.getContentPane();
            JCheckBox alwaysOnTop = requireCheckBox(content, "Always on top");
            JCheckBox doNotDisturb = requireCheckBox(content, "Do not disturb");
            JCheckBox followPointer = requireCheckBox(content, "Follow pointer");
            JComboBox<?> skinCombo = requireComboBox(content, "Cat skin");
            JComboBox<?> bowlCombo = requireComboBox(content, "Bowl skin");
            assertTrue(alwaysOnTop.isSelected());
            assertFalse(doNotDisturb.isSelected());
            assertFalse(followPointer.isSelected());
            assertEquals(0, skinCombo.getSelectedIndex(), "Random should be selected by default");
            assertEquals(0, bowlCombo.getSelectedIndex(), "Random should be selected by default");

            SwingUtilities.invokeAndWait(alwaysOnTop::doClick);
            assertFalse(manager.settings().alwaysOnTop());
            assertEquals(manager.settings(), store.load(SKINS, BOWLS));

            SwingUtilities.invokeAndWait(doNotDisturb::doClick);
            assertTrue(manager.settings().doNotDisturb());
            assertEquals(manager.settings(), store.load(SKINS, BOWLS));

            SwingUtilities.invokeAndWait(followPointer::doClick);
            assertTrue(manager.settings().followPointer());
            assertTrue(followPointer.isSelected());
            assertEquals(manager.settings(), store.load(SKINS, BOWLS));

            SwingUtilities.invokeAndWait(() -> skinCombo.setSelectedIndex(2));
            assertEquals(SKINS.get(1), manager.settings().skin());
            assertEquals(manager.settings(), store.load(SKINS, BOWLS));

            SwingUtilities.invokeAndWait(() -> bowlCombo.setSelectedIndex(2));
            assertEquals(BOWLS.get(1), manager.settings().bowlSkin());
            assertEquals(SKINS.get(1), manager.settings().skin(), "bowl selection must not change the cat");
            assertEquals(manager.settings(), store.load(SKINS, BOWLS));

            SwingUtilities.invokeAndWait(() -> {
                manager.setAlwaysOnTop(true);
                manager.setDoNotDisturb(false);
                manager.setFollowPointer(false);
                manager.setSkin(SKINS.getFirst());
                manager.setBowlSkin(BOWLS.getLast());
            });
            assertTrue(alwaysOnTop.isSelected());
            assertFalse(doNotDisturb.isSelected());
            assertFalse(followPointer.isSelected());
            assertEquals(1, skinCombo.getSelectedIndex());
            assertEquals(1 + BOWLS.size() - 1, bowlCombo.getSelectedIndex());
        } finally {
            SwingUtilities.invokeAndWait(dialog::dispose);
        }
    }

    private static JCheckBox requireCheckBox(Container root, String text) {
        JCheckBox found = findCheckBox(root, text);
        if (found == null) {
            throw new IllegalStateException("Check box not found: " + text + " in " + describe(root, ""));
        }
        return found;
    }

    private static JCheckBox findCheckBox(Container root, String text) {
        for (Component component : root.getComponents()) {
            if (component instanceof JCheckBox checkBox && text.equals(checkBox.getText())) {
                return checkBox;
            }
            if (component instanceof Container container) {
                JCheckBox found = findCheckBox(container, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static JComboBox<?> requireComboBox(Container root, String accessibleName) {
        JComboBox<?> found = findComboBox(root, accessibleName);
        if (found == null) {
            throw new IllegalStateException(accessibleName + " combo box not found in " + describe(root, ""));
        }
        return found;
    }

    private static JComboBox<?> findComboBox(Container root, String accessibleName) {
        for (Component component : root.getComponents()) {
            if (component instanceof JComboBox<?> comboBox
                    && accessibleName.equals(comboBox.getAccessibleContext().getAccessibleName())) {
                return comboBox;
            }
            if (component instanceof Container container) {
                JComboBox<?> found = findComboBox(container, accessibleName);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String describe(Component component, String indent) {
        StringBuilder description = new StringBuilder(indent).append(component.getClass().getSimpleName());
        if (component instanceof JCheckBox checkBox) {
            description.append(" [").append(checkBox.getText()).append(']');
        }
        description.append('\n');
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                description.append(describe(child, indent + "  "));
            }
        }
        return description.toString();
    }
}
