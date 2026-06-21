package com.workhour.ui.export;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class ReportExportSupport {
    private static final DateTimeFormatter PRINTED_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ReportExportSupport() { }

    public static void saveTextReport(Component parent, String title, String body, String suggestedFileName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save Printable Report");
        chooser.setFileFilter(new FileNameExtensionFilter("Text reports", "txt"));
        chooser.setSelectedFile(Path.of(normalizeTextFileName(suggestedFileName)).toFile());
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        Path target = ensureExtension(chooser.getSelectedFile().toPath(), ".txt");
        try {
            Files.createDirectories(target.toAbsolutePath().normalize().getParent());
            Files.writeString(target, format(title, body), StandardCharsets.UTF_8);
            JOptionPane.showMessageDialog(parent, "Printable report saved successfully:\n" + target);
        } catch (IOException exception) {
            JOptionPane.showMessageDialog(parent, "Report export failed: " + exception.getMessage(), "Report error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public static String format(String title, String body) {
        return "WorkHour Report\n"
                + "==============\n"
                + title + "\n"
                + "Printed at: " + LocalDateTime.now().format(PRINTED_AT) + "\n\n"
                + body
                + (body.endsWith("\n") ? "" : "\n");
    }

    private static Path ensureExtension(Path path, String extension) {
        String fileName = path.getFileName().toString().toLowerCase();
        return fileName.endsWith(extension) ? path : path.resolveSibling(path.getFileName() + extension);
    }

    private static String normalizeTextFileName(String value) {
        String clean = value == null || value.isBlank() ? "workhour-report.txt" : value.trim();
        return clean.toLowerCase().endsWith(".txt") ? clean : clean + ".txt";
    }
}
