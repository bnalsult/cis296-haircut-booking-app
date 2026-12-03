package app;

import database.DatabaseConnection;
import java.io.IOException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    private Stage primaryStage;

    @Override
    public void start(Stage primaryStage) throws IOException {
        this.primaryStage = primaryStage;
        DatabaseConnection.initialize();

        switchScene("/ui/booking_view.fxml", "Haircut Booking App", 850, 550);
        primaryStage.show();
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