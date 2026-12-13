import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import java.io.IOException;

public class MainMenuController {

    @FXML private ToggleGroup timeToggleGroup;
    @FXML private VBox onlinePanel;
    @FXML private TextField ipTextField;
    @FXML private Label networkStatusLabel;
    @FXML private Button hostButton;
    @FXML private Button joinButton;
    @FXML private Button cancelNetworkButton;

    // Prvky pro vyber tematiky desky a sady figurek
    @FXML private ComboBox<ThemeManager.BoardTheme> boardThemeCombo;
    @FXML private ComboBox<ThemeManager.PieceSet> pieceSetCombo;
    @FXML private GridPane themePreviewGrid;

    private NetworkManager networkManager;

    @FXML
    public void initialize() {
        updateTimeButtonStyles();
        timeToggleGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null && oldVal != null) {
                oldVal.setSelected(true);
            }
            updateTimeButtonStyles();
        });

        initThemeSelector();

        // Pri navratu ze hry zpet do menu vrati pevne rozmery okna
        javafx.application.Platform.runLater(() -> {
            if (boardThemeCombo != null && boardThemeCombo.getScene() != null) {
                Stage stage = (Stage) boardThemeCombo.getScene().getWindow();
                if (stage != null) {
                    stage.setMaximized(false);
                    stage.setResizable(false);
                    stage.setMinWidth(0);
                    stage.setMinHeight(0);
                    stage.sizeToScene();
                    stage.centerOnScreen();
                }
            }
        });
    }

    // Inicializace vyberu barev sachovnice, sady figurek a ziveho nahledu
    private void initThemeSelector() {
        String comboStyle = "-fx-background-color: #302e2b; -fx-mark-color: #bababa; -fx-background-radius: 6; -fx-cursor: hand;";

        if (boardThemeCombo != null) {
            boardThemeCombo.getItems().setAll(ThemeManager.BoardTheme.values());
            boardThemeCombo.setValue(ThemeManager.getBoardTheme());
            boardThemeCombo.setStyle(comboStyle);
            setupComboCellColors(boardThemeCombo);
            boardThemeCombo.setOnAction(e -> {
                ThemeManager.setBoardTheme(boardThemeCombo.getValue());
                updateThemePreview();
            });
        }

        if (pieceSetCombo != null) {
            pieceSetCombo.getItems().setAll(ThemeManager.PieceSet.values());
            pieceSetCombo.setValue(ThemeManager.getPieceSet());
            pieceSetCombo.setStyle(comboStyle);
            setupComboCellColors(pieceSetCombo);
            pieceSetCombo.setOnAction(e -> {
                ThemeManager.setPieceSet(pieceSetCombo.getValue());
                updateThemePreview();
            });
        }

        updateThemePreview();
    }

    // Nastavi tmavy styl polozek v rozbalovacim seznamu ComboBoxu
    private <T> void setupComboCellColors(ComboBox<T> combo) {
        combo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.toString());
                setTextFill(Color.WHITE);
                setStyle("-fx-background-color: transparent; -fx-font-weight: bold;");
            }
        });
        combo.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.toString());
                setTextFill(Color.WHITE);
                setStyle(isSelected()
                        ? "-fx-background-color: #81b64c;"
                        : "-fx-background-color: #302e2b;");
            }
        });
    }

    // Vykresli maly 2x2 nahled zvolene desky a aktivni sady figurek primo v hlavnim menu
    private void updateThemePreview() {
        if (themePreviewGrid == null) return;
        themePreviewGrid.getChildren().clear();

        ThemeManager.BoardTheme theme = ThemeManager.getBoardTheme();
        double tileSize = 36;

        Image[][] previewImages = {
                {ThemeManager.loadPieceImage(false, "knight"), ThemeManager.loadPieceImage(false, "king")},
                {ThemeManager.loadPieceImage(true, "king"), ThemeManager.loadPieceImage(true, "knight")}
        };

        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 2; c++) {
                StackPane cell = new StackPane();
                cell.setPrefSize(tileSize, tileSize);
                String bg = (r + c) % 2 == 0 ? theme.getLightSquare() : theme.getDarkSquare();
                cell.setStyle("-fx-background-color: " + bg + ";");

                Image img = previewImages[r][c];
                if (img != null) {
                    ImageView iv = new ImageView(img);
                    iv.setFitWidth(tileSize * 0.82);
                    iv.setFitHeight(tileSize * 0.82);
                    iv.setPreserveRatio(true);
                    iv.setSmooth(true);
                    cell.getChildren().add(iv);
                }
                themePreviewGrid.add(cell, c, r);
            }
        }
    }

    // Zmena barvy tlacitek casu podle vyberu
    private void updateTimeButtonStyles() {
        for (Toggle toggle : timeToggleGroup.getToggles()) {
            ToggleButton btn = (ToggleButton) toggle;
            if (btn.isSelected()) {
                btn.setStyle("-fx-background-color: #81b64c; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 5; -fx-cursor: hand;");
            } else {
                btn.setStyle("-fx-background-color: #302e2b; -fx-text-fill: #bababa; -fx-font-weight: bold; -fx-background-radius: 5; -fx-cursor: hand;");
            }
        }
    }

    // Prepina stav tlacitek pri cekani na sitove spojeni
    private void setNetworkWaitingState(boolean waiting) {
        hostButton.setDisable(waiting);
        joinButton.setDisable(waiting);
        ipTextField.setDisable(waiting);
        cancelNetworkButton.setVisible(waiting);
        cancelNetworkButton.setManaged(waiting);
    }

    // Vrati vybrany cas v sekundach (0 = bez casu)
    private int getSelectedTimeSeconds() {
        Toggle selected = timeToggleGroup.getSelectedToggle();
        if (selected != null && selected.getUserData() != null) {
            return Integer.parseInt(selected.getUserData().toString());
        }
        return 0;
    }

    // Spusteni lokalni hry pro dva hrace na jednom PC
    @FXML
    private void onPlayOfflineClick(ActionEvent event) {
        if (networkManager != null) {
            networkManager.close();
            networkManager = null;
        }
        int timeSeconds = getSelectedTimeSeconds();
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        openGameScreen(stage, timeSeconds, false, true, null);
    }

    // Rozbaleni nebo skryti panelu pro online hru
    @FXML
    private void onToggleOnlinePanelClick() {
        boolean show = !onlinePanel.isVisible();
        onlinePanel.setVisible(show);
        onlinePanel.setManaged(show);
    }

    // Zruseni cekani na soupere nebo pripojovani
    @FXML
    private void onCancelNetworkClick() {
        if (networkManager != null) {
            networkManager.close();
            networkManager = null;
        }
        setNetworkWaitingState(false);
        networkStatusLabel.setTextFill(Color.web("#bababa"));
        networkStatusLabel.setText("Připojování zrušeno.");
    }

    // Vytvoreni hry jako Host (Bily hrac)
    @FXML
    private void onHostGameClick(ActionEvent event) {
        int timeSeconds = getSelectedTimeSeconds();
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();

        setNetworkWaitingState(true);
        networkStatusLabel.setTextFill(Color.web("#81b64c"));
        networkStatusLabel.setText("Čekám na připojení soupeře (port 5555)...");

        if (networkManager != null) networkManager.close();
        networkManager = new NetworkManager();

        networkManager.setOnError(err -> {
            setNetworkWaitingState(false);
            networkStatusLabel.setTextFill(Color.web("#e53935"));
            networkStatusLabel.setText(err);
        });

        networkManager.setOnConnected(() -> {
            networkManager.sendMessage("CONFIG " + timeSeconds);
            openGameScreen(stage, timeSeconds, true, true, networkManager);
        });

        networkManager.startHost(5555);
    }

    // Pripojeni k Hostovi jako Klient (Cerny hrac)
    @FXML
    private void onJoinGameClick(ActionEvent event) {
        String rawInput = ipTextField.getText().trim();
        if (rawInput.isEmpty()) {
            networkStatusLabel.setTextFill(Color.web("#e53935"));
            networkStatusLabel.setText("Zadej IP adresu hosta!");
            return;
        }

        // Rozdeleni IP a volitelneho portu (podporuje "127.0.0.1" i "127.0.0.1:5555")
        String hostIp = rawInput;
        int port = 5555;
        if (rawInput.contains(":")) {
            String[] parts = rawInput.split(":");
            hostIp = parts[0].trim();
            try {
                port = Integer.parseInt(parts[1].trim());
            } catch (NumberFormatException e) {
                networkStatusLabel.setTextFill(Color.web("#e53935"));
                networkStatusLabel.setText("Neplatný port za dvojtečkou!");
                return;
            }
        }

        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        setNetworkWaitingState(true);
        networkStatusLabel.setTextFill(Color.web("#81b64c"));
        networkStatusLabel.setText("Připojování k " + hostIp + ":" + port + "...");

        if (networkManager != null) networkManager.close();
        networkManager = new NetworkManager();

        networkManager.setOnError(err -> {
            setNetworkWaitingState(false);
            networkStatusLabel.setTextFill(Color.web("#e53935"));
            networkStatusLabel.setText(err);
        });

        networkManager.setOnMessageReceived(msg -> {
            if (msg.startsWith("CONFIG ")) {
                int hostTimeSeconds = Integer.parseInt(msg.split(" ")[1]);
                openGameScreen(stage, hostTimeSeconds, true, false, networkManager);
            }
        });

        networkManager.connectToHost(hostIp, port);
    }

