package models;

import enums.Color;
import enums.PieceType;

public class Knight extends Piece {

    public Knight(Color color) {
        super(color, PieceType.KNIGHT);
    }

    @Override
    public boolean canMove(Board board,
                           Position from,
                           Position to) {

        int rowDiff = Math.abs(
                from.getRow() - to.getRow());

        int colDiff = Math.abs(
                from.getCol() - to.getCol());

        return (rowDiff == 2 && colDiff == 1)
                || (rowDiff == 1 && colDiff == 2);
    }
}