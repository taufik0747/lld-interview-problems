package models;

import enums.*;

public class Bishop extends Piece {

    public Bishop(Color color) {
        super(color, PieceType.BISHOP);
    }

    @Override
    public boolean canMove(
            Board board,
            Position from,
            Position to) {

        int rowDiff = Math.abs(
                from.getRow() - to.getRow());

        int colDiff = Math.abs(
                from.getCol() - to.getCol());

        return rowDiff > 0
                && rowDiff == colDiff
                && board.isPathClear(from, to);
    }
}
