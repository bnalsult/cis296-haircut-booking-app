package app;

import database.DatabaseConnection;
import email.EmailSenders;
import java.io.IOException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import service.ReminderService;

public class Main extends Application {

    private Stage primaryStage;
    private ReminderService reminders;

    @Override
    public void start(Stage primaryStage) throws IOException {
        this.primaryStage = primaryStage;
        DatabaseConnection.initialize();

        // Emails customers an hour before their appointment. Set the SMTP_* environment variables
        // (see EmailSenders) to send real email; without them, reminders are only logged.
        reminders = new ReminderService(EmailSenders.fromEnvironment());
        reminders.start();

        switchScene("/ui/booking_view.fxml", "Haircut Booking App", 850, 550);
        primaryStage.show();
    }

    @Override
    public void stop() {
        if (reminders != null) {
            reminders.stop();
        }
    }

    public void switchScene(String fxmlPath, String title, double width, double height) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
        Parent root = loader.load();
        primaryStage.setTitle(title);
        primaryStage.setScene(new Scene(root, width, height));
    }

    public static void main(String[] args) {
        launch(args);
    }
}