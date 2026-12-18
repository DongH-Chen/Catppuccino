package dev.cdh.settings;

import dev.cdh.resources.CatSkins;
import java.awt.CheckboxMenuItem;
import java.awt.GraphicsEnvironment;
import java.awt.Menu;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemTrayManagerTest {
    private static final List<String> SKINS = List.of("calico_cat", "orange_cat");

    @TempDir
    Path tempDirectory;

    @Test
    void trayMenuHasNoSettingsItemAndStillTogglesPreferences() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "AWT menu test needs a display");
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager settings = new SettingsManager(store, SKINS, AppSettings.DEFAULTS);
        SystemTrayManager tray = new SystemTrayManager(settings, SKINS, () -> { });
        PopupMenu menu = tray.createPopupMenu();
        settings.subscribe(tray::syncControls);
        tray.syncControls(settings.settings());

        CheckboxMenuItem alwaysOnTop = (CheckboxMenuItem) require(menu, "Always on top");
        CheckboxMenuItem doNotDisturb = (CheckboxMenuItem) require(menu, "Do not disturb");
        CheckboxMenuItem followPointer = (CheckboxMenuItem) require(menu, "Follow pointer");
        Menu skinMenu = (Menu) require(menu, "Cat skin");
        CheckboxMenuItem randomSkin = (CheckboxMenuItem) require(skinMenu, "Random");
        CheckboxMenuItem calico = (CheckboxMenuItem) require(skinMenu, CatSkins.displayName("calico_cat"));
        CheckboxMenuItem orange = (CheckboxMenuItem) require(skinMenu, CatSkins.displayName("orange_cat"));
        assertTrue(alwaysOnTop.getState());
        assertFalse(doNotDisturb.getState());
        assertFalse(followPointer.getState());
        assertTrue(randomSkin.getState());

        alwaysOnTop.setState(false);
        fireItemChanged(alwaysOnTop);
        assertFalse(settings.settings().alwaysOnTop());
        assertEquals(settings.settings(), store.load(SKINS));

        doNotDisturb.setState(true);
        fireItemChanged(doNotDisturb);
        assertTrue(settings.settings().doNotDisturb());
        assertEquals(settings.settings(), store.load(SKINS));

        followPointer.setState(true);
        fireItemChanged(followPointer);
        assertTrue(settings.settings().followPointer());
        assertTrue(followPointer.getState());
        assertEquals(settings.settings(), store.load(SKINS));

        followPointer.setState(false);
        fireItemChanged(followPointer);
        assertFalse(settings.settings().followPointer());
        assertEquals(settings.settings(), store.load(SKINS));

        orange.setState(true);
        fireItemChanged(orange);
        assertEquals("orange_cat", settings.settings().skin());
        assertTrue(orange.getState());
        assertFalse(randomSkin.getState());
        assertFalse(calico.getState());

        // Clicking the selected check-box item unchecks it in AWT. The tray must restore the exclusive selection.
        orange.setState(false);
        fireItemChanged(orange);
        assertEquals("orange_cat", settings.settings().skin());
        assertTrue(orange.getState(), "the selected skin must remain checked");

        calico.setState(true);
        fireItemChanged(calico);
        assertEquals("calico_cat", settings.settings().skin());
        assertTrue(calico.getState());
        assertFalse(orange.getState());
        assertTrue(require(menu, "Exit").isEnabled());
    }

    private static MenuItem find(PopupMenu menu, String label) {
        for (int i = 0; i < menu.getItemCount(); i++) {
            if (label.equals(menu.getItem(i).getLabel())) {
                return menu.getItem(i);
            }
        }
        return null;
    }

    private static MenuItem require(PopupMenu menu, String label) {
        MenuItem item = find(menu, label);
        if (item == null) {
            throw new IllegalStateException("Menu item not found: " + label);
        }
        return item;
    }

    private static MenuItem find(Menu menu, String label) {
        for (int i = 0; i < menu.getItemCount(); i++) {
            if (label.equals(menu.getItem(i).getLabel())) {
                return menu.getItem(i);
            }
        }
        return null;
    }

    private static MenuItem require(Menu menu, String label) {
        MenuItem item = find(menu, label);
        if (item == null) {
            throw new IllegalStateException("Menu item not found: " + label);
        }
        return item;
    }

    private static void fireItemChanged(CheckboxMenuItem item) {
        ItemEvent event = new ItemEvent(
                item, ItemEvent.ITEM_STATE_CHANGED, item, item.getState() ? ItemEvent.SELECTED : ItemEvent.DESELECTED);
        for (ItemListener listener : item.getItemListeners()) {
            listener.itemStateChanged(event);
        }
    }
}
