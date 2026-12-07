import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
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

            stage.setScene(new Scene(root));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}