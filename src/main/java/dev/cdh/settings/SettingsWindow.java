package dev.cdh.settings;

import dev.cdh.resources.BowlSkins;
import dev.cdh.resources.CatSkins;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Objects;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;

/**
 * Lazily created settings dialog. It stays in sync with the tray menu and writes every change through
 * {@link SettingsManager}.
 */
public final class SettingsWindow {
    private final SettingsManager settingsManager;
    private final List<String> availableSkins;
    private final List<String> availableBowls;
    private JDialog dialog;
    private JComboBox<Choice> skinCombo;
    private JComboBox<Choice> bowlCombo;
    private JCheckBox alwaysOnTopCheck;
    private JCheckBox doNotDisturbCheck;
    private JCheckBox followPointerCheck;
    private boolean syncing;

    public SettingsWindow(SettingsManager settingsManager, List<String> availableSkins) {
        this(settingsManager, availableSkins,
                Objects.requireNonNull(settingsManager, "settingsManager").availableBowls());
    }

    public SettingsWindow(
            SettingsManager settingsManager, List<String> availableSkins, List<String> availableBowls) {
        this.settingsManager = Objects.requireNonNull(settingsManager, "settingsManager");
        this.availableSkins = List.copyOf(Objects.requireNonNull(availableSkins, "availableSkins"));
        this.availableBowls = List.copyOf(Objects.requireNonNull(availableBowls, "availableBowls"));
    }

    /** Opens the dialog, creating it on first use, and brings it to the front. Must be called on the Swing event thread. */
    public void open() {
        if (dialog == null) {
            createDialog();
        }
        syncControls(settingsManager.settings());
        if (!dialog.isVisible()) {
            dialog.setLocationRelativeTo(null);
        }
        dialog.setVisible(true);
        dialog.toFront();
    }

    private void createDialog() {
        dialog = new JDialog((Frame) null, "Catppuccino Settings", false);
        dialog.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);

        skinCombo = new JComboBox<>();
        skinCombo.addItem(new Choice(AppSettings.RANDOM_SKIN, "Random"));
        for (String skin : availableSkins) {
            skinCombo.addItem(new Choice(skin, CatSkins.displayName(skin)));
        }
        skinCombo.getAccessibleContext().setAccessibleName("Cat skin");
        bowlCombo = new JComboBox<>();
        bowlCombo.addItem(new Choice(AppSettings.RANDOM_BOWL_SKIN, "Random"));
        for (String bowlSkin : availableBowls) {
            bowlCombo.addItem(new Choice(bowlSkin, BowlSkins.displayName(bowlSkin)));
        }
        bowlCombo.getAccessibleContext().setAccessibleName("Bowl skin");
        alwaysOnTopCheck = new JCheckBox("Always on top");
        doNotDisturbCheck = new JCheckBox("Do not disturb");
        followPointerCheck = new JCheckBox("Follow pointer");

        JPanel content = new JPanel(new GridBagLayout());
        content.setBorder(new EmptyBorder(16, 18, 14, 18));

        JLabel heading = new JLabel("Catppuccino Settings");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() + 2f));
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.gridwidth = 2;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.weightx = 1;
        constraints.insets = new Insets(0, 0, 12, 0);
        content.add(heading, constraints);

        constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 1;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.insets = new Insets(0, 0, 10, 8);
        content.add(new JLabel("Cat skin:"), constraints);
        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        content.add(skinCombo, constraints);

        constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 2;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.insets = new Insets(0, 0, 10, 8);
        content.add(new JLabel("Bowl skin:"), constraints);
        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        content.add(bowlCombo, constraints);

        constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 3;
        constraints.gridwidth = 2;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.insets = new Insets(0, 0, 4, 0);
        content.add(alwaysOnTopCheck, constraints);
        constraints.gridy = 4;
        content.add(doNotDisturbCheck, constraints);
        constraints.gridy = 5;
        content.add(followPointerCheck, constraints);

        JLabel hint = new JLabel(
                "<html>Do not disturb keeps the kitten asleep and pauses feeding and interactions.<br>"
                        + "Follow pointer makes it walk after the mouse and settle when the pointer stops.</html>");
        hint.setFont(hint.getFont().deriveFont(Font.PLAIN, hint.getFont().getSize2D() - 1f));
        hint.setForeground(hint.getForeground().darker());
        constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 6;
        constraints.gridwidth = 2;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.insets = new Insets(2, 23, 12, 0);
        content.add(hint, constraints);

        JButton closeButton = new JButton("Close");
        closeButton.addActionListener(_ -> dialog.setVisible(false));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.add(closeButton);
        constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 7;
        constraints.gridwidth = 2;
        constraints.anchor = GridBagConstraints.EAST;
        content.add(buttons, constraints);

        dialog.setContentPane(content);
        dialog.setResizable(false);
        dialog.pack();
        dialog.setLocationRelativeTo(null);
        dialog.getRootPane().setDefaultButton(closeButton);
        dialog.getRootPane().registerKeyboardAction(
                _ -> dialog.setVisible(false),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        skinCombo.addActionListener(_ -> {
            if (!syncing && skinCombo.getSelectedItem() instanceof Choice choice) {
                settingsManager.setSkin(choice.id());
            }
        });
        bowlCombo.addActionListener(_ -> {
            if (!syncing && bowlCombo.getSelectedItem() instanceof Choice choice) {
                settingsManager.setBowlSkin(choice.id());
            }
        });
        alwaysOnTopCheck.addActionListener(_ -> {
            if (!syncing) {
                settingsManager.setAlwaysOnTop(alwaysOnTopCheck.isSelected());
            }
        });
        doNotDisturbCheck.addActionListener(_ -> {
            if (!syncing) {
                settingsManager.setDoNotDisturb(doNotDisturbCheck.isSelected());
            }
        });
        followPointerCheck.addActionListener(_ -> {
            if (!syncing) {
                settingsManager.setFollowPointer(followPointerCheck.isSelected());
            }
        });
        settingsManager.subscribe(this::syncControls);
        syncControls(settingsManager.settings());
    }

    private void syncControls(AppSettings current) {
        if (dialog == null) {
            return;
        }
        syncing = true;
        try {
            for (int i = 0; i < skinCombo.getItemCount(); i++) {
                if (skinCombo.getItemAt(i).id().equals(current.skin())) {
                    skinCombo.setSelectedIndex(i);
                    break;
                }
            }
            for (int i = 0; i < bowlCombo.getItemCount(); i++) {
                if (bowlCombo.getItemAt(i).id().equals(current.bowlSkin())) {
                    bowlCombo.setSelectedIndex(i);
                    break;
                }
            }
            alwaysOnTopCheck.setSelected(current.alwaysOnTop());
            doNotDisturbCheck.setSelected(current.doNotDisturb());
            followPointerCheck.setSelected(current.followPointer());
            dialog.setAlwaysOnTop(current.alwaysOnTop());
        } finally {
            syncing = false;
        }
    }

    private record Choice(String id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
