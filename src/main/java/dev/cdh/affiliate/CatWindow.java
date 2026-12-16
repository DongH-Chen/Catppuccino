package dev.cdh.affiliate;

import dev.cdh.constants.Layout;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public final class CatWindow extends JWindow {
    private final Cat cat;

    public CatWindow(Cat cat) {
        this.cat = cat;
        setupWindow();
        setupMouseListeners();
        add(new Stage(cat));
    }

    private void setupWindow() {
        setType(Type.UTILITY);
        setSize(Layout.WINDOW_SIZE, Layout.WINDOW_SIZE);
        setPreferredSize(new Dimension(Layout.WINDOW_SIZE, Layout.WINDOW_SIZE));
        setLocationRelativeTo(null);
        setAlwaysOnTop(true);
        setBackground(new Color(0, 0, 0, 0));
    }

    private void setupMouseListeners() {
        MouseAdapter adapter = new MouseAdapter() {
            private final Point dragOffset = new Point(0, 0);

            @Override
            public void mousePressed(final MouseEvent e) {
                dragOffset.setLocation(e.getX(), e.getY());
                cat.fire(CatEventType.DRAG_START);
            }

            @Override
            public void mouseDragged(final MouseEvent e) {
                setLocation(e.getLocationOnScreen().x - dragOffset.x, e.getLocationOnScreen().y - dragOffset.y);
                cat.fire(CatEventType.DRAG);
            }

            @Override
            public void mouseReleased(final MouseEvent e) {
                cat.fire(CatEventType.DRAG_END);
            }

            @Override
            public void mouseClicked(final MouseEvent e) {
                cat.fire(CatEventType.CLICK);
            }
        };
        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }
}
