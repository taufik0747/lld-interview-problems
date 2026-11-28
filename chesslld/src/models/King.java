package models;

import enums.Color;
import enums.PieceType;

public class King extends Piece {

    public King(Color color) {
        super(color, PieceType.KING);
    }

    @Override
    public boolean canMove(Board board,
                           Position from,
                           Position to) {

        int rowDiff = Math.abs(
                from.getRow() - to.getRow());

        int colDiff = Math.abs(
                from.getCol() - to.getCol());

        return Math.max(rowDiff, colDiff) == 1;
    }
}