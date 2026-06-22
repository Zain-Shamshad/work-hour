package com.workhour.ui.charts;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;

public final class ComparisonBarChartPanel extends JPanel {
    public record BarPoint(String label, int workedMinutes, int expectedMinutes) { }

    private List<BarPoint> points = List.of();
    private String title = "Worked vs Expected";

    public ComparisonBarChartPanel() {
        setPreferredSize(new Dimension(520, 260));
        setMinimumSize(new Dimension(320, 200));
    }

    public void setData(String title, List<BarPoint> points) {
        this.title = title == null || title.isBlank() ? "Worked vs Expected" : title;
        this.points = points == null ? List.of() : List.copyOf(points);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();
            int left = 46;
            int right = 18;
            int top = 34;
            int bottom = 42;
            g.setColor(getForeground());
            g.drawString(title, left, 20);
            if (points.isEmpty()) {
                g.drawString("No approved data for this chart yet.", left, top + 35);
                return;
            }
            int chartWidth = Math.max(1, width - left - right);
            int chartHeight = Math.max(1, height - top - bottom);
            int max = 1;
            for (BarPoint point : points) {
                max = Math.max(max, Math.max(point.workedMinutes(), point.expectedMinutes()));
            }
            g.setColor(new Color(125, 125, 125, 70));
            g.drawLine(left, top + chartHeight, left + chartWidth, top + chartHeight);
            g.drawLine(left, top, left, top + chartHeight);
            int groupWidth = Math.max(26, chartWidth / Math.max(1, points.size()));
            int barWidth = Math.max(5, Math.min(16, (groupWidth - 8) / 2));
            FontMetrics fm = g.getFontMetrics();
            for (int i = 0; i < points.size(); i++) {
                BarPoint point = points.get(i);
                int groupX = left + i * groupWidth + Math.max(3, (groupWidth - (barWidth * 2 + 4)) / 2);
                int workedHeight = (int) Math.round(point.workedMinutes() * 1.0 / max * chartHeight);
                int expectedHeight = (int) Math.round(point.expectedMinutes() * 1.0 / max * chartHeight);
                int base = top + chartHeight;
                g.setColor(new Color(70, 130, 180));
                g.fillRoundRect(groupX, base - workedHeight, barWidth, workedHeight, 6, 6);
                g.setColor(new Color(180, 180, 180));
                g.fillRoundRect(groupX + barWidth + 4, base - expectedHeight, barWidth, expectedHeight, 6, 6);
                g.setColor(getForeground());
                String label = point.label();
                int labelWidth = fm.stringWidth(label);
                g.drawString(label, groupX + barWidth - labelWidth / 2, base + 16);
            }
            int legendX = left;
            int legendY = height - 12;
            g.setColor(new Color(70, 130, 180));
            g.fillRect(legendX, legendY - 10, 12, 8);
            g.setColor(getForeground());
            g.drawString("Worked", legendX + 18, legendY);
            g.setColor(new Color(180, 180, 180));
            g.fillRect(legendX + 90, legendY - 10, 12, 8);
            g.setColor(getForeground());
            g.drawString("Expected", legendX + 108, legendY);
        } finally {
            g.dispose();
        }
    }
}
