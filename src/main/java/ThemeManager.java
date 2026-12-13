import javafx.scene.image.Image;
import java.io.InputStream;
import java.util.prefs.Preferences;

public class ThemeManager {

    // 9 barevnych kombinaci sachovnice (svetle pole, tmave pole, zvyrazneni posledniho tahu)
    public enum BoardTheme {
        GREEN("Zelena (Vychozi)", "#eeeed2", "#769656", "#f5f682", "#b9ca43"),
        BLUE("Ledova", "#dee3e6", "#8ca2ad", "#9bc7e4", "#6fa8dc"),
        BROWN("Drevena", "#f0d9b5", "#b58863", "#cdd26a", "#aaa23a"),
        GRAY("Seda", "#e8e8e8", "#7d8796", "#f5f682", "#b9ca43"),
        PURPLE("Kralovska", "#ede5f5", "#8869a5", "#d8b4f8", "#a87fd1"),
        EMERALD("Turnaj", "#eaebd0", "#558b6e", "#f5f682", "#a3c96b"),
        CORAL("Terakota", "#f5e6d8", "#c1665b", "#f7ec74", "#d69e49"),
        MIDNIGHT("Polarni noc", "#cfd8dc", "#455a64", "#80deea", "#26a69a"),
        CHRISTMAS("Jolly chess", "#ffffff", "#ff0015", "#ffe79e", "#ff5b1e");

        private final String displayName;
        private final String lightSquare;
        private final String darkSquare;
        private final String lightHighlight;
        private final String darkHighlight;

        BoardTheme(String displayName, String lightSquare, String darkSquare,
                   String lightHighlight, String darkHighlight) {
            this.displayName = displayName;
            this.lightSquare = lightSquare;
            this.darkSquare = darkSquare;
            this.lightHighlight = lightHighlight;
            this.darkHighlight = darkHighlight;
        }

        public String getLightSquare() { return lightSquare; }
        public String getDarkSquare() { return darkSquare; }
        public String getLightHighlight() { return lightHighlight; }
        public String getDarkHighlight() { return darkHighlight; }

        @Override
        public String toString() {
            return displayName;
        }
    }

    // 3 sady figurek (slozky v src/main/resources/pieces_skin/)
    public enum PieceSet {
        SKIN01("Klasicka (Vychozi)", "pieces_skin/skin01/", "01"),
        SKIN02("Fantasy", "pieces_skin/skin02/", "02"),
        SKIN03("Neo", "pieces_skin/skin03/", "03");

        private final String displayName;
        private final String folderPath;
        private final String code;

        PieceSet(String displayName, String folderPath, String code) {
            this.displayName = displayName;
            this.folderPath = folderPath;
            this.code = code;
        }

        public String getFolderPath() { return folderPath; }
        public String getCode() { return code; }

        @Override
        public String toString() {
            return displayName;
        }
    }

    private static final Preferences PREFS = Preferences.userNodeForPackage(ThemeManager.class);
    private static BoardTheme currentBoardTheme = loadSavedBoardTheme();
    private static PieceSet currentPieceSet = loadSavedPieceSet();

    public static BoardTheme getBoardTheme() {
        return currentBoardTheme;
    }

    public static void setBoardTheme(BoardTheme theme) {
        if (theme != null) {
            currentBoardTheme = theme;
            PREFS.put("boardTheme", theme.name());
        }
    }

    public static PieceSet getPieceSet() {
        return currentPieceSet;
    }

    public static void setPieceSet(PieceSet pieceSet) {
        if (pieceSet != null) {
            currentPieceSet = pieceSet;
            PREFS.put("pieceSet", pieceSet.name());
        }
    }

    // Nacte obrazek figurky pro aktivni skin (pri chybejicim souboru pouzije skin01)
    public static Image loadPieceImage(boolean isWhite, String pieceName) {
        InputStream stream = ThemeManager.class.getResourceAsStream(
                buildPiecePath(currentPieceSet, isWhite, pieceName));

        if (stream == null && currentPieceSet != PieceSet.SKIN01) {
            stream = ThemeManager.class.getResourceAsStream(
                    buildPiecePath(PieceSet.SKIN01, isWhite, pieceName));
        }

        return stream != null ? new Image(stream) : null;
    }

    private static String buildPiecePath(PieceSet set, boolean isWhite, String pieceName) {
        String colorFolder = isWhite ? "white/" : "black/";
        String colorPrefix = isWhite ? "L" : "D";
        return "/" + set.getFolderPath() + colorFolder + colorPrefix + set.getCode()
                + pieceName.toLowerCase() + ".png";
    }

    private static BoardTheme loadSavedBoardTheme() {
        try {
            return BoardTheme.valueOf(PREFS.get("boardTheme", BoardTheme.GREEN.name()));
        } catch (IllegalArgumentException e) {
            return BoardTheme.GREEN;
        }
    }

    private static PieceSet loadSavedPieceSet() {
        try {
            return PieceSet.valueOf(PREFS.get("pieceSet", PieceSet.SKIN01.name()));
        } catch (IllegalArgumentException e) {
            return PieceSet.SKIN01;
        }
    }
}