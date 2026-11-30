import javafx.scene.image.Image;

public class Queen extends Piece {

    private final Image image;

    // konstruktor + nacteni obrazku
    public Queen(boolean isWhite) {
        super(isWhite);
        String imagePath = isWhite
                ? "/pieces_skin/skin01/white/L01queen.png"
                : "/pieces_skin/skin01/black/D01queen.png";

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

        // dama se pohybuje po primce (jako vez) nebo po diagonale (jako strelec)
        boolean isStraight = (startRow == targetRow || startCol == targetCol);
        boolean isDiagonal = (dRow == dCol);

        if (!isStraight && !isDiagonal) {
            return false;
        }

        // smer krokovani (-1, 0 nebo 1)
        int rowStep = Integer.compare(targetRow, startRow);
        int colStep = Integer.compare(targetCol, startCol);

        // kontrola volne cesty k cili
        int currentRow = startRow + rowStep;
        int currentCol = startCol + colStep;

        while (currentRow != targetRow || currentCol != targetCol) {
            if (board[currentRow][currentCol] != null) {
                return false; // v ceste stoji figurka
            }
            currentRow += rowStep;
            currentCol += colStep;
        }

        // cilove policko musi byt prazdne nebo na nem musi byt souper
        Piece targetPiece = board[targetRow][targetCol];
        return targetPiece == null || targetPiece.isWhite() != isWhite();
    }
}