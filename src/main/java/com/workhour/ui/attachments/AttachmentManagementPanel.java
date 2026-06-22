package com.workhour.ui.attachments;

import com.workhour.application.usecase.LoadAttachmentsUseCase;
import com.workhour.application.usecase.LoadUserSettingsUseCase;
import com.workhour.application.usecase.SaveAttachmentUseCase;
import com.workhour.domain.attachment.RecordAttachment;
import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

public final class AttachmentManagementPanel extends JPanel {
    private final LoadAttachmentsUseCase loadUseCase;
    private final SaveAttachmentUseCase saveUseCase;
    private final LoadUserSettingsUseCase settingsUseCase;
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"Period", "Start", "End", "Type", "File", "Description", "Created"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JComboBox<String> periodTypeBox = new JComboBox<>(new String[]{"WEEKLY", "MONTHLY", "YEARLY", "CUSTOM"});
    private final JComboBox<String> documentTypeBox = new JComboBox<>(new String[]{"Invoice", "Receipt", "Tax Filing", "Salary Proof", "Contract", "Other"});
    private final JTextField startDateField = new JTextField(10);
    private final JTextField endDateField = new JTextField(10);
    private final JTextField fileField = new JTextField(42);
    private final JTextArea descriptionArea = new JTextArea(3, 38);

    public AttachmentManagementPanel(LoadAttachmentsUseCase loadUseCase, SaveAttachmentUseCase saveUseCase, LoadUserSettingsUseCase settingsUseCase) {
        super(new BorderLayout(12, 12));
        this.loadUseCase = Objects.requireNonNull(loadUseCase);
        this.saveUseCase = Objects.requireNonNull(saveUseCase);
        this.settingsUseCase = Objects.requireNonNull(settingsUseCase);
        buildLayout();
        setCurrentWeek();
        reload();
    }

    private void buildLayout() {
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Attachments");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel description = new JLabel("Attach invoices, receipts, tax filing documents, salary proof, or contracts to weekly/monthly/yearly records for the active profile.");
        JButton chooseButton = new JButton("Choose File");
        JButton saveButton = new JButton("Attach File");
        JButton reloadButton = new JButton("Reload");
        chooseButton.addActionListener(event -> chooseFile());
        saveButton.addActionListener(event -> saveAttachment());
        reloadButton.addActionListener(event -> reload());
        JPanel header = new JPanel(new BorderLayout(8, 8));
        JPanel text = new JPanel(new java.awt.GridLayout(0, 1, 0, 4));
        text.add(title); text.add(description);
        header.add(text, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(chooseButton); actions.add(saveButton); actions.add(reloadButton);
        header.add(actions, BorderLayout.EAST);
        table.setAutoCreateRowSorter(true);
        TableSupport.configureStandardTable(table);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints(); gbc.insets = new Insets(4,4,4,4); gbc.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;
        addRow(form, gbc, row++, "Period type", periodTypeBox);
        addRow(form, gbc, row++, "Start date", startDateField);
        addRow(form, gbc, row++, "End date", endDateField);
        addRow(form, gbc, row++, "Document type", documentTypeBox);
        addRow(form, gbc, row++, "File", fileField);
        addRow(form, gbc, row, "Description", new JScrollPane(descriptionArea));
        JPanel center = new JPanel(new BorderLayout(12,12));
        center.add(form, BorderLayout.NORTH);
        center.add(new JScrollPane(table), BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, java.awt.Component component) {
        gbc.gridx = 0; gbc.gridy = row; gbc.weightx = 0; form.add(new JLabel(label), gbc);
        gbc.gridx = 1; gbc.gridy = row; gbc.weightx = 1; form.add(component, gbc);
    }

    private void setCurrentWeek() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        startDateField.setText(start.toString());
        endDateField.setText(start.plusDays(6).toString());
    }

    private void chooseFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose attachment file");
        if (!fileField.getText().isBlank()) chooser.setSelectedFile(Path.of(fileField.getText()).toFile());
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            fileField.setText(chooser.getSelectedFile().toPath().toAbsolutePath().normalize().toString());
        }
    }

    private void saveAttachment() {
        try {
            UUID profileId = settingsUseCase.execute().currentProfileId();
            RecordAttachment attachment = new RecordAttachment(UUID.randomUUID(), profileId, String.valueOf(periodTypeBox.getSelectedItem()),
                    LocalDate.parse(startDateField.getText().trim()), LocalDate.parse(endDateField.getText().trim()),
                    String.valueOf(documentTypeBox.getSelectedItem()), Path.of(fileField.getText().trim()), descriptionArea.getText(), null);
            saveUseCase.execute(attachment);
            JOptionPane.showMessageDialog(this, "Attachment saved for active profile.");
            reload();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Attachment save error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void reload() {
        SwingWorker<List<RecordAttachment>, Void> worker = new SwingWorker<>() {
            @Override protected List<RecordAttachment> doInBackground() { return loadUseCase.execute(200); }
            @Override protected void done() {
                try {
                    model.setRowCount(0);
                    for (RecordAttachment a : get()) {
                        model.addRow(new Object[]{a.periodType(), a.periodStart(), a.periodEnd(), a.documentType(), a.filePath(), a.description(), a.createdAt()});
                    }
                    TableSupport.adjustColumnWidthsLater(table);
                } catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
                catch (ExecutionException exception) { JOptionPane.showMessageDialog(AttachmentManagementPanel.this, exception.getCause().getMessage(), "Attachments error", JOptionPane.ERROR_MESSAGE); }
            }
        };
        worker.execute();
    }
}
