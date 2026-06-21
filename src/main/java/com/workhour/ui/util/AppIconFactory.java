package com.workhour.ui.util;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public final class AppIconFactory {
    private static final String ICON_RESOURCE = "/icons/workhour.png";

    private AppIconFactory() {
    }

    public static List<Image> windowIcons() {
        Image base = loadResourceIcon();
        List<Image> icons = new ArrayList<>();
        for (int size : new int[]{16, 24, 32, 48, 64, 128, 256}) {
            icons.add(base.getScaledInstance(size, size, Image.SCALE_SMOOTH));
        }
        return icons;
    }

    private static Image loadResourceIcon() {
        try (InputStream inputStream = AppIconFactory.class.getResourceAsStream(ICON_RESOURCE)) {
            if (inputStream != null) {
                return ImageIO.read(inputStream);
            }
        } catch (IOException ignored) {
            // Fallback below keeps the application usable even if resources are missing in development.
        }
        return generatedFallbackIcon();
    }

    private static BufferedImage generatedFallbackIcon() {
        int size = 256;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setColor(new Color(36, 123, 160));
        graphics.fillRoundRect(10, 10, size - 20, size - 20, 48, 48);
        graphics.setColor(new Color(46, 170, 130));
        graphics.fillRoundRect(34, 34, size - 68, size - 68, 34, 34);
        graphics.setColor(Color.WHITE);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 88));
        graphics.drawString("WH", 56, 154);
        graphics.dispose();
        return image;
    }
}
