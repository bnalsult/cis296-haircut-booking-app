package app;

import database.DatabaseConnection;
import java.io.IOException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {
    private static Stage stage;

    @Override
    public void start(Stage primaryStage) throws Exception {
        stage = primaryStage;
        DatabaseConnection.initialize();
        stage.setTitle("Haircut Booking App");
        showBooking();
        stage.show();
    }

    // Shows the booking screen (tabs for booking and viewing appointments).
    public static void showBooking() throws IOException {
        Parent root = FXMLLoader.load(Main.class.getResource("/ui/booking_view.fxml"));
        stage.setScene(new Scene(root, 600, 450));
    }

    // Shows the reminder screen for a booking that was just made.
    public static void showReminder(int appointmentId, String summary) throws IOException {
        FXMLLoader loader = new FXMLLoader(Main.class.getResource("/ui/reminder_view.fxml"));
        Parent root = loader.load();
        ReminderController controller = loader.getController();
        controller.setAppointment(appointmentId, summary);
        stage.setScene(new Scene(root, 600, 450));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
