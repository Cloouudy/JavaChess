
import javafx.scene.image.Image;

public class Bishop extends Piece {

    private final Image image;

    public Bishop(boolean isWhite) {
        super(isWhite);
        String imagePath = isWhite
                ? "/pieces_skin/skin01/white/L01bishop.png"
                : "/pieces_skin/skin01/black/D01bishop.png";
        this.image = new Image(getClass().getResourceAsStream(imagePath));
    }

    @Override
    public Image getImage() {
        return image;
    }

    @Override
    public boolean isValidMove(int startRow, int startCol, int targetRow, int targetCol, Piece[][] board) {
        int dRow = Math.abs(targetRow - startRow);
        int dCol = Math.abs(targetCol - startCol);

        // bishop muze jen diagonalne
        if (dRow != dCol || dRow == 0) {
            return false;
        }

        // urceni smeru
        int rowDirection = Integer.compare(targetRow, startRow);
        int colDirection = Integer.compare(targetCol, startCol);

        // kontrola jestli cesta je volna
        int currentRow = startRow + rowDirection;
        int currentCol = startCol + colDirection;

        while (currentRow != targetRow && currentCol != targetCol) {
            if (board[currentRow][currentCol] != null) {
                return false; // cesta je blokovana
            }
            currentRow += rowDirection;
            currentCol += colDirection;
        }

        // target policko musi byt prazdne nebo tam musi byt nepratel
        Piece targetPiece = board[targetRow][targetCol];
        return targetPiece == null || targetPiece.isWhite() != isWhite();
    }
}