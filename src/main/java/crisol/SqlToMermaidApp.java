package crisol;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public class SqlToMermaidApp extends Application {

    private TextArea sqlInput;
    private TextArea mermaidOutput;
    private Label statsLabel;

    @Override
    public void start(Stage stage) {

        sqlInput = new TextArea();
        sqlInput.setPromptText("Pega aquí tu script PostgreSQL...");
        sqlInput.setWrapText(true);

        mermaidOutput = new TextArea();
        mermaidOutput.setPromptText("El diagrama Mermaid generado aparecerá aquí...");
        mermaidOutput.setEditable(false);
        mermaidOutput.setWrapText(true);

        statsLabel = new Label("Listo");

        ChoiceBox<String> diagramTypeChoice = new ChoiceBox<>(FXCollections.observableArrayList(
                "ER Diagram",
                "Flowchart",
                "Class Diagram"));
        diagramTypeChoice.setValue("ER Diagram");

        ChoiceBox<String> layoutDirectionChoice = new ChoiceBox<>(FXCollections.observableArrayList(
                "TB",
                "LR"));
        layoutDirectionChoice.setValue("TB");

        CheckBox hideJunctionCheck = new CheckBox("Ocultar tablas de unión");

        Button loadButton = new Button("Cargar SQL");
        loadButton.setStyle("-fx-font-size: 12; -fx-padding: 10;");

        Button generateButton = new Button("Generar Diagrama");
        generateButton.setStyle("-fx-font-size: 12; -fx-padding: 10;");

        Button copyButton = new Button("Copiar Mermaid");
        copyButton.setStyle("-fx-font-size: 12; -fx-padding: 10;");
        copyButton.setDisable(true);

        Button saveButton = new Button("Guardar .mmd");
        saveButton.setStyle("-fx-font-size: 12; -fx-padding: 10;");
        saveButton.setDisable(true);

        Button clearButton = new Button("Limpiar");
        clearButton.setStyle("-fx-font-size: 12; -fx-padding: 10;");

        loadButton.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Cargar archivo SQL");
            chooser.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("SQL Files", "*.sql", "*.txt"),
                    new FileChooser.ExtensionFilter("All Files", "*.*"));
            File file = chooser.showOpenDialog(stage);
            if (file != null) {
                try {
                    String content = Files.readString(file.toPath());
                    sqlInput.setText(content);
                    statsLabel.setText("✓ SQL cargado: " + file.getName());
                } catch (IOException ex) {
                    statsLabel.setText("✗ No se pudo cargar el archivo");
                }
            }
        });

        generateButton.setOnAction(e -> {
            String sql = sqlInput.getText();
            if (sql.trim().isEmpty()) {
                statsLabel.setText("⚠ Por favor, pega el script SQL");
                return;
            }

            try {
                ConversionResult result = SqlToMermaidConverter.convert(
                        sql,
                        diagramTypeChoice.getValue(),
                        layoutDirectionChoice.getValue(),
                        hideJunctionCheck.isSelected());

                mermaidOutput.setText(result.getMermaidDiagram());
                copyButton.setDisable(false);
                saveButton.setDisable(false);

                statsLabel.setText(String.format("✓ Generado: %d tablas, %d relaciones", 
                        result.getTableCount(), result.getRelationCount()));
            } catch (Exception ex) {
                mermaidOutput.setText("Error: " + ex.getMessage());
                statsLabel.setText("✗ Error en el parsing");
                copyButton.setDisable(true);
                saveButton.setDisable(true);
            }
        });

        copyButton.setOnAction(e -> {
            String content = mermaidOutput.getText();
            Clipboard clipboard = Clipboard.getSystemClipboard();
            ClipboardContent clipboardContent = new ClipboardContent();
            clipboardContent.putString(content);
            clipboard.setContent(clipboardContent);
            statsLabel.setText("✓ Copiado al portapapeles");
        });

        saveButton.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Guardar Mermaid");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Mermaid Files", "*.mmd", "*.md"));
            chooser.setInitialFileName("diagram.mmd");
            File file = chooser.showSaveDialog(stage);
            if (file != null) {
                try {
                    Files.writeString(file.toPath(), mermaidOutput.getText());
                    statsLabel.setText("✓ Guardado: " + file.getName());
                } catch (IOException ex) {
                    statsLabel.setText("✗ No se pudo guardar el archivo");
                }
            }
        });

        clearButton.setOnAction(e -> {
            sqlInput.clear();
            mermaidOutput.clear();
            statsLabel.setText("Listo");
            copyButton.setDisable(true);
            saveButton.setDisable(true);
        });

        HBox buttonBox = new HBox(10);
        buttonBox.setPadding(new Insets(10));
        buttonBox.getChildren().addAll(loadButton, generateButton, copyButton, saveButton, clearButton);

        HBox optionsBox = new HBox(10);
        optionsBox.setPadding(new Insets(10));
        optionsBox.getChildren().addAll(
                new Label("Tipo:"),
                diagramTypeChoice,
                new Label("Dirección:"),
                layoutDirectionChoice,
                hideJunctionCheck);

        VBox leftPanel = new VBox(10);
        leftPanel.setPadding(new Insets(10));
        leftPanel.getChildren().addAll(
                new Label("SQL Input:"),
                sqlInput);
        VBox.setVgrow(sqlInput, Priority.ALWAYS);

        VBox rightPanel = new VBox(10);
        rightPanel.setPadding(new Insets(10));
        rightPanel.getChildren().addAll(
                new Label("Mermaid Output:"),
                mermaidOutput);
        VBox.setVgrow(mermaidOutput, Priority.ALWAYS);

        SplitPane splitPane = new SplitPane();
        splitPane.getItems().addAll(leftPanel, rightPanel);
        splitPane.setDividerPositions(0.5);

        VBox mainPanel = new VBox(10);
        mainPanel.setPadding(new Insets(10));
        mainPanel.getChildren().addAll(buttonBox, optionsBox, splitPane);
        VBox.setVgrow(splitPane, Priority.ALWAYS);

        BorderPane root = new BorderPane();
        root.setCenter(mainPanel);
        root.setBottom(statsLabel);
        BorderPane.setMargin(statsLabel, new Insets(10));

        Scene scene = new Scene(root, 1400, 800);

        stage.setTitle("PostgreSQL to Mermaid Diagram Generator");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch();
    }
}