package models;

import enums.Color;
import enums.PieceType;

public class Queen extends Piece {

    public Queen(Color color) {
        super(color, PieceType.QUEEN);
    }

    @Override
    public boolean canMove(Board board,
                           Position from,
                           Position to) {

        int rowDiff = Math.abs(
                from.getRow() - to.getRow());

        int colDiff = Math.abs(
                from.getCol() - to.getCol());

        if (rowDiff == 0 && colDiff == 0) {
            return false;
        }

        boolean straight =
                rowDiff == 0 || colDiff == 0;

        boolean diagonal =
                rowDiff == colDiff;

        return (straight || diagonal)
                && board.isPathClear(from, to);
    }
}
