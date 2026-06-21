package com.workhour.ui.export;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.TableModel;
import java.awt.Component;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CsvExportSupport {
    private CsvExportSupport() { }

    public static void exportTable(Component parent, JTable table, String suggestedFileName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files", "csv"));
        chooser.setSelectedFile(Path.of(normalizeCsvFileName(suggestedFileName)).toFile());
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        Path target = ensureExtension(chooser.getSelectedFile().toPath(), ".csv");
        try {
            writeTable(table, target);
            JOptionPane.showMessageDialog(parent, "CSV exported successfully:\n" + target);
        } catch (IOException exception) {
            JOptionPane.showMessageDialog(parent, "CSV export failed: " + exception.getMessage(), "Export error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public static void writeTable(JTable table, Path target) throws IOException {
        TableModel model = table.getModel();
        Files.createDirectories(target.toAbsolutePath().normalize().getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            for (int column = 0; column < model.getColumnCount(); column++) {
                if (column > 0) writer.write(',');
                writer.write(csv(model.getColumnName(column)));
            }
            writer.newLine();

            for (int viewRow = 0; viewRow < table.getRowCount(); viewRow++) {
                int modelRow = table.convertRowIndexToModel(viewRow);
                for (int column = 0; column < model.getColumnCount(); column++) {
                    if (column > 0) writer.write(',');
                    writer.write(csv(model.getValueAt(modelRow, column)));
                }
                writer.newLine();
            }
        }
    }

    public static String csv(Object value) {
        String text = value == null ? "" : value.toString();
        boolean quote = text.contains(",") || text.contains("\n") || text.contains("\r") || text.contains("\"");
        text = text.replace("\"", "\"\"");
        return quote ? "\"" + text + "\"" : text;
    }

    private static Path ensureExtension(Path path, String extension) {
        String fileName = path.getFileName().toString().toLowerCase();
        return fileName.endsWith(extension) ? path : path.resolveSibling(path.getFileName() + extension);
    }

    private static String normalizeCsvFileName(String value) {
        String clean = value == null || value.isBlank() ? "workhour-export.csv" : value.trim();
        return clean.toLowerCase().endsWith(".csv") ? clean : clean + ".csv";
    }
}
