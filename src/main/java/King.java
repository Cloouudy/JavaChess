import javafx.scene.image.Image;

public class King extends Piece {

    private final Image image;

    // konstruktor + nacteni obrazku
    public King(boolean isWhite) {
        super(isWhite);
        String imagePath = isWhite
                ? "/pieces_skin/skin01/white/L01king.png"
                : "/pieces_skin/skin01/black/D01king.png";
        this.image = new Image(getClass().getResourceAsStream(imagePath));
    }

    @Override
    public Image getImage() {
        return image;
    }

    // kontrola validniho tahu
    @Override
    public boolean isValidMove(int startRow, int startCol, int targetRow, int targetCol, Piece[][] board) {
        int dRow = Math.abs(targetRow - startRow);
        int dCol = Math.abs(targetCol - startCol);

        // kral nemuze zustat na miste
        if (dRow == 0 && dCol == 0) {
            return false;
        }

        // pohyb max o 1 policko do vsech smeru
        boolean isOneSquareMove = dRow <= 1 && dCol <= 1;

        if (!isOneSquareMove) {
            return false;
        }

        // cilove policko musi byt prazdne nebo na nem musi byt souper
        Piece targetPiece = board[targetRow][targetCol];
        return targetPiece == null || targetPiece.isWhite() != isWhite();
    }
}