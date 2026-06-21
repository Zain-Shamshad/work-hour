package com.workhour;

import com.workhour.ui.MainFrame;
import com.workhour.ui.theme.AppTheme;
import com.workhour.ui.theme.ThemeManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.SwingUtilities;

public final class WorkHourApplication {

    private static final Logger LOGGER = LoggerFactory.getLogger(WorkHourApplication.class);

    private WorkHourApplication() {
    }

    public static void main(String[] args) {
        configureDesktopSystemProperties();

        SwingUtilities.invokeLater(() -> {
            try {
                ThemeManager.applyTheme(AppTheme.DARK);

                MainFrame frame = new MainFrame();
                frame.setVisible(true);

                LOGGER.info("WorkHour application started.");
            } catch (Exception exception) {
                LOGGER.error("Failed to start WorkHour application.", exception);
                throw new IllegalStateException("Unable to start WorkHour application.", exception);
            }
        });
    }

    private static void configureDesktopSystemProperties() {
        System.setProperty("sun.java2d.uiScale.enabled", "true");
        System.setProperty("flatlaf.useWindowDecorations", "true");
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("apple.awt.application.name", "WorkHour");
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "info");
    }
}
