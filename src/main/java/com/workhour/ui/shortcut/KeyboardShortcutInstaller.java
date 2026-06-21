package com.workhour.ui.shortcut;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import java.awt.event.ActionEvent;
import java.util.Objects;

public final class KeyboardShortcutInstaller {
    private final JRootPane rootPane;

    public KeyboardShortcutInstaller(JRootPane rootPane) {
        this.rootPane = Objects.requireNonNull(rootPane, "rootPane cannot be null");
    }

    public void bind(String actionId, KeyStroke keyStroke, Runnable action) {
        Objects.requireNonNull(actionId, "actionId cannot be null");
        Objects.requireNonNull(keyStroke, "keyStroke cannot be null");
        Objects.requireNonNull(action, "action cannot be null");

        InputMap inputMap = rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = rootPane.getActionMap();
        inputMap.put(keyStroke, actionId);
        actionMap.put(actionId, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                action.run();
            }
        });
    }
}
