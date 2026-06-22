package com.workhour.ui.profile;

import com.workhour.application.usecase.DeactivateProfileUseCase;
import com.workhour.application.usecase.LoadProfilesUseCase;
import com.workhour.application.usecase.SaveProfileUseCase;
import com.workhour.domain.profile.Profile;
import com.workhour.ui.export.ReportExportSupport;
import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

public final class ProfileManagementPanel extends JPanel {
    private final LoadProfilesUseCase loadProfilesUseCase;
    private final SaveProfileUseCase saveProfileUseCase;
    private final DeactivateProfileUseCase deactivateProfileUseCase;
    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{
            "Profile", "Role", "Employee Code", "Expected / Day", "Work Email", "Work Contact", "Skills", "Active", "ID"
    }, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);
    private final JTextArea detailsArea = new JTextArea(8, 32);
    private List<Profile> profiles = List.of();

    public ProfileManagementPanel(LoadProfilesUseCase loadProfilesUseCase, SaveProfileUseCase saveProfileUseCase, DeactivateProfileUseCase deactivateProfileUseCase) {
        super(new BorderLayout(12, 12));
        this.loadProfilesUseCase = Objects.requireNonNull(loadProfilesUseCase, "loadProfilesUseCase cannot be null");
        this.saveProfileUseCase = Objects.requireNonNull(saveProfileUseCase, "saveProfileUseCase cannot be null");
        this.deactivateProfileUseCase = Objects.requireNonNull(deactivateProfileUseCase, "deactivateProfileUseCase cannot be null");
        buildLayout();
        reload();
    }

    private void buildLayout() {
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Profiles");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel description = new JLabel("Manage profile-wise expected hours, employee identity, skills, contact information, employee card, and printable profile reports.");
        JButton addButton = new JButton("Add Profile");
        JButton editButton = new JButton("Edit Selected");
        JButton cardButton = new JButton("Printable Employee Card");
        JButton reportButton = new JButton("Printable Profile Report");
        JButton deactivateButton = new JButton("Deactivate Selected");
        JButton reloadButton = new JButton("Reload");
        addButton.addActionListener(event -> addProfile());
        editButton.addActionListener(event -> editSelected());
        cardButton.addActionListener(event -> printSelectedCard());
        reportButton.addActionListener(event -> printSelectedReport());
        deactivateButton.addActionListener(event -> deactivateSelected());
        reloadButton.addActionListener(event -> reload());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(addButton); actions.add(editButton); actions.add(cardButton); actions.add(reportButton); actions.add(deactivateButton); actions.add(reloadButton);
        JPanel header = new JPanel(new BorderLayout(8, 8));
        JPanel text = new JPanel(new GridLayout(0, 1, 0, 4));
        text.add(title); text.add(description);
        header.add(text, BorderLayout.CENTER); header.add(actions, BorderLayout.EAST);
        table.setAutoCreateRowSorter(true);
        TableSupport.configureStandardTable(table);
        table.getSelectionModel().addListSelectionListener(event -> { if (!event.getValueIsAdjusting()) renderDetails(); });
        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        JPanel center = new JPanel(new BorderLayout(12, 12));
        center.add(new JScrollPane(table), BorderLayout.CENTER);
        center.add(new JScrollPane(detailsArea), BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
    }

    private void reload() {
        SwingWorker<List<Profile>, Void> worker = new SwingWorker<>() {
            @Override protected List<Profile> doInBackground() { return loadProfilesUseCase.execute(); }
            @Override protected void done() {
                try { profiles = get(); render(); }
                catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
                catch (ExecutionException exception) { JOptionPane.showMessageDialog(ProfileManagementPanel.this, exception.getCause().getMessage(), "Profiles error", JOptionPane.ERROR_MESSAGE); }
            }
        };
        worker.execute();
    }

    private void render() {
        tableModel.setRowCount(0);
        for (Profile profile : profiles) {
            tableModel.addRow(new Object[]{profile.displayName(), profile.role(), profile.employeeCode(), profile.expectedWorkDurationText(), profile.workEmail(), profile.workPhone(), profile.skillSets(), profile.active(), profile.id()});
        }
        detailsArea.setText(profiles.isEmpty() ? "No profiles yet." : "Select a profile to see full employee details.");
        TableSupport.adjustColumnWidthsLater(table);
    }

    private void renderDetails() {
        Profile profile = selectedProfile();
        detailsArea.setText(profile == null ? "Select a profile to see details." : profileDetails(profile));
    }

    private void addProfile() {
        showProfileDialog(null).ifPresent(profile -> { saveProfileUseCase.execute(profile); reload(); });
    }

    private void editSelected() {
        Profile selected = selectedProfile();
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Select a profile first.");
            return;
        }
        showProfileDialog(selected).ifPresent(profile -> { saveProfileUseCase.execute(profile); reload(); });
    }

    private void deactivateSelected() {
        Profile selected = selectedProfile();
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Select a profile first.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Deactivate profile " + selected.displayName() + "?", "Deactivate Profile", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            deactivateProfileUseCase.execute(selected.id());
            reload();
        }
    }

    private java.util.Optional<Profile> showProfileDialog(Profile existing) {
        JTextField nameField = new JTextField(existing == null ? "" : existing.displayName(), 22);
        JTextField roleField = new JTextField(existing == null ? "" : existing.role(), 22);
        JTextField employeeCodeField = new JTextField(existing == null ? "" : existing.employeeCode(), 18);
        JSpinner expectedHoursField = new JSpinner(new SpinnerNumberModel(existing == null ? 8.0d : existing.expectedWorkMinutesPerDay() / 60.0d, 0.0d, 24.0d, 0.25d));
        JTextField expertiseField = new JTextField(existing == null ? "" : existing.areasOfExpertise(), 26);
        JTextField skillsField = new JTextField(existing == null ? "" : existing.skillSets(), 26);
        JTextField pictureField = new JTextField(existing == null ? "" : existing.profilePicturePath(), 26);
        JButton choosePictureButton = new JButton("Choose");
        choosePictureButton.addActionListener(event -> choosePicture(pictureField));
        JTextField ageField = new JTextField(existing == null || existing.age() == null ? "" : String.valueOf(existing.age()), 6);
        JTextField genderField = new JTextField(existing == null ? "" : existing.gender(), 10);
        JTextField workEmailField = new JTextField(existing == null ? "" : existing.workEmail(), 22);
        JTextField personalEmailField = new JTextField(existing == null ? "" : existing.personalEmail(), 22);
        JTextField workPhoneField = new JTextField(existing == null ? "" : existing.workPhone(), 16);
        JTextField personalPhoneField = new JTextField(existing == null ? "" : existing.personalPhone(), 16);
        JTextField linkedInField = new JTextField(existing == null ? "" : existing.linkedInUrl(), 26);
        JTextArea temporaryAddressArea = new JTextArea(existing == null ? "" : existing.temporaryAddress(), 3, 26);
        JTextArea permanentAddressArea = new JTextArea(existing == null ? "" : existing.permanentAddress(), 3, 26);
        JTextArea additionalArea = new JTextArea(existing == null ? "" : existing.additionalDetails(), 3, 26);
        JTextArea notesArea = new JTextArea(existing == null ? "" : existing.notes(), 4, 26);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        int row = 0;
        addRow(form, gbc, row++, "Profile name", nameField);
        addRow(form, gbc, row++, "Role", roleField);
        addRow(form, gbc, row++, "Employee code", employeeCodeField);
        addRow(form, gbc, row++, "Expected hours per day", expectedHoursField);
        addRow(form, gbc, row++, "Areas of expertise", expertiseField);
        addRow(form, gbc, row++, "Skill sets", skillsField);
        JPanel picturePanel = new JPanel(new BorderLayout(6, 0)); picturePanel.add(pictureField, BorderLayout.CENTER); picturePanel.add(choosePictureButton, BorderLayout.EAST);
        addRow(form, gbc, row++, "Profile picture path", picturePanel);
        addRow(form, gbc, row++, "Age", ageField);
        addRow(form, gbc, row++, "Gender", genderField);
        addRow(form, gbc, row++, "Work email", workEmailField);
        addRow(form, gbc, row++, "Personal email", personalEmailField);
        addRow(form, gbc, row++, "Work contact", workPhoneField);
        addRow(form, gbc, row++, "Personal contact", personalPhoneField);
        addRow(form, gbc, row++, "LinkedIn / social", linkedInField);
        addRow(form, gbc, row++, "Temporary address", new JScrollPane(temporaryAddressArea));
        addRow(form, gbc, row++, "Permanent address", new JScrollPane(permanentAddressArea));
        addRow(form, gbc, row++, "Additional details", new JScrollPane(additionalArea));
        addRow(form, gbc, row, "Notes", new JScrollPane(notesArea));

        int result = JOptionPane.showConfirmDialog(this, new JScrollPane(form), existing == null ? "Add Profile" : "Edit Profile", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return java.util.Optional.empty();
        }
        UUID id = existing == null ? UUID.randomUUID() : existing.id();
        return java.util.Optional.of(new Profile(
                id,
                nameField.getText(),
                roleField.getText(),
                expertiseField.getText(),
                skillsField.getText(),
                pictureField.getText(),
                parseAge(ageField.getText()),
                genderField.getText(),
                employeeCodeField.getText(),
                workEmailField.getText(),
                personalEmailField.getText(),
                workPhoneField.getText(),
                personalPhoneField.getText(),
                linkedInField.getText(),
                temporaryAddressArea.getText(),
                permanentAddressArea.getText(),
                additionalArea.getText(),
                notesArea.getText(),
                true,
                expectedMinutes(expectedHoursField)
        ));
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, java.awt.Component component) {
        gbc.gridx = 0; gbc.gridy = row; gbc.weightx = 0; form.add(new JLabel(label), gbc);
        gbc.gridx = 1; gbc.gridy = row; gbc.weightx = 1; form.add(component, gbc);
    }

    private void choosePicture(JTextField field) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose Profile Picture");
        if (!field.getText().isBlank()) chooser.setSelectedFile(Path.of(field.getText()).toFile());
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            field.setText(chooser.getSelectedFile().toPath().toAbsolutePath().normalize().toString());
        }
    }

    private Integer parseAge(String value) {
        if (value == null || value.isBlank()) return null;
        return Integer.parseInt(value.trim());
    }

    private int expectedMinutes(JSpinner spinner) {
        Object value = spinner.getValue();
        double hours = value instanceof Number number ? number.doubleValue() : Double.parseDouble(String.valueOf(value));
        return (int) Math.round(hours * 60.0d);
    }

    private void printSelectedCard() {
        Profile profile = selectedProfile();
        if (profile == null) { JOptionPane.showMessageDialog(this, "Select a profile first."); return; }
        ReportExportSupport.saveHtmlReport(this, "Employee Card - " + profile.displayName(), employeeCardHtml(profile), "workhour-employee-card-" + safe(profile.displayName()) + ".html");
    }

    private void printSelectedReport() {
        Profile profile = selectedProfile();
        if (profile == null) { JOptionPane.showMessageDialog(this, "Select a profile first."); return; }
        ReportExportSupport.saveHtmlReport(this, "Profile Report - " + profile.displayName(), profileReportHtml(profile), "workhour-profile-report-" + safe(profile.displayName()) + ".html");
    }

    private String employeeCardHtml(Profile p) {
        String image = p.profilePicturePath().isBlank() ? "" : "<img class='avatar' src='file:///" + escape(p.profilePicturePath().replace("\\", "/")) + "'>";
        return """
                <style>
                body{font-family:Arial,sans-serif;background:#f5f5f5;padding:28px}.card{width:460px;border-radius:18px;background:#111827;color:#f9fafb;padding:26px;box-shadow:0 8px 24px #999}.avatar{width:92px;height:92px;object-fit:cover;border-radius:50%;float:right;border:3px solid #fff}.muted{color:#cbd5e1}.code{font-size:14px;letter-spacing:2px}.name{font-size:30px;font-weight:bold;margin-top:14px}.role{font-size:18px;margin:6px 0 20px}.line{margin:8px 0}.footer{margin-top:24px;border-top:1px solid #374151;padding-top:12px;font-size:12px;color:#cbd5e1}
                </style>
                <div class='card'>%s<div class='code'>%s</div><div class='name'>%s</div><div class='role'>%s</div><div class='line'>Expected/day: <b>%s</b></div><div class='line'>Work email: %s</div><div class='line'>Work contact: %s</div><div class='line'>Skills: %s</div><div class='footer'>WorkHour Employee Card</div></div>
                """.formatted(image, escape(p.employeeCode()), escape(p.displayName()), escape(p.role()), p.expectedWorkDurationText(), escape(p.workEmail()), escape(p.workPhone()), escape(p.skillSets()));
    }

    private String profileReportHtml(Profile p) {
        return """
                <style>body{font-family:Arial,sans-serif;padding:32px}h1{margin-bottom:4px}.section{margin-top:22px}table{border-collapse:collapse;width:100%%}td{border:1px solid #ddd;padding:8px;vertical-align:top}.label{width:230px;background:#f3f4f6;font-weight:bold}</style>
                <h1>Profile Report</h1><p>%s</p><table>%s</table>
                """.formatted(escape(p.displayName()), profileRows(p));
    }

    private String profileRows(Profile p) {
        return row("Role", p.role()) + row("Employee code", p.employeeCode()) + row("Expected hours/day", p.expectedWorkDurationText())
                + row("Age", p.age() == null ? "" : String.valueOf(p.age())) + row("Gender", p.gender())
                + row("Areas of expertise", p.areasOfExpertise()) + row("Skill sets", p.skillSets())
                + row("Work email", p.workEmail()) + row("Personal email", p.personalEmail())
                + row("Work contact", p.workPhone()) + row("Personal contact", p.personalPhone())
                + row("LinkedIn / social", p.linkedInUrl()) + row("Temporary address", p.temporaryAddress())
                + row("Permanent address", p.permanentAddress()) + row("Additional details", p.additionalDetails())
                + row("Notes", p.notes());
    }

    private String row(String label, String value) { return "<tr><td class='label'>" + escape(label) + "</td><td>" + escape(value) + "</td></tr>"; }

    private String profileDetails(Profile profile) {
        return "Name: " + profile.displayName() + "\n"
                + "Role: " + profile.role() + "\n"
                + "Employee code: " + profile.employeeCode() + "\n"
                + "Expected hours/day: " + profile.expectedWorkDurationText() + "\n"
                + "Expertise: " + profile.areasOfExpertise() + "\n"
                + "Skills: " + profile.skillSets() + "\n"
                + "Work email/contact: " + profile.workEmail() + " / " + profile.workPhone() + "\n"
                + "Personal email/contact: " + profile.personalEmail() + " / " + profile.personalPhone() + "\n"
                + "LinkedIn/social: " + profile.linkedInUrl() + "\n"
                + "Temporary address: " + profile.temporaryAddress() + "\n"
                + "Permanent address: " + profile.permanentAddress() + "\n"
                + "Additional: " + profile.additionalDetails() + "\n"
                + "Notes: " + profile.notes();
    }

    private String safe(String value) { return value == null ? "profile" : value.toLowerCase().replaceAll("[^a-z0-9]+", "-"); }
    private String escape(String value) { return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>"); }

    private Profile selectedProfile() {
        int row = table.getSelectedRow();
        if (row < 0) return null;
        int model = table.convertRowIndexToModel(row);
        return profiles.get(model);
    }
}
