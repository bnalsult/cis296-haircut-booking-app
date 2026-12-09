package app;

import dao.AppointmentDAO;
import dao.BarberDAO;
import dao.ServiceDAO;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import model.Appointment;
import model.Barber;
import model.Service;

public class BookingController {
    // Book tab
    @FXML private TextField nameField;
    @FXML private ComboBox<Barber> barberBox;
    @FXML private ComboBox<Service> serviceBox;
    @FXML private DatePicker datePicker;
    @FXML private Label warningLabel;
    @FXML private ComboBox<LocalTime> timeBox;
    @FXML private Label bookMessage;

    // My Appointments tab
    @FXML private TextField lookupField;
    @FXML private ListView<Appointment> appointmentList;
    @FXML private Label listMessage;

    private final BarberDAO barberDAO = new BarberDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();
    private final AppointmentDAO appointmentDAO = new AppointmentDAO();

    @FXML
    public void initialize() {
        try {
            barberBox.getItems().addAll(barberDAO.findAll());
            serviceBox.getItems().addAll(serviceDAO.findAll());
        } catch (SQLException e) {
            bookMessage.setText("Could not load data: " + e.getMessage());
        }

        datePicker.setValue(LocalDate.now());
        // Don't allow dates in the past.
        datePicker.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || date.isBefore(LocalDate.now()));
            }
        });

        // Refresh the times whenever the barber or date changes.
        barberBox.valueProperty().addListener((obs, oldVal, newVal) -> refreshTimes());
        datePicker.valueProperty().addListener((obs, oldVal, newVal) -> {
            refreshTimes();
            checkDateWarning();
        });
        // Check for an existing booking when the user finishes typing their name.
        nameField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                checkDateWarning();
            }
        });
    }

    // Shows an orange warning if this customer already has a booking on the chosen date.
    private void checkDateWarning() {
        warningLabel.setText("");
        String name = nameField.getText().trim();
        LocalDate date = datePicker.getValue();
        if (name.isEmpty() || date == null) {
            return;
        }
        try {
            if (appointmentDAO.hasBookingOn(name, date)) {
                warningLabel.setText("Heads up: you already have a booking on " + date + ".");
            }
        } catch (SQLException e) {
            bookMessage.setText("Could not check your bookings: " + e.getMessage());
        }
    }

    // Fills the time box with the free hourly slots (9am - 4pm) for the chosen barber and date.
    private void refreshTimes() {
        timeBox.getItems().clear();
        Barber barber = barberBox.getValue();
        LocalDate date = datePicker.getValue();
        if (barber == null || date == null) {
            return;
        }
        try {
            List<String> booked = appointmentDAO.findBookedTimes(barber.getId(), date);
            for (int hour = 9; hour <= 16; hour++) {
                LocalDateTime slot = date.atTime(hour, 0);
                boolean isPast = slot.isBefore(LocalDateTime.now());
                if (!isPast && !booked.contains(slot.toString())) {
                    timeBox.getItems().add(LocalTime.of(hour, 0));
                }
            }
        } catch (SQLException e) {
            bookMessage.setText("Could not load times: " + e.getMessage());
        }
    }

    @FXML
    private void onBook() {
        String name = nameField.getText().trim();
        Barber barber = barberBox.getValue();
        Service service = serviceBox.getValue();
        LocalDate date = datePicker.getValue();
        LocalTime time = timeBox.getValue();

        if (name.isEmpty() || barber == null || service == null || date == null || time == null) {
            bookMessage.setText("Please fill in every field.");
            return;
        }

        try {
            // Warn the user and let them choose whether to continue.
            if (appointmentDAO.hasBookingOn(name, date)) {
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                        "You already have a booking on " + date + ". Book another one anyway?",
                        ButtonType.YES, ButtonType.NO);
                alert.setHeaderText("Booking already exists on this date");
                if (alert.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
                    return;
                }
            }

            int appointmentId = appointmentDAO.book(name, barber.getId(), service.getId(), date.atTime(time));
            if (appointmentId == -1) {
                bookMessage.setText("Sorry, that time was just taken.");
                refreshTimes();
                return;
            }
            // Booked! Go to the reminder screen.
            Main.showReminder(appointmentId, date + " at " + time + " with " + barber.getName());
        } catch (SQLException | IOException e) {
            bookMessage.setText("Could not book: " + e.getMessage());
        }
    }

    @FXML
    private void onFind() {
        String name = lookupField.getText().trim();
        if (name.isEmpty()) {
            listMessage.setText("Enter your name.");
            return;
        }
        try {
            appointmentList.getItems().setAll(appointmentDAO.findByCustomer(name));
            listMessage.setText(appointmentList.getItems().isEmpty() ? "No appointments found." : "");
        } catch (SQLException e) {
            listMessage.setText("Could not load appointments: " + e.getMessage());
        }
    }

    @FXML
    private void onCancel() {
        Appointment selected = appointmentList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            listMessage.setText("Select an appointment to cancel.");
            return;
        }
        try {
            appointmentDAO.cancel(selected.getId());
            onFind();
            listMessage.setText("Appointment cancelled.");
            refreshTimes();
            checkDateWarning();
        } catch (SQLException e) {
            listMessage.setText("Could not cancel: " + e.getMessage());
        }
    }
}
