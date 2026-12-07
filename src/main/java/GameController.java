import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

public class GameController {

    // Prvky napojene z GameView.fxml (Scene Builder) podle fx:id
    @FXML private StackPane boardContainer;
    @FXML private HBox topPlayerBox;
    @FXML private HBox bottomPlayerBox;
    @FXML private Label statusLabel;
    @FXML private Button resignButton;
    @FXML private ListView<String> moveHistoryList;

    @FXML private Label blackTimerLabel;
    @FXML private Label whiteTimerLabel;

    // Zakladni rozmery desky (sirka okraje se souradnicemi a pocet policek 8x8)
    private static final int BORDER_SIZE = 28;
    private static final int BOARD_SIZE = 8;
    private double currentTileSize = 75;

    private GridPane grid;
    private Pane promotionOverlay; // pruhledna vrstva pres desku pri promene pesce
    private final List<Label> colLabels = new ArrayList<>(); // seznam popisku A-H pro zmenu velikosti
    private final List<Label> rowLabels = new ArrayList<>(); // seznam popisku 8-1 pro zmenu velikosti

    // Obrazek tecky pro vykresleni moznych tahu (nacteny jednou pri startu)
    private final javafx.scene.image.Image moveDotImage =
            new javafx.scene.image.Image(getClass().getResourceAsStream("/moveDot.png"));

    // Stav hry a pamet sachovnice
    private boolean isOnMove = true; // true = hraje bily, false = hraje cerny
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

        // Vlozeni hotove sachovnice do leveho kontejneru ze Scene Builderu
        boardContainer.getChildren().add(grid);

        // Posluchace na zmenu sirky a vysky okna -> automaticky prepocita velikost desky
        boardContainer.widthProperty().addListener((obs, oldVal, newVal) -> resizeBoard());
        boardContainer.heightProperty().addListener((obs, oldVal, newVal) -> resizeBoard());

        // Vychozi skryti casomir (zobrazi se v initGame, pokud je zvolen casovy limit)
        if (blackTimerLabel != null && whiteTimerLabel != null) {
            blackTimerLabel.setVisible(false);
            blackTimerLabel.setManaged(false);
            whiteTimerLabel.setVisible(false);
            whiteTimerLabel.setManaged(false);
        }

