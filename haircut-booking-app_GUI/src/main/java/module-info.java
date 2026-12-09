module com.example.haircutbookingapp_gui {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.example.haircutbookingapp_gui to javafx.fxml;
    exports com.example.haircutbookingapp_gui;
}