// Prepnuti sceny na sachovnici a predani vsech parametru
    private void openGameScreen(Stage stage, int timeSeconds, boolean isOnline, boolean isLocalWhite, NetworkManager netManager) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/GameView.fxml"));
            Parent root = loader.load();

            GameController gameController = loader.getController();
            gameController.initGame(timeSeconds, isOnline, isLocalWhite, netManager);

            // Zjisteni vychozich rozmeru z FXML pro plynule skalovani
            root.applyCss();
            root.autosize();
            double baseWidth = Math.max(root.prefWidth(-1), root.getLayoutBounds().getWidth());
            double baseHeight = Math.max(root.prefHeight(-1), root.getLayoutBounds().getHeight());

            // Obaleni sceny, aby se pri zmenseni na 200x200 px obsah proporcionalne zmensil a neorezal
            javafx.scene.Group scaleGroup = new javafx.scene.Group(root);
            StackPane wrapper = new StackPane(scaleGroup);
            wrapper.setMinSize(0, 0);
            wrapper.setPrefSize(baseWidth, baseHeight);
            wrapper.setStyle("-fx-background-color: #262421;");

            var scaleBinding = javafx.beans.binding.Bindings.createDoubleBinding(() -> {
                if (wrapper.getWidth() <= 0 || wrapper.getHeight() <= 0) return 1.0;
                return Math.min(wrapper.getWidth() / baseWidth, wrapper.getHeight() / baseHeight);
            }, wrapper.widthProperty(), wrapper.heightProperty());

            root.scaleXProperty().bind(scaleBinding);
            root.scaleYProperty().bind(scaleBinding);

            stage.setScene(new Scene(wrapper));
            stage.setResizable(true);
            stage.setMinWidth(200);
            stage.setMinHeight(200);
            stage.sizeToScene();
            stage.centerOnScreen();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}