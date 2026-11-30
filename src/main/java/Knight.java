import javafx.scene.image.Image;

public class Knight extends Piece {

    private final Image image;

    // konstruktor + nacteni obrazku
    public Knight(boolean isWhite) {
        super(isWhite);
        String imagePath = isWhite
                ? "/pieces_skin/skin01/white/L01knight.png"
                : "/pieces_skin/skin01/black/D01knight.png";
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

        // skok do L (2 pole jednim smerem a 1 pole druhym)
        boolean isLMove = (dRow == 2 && dCol == 1) || (dRow == 1 && dCol == 2);

        if (!isLMove) {
            return false;
        }

        // cilove policko musi byt prazdne nebo na nem musi byt souper
        Piece targetPiece = board[targetRow][targetCol];
        return targetPiece == null || targetPiece.isWhite() != isWhite();
    }
}