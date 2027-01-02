package gui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class RoboLabyrinthApp extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        var url = RoboLabyrinthApp.class.getResource("RoboLabyrinthView.fxml");
        if (url == null) {
            throw new IllegalStateException("Não foi possível encontrar RoboLabyrinthView.fxml no classpath.");
        }
        FXMLLoader loader = new FXMLLoader(url);
        Scene scene = new Scene(loader.load(), 1120, 720);
        stage.setTitle("RoboLabyrinth — R9 (JavaFX + FXML)");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}