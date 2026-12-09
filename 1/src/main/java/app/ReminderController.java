package app;

import dao.ReminderDAO;
import java.io.IOException;
import java.sql.SQLException;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

public class ReminderController {
    @FXML private Label summaryLabel;
    @FXML private TextField contactField;
    @FXML private Button saveButton;
    @FXML private Label messageLabel;

    private final ReminderDAO reminderDAO = new ReminderDAO();
    private int appointmentId;

    // Called by Main right after this screen loads.
    public void setAppointment(int appointmentId, String summary) {
        this.appointmentId = appointmentId;
        summaryLabel.setText("Your appointment: " + summary);
    }

    @FXML
    private void onSave() {
        String contact = contactField.getText().trim();
        if (!isEmail(contact) && !isPhone(contact)) {
            messageLabel.setStyle("-fx-text-fill: #c0392b;");
            messageLabel.setText("Enter a valid email (name@example.com) or a 10-digit phone number.");
            return;
        }
        try {
            reminderDAO.save(appointmentId, contact);
            messageLabel.setStyle("-fx-text-fill: #1e8449; -fx-font-weight: bold;");
            messageLabel.setText("Reminder confirmed! We will remind you at " + contact + ".");
            contactField.setDisable(true);
            saveButton.setDisable(true);
        } catch (SQLException e) {
            messageLabel.setStyle("-fx-text-fill: #c0392b;");
            messageLabel.setText("Could not save the reminder: " + e.getMessage());
        }
    }

    @FXML
    private void onBack() {
        try {
            Main.showBooking();
        } catch (IOException e) {
            messageLabel.setText("Could not go back: " + e.getMessage());
        }
    }

    // Something@something.something with no spaces.
    private boolean isEmail(String text) {
        return text.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    }

    // Exactly 10 digits once spaces, dashes and brackets are removed.
    private boolean isPhone(String text) {
        return text.replaceAll("[^0-9]", "").length() == 10 && text.matches("[0-9 ()+\\-.]+");
    }
}
