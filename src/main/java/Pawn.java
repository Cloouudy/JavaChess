import javafx.scene.image.Image;

public class Pawn extends Piece {

    private final Image image;

    // konstruktor + nacteni obrazku
    public Pawn(boolean isWhite) {
        super(isWhite);
        String imagePath = isWhite
                ? "/pieces_skin/skin01/white/L01pawn.png"
                : "/pieces_skin/skin01/black/D01pawn.png";
        this.image = new Image(getClass().getResourceAsStream(imagePath));
    }

    @Override
    public Image getImage() {
        return image;
    }

    // kontrola validniho tahu
    @Override
    public boolean isValidMove(int startRow, int startCol, int targetRow, int targetCol, Piece[][] board) {
        // bila jde nahoru (-1), cerna dolu (+1)
        int direction = isWhite() ? -1 : 1;
        int startRank = isWhite() ? 6 : 1; // startovni radek (6 pro bileho, 1 pro cerneho)

        int dRow = targetRow - startRow;
        int dCol = targetCol - startCol;

        // pohyb o 1 pole dopredu na prazdne policko
        if (dCol == 0 && dRow == direction && board[targetRow][targetCol] == null) {
            return true;
        }

        // prvni pohyb o 2 pole dopredu (ze startovniho radku, obe pole volna)
        if (dCol == 0 && startRow == startRank && dRow == 2 * direction) {
            int middleRow = startRow + direction;
            if (board[middleRow][targetCol] == null && board[targetRow][targetCol] == null) {
                return true;
            }
        }

        // brani sikmo o 1 pole
        if (Math.abs(dCol) == 1 && dRow == direction && board[targetRow][targetCol] != null) {
            // musi to byt souper
            if (board[targetRow][targetCol].isWhite() != isWhite()) {
                return true;
            }
        }

        return false; // jinak neplatny tah
    }
}