        refreshBoard();
        updateGameStatus();
    }

    // Inicializace hry podle nastaveni z MainMenu
    public void initGame(int timeSeconds, boolean isOnline, boolean isLocalPlayerWhite, NetworkManager networkManager) {
        this.isOnline = isOnline;
        this.isLocalPlayerWhite = isLocalPlayerWhite;
        this.networkManager = networkManager;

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
            // Pripojeni posluchace pro prichozi tahy ze site
            networkManager.setOnMessageReceived(this::handleNetworkMessage);
            resignButton.setText("Vzdát se");
            updateGameStatus();
        }
        if (isOnline && networkManager != null) {
            // Pripojeni posluchacu pro prichozi tahy a odpojeni soupere
            networkManager.setOnMessageReceived(this::handleNetworkMessage);
            networkManager.setOnDisconnected(this::handleOpponentDisconnected);
            resignButton.setText("Vzdát se");
            updateGameStatus();
        }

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
            gameResult = isLocalPlayerWhite ? "1-0" : "0-1";
            statusLabel.setText("Soupeř se vzdal! Vyhrál jsi.");
            resignButton.setDisable(true);
        } else if (message.equals("LEAVE")) {
            handleOpponentDisconnected();;
        }
    }

    // Ukonci hru, pokud souper zavrel aplikaci nebo odesel do menu
    private void handleOpponentDisconnected() {
        if (gameOver) return;
        gameOver = true;
        if (chessClock != null) chessClock.stop();
        closePromotionMenu();
        gameResult = isLocalPlayerWhite ? "1-0" : "0-1";
        statusLabel.setText("Soupeř opustil hru! Vyhrál jsi.");
        resignButton.setDisable(true);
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
        gameResult = whiteRanOut ? "0-1" : "1-0";
        statusLabel.setText(whiteRanOut ? "Čas vypršel! Vyhrál Černý." : "Čas vypršel! Vyhrál Bílý.");
        resignButton.setDisable(true);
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
            rowLabels.add(leftLbl);
            rowLabels.add(rightLbl);
            grid.add(leftLbl, 0, row + 1);
            grid.add(rightLbl, BOARD_SIZE + 1, row + 1);
        }

        // Vygenerovani 64 hracich policek a ulozeni do pole i do mrizky
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                StackPane square = createSquare(row, col);
                squarePanes[row][col] = square;
                grid.add(square, col + 1, row + 1);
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
            }
        }
    }


    // Tlacitko vzdat se -> ukonci hru a vyhodnoti viteze
    @FXML
    private void onResignClick() {
        if (gameOver) return;
        if (chessClock != null) chessClock.stop();

        if (isOnline) {
            gameOver = true;
            gameResult = isLocalPlayerWhite ? "0-1" : "1-0";
            statusLabel.setText("Vzdal ses! Vyhrál soupeř.");
            resignButton.setDisable(true);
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

    // Vytvori jedno klikaci policko StackPane (umoznuje vrstvit figurku a tecku na sebe)
    private StackPane createSquare(int row, int col) {
        StackPane square = new StackPane();
        square.setPrefSize(currentTileSize, currentTileSize);
        square.setAlignment(Pos.CENTER);
        square.setOnMouseClicked(event -> handleSquareClick(row, col)); // pri kliknuti zavola handleSquareClick
        return square;
    }


    // Hlavni logika po kliknuti na jakekoliv policko
    private void handleSquareClick(int row, int col) {
        // Kdyz uz skoncila hra nebo je otevrena nabidka promeny pesce, klikani ignorujeme
        if (gameOver || promotionOverlay != null) return;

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
        boolean castling = isCastlingMove(movingPiece, startRow, startCol, targetRow, targetCol);

        // Sestaveni sachoveho zapisu tahu jeste pred zmenou pozic na desce
        String moveNotation = buildSanNotation(movingPiece, startRow, startCol, targetRow, targetCol,
                capturedPiece != null || enPassantCapture, castling, promotion);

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

        // Predani tahu souperi, prekresleni desky a kontrola sachu/matu
        isOnMove = !isOnMove;
        clearSelection();
        refreshBoard();
        updateGameStatus();

        if (hasTimeLimit) {
            updateTimerLabels();
        }

        // Pridani znaku sachu (+) nebo matu (#) a zapis do praveho panelu
        if (gameOver && isInCheck(isOnMove)) {
            moveNotation += "#";
        } else if (isInCheck(isOnMove)) {
            moveNotation += "+";
        }
        recordMoveInHistory(moveNotation);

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

            ImageView icon = new ImageView(samplePiece.getImage());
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
        int topRow = white ? 0 : 4;
        StackPane anchorSquare = squarePanes[topRow][targetCol];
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

    // Vyhodnoti stav partie po kazdem tahu (sachmat, pat, nedostatek materialu, vzdani se)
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
                statusLabel.setText("Šachmat! Vyhrává " + (isOnMove ? "Černý" : "Bílý"));
            } else {
                gameResult = "1/2-1/2";
                statusLabel.setText("Remíza - Pat");
            }
            return;
        }

        // Kontrola, jestli na desce zbyva dost figurek na to dat mat
        if (isInsufficientMaterial()) {
            gameOver = true;
            if (chessClock != null) chessClock.stop();
            resignButton.setDisable(true);
            gameResult = "1/2-1/2";
            statusLabel.setText("Remíza - Nedostatek materiálu");
            return;
        }

        // Kontrola, jestli nekdo nekliknul na tlacitko Vzdat se v offline rezimu
        if (resign) {
            gameOver = true;
            if (chessClock != null) chessClock.stop();
            resignButton.setDisable(true);
            gameResult = isOnMove ? "0-1" : "1-0";
            if (isOnMove) {
                statusLabel.setText("Černý vyhrál - bílý rezignoval");
            } else {
                statusLabel.setText("Bílý vyhrál - černý rezignoval");
            }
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
    //  VYKRESLOVANI SACHOVNICE
    // ===============================

    // Prekresli vsech 64 policek na obrazovce
    private void refreshBoard() {
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                updateSquareVisual(squarePanes[row][col], row, col);
            }
        }
    }

    // Vykresli jedno konkretni policko (barva, figurka a pripadne tecka mozneho tahu)
    private void updateSquareVisual(StackPane square, int row, int col) {
        square.getChildren().clear();

        boolean isLight = (row + col) % 2 == 0;
        String background = isLight ? "#eeeed2" : "#769656"; // Chess.com zelena & kremova

        // zvyrazneni vybrane figurky zlute
        if (row == selectedRow && col == selectedCol) {
            background = "#f6f669";
        }

        // Cerveny ramecek kolem krale, kdyz je v sachu
        Piece piece = boardState[row][col];
        boolean checkedKing = piece instanceof King && isInCheck(piece.isWhite());
        String style = "-fx-background-color: " + background + ";";
        if (checkedKing) {
            style += " -fx-border-color: #e53935; -fx-border-width: 4;";
        }
        square.setStyle(style);

        // 1. vrstva: vykresleni obrazku figurky, pokud na policku stoji
        if (piece != null && piece.getImage() != null) {
            ImageView imageView = new ImageView(piece.getImage());
            imageView.setFitWidth(currentTileSize * 0.85);
            imageView.setFitHeight(currentTileSize * 0.85);
            imageView.setPreserveRatio(true);
            imageView.setSmooth(true);
            square.getChildren().add(imageView);
        }

        // 2. vrstva: vykresleni tecky povoleneho tahu pres policko/figurku
        if (legalHighlights[row][col]) {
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