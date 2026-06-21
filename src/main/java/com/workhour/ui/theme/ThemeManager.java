package com.workhour.ui.theme;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.UIManager;

public final class ThemeManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(ThemeManager.class);

    private ThemeManager() {
    }

    public static void applyTheme(AppTheme theme) {
        try {
            if (theme == AppTheme.DARK) {
                UIManager.setLookAndFeel(new FlatDarkLaf());
            } else {
                UIManager.setLookAndFeel(new FlatLightLaf());
            }

            UIManager.put("Button.arc", 10);
            UIManager.put("Component.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("TabbedPane.tabSeparatorsFullHeight", true);

            LOGGER.info("Applied {} theme.", theme);
        } catch (Exception exception) {
            LOGGER.error("Unable to apply theme: {}", theme, exception);
            throw new IllegalStateException("Unable to apply application theme: " + theme, exception);
        }
    }
}
