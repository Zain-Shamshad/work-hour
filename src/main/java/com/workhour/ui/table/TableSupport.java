package com.workhour.ui.table;

import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import java.awt.Component;
import java.awt.Insets;

public final class TableSupport {
    private static final int DEFAULT_CELL_PADDING = 18;
    private static final int MAX_COLUMN_WIDTH = 650;

    private TableSupport() {
    }

    public static void configureStandardTable(JTable table) {
        configureStandardTable(table, DEFAULT_CELL_PADDING);
    }

    public static void configureStandardTable(JTable table, int horizontalPadding) {
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setRowHeight(Math.max(table.getRowHeight(), 28));
        table.setShowGrid(true);
        table.setIntercellSpacing(new java.awt.Dimension(8, 4));
        table.getTableHeader().setReorderingAllowed(false);
        table.setFillsViewportHeight(true);
        adjustColumnWidths(table, horizontalPadding);
    }

    public static void adjustColumnWidthsLater(JTable table) {
        SwingUtilities.invokeLater(() -> adjustColumnWidths(table, DEFAULT_CELL_PADDING));
    }

    public static void adjustColumnWidths(JTable table) {
        adjustColumnWidths(table, DEFAULT_CELL_PADDING);
    }

    public static void adjustColumnWidths(JTable table, int horizontalPadding) {
        if (table.getColumnCount() == 0) {
            return;
        }
        TableColumnModel columnModel = table.getColumnModel();
        for (int column = 0; column < table.getColumnCount(); column++) {
            int viewColumn = column;
            TableColumn tableColumn = columnModel.getColumn(column);
            int preferredWidth = headerWidth(table, viewColumn) + horizontalPadding;
            int rowLimit = Math.min(table.getRowCount(), 250);
            for (int row = 0; row < rowLimit; row++) {
                TableCellRenderer renderer = table.getCellRenderer(row, viewColumn);
                Component component = table.prepareRenderer(renderer, row, viewColumn);
                Insets insets = component instanceof javax.swing.JComponent jc ? jc.getInsets() : new Insets(0, 0, 0, 0);
                preferredWidth = Math.max(preferredWidth, component.getPreferredSize().width + insets.left + insets.right + horizontalPadding);
            }
            tableColumn.setPreferredWidth(Math.min(Math.max(preferredWidth, 70), MAX_COLUMN_WIDTH));
        }
    }

    private static int headerWidth(JTable table, int column) {
        TableCellRenderer renderer = table.getTableHeader().getDefaultRenderer();
        Component component = renderer.getTableCellRendererComponent(table, table.getColumnName(column), false, false, -1, column);
        return component.getPreferredSize().width;
    }
}
