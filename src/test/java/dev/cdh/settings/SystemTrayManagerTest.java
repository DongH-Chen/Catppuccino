package dev.cdh.settings;

import dev.cdh.resources.BowlSkins;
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
    private static final List<String> BOWLS = List.of("lavender", "mint", "pumpkin", "sakura");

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

    @Test
    void trayBowlSkinMenuSelectsPersistsAndKeepsExclusiveSelection() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "AWT menu test needs a display");
        SettingsStore store = new SettingsStore(tempDirectory.resolve("settings.properties"));
        SettingsManager settings = new SettingsManager(store, SKINS, BOWLS, AppSettings.DEFAULTS);
        SystemTrayManager tray = new SystemTrayManager(settings, SKINS, BOWLS, () -> { });
        PopupMenu menu = tray.createPopupMenu();
        settings.subscribe(tray::syncControls);
        tray.syncControls(settings.settings());

        Menu bowlMenu = (Menu) require(menu, "Bowl skin");
        CheckboxMenuItem randomBowl = (CheckboxMenuItem) require(bowlMenu, "Random");
        CheckboxMenuItem lavender = (CheckboxMenuItem) require(bowlMenu, BowlSkins.displayName("lavender"));
        CheckboxMenuItem mint = (CheckboxMenuItem) require(bowlMenu, BowlSkins.displayName("mint"));
        CheckboxMenuItem pumpkin = (CheckboxMenuItem) require(bowlMenu, BowlSkins.displayName("pumpkin"));
        CheckboxMenuItem sakura = (CheckboxMenuItem) require(bowlMenu, BowlSkins.displayName("sakura"));
        assertTrue(randomBowl.getState(), "Random should be selected by default");
        assertFalse(lavender.getState());

        lavender.setState(true);
        fireItemChanged(lavender);
        assertEquals("lavender", settings.settings().bowlSkin());
        assertEquals(AppSettings.DEFAULTS.skin(), settings.settings().skin(), "bowl selection must not change the cat");
        assertTrue(lavender.getState());
        assertFalse(randomBowl.getState());
        assertEquals(settings.settings(), store.load(SKINS, BOWLS));

        // Clicking the selected check-box item unchecks it in AWT. The tray must restore the exclusive selection.
        lavender.setState(false);
        fireItemChanged(lavender);
        assertEquals("lavender", settings.settings().bowlSkin());
        assertTrue(lavender.getState(), "the selected bowl skin must remain checked");

        mint.setState(true);
        fireItemChanged(mint);
        assertEquals("mint", settings.settings().bowlSkin());
        assertTrue(mint.getState());
        assertFalse(lavender.getState());
        assertFalse(randomBowl.getState());
        assertEquals(settings.settings(), store.load(SKINS, BOWLS));

        settings.setBowlSkin("sakura");
        assertTrue(sakura.getState(), "changes made elsewhere must sync into the tray menu");
        assertFalse(pumpkin.getState());
        assertFalse(randomBowl.getState());

        randomBowl.setState(true);
        fireItemChanged(randomBowl);
        assertEquals(AppSettings.RANDOM_BOWL_SKIN, settings.settings().bowlSkin());
        assertTrue(randomBowl.getState());
        assertFalse(sakura.getState());
        assertEquals(settings.settings(), store.load(SKINS, BOWLS));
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
