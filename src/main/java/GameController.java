import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class GameController {

    // Prvky napojene z GameView.fxml (Scene Builder) podle fx:id
    @FXML private StackPane boardContainer;
    @FXML private HBox topPlayerBox;
    @FXML private HBox bottomPlayerBox;
    @FXML private Label statusLabel;
    @FXML private Button resignButton;
    @FXML private Button soundToggleButton;
    @FXML private ListView<String> moveHistoryList;

    @FXML private Label blackTimerLabel;
    @FXML private Label whiteTimerLabel;

    @FXML private Button firstMoveBtn;
    @FXML private Button prevMoveBtn;
    @FXML private Button nextMoveBtn;
    @FXML private Button lastMoveBtn;

    // Zakladni rozmery desky (sirka okraje se souradnicemi a pocet policek 8x8)
    private static final int BORDER_SIZE = 28;
    private static final int BOARD_SIZE = 8;
    private double currentTileSize = 75;

    private GridPane grid;
    private Pane promotionOverlay; // pruhledna vrstva pres desku pri promene pesce
    private Pane vfxOverlay; // pruhledna efektova vrstva pres desku (napr. mat)
    private ParallelTransition checkmateAnimation;
    private final Random vfxRandom = new Random();
    private final SoundManager soundManager = new SoundManager();
    private final List<Label> colLabels = new ArrayList<>(); // seznam popisku A-H pro zmenu velikosti
    private final List<Label> rowLabels = new ArrayList<>(); // seznam popisku 8-1 pro zmenu velikosti
    private final List<Label> topColLabels = new ArrayList<>();
    private final List<Label> bottomColLabels = new ArrayList<>();
    private final List<Label> leftRowLabels = new ArrayList<>();
    private final List<Label> rightRowLabels = new ArrayList<>();

    // Obrazek tecky pro vykresleni moznych tahu (nacteny jednou pri startu)
    private final javafx.scene.image.Image moveDotImage =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/moveDot.png"));

    // Ikony zvuku
    private final javafx.scene.image.Image soundOnImage =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/soundON.png"));
    private final javafx.scene.image.Image soundOffImage =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/soundOFF.png"));
    private ImageView soundIconView;

    // Cache obrazku figurek pro aktualni partii (zabranuje opakovanemu nacitani pri kazdem kliknuti)
    private final Map<String, javafx.scene.image.Image> pieceImageCache = new HashMap<>();

    // Ikony vysledku partie (L = bily kral, D = cerny kral)
    private final javafx.scene.image.Image winIcon =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/icons/winIcon.png"));
    private final javafx.scene.image.Image mateIconL =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/icons/mateIconL.png"));
    private final javafx.scene.image.Image mateIconD =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/icons/mateIconD.png"));
    private final javafx.scene.image.Image drawIconL =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/icons/drawIconL.png"));
    private final javafx.scene.image.Image drawIconD =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/icons/drawIconD.png"));
    private final javafx.scene.image.Image resignIconL =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/icons/resignIconL.png"));
    private final javafx.scene.image.Image resignIconD =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/icons/resignIconD.png"));

    private javafx.scene.image.Image whiteKingEndIcon = null;
    private javafx.scene.image.Image blackKingEndIcon = null;


    // Stav hry a pamet sachovnice
    private boolean isOnMove = true; // true = hraje bily, false = hraje cerny
    private boolean boardFlipped = false; // true = cerny dole (u lokalni hry dle tahu, u online hry dle barvy hrace)
    private boolean gameOver;
    private boolean resign = false;
    private final Piece[][] boardState = new Piece[BOARD_SIZE][BOARD_SIZE]; // logicka data (kde jaka figurka stoji)
    private final StackPane[][] squarePanes = new StackPane[BOARD_SIZE][BOARD_SIZE]; // graficka policka na obrazovce
    private boolean[][] legalHighlights = new boolean[BOARD_SIZE][BOARD_SIZE]; // mapa povolenych tahu (true = tecka)
    private boolean[][] captureHighlights = new boolean[BOARD_SIZE][BOARD_SIZE]; // mapa brani (true = vetsi krouzek)
    private int selectedRow = -1; // -1 znamena, ze neni vybrana zadna figurka
    private int selectedCol = -1;

    // Hlida, jestli se kral nebo veze uz pohnuly (kvuli rosade)
    private boolean whiteKingSideCastle = true;
    private boolean whiteQueenSideCastle = true;
    private boolean blackKingSideCastle = true;
    private boolean blackQueenSideCastle = true;

    // Souradnice pole preskoceneho pescem o 2 pole (kvuli brani mimochodem)
    private int enPassantRow = -1;
    private int enPassantCol = -1;

    // Historie tahu pro vypis a vysledek partie
    private final List<String> sanMoves = new ArrayList<>();
    private String gameResult = "*";

    // Pocet vyskytu jednotlivych pozic v partii (kvuli remize trojim opakovanim)
    private final Map<String, Integer> positionCounts = new HashMap<>();

    // Snimek jedne pozice v historii partie (pro posouvani sipkami)
    private static class BoardSnapshot {
        final Piece[][] board;
        final boolean whiteToMove;
        final int lastStartRow, lastStartCol, lastTargetRow, lastTargetCol;

        BoardSnapshot(Piece[][] board, boolean whiteToMove, int sRow, int sCol, int tRow, int tCol) {
            this.board = board;
            this.whiteToMove = whiteToMove;
            this.lastStartRow = sRow;
            this.lastStartCol = sCol;
            this.lastTargetRow = tRow;
            this.lastTargetCol = tCol;
        }
    }

    private final List<BoardSnapshot> historySnapshots = new ArrayList<>();
    private int viewIndex = 0; // Index aktualne zobrazene pozice v historii

    // Casomira a online rezim
    private int whiteTimeSeconds;
    private int blackTimeSeconds;
    private boolean hasTimeLimit = false;
    private Timeline chessClock;

    private boolean isOnline = false;
    private boolean isLocalPlayerWhite = true;
    private NetworkManager networkManager;


    // Spusti se automaticky hned po nacteni GameView.fxml
    @FXML
    public void initialize() {
        initializeBoardData();
        buildChessGrid();

        // Vlozeni hotove sachovnice a efektove vrstvy do leveho kontejneru ze Scene Builderu
        vfxOverlay = new Pane();
        vfxOverlay.setMouseTransparent(true);
        vfxOverlay.setPickOnBounds(false);
        boardContainer.getChildren().addAll(grid, vfxOverlay);

        // Posluchace na zmenu sirky a vysky okna -> automaticky prepocita velikost desky
        boardContainer.widthProperty().addListener((obs, oldVal, newVal) -> {
            clearCheckmateVfx();
            resizeBoard();
        });
        boardContainer.heightProperty().addListener((obs, oldVal, newVal) -> {
            clearCheckmateVfx();
            resizeBoard();
        });

        // Vychozi skryti casomir (zobrazi se v initGame, pokud je zvolen casovy limit)
        if (blackTimerLabel != null && whiteTimerLabel != null) {
            blackTimerLabel.setVisible(false);
            blackTimerLabel.setManaged(false);
            whiteTimerLabel.setVisible(false);
            whiteTimerLabel.setManaged(false);
        }

        // Napojeni klavesovych sipek doleva/doprava na krokovani historie
        boardContainer.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                newScene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
                    if (event.getCode() == KeyCode.LEFT) {
                        onPrevMoveClick();
                        event.consume();
                    } else if (event.getCode() == KeyCode.RIGHT) {
                        onNextMoveClick();
                        event.consume();
                    }
                });
            }
        });

        updateSoundButtonText();
        resetPositionHistory();
        resetHistoryWithCurrentBoard();
        refreshBoard();
        updateGameStatus();
    }

    // Inicializace hry podle nastaveni z MainMenu
    public void initGame(int timeSeconds, boolean isOnline, boolean isLocalPlayerWhite, NetworkManager networkManager) {
        this.isOnline = isOnline;
        this.isLocalPlayerWhite = isLocalPlayerWhite;
        this.networkManager = networkManager;
        pieceImageCache.clear();
        clearCheckmateVfx();
        updateBoardFlipState();
        refreshBoard();

        if (timeSeconds > 0) {
            this.hasTimeLimit = true;
            this.whiteTimeSeconds = timeSeconds;
            this.blackTimeSeconds = timeSeconds;
            blackTimerLabel.setVisible(true);
            blackTimerLabel.setManaged(true);
            whiteTimerLabel.setVisible(true);
            whiteTimerLabel.setManaged(true);
            updateTimerLabels();
            startChessClock();
        } else {
            this.hasTimeLimit = false;
            blackTimerLabel.setVisible(false);
            blackTimerLabel.setManaged(false);
            whiteTimerLabel.setVisible(false);
            whiteTimerLabel.setManaged(false);
        }

        if (isOnline && networkManager != null) {
            // Pripojeni posluchacu pro prichozi tahy a odpojeni soupere
            networkManager.setOnMessageReceived(this::handleNetworkMessage);
            networkManager.setOnDisconnected(this::handleOpponentDisconnected);
            resignButton.setText("Vzdát se");
            updateGameStatus();
        }
    }

    // Inicializace hry z vlastni pozice vytvorene v Editoru pozice
    public void initCustomGame(Piece[][] customBoard, boolean whiteToMove,
                               boolean wKingCastle, boolean wQueenCastle,
                               boolean bKingCastle, boolean bQueenCastle,
                               int timeSeconds) {
        for (int r = 0; r < BOARD_SIZE; r++) {
            System.arraycopy(customBoard[r], 0, boardState[r], 0, BOARD_SIZE);
        }
        this.isOnMove = whiteToMove;
        this.whiteKingSideCastle = wKingCastle;
        this.whiteQueenSideCastle = wQueenCastle;
        this.blackKingSideCastle = bKingCastle;
        this.blackQueenSideCastle = bQueenCastle;
        this.enPassantRow = -1;
        this.enPassantCol = -1;
        this.gameOver = false;
        this.resign = false;
        this.whiteKingEndIcon = null;
        this.blackKingEndIcon = null;

        sanMoves.clear();
        moveHistoryList.getItems().clear();
        clearSelection();
        clearCheckmateVfx();
        resetPositionHistory();
        resetHistoryWithCurrentBoard();

        initGame(timeSeconds, false, true, null);
        updateBoardFlipState();
        refreshBoard();
        updateGameStatus();
    }

    // Zpracovani zprav prichazejicich ze site od soupere
    private void handleNetworkMessage(String message) {
        if (message.startsWith("MOVE ")) {
            String[] parts = message.split(" ");
            int startRow = Integer.parseInt(parts[1]);
            int startCol = Integer.parseInt(parts[2]);
            int targetRow = Integer.parseInt(parts[3]);
            int targetCol = Integer.parseInt(parts[4]);
            String promotion = parts.length > 5 ? parts[5] : null;

            // Provedeme souperuv tah na desce (false = neposilat znovu po siti)
            playMove(startRow, startCol, targetRow, targetCol, promotion, false);
        } else if (message.equals("RESIGN")) {
            gameOver = true;
            if (chessClock != null) chessClock.stop();
            jumpToLatestSnapshot();
            gameResult = isLocalPlayerWhite ? "1-0" : "0-1";
            setWinLossIcons(isLocalPlayerWhite, resignIconL, resignIconD);
            statusLabel.setText("Soupeř se vzdal! Vyhrál jsi.");
            resignButton.setDisable(true);
            refreshBoard();
        } else if (message.equals("LEAVE")) {
            handleOpponentDisconnected();
        }
    }

    // Ukonci hru, pokud souper zavrel aplikaci nebo odesel do menu
    private void handleOpponentDisconnected() {
        if (gameOver) return;
        gameOver = true;
        if (chessClock != null) chessClock.stop();
        closePromotionMenu();
        jumpToLatestSnapshot();
        gameResult = isLocalPlayerWhite ? "1-0" : "0-1";
        setWinLossIcons(isLocalPlayerWhite, resignIconL, resignIconD);
        statusLabel.setText("Soupeř opustil hru! Vyhrál jsi.");
        resignButton.setDisable(true);
        refreshBoard();
    }

    // Spusteni vterinoveho odpoctu casu
    private void startChessClock() {
        if (chessClock != null) {
            chessClock.stop();
        }
        chessClock = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (gameOver) {
                chessClock.stop();
                return;
            }

            if (isOnMove) {
                whiteTimeSeconds--;
                if (whiteTimeSeconds <= 0) {
                    whiteTimeSeconds = 0;
                    updateTimerLabels();
                    handleTimeOut(true);
                    return;
                }
            } else {
                blackTimeSeconds--;
                if (blackTimeSeconds <= 0) {
                    blackTimeSeconds = 0;
                    updateTimerLabels();
                    handleTimeOut(false);
                    return;
                }
            }
            updateTimerLabels();
        }));
        chessClock.setCycleCount(Timeline.INDEFINITE);
        chessClock.play();
    }

    // Aktualizace textu a zvyrazneni aktivnich hodin
    private void updateTimerLabels() {
        whiteTimerLabel.setText(formatTime(whiteTimeSeconds));
        blackTimerLabel.setText(formatTime(blackTimeSeconds));

        if (isOnMove) {
            whiteTimerLabel.setStyle("-fx-background-color: #81b64c; -fx-background-radius: 6; -fx-padding: 6 14 6 14;");
            whiteTimerLabel.setTextFill(Color.WHITE);
            blackTimerLabel.setStyle("-fx-background-color: #262421; -fx-background-radius: 6; -fx-padding: 6 14 6 14;");
            blackTimerLabel.setTextFill(Color.web("#bababa"));
        } else {
            blackTimerLabel.setStyle("-fx-background-color: #81b64c; -fx-background-radius: 6; -fx-padding: 6 14 6 14;");
            blackTimerLabel.setTextFill(Color.WHITE);
            whiteTimerLabel.setStyle("-fx-background-color: #262421; -fx-background-radius: 6; -fx-padding: 6 14 6 14;");
            whiteTimerLabel.setTextFill(Color.web("#bababa"));
        }
    }

    // Prevod sekund na format MM:SS
    private String formatTime(int totalSeconds) {
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    // Konec hry pri vyprseni casu
    private void handleTimeOut(boolean whiteRanOut) {
        gameOver = true;
        if (chessClock != null) chessClock.stop();
        jumpToLatestSnapshot();
        gameResult = whiteRanOut ? "0-1" : "1-0";
        setWinLossIcons(!whiteRanOut, resignIconL, resignIconD);
        statusLabel.setText(whiteRanOut ? "Čas vypršel! Vyhrál Černý." : "Čas vypršel! Vyhrál Bílý.");
        resignButton.setDisable(true);
        refreshBoard();
    }


    // Vytvori mrizku 10x10 (uprostred 8x8 policka a po obvodu listy se souradnicemi)
    private void buildChessGrid() {
        grid = new GridPane();
        grid.setAlignment(Pos.CENTER);

        String borderStyle = "-fx-background-color: #262421; -fx-text-fill: #bababa;";

        // 4 rohove ctverecky okraje
        int[][] corners = {{0, 0}, {BOARD_SIZE + 1, 0}, {0, BOARD_SIZE + 1}, {BOARD_SIZE + 1, BOARD_SIZE + 1}};
        for (int[] c : corners) {
            Pane corner = new Pane();
            corner.setPrefSize(BORDER_SIZE, BORDER_SIZE);
            corner.setStyle(borderStyle);
            grid.add(corner, c[0], c[1]);
        }

        // Popisky sloupcu (A - H) nahore i dole pomoci ASCII kodu znaku 'A'
        for (int col = 0; col < BOARD_SIZE; col++) {
            String letter = String.valueOf((char) ('A' + col));
            Label topLbl = createCoordinateLabel(letter, borderStyle);
            Label botLbl = createCoordinateLabel(letter, borderStyle);
            topColLabels.add(topLbl);
            bottomColLabels.add(botLbl);
            colLabels.add(topLbl);
            colLabels.add(botLbl);
            grid.add(topLbl, col + 1, 0);
            grid.add(botLbl, col + 1, BOARD_SIZE + 1);
        }

        // Popisky radku (8 - 1) nalevo i napravo
        for (int row = 0; row < BOARD_SIZE; row++) {
            String number = String.valueOf(8 - row);
            Label leftLbl = createCoordinateLabel(number, borderStyle);
            Label rightLbl = createCoordinateLabel(number, borderStyle);
            leftRowLabels.add(leftLbl);
            rightRowLabels.add(rightLbl);
            rowLabels.add(leftLbl);
            rowLabels.add(rightLbl);
            grid.add(leftLbl, 0, row + 1);
            grid.add(rightLbl, BOARD_SIZE + 1, row + 1);
        }

        // Vygenerovani 64 hracich policek a ulozeni do pole i do mrizky
        for (int visRow = 0; visRow < BOARD_SIZE; visRow++) {
            for (int visCol = 0; visCol < BOARD_SIZE; visCol++) {
                StackPane square = createSquare(visRow, visCol);
                squarePanes[visRow][visCol] = square;
                grid.add(square, visCol + 1, visRow + 1);
            }
        }
    }


    // Dynamicky prepocet velikosti sachovnice podle velikosti okna
    private void resizeBoard() {
        closePromotionMenu();
        double available = Math.min(boardContainer.getWidth() - 40, boardContainer.getHeight() - 8);
        if (available <= 100) return;

        currentTileSize = (available - (BORDER_SIZE * 2)) / BOARD_SIZE;

        // Zarovnani horniho a dolniho panelu hrace na stejnou sirku jako ma sachovnice
        double exactBoardWidth = (currentTileSize * BOARD_SIZE) + (BORDER_SIZE * 2);
        if (topPlayerBox != null) {
            topPlayerBox.setPrefWidth(exactBoardWidth);
            topPlayerBox.setMaxWidth(exactBoardWidth);
        }
        if (bottomPlayerBox != null) {
            bottomPlayerBox.setPrefWidth(exactBoardWidth);
            bottomPlayerBox.setMaxWidth(exactBoardWidth);
        }

        for (Label l : colLabels) l.setPrefWidth(currentTileSize);
        for (Label l : rowLabels) l.setPrefHeight(currentTileSize);

        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                squarePanes[r][c].setPrefSize(currentTileSize, currentTileSize);
                if (!squarePanes[r][c].getChildren().isEmpty()
                        && squarePanes[r][c].getChildren().get(0) instanceof ImageView iv) {
                    iv.setFitWidth(currentTileSize * 0.85);
                    iv.setFitHeight(currentTileSize * 0.85);
                }
                if (gameOver && squarePanes[r][c].getChildren().size() > 1
                        && squarePanes[r][c].getChildren().get(1) instanceof ImageView badgeIv) {
                    badgeIv.setFitWidth(currentTileSize * 0.38);
                    badgeIv.setFitHeight(currentTileSize * 0.38);
                }
            }
        }
    }


    // Prepinani zvuku (mute / unmute) - lze napojit na tlacitko v GameView.fxml pres onAction="#onToggleSoundClick"
    @FXML
    private void onToggleSoundClick() {
        soundManager.setEnabled(!soundManager.isEnabled());
        updateSoundButtonText();
        if (soundManager.isEnabled()) {
            soundManager.play(SoundManager.SoundType.MOVE);
        }
    }

    private void updateSoundButtonText() {
        if (soundToggleButton != null) {
            if (soundIconView == null) {
                soundIconView = new ImageView();
                soundIconView.setFitWidth(26);
                soundIconView.setFitHeight(26);
                soundIconView.setPreserveRatio(true);
                soundIconView.setSmooth(true);
                soundToggleButton.setGraphic(soundIconView);
                soundToggleButton.setText("");
            }
            soundIconView.setImage(soundManager.isEnabled() ? soundOnImage : soundOffImage);
        }
    }


    // Tlacitko vzdat se -> ukonci hru a vyhodnoti viteze
    @FXML
    private void onResignClick() {
        if (gameOver) return;
        if (chessClock != null) chessClock.stop();
        jumpToLatestSnapshot();

        if (isOnline) {
            gameOver = true;
            gameResult = isLocalPlayerWhite ? "0-1" : "1-0";
            setWinLossIcons(!isLocalPlayerWhite, resignIconL, resignIconD);
            statusLabel.setText("Vzdal ses! Vyhrál soupeř.");
            resignButton.setDisable(true);
            refreshBoard();
            if (networkManager != null) {
                networkManager.sendMessage("RESIGN");
            }
        } else {
            resign = true;
            updateGameStatus();
        }
    }


    // Tlacitko zpet do hlavniho menu -> zastavi cas, zavre sit a nacte MainMenu.fxml
    @FXML
    private void onBackToMenuClick() throws Exception {
        clearCheckmateVfx();
        if (chessClock != null) chessClock.stop();
        if (networkManager != null) {
            if (isOnline && !gameOver) {
                networkManager.sendMessage("LEAVE");
            }
            networkManager.close();
        }

        Parent root = FXMLLoader.load(getClass().getResource("/MainMenu.fxml"));
        Stage stage = (Stage) boardContainer.getScene().getWindow();
        stage.setScene(new Scene(root));
    }


    // ===============================
    //  NAVIGACE V HISTORII TAHU
    // ===============================

    @FXML
    private void onFirstMoveClick() {
        goToHistoryIndex(0);
    }

    @FXML
    private void onPrevMoveClick() {
        goToHistoryIndex(viewIndex - 1);
    }

    @FXML
    private void onNextMoveClick() {
        goToHistoryIndex(viewIndex + 1);
    }

    @FXML
    private void onLastMoveClick() {
        goToHistoryIndex(historySnapshots.size() - 1);
    }

    private void goToHistoryIndex(int newIndex) {
        if (historySnapshots.isEmpty()) return;
        int clamped = Math.max(0, Math.min(historySnapshots.size() - 1, newIndex));
        if (clamped == viewIndex) return;

        viewIndex = clamped;
        clearSelection();
        refreshBoard();
        updateHistoryNavButtons();

        // Oznaci odpovidajici radek v seznamu tahu napravo
        if (viewIndex == 0) {
            moveHistoryList.getSelectionModel().clearSelection();
        } else {
            int listRow = (viewIndex - 1) / 2;
            if (listRow < moveHistoryList.getItems().size()) {
                moveHistoryList.getSelectionModel().select(listRow);
                moveHistoryList.scrollTo(listRow);
            }
        }
    }

    private void jumpToLatestSnapshot() {
        if (!historySnapshots.isEmpty() && viewIndex != historySnapshots.size() - 1) {
            viewIndex = historySnapshots.size() - 1;
            clearSelection();
            refreshBoard();
            updateHistoryNavButtons();
        }
    }

    private boolean isViewingHistory() {
        return !historySnapshots.isEmpty() && viewIndex < historySnapshots.size() - 1;
    }

    private void updateHistoryNavButtons() {
        if (firstMoveBtn == null) return;
        boolean atStart = viewIndex <= 0;
        boolean atEnd = viewIndex >= historySnapshots.size() - 1;
        firstMoveBtn.setDisable(atStart);
        prevMoveBtn.setDisable(atStart);
        nextMoveBtn.setDisable(atEnd);
        lastMoveBtn.setDisable(atEnd);
    }

    private void resetHistoryWithCurrentBoard() {
        historySnapshots.clear();
        historySnapshots.add(new BoardSnapshot(copyBoard(boardState), isOnMove, -1, -1, -1, -1));
        viewIndex = 0;
        updateHistoryNavButtons();
    }

    // Rychla kopie referenci na figurky v poli (bez opetovneho nacitani PNG z disku)
    private Piece[][] copyBoard(Piece[][] source) {
        Piece[][] copy = new Piece[BOARD_SIZE][BOARD_SIZE];
        for (int r = 0; r < BOARD_SIZE; r++) {
            System.arraycopy(source[r], 0, copy[r], 0, BOARD_SIZE);
        }
        return copy;
    }


    // ===============================
    //  LOGIKA HRY
    // ===============================

    // Zakladni rozestaveni figurek na zacatku partie (false = cerny, true = bily)
    private void initializeBoardData() {

        // tmave figurky nahore (radek 0)
        boardState[0][0] = new Rook(false);
        boardState[0][1] = new Knight(false);
        boardState[0][2] = new Bishop(false);
        boardState[0][3] = new Queen(false);
        boardState[0][4] = new King(false);
        boardState[0][5] = new Bishop(false);
        boardState[0][6] = new Knight(false);
        boardState[0][7] = new Rook(false);

        // pesci pro obe strany (radek 1 a 6)
        for (int col = 0; col < BOARD_SIZE; col++) {
            boardState[1][col] = new Pawn(false);
            boardState[6][col] = new Pawn(true);
        }

        // svetle figurky dole (radek 7)
        boardState[7][0] = new Rook(true);
        boardState[7][1] = new Knight(true);
        boardState[7][2] = new Bishop(true);
        boardState[7][3] = new Queen(true);
        boardState[7][4] = new King(true);
        boardState[7][5] = new Bishop(true);
        boardState[7][6] = new Knight(true);
        boardState[7][7] = new Rook(true);
    }

    // Vytvori jedno klikaci policko StackPane (reaguje okamzite pri stisku tlacitka mysi)
    private StackPane createSquare(int visualRow, int visualCol) {
        StackPane square = new StackPane();
        square.setPrefSize(currentTileSize, currentTileSize);
        square.setAlignment(Pos.CENTER);
        square.setOnMousePressed(event -> {
            if (event.isPrimaryButtonDown()) {
                int logicalRow = toLogicalRow(visualRow);
                int logicalCol = toLogicalCol(visualCol);
                handleSquareClick(logicalRow, logicalCol);
            }
        });
        return square;
    }


    // Hlavni logika po kliknuti na jakekoliv policko
    private void handleSquareClick(int row, int col) {
        // Kdyz uz skoncila hra, prohlizime historii nebo je otevrena nabidka promeny pesce, klikani ignorujeme
        if (gameOver || promotionOverlay != null || isViewingHistory()) return;

        // V online rezimu muze klikat jen hrac, ktery je prave na tahu
        if (isOnline && isOnMove != isLocalPlayerWhite) return;

        Piece clickedPiece = boardState[row][col];
        // Kliknuti na vlastni figurku -> vybereme ji, nebo odznacime pokud uz vybrana byla
        if (clickedPiece != null && clickedPiece.isWhite() == isOnMove) {
            if (row == selectedRow && col == selectedCol) {
                clearSelection();
                refreshBoard();
            } else {
                selectPiece(row, col);
            }
            return;
        }

        // Kliknuti na prazdne pole nebo souperovu figurku bez predchoziho vyberu nedela nic
        if (selectedRow == -1) return;

        Piece movingPiece = boardState[selectedRow][selectedCol];
        // Kontrola, jestli je tah na cilove pole podle pravidel
        if (isLegalMove(selectedRow, selectedCol, row, col, isOnMove)) {
            // Dosel pesec na konec sachovnice (radek 0 pro bileho, 7 pro cerneho)? -> Otevreme menu promeny
            if (movingPiece instanceof Pawn && row == (movingPiece.isWhite() ? 0 : 7)) {
                showPromotionMenu(selectedRow, selectedCol, row, col, movingPiece.isWhite());
            } else {
                playMove(selectedRow, selectedCol, row, col, null, true);
            }
        } else {
            // Tah neni povoleny -> zrusime vyber
            clearSelection();
            refreshBoard();
        }
    }


    // Oznaci figurku a ulozi si vsechny jeji povolene tahy do zvyraznovacich poli
    private void selectPiece(int row, int col) {
        clearSelection();
        selectedRow = row;
        selectedCol = col;

        for (int[] move : getLegalMoves(row, col, isOnMove)) {
            int targetRow = move[0];
            int targetCol = move[1];
            legalHighlights[targetRow][targetCol] = true;
            // Zjistime, jestli na tom policku bereme souperovu figurku (nebo jde o en passant)
            captureHighlights[targetRow][targetCol] = boardState[targetRow][targetCol] != null
                    || isEnPassantMove(row, col, targetRow, targetCol);
        }
        refreshBoard();
    }


    // Vymaze vyber figurky i vsechny tecky povolenych tahu
    private void clearSelection() {
        selectedRow = -1;
        selectedCol = -1;
        legalHighlights = new boolean[BOARD_SIZE][BOARD_SIZE];
        captureHighlights = new boolean[BOARD_SIZE][BOARD_SIZE];
    }

    // Provede tah, upravi stav desky, prepne hrace a pripadne odesle tah po siti
    private void playMove(int startRow, int startCol, int targetRow, int targetCol, String promotion, boolean sendOverNetwork) {
        Piece movingPiece = boardState[startRow][startCol];
        Piece capturedPiece = boardState[targetRow][targetCol];
        boolean enPassantCapture = isEnPassantMove(startRow, startCol, targetRow, targetCol);
        boolean wasCapture = capturedPiece != null || enPassantCapture;
        boolean castling = isCastlingMove(movingPiece, startRow, startCol, targetRow, targetCol);

        // Sestaveni sachoveho zapisu tahu jeste pred zmenou pozic na desce
        String moveNotation = buildSanNotation(movingPiece, startRow, startCol, targetRow, targetCol,
                wasCapture, castling, promotion);

        // Kdyz byla sebrana vez, odebere se ji pravo na rosadu
        if (capturedPiece instanceof Rook) {
            revokeRookCastleRight(capturedPiece.isWhite(), targetRow, targetCol);
        }
        // Pri brani mimochodem smazeme souperova pesce stojiciho vedle
        if (enPassantCapture) {
            boardState[startRow][targetCol] = null;
        }

        // Pohyb kralem nebo vezi rusi pravo na rosadu
        if (movingPiece instanceof King) {
            revokeKingCastleRights(movingPiece.isWhite());
        } else if (movingPiece instanceof Rook) {
            revokeRookCastleRight(movingPiece.isWhite(), startRow, startCol);
        }

        // Samotny presun figurky na nove pole
        boardState[targetRow][targetCol] = movingPiece;
        boardState[startRow][startCol] = null;

        // Pri rosade musime presunout i prislusnou vez vedle krale
        if (castling) {
            int rookStartCol = targetCol == 6 ? 7 : 0;
            int rookTargetCol = targetCol == 6 ? 5 : 3;
            boardState[targetRow][rookTargetCol] = boardState[targetRow][rookStartCol];
            boardState[targetRow][rookStartCol] = null;
        }

        // Promena pesce na konci desky za zvolenou figurku
        if (movingPiece instanceof Pawn && (targetRow == 0 || targetRow == 7)) {
            boardState[targetRow][targetCol] = createPromotedPiece(promotion, movingPiece.isWhite());
        }

        // Kdyz pesec skocil o 2 pole vpred, ulozime preskocene pole pro brani mimochodem v dalsim tahu
        if (movingPiece instanceof Pawn && Math.abs(targetRow - startRow) == 2) {
            enPassantRow = (startRow + targetRow) / 2;
            enPassantCol = startCol;
        } else {
            enPassantRow = -1;
            enPassantCol = -1;
        }

        // Predani tahu souperi, zaznam pozice, ulozeni snimku historie, prekresleni desky a kontrola sachu/matu
        isOnMove = !isOnMove;
        updateBoardFlipState();
        clearSelection();
        recordCurrentPosition();

        historySnapshots.add(new BoardSnapshot(
                copyBoard(boardState), isOnMove, startRow, startCol, targetRow, targetCol));
        viewIndex = historySnapshots.size() - 1;
        updateHistoryNavButtons();

        updateGameStatus();
        refreshBoard();

        if (hasTimeLimit) {
            updateTimerLabels();
        }

        boolean nowInCheck = isInCheck(isOnMove);
        boolean checkmateNow = gameOver && nowInCheck;

        // Pridani znaku sachu (+) nebo matu (#) a zapis do praveho panelu
        if (checkmateNow) {
            moveNotation += "#";
        } else if (nowInCheck) {
            moveNotation += "+";
        }
        recordMoveInHistory(moveNotation);

        // Zvukovy efekt podle vysledku tahu (mat > sach > rosada > sebrani > bezny tah)
        if (checkmateNow) {
            soundManager.play(SoundManager.SoundType.MATE);
        } else if (nowInCheck) {
            soundManager.play(SoundManager.SoundType.CHECK);
        } else if (castling) {
            soundManager.play(SoundManager.SoundType.CASTLE);
        } else if (wasCapture) {
            soundManager.play(SoundManager.SoundType.CAPTURE);
        } else {
            soundManager.play(SoundManager.SoundType.MOVE);
        }

        // Odeslani tahu souperi v online rezimu
        if (isOnline && sendOverNetwork && networkManager != null) {
            String msg = "MOVE " + startRow + " " + startCol + " " + targetRow + " " + targetCol
                    + (promotion != null ? " " + promotion : "");
            networkManager.sendMessage(msg);
        }
    }

    // Prevede souradnice tahu do standardni sachove notace (napr. e4, Nf3, O-O)
    private String buildSanNotation(Piece piece, int sRow, int sCol, int tRow, int tCol,
                                    boolean isCapture, boolean isCastling, String promotion) {
        if (isCastling) {
            return tCol == 6 ? "O-O" : "O-O-O";
        }
        // Prevod souradnic pole na sachovy nazev (sloupec a-h, radek 8-1)
        String targetSquare = "" + (char) ('a' + tCol) + (8 - tRow);
        if (piece instanceof Pawn) {
            String prefix = isCapture ? ((char) ('a' + sCol)) + "x" : "";
            String promo = promotion != null ? "=" + promotion.charAt(0) : "";
            return prefix + targetSquare + promo;
        }

        // Urceni pismene figurky podle jeji tridy pomoci moderniho switche
        String pieceLetter = switch (piece) {
            case Knight k -> "K";
            case Queen q -> "Q";
            case Bishop b -> "B";
            case Rook r -> "R";
            default -> "K";
        };

        return pieceLetter + (isCapture ? "x" : "") + targetSquare;
    }

    // Zapise tah do seznamu v pravem panelu (sdruzuje bily a cerny tah na jeden radek)
    private void recordMoveInHistory(String san) {
        sanMoves.add(san);
        int moveNumber = (sanMoves.size() + 1) / 2;
        if (sanMoves.size() % 2 == 1) {
            // Lichy tah = tah bileho -> vytvori novy ocislovany radek
            moveHistoryList.getItems().add(moveNumber + ". " + san);
        } else {
            // Sudy tah = tah cerneho -> dopise ho na konec posledniho radku
            int lastIdx = moveHistoryList.getItems().size() - 1;
            String prev = moveHistoryList.getItems().get(lastIdx);
            moveHistoryList.getItems().set(lastIdx, prev + "   " + san);
        }
        moveHistoryList.scrollTo(moveHistoryList.getItems().size() - 1); // odroluje na posledni tah
    }


    // Zobrazi plovouci dropdown menu pro vyber figurky pri promene pesce (styl Chess.com)
    private void showPromotionMenu(int startRow, int startCol, int targetRow, int targetCol, boolean white) {
        closePromotionMenu();

        // Pruhledna vrstva pres celou sachovnici (kliknuti mimo menu vyber zrusi)
        promotionOverlay = new Pane();
        promotionOverlay.setOnMouseClicked(e -> closePromotionMenu());

        // Bily ma nabidku shora dolu, cerny zdola nahoru
        String[] choices = white
                ? new String[]{"Queen", "Knight", "Rook", "Bishop"}
                : new String[]{"Bishop", "Rook", "Knight", "Queen"};

        VBox menuBox = new VBox();
        menuBox.setStyle(
                "-fx-background-color: #ffffff;" +
                        "-fx-background-radius: 8;" +
                        "-fx-border-color: #cccccc;" +
                        "-fx-border-radius: 8;" +
                        "-fx-border-width: 1;"
        );
        menuBox.setEffect(new DropShadow(18, Color.rgb(0, 0, 0, 0.55)));

        // Vytvoreni 4 klikacich policek s ikonami figurek
        for (String choice : choices) {
            Piece samplePiece = createPromotedPiece(choice, white);

            StackPane optionTile = new StackPane();
            optionTile.setPrefSize(currentTileSize, currentTileSize);
            optionTile.setAlignment(Pos.CENTER);
            optionTile.setStyle("-fx-background-radius: 6; -fx-cursor: hand;");

            ImageView icon = new ImageView(getPieceImage(samplePiece));
            icon.setFitWidth(currentTileSize * 0.85);
            icon.setFitHeight(currentTileSize * 0.85);
            icon.setPreserveRatio(true);
            icon.setSmooth(true);
            optionTile.getChildren().add(icon);

            // Zvyrazneni policka pri najeti mysi
            optionTile.setOnMouseEntered(e ->
                    optionTile.setStyle("-fx-background-color: #e6e6e6; -fx-background-radius: 6; -fx-cursor: hand;"));
            optionTile.setOnMouseExited(e ->
                    optionTile.setStyle("-fx-background-color: transparent; -fx-background-radius: 6; -fx-cursor: hand;"));

            // Kliknuti na figurku dokonci tah s vybranou promenou
            optionTile.setOnMouseClicked(e -> {
                e.consume(); // zabrani tomu, aby kliknuti proslo na pruhlednou vrstvu pod tim a zrusilo vyber
                closePromotionMenu();
                playMove(startRow, startCol, targetRow, targetCol, choice, true);
            });

            menuBox.getChildren().add(optionTile);
        }

        // Vypocet presne pozice sloupce na obrazovce, aby menu sedelo primo nad polickem
        int logicalTopRow = white ? 0 : 4;
        int visualTopRow = toVisualRow(logicalTopRow);
        int visualTargetCol = toVisualCol(targetCol);
        StackPane anchorSquare = squarePanes[visualTopRow][visualTargetCol];
        Bounds boundsInScene = anchorSquare.localToScene(anchorSquare.getBoundsInLocal());
        Bounds boundsInContainer = boardContainer.sceneToLocal(boundsInScene);

        menuBox.setLayoutX(boundsInContainer.getMinX());
        menuBox.setLayoutY(boundsInContainer.getMinY());

        promotionOverlay.getChildren().add(menuBox);
        boardContainer.getChildren().add(promotionOverlay);
    }

    // Odstrani plovouci menu promeny ze sachovnice
    private void closePromotionMenu() {
        if (promotionOverlay != null) {
            boardContainer.getChildren().remove(promotionOverlay);
            promotionOverlay = null;
        }
    }


    // Vytvori novou instanci figurky podle zvoleneho nazvu pri promene pesce
    private Piece createPromotedPiece(String choice, boolean white) {
        if ("Rook".equals(choice)) return new Rook(white);
        if ("Bishop".equals(choice)) return new Bishop(white);
        if ("Knight".equals(choice)) return new Knight(white);
        return new Queen(white);
    }

    // -------------------------------
    //  STATUS HRY A PRAVIDLA
    // -------------------------------

    // Nastavi ikony viteze a porazeneho nad krale
    private void setWinLossIcons(boolean whiteWon, javafx.scene.image.Image loserLightIcon, javafx.scene.image.Image loserDarkIcon) {
        if (whiteWon) {
            whiteKingEndIcon = winIcon;
            blackKingEndIcon = loserDarkIcon;
        } else {
            whiteKingEndIcon = loserLightIcon;
            blackKingEndIcon = winIcon;
        }
    }

    // Nastavi ikony remizy nad oba krale
    private void setDrawIcons() {
        whiteKingEndIcon = drawIconL;
        blackKingEndIcon = drawIconD;
    }

    // Vyhodnoti stav partie po kazdem tahu (sachmat, pat, nedostatek materialu, opakovani pozice, vzdani se)
    private void updateGameStatus() {
        boolean inCheck = isInCheck(isOnMove);
        boolean hasLegalMove = hasAnyLegalMove(isOnMove);
        String sideToMove = isOnMove ? "Bílý" : "Černý";

        // Hrac na tahu nema zadny legalni tah -> bud je to sachmat, nebo pat
        if (!hasLegalMove) {
            gameOver = true;
            if (chessClock != null) chessClock.stop();
            resignButton.setDisable(true);
            if (inCheck) {
                gameResult = isOnMove ? "0-1" : "1-0";
                setWinLossIcons(!isOnMove, mateIconL, mateIconD);
                statusLabel.setText("Šachmat! Vyhrává " + (isOnMove ? "Černý" : "Bílý"));
                playCheckmateVfx(isOnMove);
            } else {
                gameResult = "1/2-1/2";
                setDrawIcons();
                statusLabel.setText("Remíza - Pat");
            }
            refreshBoard();
            return;
        }

        // Kontrola, jestli na desce zbyva dost figurek na to dat mat
        if (isInsufficientMaterial()) {
            gameOver = true;
            if (chessClock != null) chessClock.stop();
            resignButton.setDisable(true);
            gameResult = "1/2-1/2";
            setDrawIcons();
            statusLabel.setText("Remíza - Nedostatek materiálu");
            refreshBoard();
            return;
        }

        // Kontrola remizy trojim opakovanim stejne pozice
        if (isThreefoldRepetition()) {
            gameOver = true;
            if (chessClock != null) chessClock.stop();
            resignButton.setDisable(true);
            gameResult = "1/2-1/2";
            setDrawIcons();
            statusLabel.setText("Remíza - Trojí opakování pozice");
            refreshBoard();
            return;
        }

        // Kontrola, jestli nekdo nekliknul na tlacitko Vzdat se v offline rezimu
        if (resign) {
            gameOver = true;
            if (chessClock != null) chessClock.stop();
            resignButton.setDisable(true);
            gameResult = isOnMove ? "0-1" : "1-0";
            setWinLossIcons(!isOnMove, resignIconL, resignIconD);
            if (isOnMove) {
                statusLabel.setText("Černý vyhrál - bílý rezignoval");
            } else {
                statusLabel.setText("Bílý vyhrál - černý rezignoval");
            }
            refreshBoard();
            return;
        }

        // Hra pokracuje -> aktualizujeme text kdo je na tahu a popisek tlacitka
        gameOver = false;
        if (isOnline) {
            boolean myTurn = (isOnMove == isLocalPlayerWhite);
            String turnText = myTurn ? "Tvůj tah (" + sideToMove + ")" : "Tah soupeře (" + sideToMove + ")";
            statusLabel.setText(inCheck ? "ŠACH! " + turnText : turnText);
            resignButton.setText("Vzdát se");
        } else {
            statusLabel.setText(inCheck ? "ŠACH! Na tahu: " + sideToMove : "Na tahu: " + sideToMove);
            resignButton.setText("Vzdát se? (" + sideToMove + ")");
        }
    }

    // Zjisti, jestli nastala automaticka remiza kvuli nedostatku figurek (napr. jen kralove)
    private boolean isInsufficientMaterial() {
        int bishops = 0, knights = 0, bishopSquareColor = -1;
        boolean bishopsShareSquareColor = true;

        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = boardState[row][col];
                if (piece == null || piece instanceof King) continue;
                // Jakmile je na desce pesec, vez nebo dama, mat jde vzdy dat
                if (piece instanceof Pawn || piece instanceof Rook || piece instanceof Queen) return false;
                if (piece instanceof Knight) {
                    knights++;
                } else if (piece instanceof Bishop) {
                    bishops++;
                    int color = (row + col) % 2;
                    if (bishopSquareColor == -1) bishopSquareColor = color;
                    else if (bishopSquareColor != color) bishopsShareSquareColor = false;
                }
            }
        }
        int minorPieceCount = bishops + knights;
        if (minorPieceCount <= 1) return true; // napr. kral + strelec proti samotnemu krali
        return knights == 0 && bishops > 0 && bishopsShareSquareColor; // jen strelci na stejne barve poli
    }

    // ===============================
    //  TROJI OPAKOVANI POZICE (DRAW BY REPETITION)
    // ===============================

    private void resetPositionHistory() {
        positionCounts.clear();
        recordCurrentPosition();
    }

    private void recordCurrentPosition() {
        String key = buildPositionKey();
        positionCounts.put(key, positionCounts.getOrDefault(key, 0) + 1);
    }

    private boolean isThreefoldRepetition() {
        String key = buildPositionKey();
        return positionCounts.getOrDefault(key, 0) >= 3;
    }

    // Vytvori jednoznacny otisk aktualni pozice (figurky + hrac na tahu + prava rosady + platny en passant)
    private String buildPositionKey() {
        StringBuilder sb = new StringBuilder(80);
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                Piece p = boardState[r][c];
                if (p == null) {
                    sb.append('.');
                } else {
                    char code = switch (p) {
                        case Pawn ignored -> 'P';
                        case Knight ignored -> 'N';
                        case Bishop ignored -> 'B';
                        case Rook ignored -> 'R';
                        case Queen ignored -> 'Q';
                        case King ignored -> 'K';
                        default -> '?';
                    };
                    sb.append(p.isWhite() ? code : Character.toLowerCase(code));
                }
            }
        }

        sb.append('|').append(isOnMove ? 'w' : 'b');
        sb.append('|')
                .append(whiteKingSideCastle ? 'K' : '-')
                .append(whiteQueenSideCastle ? 'Q' : '-')
                .append(blackKingSideCastle ? 'k' : '-')
                .append(blackQueenSideCastle ? 'q' : '-');

        // En passant zahrneme jen tehdy, pokud ho hrac na tahu skutecne muze legalne zahrat
        boolean canEnPassant = false;
        if (enPassantRow != -1 && enPassantCol != -1) {
            int pawnRow = isOnMove ? enPassantRow + 1 : enPassantRow - 1;
            for (int dc : new int[]{-1, 1}) {
                int pawnCol = enPassantCol + dc;
                if (isOnBoard(pawnRow, pawnCol)
                        && isLegalMove(pawnRow, pawnCol, enPassantRow, enPassantCol, isOnMove)) {
                    canEnPassant = true;
                    break;
                }
            }
        }
        sb.append('|').append(canEnPassant ? (enPassantRow + "," + enPassantCol) : "-");
        return sb.toString();
    }

    // Zkontroluje, jestli ma hrac na tahu alespon jeden mozny legalni tah
    private boolean hasAnyLegalMove(boolean white) {
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = boardState[row][col];
                if (piece == null || piece.isWhite() != white) continue;
                for (int targetRow = 0; targetRow < BOARD_SIZE; targetRow++) {
                    for (int targetCol = 0; targetCol < BOARD_SIZE; targetCol++) {
                        if (isLegalMove(row, col, targetRow, targetCol, white)) return true;
                    }
                }
            }
        }
        return false;
    }

    // Vrati pole vsech povolenych souradnic [radek, sloupec] pro jednu konkretni figurku
    private int[][] getLegalMoves(int startRow, int startCol, boolean white) {
        int[][] candidates = new int[BOARD_SIZE * BOARD_SIZE][2];
        int count = 0;
        for (int targetRow = 0; targetRow < BOARD_SIZE; targetRow++) {
            for (int targetCol = 0; targetCol < BOARD_SIZE; targetCol++) {
                if (isLegalMove(startRow, startCol, targetRow, targetCol, white)) {
                    candidates[count][0] = targetRow;
                    candidates[count][1] = targetCol;
                    count++;
                }
            }
        }
        // System.arraycopy zkopiruje jen nalezeny pocet tahu do noveho pole presne velikosti
        int[][] moves = new int[count][2];
        System.arraycopy(candidates, 0, moves, 0, count);
        return moves;
    }

    // Overi, jestli je tah podle pravidel sachu a jestli nezanecha vlastniho krale v sachu
    private boolean isLegalMove(int startRow, int startCol, int targetRow, int targetCol, boolean white) {
        if (!isOnBoard(startRow, startCol) || !isOnBoard(targetRow, targetCol)) return false;

        Piece movingPiece = boardState[startRow][startCol];
        Piece targetPiece = boardState[targetRow][targetCol];
        // Nelze tahnout cizi figurkou, vzit vlastni figurku ani primo sebrat krale
        if (movingPiece == null || movingPiece.isWhite() != white
                || (targetPiece != null && (targetPiece.isWhite() == white || targetPiece instanceof King))) {
            return false;
        }

        boolean castling = isCastlingMove(movingPiece, startRow, startCol, targetRow, targetCol);
        boolean enPassantCapture = isEnPassantMove(startRow, startCol, targetRow, targetCol);
        if (castling) {
            if (!canCastle(movingPiece.isWhite(), targetCol)) return false;
        } else if (!enPassantCapture
                && !movingPiece.isValidMove(startRow, startCol, targetRow, targetCol, boardState)) {
            return false;
        }

        return moveLeavesKingSafe(startRow, startCol, targetRow, targetCol, castling, enPassantCapture);
    }

    // Simulace tahu nanecisto: zkusi figurku posunout, overi sach na vlastniho krale a hned vse vrati zpet
    private boolean moveLeavesKingSafe(int startRow, int startCol, int targetRow, int targetCol,
                                       boolean castling, boolean enPassantCapture) {
        Piece movingPiece = boardState[startRow][startCol];
        Piece targetPiece = boardState[targetRow][targetCol];
        Piece enPassantPawn = enPassantCapture ? boardState[startRow][targetCol] : null;

        int rookStartCol = -1, rookTargetCol = -1;
        Piece rook = null;
        if (castling) {
            rookStartCol = targetCol == 6 ? 7 : 0;
            rookTargetCol = targetCol == 6 ? 5 : 3;
            rook = boardState[startRow][rookStartCol];
        }

        // Docasne provedeni tahu v pameti
        boardState[startRow][startCol] = null;
        boardState[targetRow][targetCol] = movingPiece;
        if (enPassantCapture) boardState[startRow][targetCol] = null;
        if (castling) {
            boardState[startRow][rookTargetCol] = rook;
            boardState[startRow][rookStartCol] = null;
        }

        boolean safe = !isInCheck(movingPiece.isWhite()); // je kral po tahu v bezpeci?

        // Vraceni vsech figurek na puvodni mista
        boardState[startRow][startCol] = movingPiece;
        boardState[targetRow][targetCol] = targetPiece;
        if (enPassantCapture) boardState[startRow][targetCol] = enPassantPawn;
        if (castling) {
            boardState[startRow][rookStartCol] = rook;
            boardState[startRow][rookTargetCol] = null;
        }
        return safe;
    }

    // Kontrola vsech 4 podminek pro malou a velkou rosadu
    private boolean canCastle(boolean white, int targetCol) {
        int homeRow = white ? 7 : 0;
        if (targetCol != 2 && targetCol != 6) return false;
        boolean kingSide = targetCol == 6;
        boolean hasRight = white
                ? (kingSide ? whiteKingSideCastle : whiteQueenSideCastle)
                : (kingSide ? blackKingSideCastle : blackQueenSideCastle);
        if (!hasRight || !(boardState[homeRow][4] instanceof King)
                || boardState[homeRow][4].isWhite() != white) {
            return false;
        }

        int rookCol = kingSide ? 7 : 0;
        Piece rook = boardState[homeRow][rookCol];
        if (!(rook instanceof Rook) || rook.isWhite() != white) return false;

        // Mezi kralem a vezi nesmi stat zadna figurka
        int step = kingSide ? 1 : -1;
        for (int col = 4 + step; col != rookCol; col += step) {
            if (boardState[homeRow][col] != null) return false;
        }

        // Kral nesmi byt v sachu ani prechazet pres ohrozene policko
        if (isSquareAttacked(homeRow, 4, !white)) return false;
        for (int col = 4 + step; ; col += step) {
            if (isSquareAttacked(homeRow, col, !white)) return false;
            if (col == targetCol) break;
        }
        return true;
    }

    // Zjisti, jestli se kral pokousi o skok o 2 pole do strany (rosada)
    private boolean isCastlingMove(Piece piece, int startRow, int startCol, int targetRow, int targetCol) {
        if (!(piece instanceof King)) return false;
        int homeRow = piece.isWhite() ? 7 : 0;
        return startRow == homeRow && startCol == 4 && targetRow == homeRow
                && (targetCol == 2 || targetCol == 6);
    }

    // Zjisti, jestli pesec provadi brani mimochodem (en passant)
    private boolean isEnPassantMove(int startRow, int startCol, int targetRow, int targetCol) {
        Piece movingPiece = boardState[startRow][startCol];
        if (!(movingPiece instanceof Pawn) || targetRow != enPassantRow || targetCol != enPassantCol
                || boardState[targetRow][targetCol] != null) {
            return false;
        }
        int direction = movingPiece.isWhite() ? -1 : 1;
        if (targetRow - startRow != direction || Math.abs(targetCol - startCol) != 1) return false;
        Piece capturedPawn = boardState[startRow][targetCol];
        return capturedPawn instanceof Pawn && capturedPawn.isWhite() != movingPiece.isWhite();
    }

    // Najde krale dane barvy a overi, jestli na nej neutoci zadna souperova figurka
    private boolean isInCheck(boolean white) {
        int kingRow = -1, kingCol = -1;
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = boardState[row][col];
                if (piece instanceof King && piece.isWhite() == white) {
                    kingRow = row;
                    kingCol = col;
                    break;
                }
            }
            if (kingRow != -1) break;
        }
        return kingRow == -1 || isSquareAttacked(kingRow, kingCol, !white);
    }

    // Pomocna kontrola sachu nad libovolnym snimkem desky v historii
    private boolean isInCheckOnBoard(Piece[][] board, boolean white) {
        int kingRow = -1, kingCol = -1;
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                if (board[r][c] instanceof King && board[r][c].isWhite() == white) {
                    kingRow = r;
                    kingCol = c;
                    break;
                }
            }
        }
        if (kingRow == -1) return false;

        Piece[][] backup = new Piece[BOARD_SIZE][BOARD_SIZE];
        for (int r = 0; r < BOARD_SIZE; r++) {
            System.arraycopy(boardState[r], 0, backup[r], 0, BOARD_SIZE);
            System.arraycopy(board[r], 0, boardState[r], 0, BOARD_SIZE);
        }
        boolean attacked = isSquareAttacked(kingRow, kingCol, !white);
        for (int r = 0; r < BOARD_SIZE; r++) {
            System.arraycopy(backup[r], 0, boardState[r], 0, BOARD_SIZE);
        }
        return attacked;
    }

    // Zkontroluje, jestli na dane policko utoci nejaka figurka zadane barvy
    private boolean isSquareAttacked(int targetRow, int targetCol, boolean byWhite) {
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = boardState[row][col];
                if (piece == null || piece.isWhite() != byWhite) continue;

                int rowDistance = targetRow - row;
                int colDistance = targetCol - col;
                int absRow = Math.abs(rowDistance);
                int absCol = Math.abs(colDistance);

                if (piece instanceof Pawn) {
                    int pawnDirection = piece.isWhite() ? -1 : 1;
                    if (rowDistance == pawnDirection && absCol == 1) return true;
                } else if (piece instanceof Knight) {
                    if ((absRow == 2 && absCol == 1) || (absRow == 1 && absCol == 2)) return true;
                } else if (piece instanceof King) {
                    if ((absRow != 0 || absCol != 0) && absRow <= 1 && absCol <= 1) return true;
                } else {
                    // Vez, strelec a dama musi mit k cili volnou cestu (pathIsClear)
                    boolean diagonal = absRow == absCol && absRow > 0;
                    boolean straight = (rowDistance == 0 || colDistance == 0)
                            && (rowDistance != 0 || colDistance != 0);
                    boolean attacksLine = piece instanceof Queen && (diagonal || straight)
                            || piece instanceof Bishop && diagonal
                            || piece instanceof Rook && straight;
                    if (attacksLine && pathIsClear(row, col, targetRow, targetCol)) return true;
                }
            }
        }
        return false;
    }

    // Projde policka mezi startem a cilem a overi, ze v ceste nestoji zadna figurka
    private boolean pathIsClear(int startRow, int startCol, int targetRow, int targetCol) {
        // Integer.compare vrati -1, 0 nebo 1 podle smeru pohybu
        int rowStep = Integer.compare(targetRow, startRow);
        int colStep = Integer.compare(targetCol, startCol);
        int row = startRow + rowStep;
        int col = startCol + colStep;
        while (row != targetRow || col != targetCol) {
            if (boardState[row][col] != null) return false;
            row += rowStep;
            col += colStep;
        }
        return true;
    }

    // Odebere obe prava na rosadu po pohybu krale
    private void revokeKingCastleRights(boolean white) {
        if (white) {
            whiteKingSideCastle = false;
            whiteQueenSideCastle = false;
        } else {
            blackKingSideCastle = false;
            blackQueenSideCastle = false;
        }
    }

    // Odebere pravo na rosadu na strane konkretni veze (sloupec 0 nebo 7)
    private void revokeRookCastleRight(boolean white, int row, int col) {
        int homeRow = white ? 7 : 0;
        if (row != homeRow) return;
        if (col == 0) {
            if (white) whiteQueenSideCastle = false;
            else blackQueenSideCastle = false;
        } else if (col == 7) {
            if (white) whiteKingSideCastle = false;
            else blackKingSideCastle = false;
        }
    }

    // Ochrana, abychom nevysli mimo indexy pole 0..7
    private boolean isOnBoard(int row, int col) {
        return row >= 0 && row < BOARD_SIZE && col >= 0 && col < BOARD_SIZE;
    }

    // ===============================
    //  OTOCENI SACHOVNICE (LOKALNI I ONLINE HRA)
    // ===============================

    private boolean isBoardFlipped() {
        return boardFlipped;
    }

    private int toVisualRow(int logicalRow) {
        return isBoardFlipped() ? (BOARD_SIZE - 1) - logicalRow : logicalRow;
    }

    private int toVisualCol(int logicalCol) {
        return isBoardFlipped() ? (BOARD_SIZE - 1) - logicalCol : logicalCol;
    }

    private int toLogicalRow(int visualRow) {
        return isBoardFlipped() ? (BOARD_SIZE - 1) - visualRow : visualRow;
    }

    private int toLogicalCol(int visualCol) {
        return isBoardFlipped() ? (BOARD_SIZE - 1) - visualCol : visualCol;
    }

    private void updateBoardFlipState() {
        if (isOnline) {
            // V online hre ma kazdy hrac svou barvu dole po celou dobu partie
            boardFlipped = !isLocalPlayerWhite;
        } else {
            // V lokalni hre se deska otaci podle toho, kdo je prave na tahu
            boardFlipped = !isOnMove;
        }
        updatePlayerBarsOrder();
    }

    // Prohodi horni a dolni listu hracu (kolecko, popisek Bily/Cerny i casomiru) podle natoceni desky
    private void updatePlayerBarsOrder() {
        if (topPlayerBox == null || bottomPlayerBox == null) return;

        Parent parent = topPlayerBox.getParent();
        if (parent instanceof BorderPane borderPane) {
            borderPane.setTop(null);
            borderPane.setBottom(null);
            if (boardFlipped) {
                borderPane.setTop(bottomPlayerBox);
                borderPane.setBottom(topPlayerBox);
            } else {
                borderPane.setTop(topPlayerBox);
                borderPane.setBottom(bottomPlayerBox);
            }
        } else if (parent instanceof Pane pane) {
            var children = pane.getChildren();
            int blackIdx = children.indexOf(topPlayerBox);
            int whiteIdx = children.indexOf(bottomPlayerBox);
            if (blackIdx == -1 || whiteIdx == -1) return;

            // Pri boardFlipped == true ma byt bily nahore (mensi index) a cerny dole (vetsi index)
            boolean shouldSwap = boardFlipped ? (blackIdx < whiteIdx) : (whiteIdx < blackIdx);
            if (shouldSwap) {
                int firstIdx = Math.min(blackIdx, whiteIdx);
                int secondIdx = Math.max(blackIdx, whiteIdx);
                Node firstNode = children.get(firstIdx);
                Node secondNode = children.get(secondIdx);

                Insets firstMargin = VBox.getMargin(firstNode);
                Insets secondMargin = VBox.getMargin(secondNode);

                children.remove(secondIdx);
                children.remove(firstIdx);
                children.add(firstIdx, secondNode);
                children.add(secondIdx, firstNode);

                VBox.setMargin(secondNode, firstMargin);
                VBox.setMargin(firstNode, secondMargin);
            }
        }
    }

    private void refreshCoordinateLabels() {
        boolean flipped = isBoardFlipped();
        for (int i = 0; i < BOARD_SIZE; i++) {
            int colIdx = flipped ? (BOARD_SIZE - 1) - i : i;
            String letter = String.valueOf((char) ('A' + colIdx));
            topColLabels.get(i).setText(letter);
            bottomColLabels.get(i).setText(letter);

            int rowIdx = flipped ? (BOARD_SIZE - 1) - i : i;
            String number = String.valueOf(8 - rowIdx);
            leftRowLabels.get(i).setText(number);
            rightRowLabels.get(i).setText(number);
        }
    }

    // ===============================
    //  VFX MATU
    // ===============================

    private void playCheckmateVfx(boolean matedKingWhite) {
        clearCheckmateVfx();
        if (vfxOverlay == null) return;

        int kingLogicalRow = -1;
        int kingLogicalCol = -1;
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                Piece p = boardState[r][c];
                if (p instanceof King && p.isWhite() == matedKingWhite) {
                    kingLogicalRow = r;
                    kingLogicalCol = c;
                    break;
                }
            }
            if (kingLogicalRow != -1) break;
        }
        if (kingLogicalRow == -1) return;

        int visualKingRow = toVisualRow(kingLogicalRow);
        int visualKingCol = toVisualCol(kingLogicalCol);
        StackPane kingSquare = squarePanes[visualKingRow][visualKingCol];

        Bounds kingBoundsScene = kingSquare.localToScene(kingSquare.getBoundsInLocal());
        Bounds kingBoundsOverlay = vfxOverlay.sceneToLocal(kingBoundsScene);
        double centerX = kingBoundsOverlay.getMinX() + kingBoundsOverlay.getWidth() / 2.0;
        double centerY = kingBoundsOverlay.getMinY() + kingBoundsOverlay.getHeight() / 2.0;

        List<javafx.animation.Animation> animations = new ArrayList<>();

        // 1. Jemny cerveny impulz pres efektovou vrstvu
        double overlayW = vfxOverlay.getWidth() > 0 ? vfxOverlay.getWidth() : boardContainer.getWidth();
        double overlayH = vfxOverlay.getHeight() > 0 ? vfxOverlay.getHeight() : boardContainer.getHeight();
        Rectangle flash = new Rectangle(overlayW, overlayH, Color.rgb(198, 40, 40, 0.24));
        flash.setMouseTransparent(true);
        flash.setOpacity(0);
        vfxOverlay.getChildren().add(flash);

        FadeTransition flashFadeIn = new FadeTransition(Duration.millis(180), flash);
        flashFadeIn.setFromValue(0.0);
        flashFadeIn.setToValue(1.0);
        FadeTransition flashFadeOut = new FadeTransition(Duration.millis(420), flash);
        flashFadeOut.setFromValue(1.0);
        flashFadeOut.setToValue(0.0);
        animations.add(new SequentialTransition(flashFadeIn, flashFadeOut));

        // 2. Dva soustredene rozsirujici se kruhy kolem matovaneho krale
        for (int wave = 0; wave < 2; wave++) {
            Circle ring = new Circle(centerX, centerY, currentTileSize * 0.28);
            ring.setFill(Color.TRANSPARENT);
            ring.setStroke(wave == 0 ? Color.web("#ff3d00") : Color.web("#ffab00"));
            ring.setStrokeWidth(wave == 0 ? 4.5 : 2.5);
            ring.setMouseTransparent(true);
            ring.setOpacity(0);
            vfxOverlay.getChildren().add(ring);

            Duration delay = Duration.millis(wave * 150);
            ScaleTransition expand = new ScaleTransition(Duration.millis(750), ring);
            expand.setDelay(delay);
            expand.setFromX(0.6);
            expand.setFromY(0.6);
            expand.setToX(2.4);
            expand.setToY(2.4);

            FadeTransition fade = new FadeTransition(Duration.millis(750), ring);
            fade.setDelay(delay);
            fade.setFromValue(0.95);
            fade.setToValue(0.0);

            animations.add(new ParallelTransition(expand, fade));
        }

        // 3. Jiskry vyletujici od matovaneho krale do vsech smeru
        int sparkCount = 14;
        for (int i = 0; i < sparkCount; i++) {
            double angle = (2.0 * Math.PI * i) / sparkCount + (vfxRandom.nextDouble() - 0.5) * 0.25;
            double distance = currentTileSize * (0.9 + vfxRandom.nextDouble() * 1.1);
            double dx = Math.cos(angle) * distance;
            double dy = Math.sin(angle) * distance;

            Circle spark = new Circle(centerX, centerY, 3.0 + vfxRandom.nextDouble() * 2.5);
            spark.setFill(i % 2 == 0 ? Color.web("#ff5252") : Color.web("#ffd740"));
            spark.setMouseTransparent(true);
            spark.setOpacity(0.95);
            vfxOverlay.getChildren().add(spark);

            TranslateTransition moveSpark = new TranslateTransition(Duration.millis(650), spark);
            moveSpark.setByX(dx);
            moveSpark.setByY(dy);

            FadeTransition fadeSpark = new FadeTransition(Duration.millis(650), spark);
            fadeSpark.setFromValue(0.95);
            fadeSpark.setToValue(0.0);

            animations.add(new ParallelTransition(moveSpark, fadeSpark));
        }

        checkmateAnimation = new ParallelTransition(animations.toArray(new javafx.animation.Animation[0]));
        checkmateAnimation.setOnFinished(e -> {
            if (vfxOverlay != null) {
                vfxOverlay.getChildren().clear();
            }
        });
        checkmateAnimation.play();
    }

    private void clearCheckmateVfx() {
        if (checkmateAnimation != null) {
            checkmateAnimation.stop();
            checkmateAnimation = null;
        }
        if (vfxOverlay != null) {
            vfxOverlay.getChildren().clear();
        }
    }

    // ===============================
    //  VYKRESLOVANI SACHOVNICE
    // ===============================

    // Prekresli vsech 64 policek na obrazovce
    private void refreshBoard() {
        refreshCoordinateLabels();
        for (int visRow = 0; visRow < BOARD_SIZE; visRow++) {
            for (int visCol = 0; visCol < BOARD_SIZE; visCol++) {
                int logRow = toLogicalRow(visRow);
                int logCol = toLogicalCol(visCol);
                updateSquareVisual(squarePanes[visRow][visCol], logRow, logCol);
            }
        }
    }

    private void updateSquareVisual(StackPane square, int row, int col) {
        square.getChildren().clear();

        BoardSnapshot currentSnap = historySnapshots.isEmpty() ? null : historySnapshots.get(viewIndex);
        Piece[][] displayedBoard = currentSnap != null ? currentSnap.board : boardState;
        boolean displayedTurn = currentSnap != null ? currentSnap.whiteToMove : isOnMove;

        ThemeManager.BoardTheme theme = ThemeManager.getBoardTheme();
        boolean isLight = (row + col) % 2 == 0;
        String background = isLight ? theme.getLightSquare() : theme.getDarkSquare();

        // Zvyrazneni posledniho tahu (odkud -> kam)
        if (currentSnap != null && ((row == currentSnap.lastStartRow && col == currentSnap.lastStartCol)
                || (row == currentSnap.lastTargetRow && col == currentSnap.lastTargetCol))) {
            background = isLight ? theme.getLightHighlight() : theme.getDarkHighlight();
        }

        // Zvyrazneni vybrane figurky (jen v aktualni zive pozici)
        if (!isViewingHistory() && row == selectedRow && col == selectedCol) {
            background = theme.getLightHighlight();
        }

        // Cerveny ramecek kolem krale, kdyz je v sachu
        Piece piece = displayedBoard[row][col];
        boolean checkedKing = piece instanceof King && piece.isWhite() == displayedTurn
                && isInCheckOnBoard(displayedBoard, displayedTurn);
        String style = "-fx-background-color: " + background + ";";
        if (checkedKing) {
            style += " -fx-border-color: #e53935; -fx-border-width: 4;";
        }
        square.setStyle(style);

        // 1. vrstva: vykresleni obrazku figurky podle zvolene sady v ThemeManageru
        javafx.scene.image.Image pieceImg = getPieceImage(piece);
        if (pieceImg != null) {
            ImageView imageView = new ImageView(pieceImg);
            imageView.setFitWidth(currentTileSize * 0.85);
            imageView.setFitHeight(currentTileSize * 0.85);
            imageView.setPreserveRatio(true);
            imageView.setSmooth(true);
            square.getChildren().add(imageView);
        }

        // 2. vrstva: odznak vysledku partie uplne v pravem hornim rohu nad kralem
        if (gameOver && !isViewingHistory() && piece instanceof King) {
            javafx.scene.image.Image endBadge = piece.isWhite() ? whiteKingEndIcon : blackKingEndIcon;
            if (endBadge != null && !endBadge.isError()) {
                ImageView badgeView = new ImageView(endBadge);
                double badgeSize = currentTileSize * 0.34;
                badgeView.setFitWidth(badgeSize);
                badgeView.setFitHeight(badgeSize);
                badgeView.setPreserveRatio(true);
                badgeView.setSmooth(true);
                badgeView.setMouseTransparent(true);
                StackPane.setAlignment(badgeView, Pos.TOP_RIGHT);
                StackPane.setMargin(badgeView, Insets.EMPTY);
                square.getChildren().add(badgeView);
            }
        }

        // 3. vrstva: vykresleni tecky povoleneho tahu pres policko/figurku
        if (!isViewingHistory() && legalHighlights[row][col]) {
            ImageView dotView = new ImageView(moveDotImage);

            // Pri brani souperovy figurky je obrazek vetsi (0.90) nez u prazdneho pole (0.5)
            double scale = captureHighlights[row][col] ? 0.90 : 0.5;
            dotView.setFitWidth(currentTileSize * scale);
            dotView.setFitHeight(currentTileSize * scale);
            dotView.setPreserveRatio(true);
            dotView.setSmooth(true);
            dotView.setMouseTransparent(true); // kliknuti projde skrz obrazek tecky primo na policko
            square.getChildren().add(dotView);
        }
    }

    // Nacte obrazek figurky podle aktivniho skinu v ThemeManageru (se zalohou na piece.getImage()) a ulozi do cache
    private javafx.scene.image.Image getPieceImage(Piece piece) {
        if (piece == null) return null;
        String pieceName = switch (piece) {
            case Pawn ignored -> "pawn";
            case Rook ignored -> "rook";
            case Knight ignored -> "knight";
            case Bishop ignored -> "bishop";
            case Queen ignored -> "queen";
            case King ignored -> "king";
            default -> null;
        };
        if (pieceName == null) {
            return piece.getImage();
        }

        String cacheKey = (piece.isWhite() ? "w_" : "b_") + pieceName;
        if (pieceImageCache.containsKey(cacheKey)) {
            return pieceImageCache.get(cacheKey);
        }

        javafx.scene.image.Image img = ThemeManager.loadPieceImage(piece.isWhite(), pieceName);
        if (img == null) {
            img = piece.getImage();
        }
        pieceImageCache.put(cacheKey, img);
        return img;
    }

    // Vytvori popisek souradnice (A-H nebo 1-8) pro tmavy okraj desky
    private Label createCoordinateLabel(String text, String style) {
        Label label = new Label(text);
        label.setFont(Font.font("SansSerif", FontWeight.BOLD, 13));
        label.setAlignment(Pos.CENTER);
        label.setPrefSize(BORDER_SIZE, BORDER_SIZE);
        label.setStyle(style);
        // Regex [A-H] pozna pismeno sloupce (nastavi sirku), jinak jde o cislo radku (nastavi vysku)
        if (text.matches("[A-H]")) label.setPrefWidth(currentTileSize);
        else label.setPrefHeight(currentTileSize);
        return label;
    }
}