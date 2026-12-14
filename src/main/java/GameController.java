import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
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
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class GameController {

    // prvky napojene z GameView.fxml podle fx:id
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

    // rozmery desky (prepocitavaji se dynamicky pri resize)
    private static final int BOARD_SIZE = 8;
    private double currentBorderSize = 28;
    private double currentTileSize = 75;

    // grafika, overlay vrstvy a zvuk
    private GridPane grid;
    private Pane promotionOverlay; // overlay pres desku pri promene pesce
    private Pane vfxOverlay; // overlay na efekty (napr. mat)
    private ParallelTransition checkmateAnimation;
    private final Random vfxRandom = new Random();
    private final SoundManager soundManager = new SoundManager();

    // popisky souradnic a rohy pro hromadny resize
    private final List<Pane> cornerPanes = new ArrayList<>();
    private final List<Label> colLabels = new ArrayList<>();
    private final List<Label> rowLabels = new ArrayList<>();
    private final List<Label> topColLabels = new ArrayList<>();
    private final List<Label> bottomColLabels = new ArrayList<>();
    private final List<Label> leftRowLabels = new ArrayList<>();
    private final List<Label> rightRowLabels = new ArrayList<>();

    // obrazek tecky pro mozne tahy
    private final javafx.scene.image.Image moveDotImage =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/moveDot.png"));

    // ikony zvuku
    private final javafx.scene.image.Image soundOnImage =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/soundON.png"));
    private final javafx.scene.image.Image soundOffImage =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/soundOFF.png"));
    private ImageView soundIconView;

    // cache obrazku figurek at se nenacitaji porad dokola
    private final Map<String, javafx.scene.image.Image> pieceImageCache = new HashMap<>();

    // ikony vysledku partie (L = bily kral, D = cerny kral)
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

    // stav hry a data sachovnice
    private boolean isOnMove = true; // true = hraje bily, false = hraje cerny
    private boolean boardFlipped = false; // true = cerny dole
    private boolean gameOver;
    private boolean resign = false;

    private final Piece[][] boardState = new Piece[BOARD_SIZE][BOARD_SIZE]; // kde jaka figurka stoji
    private final StackPane[][] squarePanes = new StackPane[BOARD_SIZE][BOARD_SIZE]; // policka na obrazovce
    private boolean[][] legalHighlights = new boolean[BOARD_SIZE][BOARD_SIZE]; // povolene tahy (tecka)
    private boolean[][] captureHighlights = new boolean[BOARD_SIZE][BOARD_SIZE]; // brani (vetsi krouzek)
    private int selectedRow = -1; // -1 = nic neni vybrane
    private int selectedCol = -1;

    // prava na rosadu
    private boolean whiteKingSideCastle = true;
    private boolean whiteQueenSideCastle = true;
    private boolean blackKingSideCastle = true;
    private boolean blackQueenSideCastle = true;

    // souradnice pole pro en passant
    private int enPassantRow = -1;
    private int enPassantCol = -1;

    // historie tahu a vysledek
    private final List<String> sanMoves = new ArrayList<>();
    private String gameResult = "*";

    // pocitani stejnych pozic kvuli remize trojim opakovanim
    private final Map<String, Integer> positionCounts = new HashMap<>();

    // snapshot jedne pozice v historii (pro krokovani sipkami)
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
    private int viewIndex = 0; // index aktualne zobrazene pozice v historii

    // casomira a online rezim
    private int whiteTimeSeconds;
    private int blackTimeSeconds;
    private boolean hasTimeLimit = false;
    private Timeline chessClock;

    private boolean isOnline = false;
    private boolean isLocalPlayerWhite = true;
    private NetworkManager networkManager;
    private Node sidePanelNode;

    // spusti se automaticky po nacteni fxml
    @FXML
    public void initialize() {
        initializeBoardData();
        buildChessGrid();

        // vlozeni gridu a vfx overlay vrstvy do kontejneru
        vfxOverlay = new Pane();
        vfxOverlay.setMouseTransparent(true);
        vfxOverlay.setPickOnBounds(false);

        boardContainer.setMinSize(120, 120);
        boardContainer.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        boardContainer.getChildren().addAll(grid, vfxOverlay);

        // nastaveni statusLabelu a tlacitek v pravem panelu at se text nikdy neoreze
        if (statusLabel != null) {
            statusLabel.setWrapText(true);
            statusLabel.setMinWidth(0);
            statusLabel.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(statusLabel, Priority.ALWAYS);
            statusLabel.textProperty().addListener((obs, oldText, newText) -> fitSidePanelTexts());
            if (statusLabel.getParent() instanceof HBox topBar) {
                topBar.setMinHeight(Region.USE_PREF_SIZE);
                topBar.setPrefHeight(Region.USE_COMPUTED_SIZE);
            }
        }
        if (soundToggleButton != null) {
            soundToggleButton.setMinWidth(Region.USE_PREF_SIZE);
        }
        if (resignButton != null) {
            resignButton.setMinWidth(0);
            resignButton.textProperty().addListener((obs, oldText, newText) -> fitSidePanelTexts());
        }

        // listenery na resize -> prepocita velikost desky
        boardContainer.widthProperty().addListener((obs, oldVal, newVal) -> {
            clearCheckmateVfx();
            resizeBoard();
        });
        boardContainer.heightProperty().addListener((obs, oldVal, newVal) -> {
            clearCheckmateVfx();
            resizeBoard();
        });

        // defaultne skryjeme casomiry (ukazou se v initGame kdyz je nastaveny cas)
        if (blackTimerLabel != null && whiteTimerLabel != null) {
            blackTimerLabel.setVisible(false);
            blackTimerLabel.setManaged(false);
            whiteTimerLabel.setVisible(false);
            whiteTimerLabel.setManaged(false);
        }

        // napojeni sipek na klavesnici a responzivniho scalingu okna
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

                Platform.runLater(() -> setupResponsiveScaling(newScene));
            }
        });

        updateSoundButtonText();
        resetPositionHistory();
        resetHistoryWithCurrentBoard();
        refreshBoard();
        updateGameStatus();
    }

    // inicializace hry podle nastaveni z menu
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
            // listenery na prichozi zpravy ze site a disconnect soupere
            networkManager.setOnMessageReceived(this::handleNetworkMessage);
            networkManager.setOnDisconnected(this::handleOpponentDisconnected);
            resignButton.setText("Vzdát se");
            updateGameStatus();
        }
    }

    // inicializace hry z vlastni pozice z editoru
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

    // === online a sit ===

    // zpracovani prichozich zprav od soupere
    private void handleNetworkMessage(String message) {
        if (message.startsWith("MOVE ")) {
            String[] parts = message.split(" ");
            int startRow = Integer.parseInt(parts[1]);
            int startCol = Integer.parseInt(parts[2]);
            int targetRow = Integer.parseInt(parts[3]);
            int targetCol = Integer.parseInt(parts[4]);
            String promotion = parts.length > 5 ? parts[5] : null;

            // provedeme souperuv tah na desce (false = neposilat znovu po siti)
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

    // ukonci hru kdyz se souper odpoji nebo odejde do menu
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

    // === casomira ===

    // spusti vterinovy countdown casu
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

    // update textu a zvyrazneni aktivnich hodin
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

    // prevod sekund na MM:SS
    private String formatTime(int totalSeconds) {
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    // konec hry kdyz vyprsi cas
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

    // === grid a responzivni scaling ===

    // vytvori grid 10x10 (8x8 policka + okraje se souradnicemi)
    private void buildChessGrid() {
        grid = new GridPane();
        grid.setAlignment(Pos.CENTER);
        grid.setMinSize(0, 0);

        String borderStyle = "-fx-background-color: #262421; -fx-text-fill: #bababa;";
        cornerPanes.clear();

        // 4 rohove ctverecky okraje
        int[][] corners = {{0, 0}, {BOARD_SIZE + 1, 0}, {0, BOARD_SIZE + 1}, {BOARD_SIZE + 1, BOARD_SIZE + 1}};
        for (int[] c : corners) {
            Pane corner = new Pane();
            corner.setPrefSize(currentBorderSize, currentBorderSize);
            corner.setStyle(borderStyle);
            cornerPanes.add(corner);
            grid.add(corner, c[0], c[1]);
        }

        // popisky sloupcu (A - H) nahore i dole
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

        // popisky radku (8 - 1) vlevo i vpravo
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

        // vygenerovani 64 policek
        for (int visRow = 0; visRow < BOARD_SIZE; visRow++) {
            for (int visCol = 0; visCol < BOARD_SIZE; visCol++) {
                StackPane square = createSquare(visRow, visCol);
                squarePanes[visRow][visCol] = square;
                grid.add(square, visCol + 1, visRow + 1);
            }
        }
    }

    // napoji resize okna na skalovani side panelu a desky
    private void setupResponsiveScaling(Scene scene) {
        // min velikost okna at jde plynule zmensovat
        if (scene.getWindow() instanceof Stage stage) {
            stage.setMinWidth(540);
            stage.setMinHeight(430);
        }
        scene.windowProperty().addListener((obs, oldWin, newWin) -> {
            if (newWin instanceof Stage stage) {
                stage.setMinWidth(540);
                stage.setMinHeight(430);
            }
        });

        // leva cast s deskou se muze zmensovat i roztahovat
        Parent leftSection = boardContainer.getParent();
        if (leftSection instanceof Region leftRegion) {
            leftRegion.setMinWidth(0);
            leftRegion.setMinHeight(0);
            HBox.setHgrow(leftRegion, Priority.ALWAYS);
        }

        if (topPlayerBox != null) topPlayerBox.setMinWidth(0);
        if (bottomPlayerBox != null) bottomPlayerBox.setMinWidth(0);

        // najdeme pravy side panel v root kontejneru
        Parent root = scene.getRoot();
        if (root instanceof HBox hbox) {
            for (Node child : hbox.getChildren()) {
                if (child != leftSection) {
                    sidePanelNode = child;
                    break;
                }
            }
        } else if (root instanceof BorderPane bp) {
            sidePanelNode = bp.getRight();
        }

        scene.widthProperty().addListener((obs, oldW, newW) -> updateResponsiveProportions(newW.doubleValue()));
        scene.heightProperty().addListener((obs, oldH, newH) -> resizeBoard());
        updateResponsiveProportions(scene.getWidth());
        Platform.runLater(this::fitSidePanelTexts);
    }

    // prepocita sirku, padding a fitne texty v pravem panelu podle sirky okna
    private void updateResponsiveProportions(double sceneWidth) {
        if (sidePanelNode instanceof Region sideRegion && sceneWidth > 0) {
            double targetSideWidth = Math.max(210, Math.min(390, sceneWidth * 0.28));
            sideRegion.setMinWidth(190);
            sideRegion.setPrefWidth(targetSideWidth);
            sideRegion.setMaxWidth(400);

            if (sideRegion instanceof VBox sideVBox) {
                double pad = Math.max(10, Math.min(22, targetSideWidth * 0.06));
                sideVBox.setPadding(new Insets(pad));
                sideVBox.setSpacing(Math.max(8, Math.min(16, targetSideWidth * 0.045)));
            }
        }
        fitSidePanelTexts();
        resizeBoard();
    }

    // automaticky zmensi font statusLabelu a buttonu at se text nikdy neoreze na "..."
    private void fitSidePanelTexts() {
        double panelWidth = 310;
        double padH = 36;
        if (sidePanelNode instanceof Region sideRegion) {
            if (sideRegion.getWidth() > 0) {
                panelWidth = sideRegion.getWidth();
            } else if (sideRegion.getPrefWidth() > 0) {
                panelWidth = sideRegion.getPrefWidth();
            }
            Insets p = sideRegion.getPadding();
            if (p != null) {
                padH = p.getLeft() + p.getRight();
            }
        }

        if (statusLabel != null) {
            double btnWidth = (soundToggleButton != null && soundToggleButton.getWidth() > 0)
                    ? soundToggleButton.getWidth() : 36;
            double availableWidth = panelWidth - padH - btnWidth - 18;
            if (availableWidth > 40) {
                double maxFont = Math.max(11.5, Math.min(17.0, panelWidth * 0.052));
                double fittedFont = computeFittedFontSize(statusLabel.getText(), FontWeight.BOLD, maxFont, 11.0, availableWidth);
                statusLabel.setFont(Font.font("System", FontWeight.BOLD, fittedFont));
            }
        }

        if (resignButton != null) {
            double availableBtnWidth = ((panelWidth - padH - 10) * 0.58) - 14;
            if (availableBtnWidth > 30) {
                double maxBtnFont = Math.max(10.5, Math.min(13.5, panelWidth * 0.042));
                double fittedBtnFont = computeFittedFontSize(resignButton.getText(), FontWeight.BOLD, maxBtnFont, 9.5, availableBtnWidth);
                resignButton.setFont(Font.font("System", FontWeight.BOLD, fittedBtnFont));
            }
        }
    }

    // zmeri sirku textu a zmensuje font dokud se nevejde do maxWidth
    private double computeFittedFontSize(String text, FontWeight weight, double maxSize, double minSize, double maxWidth) {
        if (text == null || text.isEmpty()) return maxSize;
        Text helper = new Text(text);
        double size = maxSize;
        helper.setFont(Font.font("System", weight, size));
        while (helper.getLayoutBounds().getWidth() > maxWidth && size > minSize) {
            size -= 0.5;
            helper.setFont(Font.font("System", weight, size));
        }
        return size;
    }

    // dynamicky resize policek, okraju, list hracu i figurek
    private void resizeBoard() {
        closePromotionMenu();

        double available = Math.min(boardContainer.getWidth() - 24, boardContainer.getHeight() - 8);
        if (available <= 60) return;

        // okraj se souradnicemi tvori cca 4.2 % desky (min 16, max 30 px)
        currentBorderSize = Math.max(16, Math.min(30, available * 0.042));
        currentTileSize = (available - (currentBorderSize * 2)) / BOARD_SIZE;

        // zarovnani horniho a dolniho player baru na sirku desky
        double exactBoardWidth = (currentTileSize * BOARD_SIZE) + (currentBorderSize * 2);
        scalePlayerBar(topPlayerBox, exactBoardWidth);
        scalePlayerBar(bottomPlayerBox, exactBoardWidth);

        // resize rohu a fontu souradnic
        double coordFontSize = Math.max(9, currentBorderSize * 0.48);
        Font coordFont = Font.font("SansSerif", FontWeight.BOLD, coordFontSize);

        for (Pane corner : cornerPanes) {
            corner.setPrefSize(currentBorderSize, currentBorderSize);
        }
        for (Label l : colLabels) {
            l.setPrefSize(currentTileSize, currentBorderSize);
            l.setFont(coordFont);
        }
        for (Label l : rowLabels) {
            l.setPrefSize(currentBorderSize, currentTileSize);
            l.setFont(coordFont);
        }

        // resize vsech 64 policek a prekresleni obsahu
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                squarePanes[r][c].setPrefSize(currentTileSize, currentTileSize);
            }
        }
        refreshBoard();
    }

    // preskaluje sirku, vysku, avatar i font timeru v liste hrace
    private void scalePlayerBar(HBox playerBar, double exactBoardWidth) {
        if (playerBar == null) return;

        playerBar.setPrefWidth(exactBoardWidth);
        playerBar.setMaxWidth(exactBoardWidth);

        double barHeight = Math.max(34, Math.min(54, currentTileSize * 0.68));
        playerBar.setPrefHeight(barHeight);
        double vPad = Math.max(3, Math.min(10, currentTileSize * 0.12));
        playerBar.setPadding(new Insets(vPad, 0, vPad, 0));

        double avatarRadius = Math.max(11, Math.min(19, currentTileSize * 0.24));
        double nameFontSize = Math.max(13, Math.min(18, currentTileSize * 0.23));
        double timerFontSize = Math.max(13, Math.min(19, currentTileSize * 0.24));

        for (Node child : playerBar.getChildren()) {
            if (child instanceof Circle circle) {
                circle.setRadius(avatarRadius);
            } else if (child instanceof Label lbl) {
                if (lbl == whiteTimerLabel || lbl == blackTimerLabel) {
                    lbl.setFont(Font.font("Monospaced", FontWeight.BOLD, timerFontSize));
                } else {
                    lbl.setFont(Font.font("System", FontWeight.BOLD, nameFontSize));
                }
            }
        }
    }

    // === tlacitka v pravem panelu ===

    // toggle zvuku (mute / unmute)
    @FXML
    private void onToggleSoundClick() {
        soundManager.setEnabled(!soundManager.isEnabled());
        updateSoundButtonText();
        if (soundManager.isEnabled()) {
            soundManager.play(SoundManager.SoundType.MOVE);
        }
    }

    // nastavi ikonu zvuku podle stavu soundManageru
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

    // button vzdat se -> ukonci hru a vyhodnoti viteze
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

    // button zpet do menu -> stopne cas, zavre sit a nacte MainMenu.fxml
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

    // === navigace v historii tahu ===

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

    // skoci na vybrany snapshot v historii a oznaci radek v listu
    private void goToHistoryIndex(int newIndex) {
        if (historySnapshots.isEmpty()) return;
        int clamped = Math.max(0, Math.min(historySnapshots.size() - 1, newIndex));
        if (clamped == viewIndex) return;

        viewIndex = clamped;
        clearSelection();
        refreshBoard();
        updateHistoryNavButtons();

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

    // vrati zobrazeni na posledni pozici
    private void jumpToLatestSnapshot() {
        if (!historySnapshots.isEmpty() && viewIndex != historySnapshots.size() - 1) {
            viewIndex = historySnapshots.size() - 1;
            clearSelection();
            refreshBoard();
            updateHistoryNavButtons();
        }
    }

    // true kdyz prohlizime historii (read-only rezim)
    private boolean isViewingHistory() {
        return !historySnapshots.isEmpty() && viewIndex < historySnapshots.size() - 1;
    }

    // disable/enable tlacitek historie podle pozice
    private void updateHistoryNavButtons() {
        if (firstMoveBtn == null) return;
        boolean atStart = viewIndex <= 0;
        boolean atEnd = viewIndex >= historySnapshots.size() - 1;
        firstMoveBtn.setDisable(atStart);
        prevMoveBtn.setDisable(atStart);
        nextMoveBtn.setDisable(atEnd);
        lastMoveBtn.setDisable(atEnd);
    }

    // reset historie na aktualni pozici
    private void resetHistoryWithCurrentBoard() {
        historySnapshots.clear();
        historySnapshots.add(new BoardSnapshot(copyBoard(boardState), isOnMove, -1, -1, -1, -1));
        viewIndex = 0;
        updateHistoryNavButtons();
    }

    // rychla melka kopie pole figurek
    private Piece[][] copyBoard(Piece[][] source) {
        Piece[][] copy = new Piece[BOARD_SIZE][BOARD_SIZE];
        for (int r = 0; r < BOARD_SIZE; r++) {
            System.arraycopy(source[r], 0, copy[r], 0, BOARD_SIZE);
        }
        return copy;
    }

    // === logika hry a klikani ===

    // zakladni rozestaveni figurek (false = cerny, true = bily)
    private void initializeBoardData() {
        // cerne figury nahore (radek 0)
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

        // bile figury dole (radek 7)
        boardState[7][0] = new Rook(true);
        boardState[7][1] = new Knight(true);
        boardState[7][2] = new Bishop(true);
        boardState[7][3] = new Queen(true);
        boardState[7][4] = new King(true);
        boardState[7][5] = new Bishop(true);
        boardState[7][6] = new Knight(true);
        boardState[7][7] = new Rook(true);
    }

    // vytvori klikaci policko StackPane
    private StackPane createSquare(int visualRow, int visualCol) {
        StackPane square = new StackPane();
        square.setMinSize(0, 0);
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

    // hlavni logika po kliknuti na policko
    private void handleSquareClick(int row, int col) {
        // pri konci hry, v historii nebo pri promene pesce klikani ignorujeme
        if (gameOver || promotionOverlay != null || isViewingHistory()) return;

        // v online modu muze klikat jen hrac na tahu
        if (isOnline && isOnMove != isLocalPlayerWhite) return;

        Piece clickedPiece = boardState[row][col];

        // klik na vlastni figurku -> vyber nebo odznaceni
        if (clickedPiece != null && clickedPiece.isWhite() == isOnMove) {
            if (row == selectedRow && col == selectedCol) {
                clearSelection();
                refreshBoard();
            } else {
                selectPiece(row, col);
            }
            return;
        }

        // klik na prazdne pole nebo soupere bez vyberu nic nedela
        if (selectedRow == -1) return;

        Piece movingPiece = boardState[selectedRow][selectedCol];

        // check jestli je tah legalni
        if (isLegalMove(selectedRow, selectedCol, row, col, isOnMove)) {
            // dosel pesec na konec desky? -> otevreme dropdown promeny
            if (movingPiece instanceof Pawn && row == (movingPiece.isWhite() ? 0 : 7)) {
                showPromotionMenu(selectedRow, selectedCol, row, col, movingPiece.isWhite());
            } else {
                playMove(selectedRow, selectedCol, row, col, null, true);
            }
        } else {
            // nelegalni tah -> reset vyberu
            clearSelection();
            refreshBoard();
        }
    }

    // vybere figurku a ulozi jeji legalni tahy do highlight poli
    private void selectPiece(int row, int col) {
        clearSelection();
        selectedRow = row;
        selectedCol = col;

        for (int[] move : getLegalMoves(row, col, isOnMove)) {
            int targetRow = move[0];
            int targetCol = move[1];
            legalHighlights[targetRow][targetCol] = true;
            // check jestli jde o brani nebo en passant
            captureHighlights[targetRow][targetCol] = boardState[targetRow][targetCol] != null
                    || isEnPassantMove(row, col, targetRow, targetCol);
        }
        refreshBoard();
    }

    // reset vyberu figurky a highlight poli
    private void clearSelection() {
        selectedRow = -1;
        selectedCol = -1;
        legalHighlights = new boolean[BOARD_SIZE][BOARD_SIZE];
        captureHighlights = new boolean[BOARD_SIZE][BOARD_SIZE];
    }

    // provede tah, upravi stav desky, prepne hrace a pripadne posle tah po siti
    private void playMove(int startRow, int startCol, int targetRow, int targetCol, String promotion, boolean sendOverNetwork) {
        Piece movingPiece = boardState[startRow][startCol];
        Piece capturedPiece = boardState[targetRow][targetCol];
        boolean enPassantCapture = isEnPassantMove(startRow, startCol, targetRow, targetCol);
        boolean wasCapture = capturedPiece != null || enPassantCapture;
        boolean castling = isCastlingMove(movingPiece, startRow, startCol, targetRow, targetCol);

        // sestavi san notaci jeste pred zmenou pozice
        String moveNotation = buildSanNotation(movingPiece, startRow, startCol, targetRow, targetCol,
                wasCapture, castling, promotion);

        // kdyz byla sebrana vez, ztraci pravo na rosadu
        if (capturedPiece instanceof Rook) {
            revokeRookCastleRight(capturedPiece.isWhite(), targetRow, targetCol);
        }
        // pri en passant smazeme souperova pesce vedle
        if (enPassantCapture) {
            boardState[startRow][targetCol] = null;
        }

        // pohyb kralem nebo vezi rusi pravo na rosadu
        if (movingPiece instanceof King) {
            revokeKingCastleRights(movingPiece.isWhite());
        } else if (movingPiece instanceof Rook) {
            revokeRookCastleRight(movingPiece.isWhite(), startRow, startCol);
        }

        // presun figurky na nove pole
        boardState[targetRow][targetCol] = movingPiece;
        boardState[startRow][startCol] = null;

        // pri rosade presuneme i vez vedle krale
        if (castling) {
            int rookStartCol = targetCol == 6 ? 7 : 0;
            int rookTargetCol = targetCol == 6 ? 5 : 3;
            boardState[targetRow][rookTargetCol] = boardState[targetRow][rookStartCol];
            boardState[targetRow][rookStartCol] = null;
        }

        // promena pesce na konci desky za zvolenou figurku
        if (movingPiece instanceof Pawn && (targetRow == 0 || targetRow == 7)) {
            boardState[targetRow][targetCol] = createPromotedPiece(promotion, movingPiece.isWhite());
        }

        // skok pesce o 2 pole ulozi pole pro en passant v dalsim tahu
        if (movingPiece instanceof Pawn && Math.abs(targetRow - startRow) == 2) {
            enPassantRow = (startRow + targetRow) / 2;
            enPassantCol = startCol;
        } else {
            enPassantRow = -1;
            enPassantCol = -1;
        }

        // predani tahu, zapis pozice, snapshot, refresh a check sachu/matu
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

        // prida + nebo # a zapise tah do listu
        if (checkmateNow) {
            moveNotation += "#";
        } else if (nowInCheck) {
            moveNotation += "+";
        }
        recordMoveInHistory(moveNotation);

        // sfx podle typu tahu (mat > sach > rosada > capture > move)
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

        // odeslani tahu souperi v online modu
        if (isOnline && sendOverNetwork && networkManager != null) {
            String msg = "MOVE " + startRow + " " + startCol + " " + targetRow + " " + targetCol
                    + (promotion != null ? " " + promotion : "");
            networkManager.sendMessage(msg);
        }
    }

    // prevede tah do san notace (napr. e4, exd5, Qf3, O-O)
    private String buildSanNotation(Piece piece, int sRow, int sCol, int tRow, int tCol,
                                    boolean isCapture, boolean isCastling, String promotion) {
        if (isCastling) {
            return tCol == 6 ? "O-O" : "O-O-O";
        }

        // prevod indexu na sachove souradnice (a-h, 8-1)
        String targetSquare = "" + (char) ('a' + tCol) + (8 - tRow);
        if (piece instanceof Pawn) {
            String prefix = isCapture ? ((char) ('a' + sCol)) + "x" : "";
            String promo = promotion != null ? "=" + promotion.charAt(0) : "";
            return prefix + targetSquare + promo;
        }

        String pieceLetter = switch (piece) {
            case Knight k -> "K";
            case Queen q -> "Q";
            case Bishop b -> "B";
            case Rook r -> "R";
            default -> "K";
        };

        return pieceLetter + (isCapture ? "x" : "") + targetSquare;
    }

    // zapise tah do listu (bily a cerny tah na jeden radek)
    private void recordMoveInHistory(String san) {
        sanMoves.add(san);
        int moveNumber = (sanMoves.size() + 1) / 2;
        if (sanMoves.size() % 2 == 1) {
            // tah bileho -> novy radek
            moveHistoryList.getItems().add(moveNumber + ". " + san);
        } else {
            // tah cerneho -> dopise se na konec posledniho radku
            int lastIdx = moveHistoryList.getItems().size() - 1;
            String prev = moveHistoryList.getItems().get(lastIdx);
            moveHistoryList.getItems().set(lastIdx, prev + "   " + san);
        }
        moveHistoryList.scrollTo(moveHistoryList.getItems().size() - 1);
    }

    // === dropdown promeny pesce ===

    // zobrazi plovouci menu pro vyber figurky pri promene pesce
    private void showPromotionMenu(int startRow, int startCol, int targetRow, int targetCol, boolean white) {
        closePromotionMenu();

        // pruhledny overlay pres desku (klik mimo zrusi vyber)
        promotionOverlay = new Pane();
        promotionOverlay.setOnMouseClicked(e -> closePromotionMenu());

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

            // hover efekt
            optionTile.setOnMouseEntered(e ->
                    optionTile.setStyle("-fx-background-color: #e6e6e6; -fx-background-radius: 6; -fx-cursor: hand;"));
            optionTile.setOnMouseExited(e ->
                    optionTile.setStyle("-fx-background-color: transparent; -fx-background-radius: 6; -fx-cursor: hand;"));

            // klik na figurku dokonci tah
            optionTile.setOnMouseClicked(e -> {
                e.consume(); // at klik neprojde na overlay pod tim
                closePromotionMenu();
                playMove(startRow, startCol, targetRow, targetCol, choice, true);
            });

            menuBox.getChildren().add(optionTile);
        }

        // prepocet pozice menu primo nad cilove policko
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

    // zavre dropdown promeny
    private void closePromotionMenu() {
        if (promotionOverlay != null) {
            boardContainer.getChildren().remove(promotionOverlay);
            promotionOverlay = null;
        }
    }

    // vytvori instanci zvolene figurky pri promene
    private Piece createPromotedPiece(String choice, boolean white) {
        if ("Rook".equals(choice)) return new Rook(white);
        if ("Bishop".equals(choice)) return new Bishop(white);
        if ("Knight".equals(choice)) return new Knight(white);
        return new Queen(white);
    }

    // === status hry a pravidla ===

    // nastavi badge viteze a porazeneho nad krale
    private void setWinLossIcons(boolean whiteWon, javafx.scene.image.Image loserLightIcon, javafx.scene.image.Image loserDarkIcon) {
        if (whiteWon) {
            whiteKingEndIcon = winIcon;
            blackKingEndIcon = loserDarkIcon;
        } else {
            whiteKingEndIcon = loserLightIcon;
            blackKingEndIcon = winIcon;
        }
    }

    // nastavi badge remizy nad oba krale
    private void setDrawIcons() {
        whiteKingEndIcon = drawIconL;
        blackKingEndIcon = drawIconD;
    }

    // vyhodnoti stav partie po tahu (mat, pat, material, opakovani, resign)
    private void updateGameStatus() {
        boolean inCheck = isInCheck(isOnMove);
        boolean hasLegalMove = hasAnyLegalMove(isOnMove);
        String sideToMove = isOnMove ? "Bílý" : "Černý";

        // hrac na tahu nema legalni tah -> mat nebo pat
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

        // remiza kvuli nedostatku materialu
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

        // remiza trojim opakovanim pozice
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

        // ukonceni po kliknuti na resign v offline modu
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

        // hra pokracuje -> update status labelu a buttonu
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

    // check jestli je remiza kvuli nedostatku figurek
    private boolean isInsufficientMaterial() {
        int bishops = 0, knights = 0, bishopSquareColor = -1;
        boolean bishopsShareSquareColor = true;

        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                Piece piece = boardState[row][col];
                if (piece == null || piece instanceof King) continue;
                // pesec, vez nebo dama vzdy mat dat umi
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
        if (minorPieceCount <= 1) return true;
        return knights == 0 && bishops > 0 && bishopsShareSquareColor;
    }

    // === troji opakovani pozice ===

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

    // vytvori string key aktualni pozice (figurky + tah + rosady + en passant)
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

        // en passant pocitame jen kdyz ho jde v tu chvili realne zahrat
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

    // === validace tahu, sachu, rosady a en passant ===

    // check jestli ma hrac alespon jeden legalni tah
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

    // vrati pole povolenych souradnic [row, col] pro figurku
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
        int[][] moves = new int[count][2];
        System.arraycopy(candidates, 0, moves, 0, count);
        return moves;
    }

    // overi jestli je tah podle pravidel a nenecha vlastniho krale v sachu
    private boolean isLegalMove(int startRow, int startCol, int targetRow, int targetCol, boolean white) {
        if (!isOnBoard(startRow, startCol) || !isOnBoard(targetRow, targetCol)) return false;

        Piece movingPiece = boardState[startRow][startCol];
        Piece targetPiece = boardState[targetRow][targetCol];

        // nejde tahnout cizi figurkou, vzit vlastni ani sebrat krale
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

    // simulace tahu nanecisto -> posune, zkontroluje sach a vrati zpet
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

        // docasny posun v pameti
        boardState[startRow][startCol] = null;
        boardState[targetRow][targetCol] = movingPiece;
        if (enPassantCapture) boardState[startRow][targetCol] = null;
        if (castling) {
            boardState[startRow][rookTargetCol] = rook;
            boardState[startRow][rookStartCol] = null;
        }

        boolean safe = !isInCheck(movingPiece.isWhite());

        // vraceni figurek zpet
        boardState[startRow][startCol] = movingPiece;
        boardState[targetRow][targetCol] = targetPiece;
        if (enPassantCapture) boardState[startRow][targetCol] = enPassantPawn;
        if (castling) {
            boardState[startRow][rookStartCol] = rook;
            boardState[startRow][rookTargetCol] = null;
        }
        return safe;
    }

    // check podminek pro malou a velkou rosadu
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

        // mezi kralem a vezi nesmi nic stat
        int step = kingSide ? 1 : -1;
        for (int col = 4 + step; col != rookCol; col += step) {
            if (boardState[homeRow][col] != null) return false;
        }

        // kral nesmi byt v sachu ani prechazet pres ohrozene pole
        if (isSquareAttacked(homeRow, 4, !white)) return false;
        for (int col = 4 + step; ; col += step) {
            if (isSquareAttacked(homeRow, col, !white)) return false;
            if (col == targetCol) break;
        }
        return true;
    }

    // check jestli jde o rosadu (skok krale o 2 pole)
    private boolean isCastlingMove(Piece piece, int startRow, int startCol, int targetRow, int targetCol) {
        if (!(piece instanceof King)) return false;
        int homeRow = piece.isWhite() ? 7 : 0;
        return startRow == homeRow && startCol == 4 && targetRow == homeRow
                && (targetCol == 2 || targetCol == 6);
    }

    // check jestli pesec bere mimochodem (en passant)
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

    // najde krale dane barvy a overi jestli neni v sachu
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

    // pomocny check sachu nad snapshotem z historie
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

    // check jestli na policko utoci figurka dane barvy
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
                    // vez, strelec a dama musi mit volnou cestu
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

    // overi ze mezi startem a cilem nestoji zadna figurka
    private boolean pathIsClear(int startRow, int startCol, int targetRow, int targetCol) {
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

    // odebere obe prava na rosadu po pohybu krale
    private void revokeKingCastleRights(boolean white) {
        if (white) {
            whiteKingSideCastle = false;
            whiteQueenSideCastle = false;
        } else {
            blackKingSideCastle = false;
            blackQueenSideCastle = false;
        }
    }

    // odebere pravo na rosadu na strane konkretni veze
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

    // check jestli jsou souradnice uvnitr desky 0..7
    private boolean isOnBoard(int row, int col) {
        return row >= 0 && row < BOARD_SIZE && col >= 0 && col < BOARD_SIZE;
    }

    // === otoceni desky (flip) ===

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

    // v online hre ma kazdy svou barvu dole celou hru, v lokalni se otaci podle tahu
    private void updateBoardFlipState() {
        if (isOnline) {
            boardFlipped = !isLocalPlayerWhite;
        } else {
            boardFlipped = !isOnMove;
        }
        updatePlayerBarsOrder();
    }

    // prohodi horni a dolni player bar podle otoceni desky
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

    // updatuje popisky A-H a 8-1 podle otoceni desky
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

    // === vfx efekt pri matu ===

    // spusti particle efekt kolem matovaneho krale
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

        // 1. cerveny flash pres desku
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

        // 2. dva rozsirujici se kruhy kolem krale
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

        // 3. jiskry od matovaneho krale do vsech smeru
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

    // zastavi animaci matu a vycisti vfx overlay
    private void clearCheckmateVfx() {
        if (checkmateAnimation != null) {
            checkmateAnimation.stop();
            checkmateAnimation = null;
        }
        if (vfxOverlay != null) {
            vfxOverlay.getChildren().clear();
        }
    }

    // === vykreslovani sachovnice ===

    // prekresli souradnice a vsech 64 policek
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

    // vykresli jedno policko (pozadi, figurka, end badge, tecka tahu)
    private void updateSquareVisual(StackPane square, int row, int col) {
        square.getChildren().clear();

        BoardSnapshot currentSnap = historySnapshots.isEmpty() ? null : historySnapshots.get(viewIndex);
        Piece[][] displayedBoard = currentSnap != null ? currentSnap.board : boardState;
        boolean displayedTurn = currentSnap != null ? currentSnap.whiteToMove : isOnMove;

        ThemeManager.BoardTheme theme = ThemeManager.getBoardTheme();
        boolean isLight = (row + col) % 2 == 0;
        String background = isLight ? theme.getLightSquare() : theme.getDarkSquare();

        // highlight posledniho tahu
        if (currentSnap != null && ((row == currentSnap.lastStartRow && col == currentSnap.lastStartCol)
                || (row == currentSnap.lastTargetRow && col == currentSnap.lastTargetCol))) {
            background = isLight ? theme.getLightHighlight() : theme.getDarkHighlight();
        }

        // highlight vybrane figurky
        if (!isViewingHistory() && row == selectedRow && col == selectedCol) {
            background = theme.getLightHighlight();
        }

        // cerveny border kolem krale v sachu
        Piece piece = displayedBoard[row][col];
        boolean checkedKing = piece instanceof King && piece.isWhite() == displayedTurn
                && isInCheckOnBoard(displayedBoard, displayedTurn);
        String style = "-fx-background-color: " + background + ";";
        if (checkedKing) {
            double borderWidth = Math.max(2, currentTileSize * 0.055);
            style += " -fx-border-color: #e53935; -fx-border-width: " + borderWidth + ";";
        }
        square.setStyle(style);

        // 1. vrstva: obrazek figurky podle aktivniho skinu
        javafx.scene.image.Image pieceImg = getPieceImage(piece);
        if (pieceImg != null) {
            ImageView imageView = new ImageView(pieceImg);
            imageView.setFitWidth(currentTileSize * 0.85);
            imageView.setFitHeight(currentTileSize * 0.85);
            imageView.setPreserveRatio(true);
            imageView.setSmooth(true);
            square.getChildren().add(imageView);
        }

        // 2. vrstva: badge vysledku partie v rohu nad kralem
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

        // 3. vrstva: tecka mozneho tahu (klik projde skrz primo na policko)
        if (!isViewingHistory() && legalHighlights[row][col]) {
            ImageView dotView = new ImageView(moveDotImage);
            double scale = captureHighlights[row][col] ? 0.90 : 0.50;
            dotView.setFitWidth(currentTileSize * scale);
            dotView.setFitHeight(currentTileSize * scale);
            dotView.setPreserveRatio(true);
            dotView.setSmooth(true);
            dotView.setMouseTransparent(true);
            square.getChildren().add(dotView);
        }
    }

    // nacte obrazek figurky podle skinu v ThemeManageru a ulozi do cache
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

    // vytvori label souradnice (A-H nebo 1-8) pro okraj desky
    private Label createCoordinateLabel(String text, String style) {
        Label label = new Label(text);
        label.setFont(Font.font("SansSerif", FontWeight.BOLD, 13));
        label.setAlignment(Pos.CENTER);
        label.setPrefSize(currentBorderSize, currentBorderSize);
        label.setStyle(style);
        if (text.matches("[A-H]")) label.setPrefWidth(currentTileSize);
        else label.setPrefHeight(currentTileSize);
        return label;
    }
}