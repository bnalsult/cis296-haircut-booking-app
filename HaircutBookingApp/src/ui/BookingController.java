package ui;
// I used ChatGPT to generate the JavaFX layout and controller for the customer booking screen.
// I added the files to the project and ran the screen locally.

import dao.AppointmentDAO;
import dao.AvailabilityDAO;
import dao.BarberDAO;
import dao.ServiceDAO;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.converter.LocalTimeStringConverter;
import model.Appointment;
import model.Barber;
import model.BookingResult;
import model.Service;

public class BookingController {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.US);
    private final AvailabilityDAO availability = new AvailabilityDAO();
    private final AppointmentDAO appointments = new AppointmentDAO();

    @FXML private TextField name;
    @FXML private TextField email;
    @FXML private ComboBox<Barber> barber;
    @FXML private ComboBox<Service> service;
    @FXML private DatePicker date;
    @FXML private ComboBox<LocalTime> time;
    @FXML private Button book;
    @FXML private Label message;

    @FXML
    private void initialize() {
        date.setValue(LocalDate.now());
        time.setConverter(new LocalTimeStringConverter(CLOCK, CLOCK));
        time.disableProperty().bind(Bindings.isEmpty(time.getItems()));
        book.disableProperty().bind(time.valueProperty().isNull().or(
                Bindings.createBooleanBinding(() -> name.getText().isBlank(), name.textProperty())));

        barber.valueProperty().addListener((obs, old, selected) -> loadTimes());
        service.valueProperty().addListener((obs, old, selected) -> loadTimes());
        date.valueProperty().addListener((obs, old, selected) -> loadTimes());
        try {
            barber.getItems().setAll(new BarberDAO().findAll());
            service.getItems().setAll(new ServiceDAO().findAll());
        } catch (SQLException ex) {
            message.setText("Could not load the booking options. Please reopen the screen to retry.");
            ex.printStackTrace();
        }
    }

    @FXML
    private void bookAppointment() {
        LocalTime selected = time.getValue();
        if (selected == null || name.getText().isBlank()) return;

        Barber chosenBarber = barber.getValue();
        Service chosenService = service.getValue();
        Appointment appointment = new Appointment(name.getText().strip(), chosenBarber.getId(),
                chosenService.getId(), date.getValue().atTime(selected));
        try {
            BookingResult result = appointments.save(appointment, null, email.getText().strip());
            switch (result) {
                case BOOKED -> {
                    String confirmation = String.format("Confirmed: %s with %s on %s at %s.",
                            chosenService.getTitle(), chosenBarber.getName(), date.getValue(), CLOCK.format(selected));
                    name.clear();
                    email.clear();
                    loadTimes();
                    message.setText(confirmation + " " + message.getText());
                }
                case EMAIL_REQUIRED, INVALID_EMAIL -> {
                    message.setText("Enter a valid email address for appointment reminders.");
                    email.requestFocus();
                }
                case ALREADY_HAS_APPOINTMENT -> message.setText("You already have an upcoming appointment.");
                case SLOT_TAKEN, OUTSIDE_SHIFT, IN_THE_PAST, INVALID_START_TIME -> {
                    // The barber's schedule may have changed since the customer opened this screen.
                    loadTimes();
                    message.setText("That time is no longer available. " + message.getText());
                }
                default -> message.setText("The appointment could not be booked. Please review your choices.");
            }
        } catch (SQLException ex) {
            message.setText("Could not confirm the booking. Check your appointment before trying again.");
            ex.printStackTrace();
        }
    }

    private void loadTimes() {
        time.setValue(null);
        time.getItems().clear();
        message.setText("");
        if (barber.getValue() == null || service.getValue() == null || date.getValue() == null) return;

        try {
            var starts = availability.findOpenStartTimes(barber.getValue().getId(),
                    service.getValue().getId(), date.getValue());
            time.getItems().setAll(starts.stream().map(LocalDateTime::toLocalTime).toList());
            if (starts.isEmpty()) {
                message.setText("No openings. Try another date or barber.");
            }
        } catch (SQLException ex) {
            message.setText("Could not load times. Select a date again to retry.");
            ex.printStackTrace();
        }
    }
}
