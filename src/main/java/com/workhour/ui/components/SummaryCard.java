package com.workhour.ui.components;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Font;

public final class SummaryCard extends JPanel {

    public SummaryCard(String title, String value, String caption) {
        super(new BorderLayout(4, 4));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)
        ));

        JLabel titleLabel = new JLabel(title);
        JLabel valueLabel = new JLabel(value);
        JLabel captionLabel = new JLabel(caption);

        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 13f));
        valueLabel.setFont(valueLabel.getFont().deriveFont(Font.BOLD, 26f));
        captionLabel.setFont(captionLabel.getFont().deriveFont(12f));

        add(titleLabel, BorderLayout.NORTH);
        add(valueLabel, BorderLayout.CENTER);
        add(captionLabel, BorderLayout.SOUTH);
    }
}
