package models;

import enums.Color;
import enums.PieceType;

public class Pawn extends Piece {

    public Pawn(Color color) {
        super(color, PieceType.PAWN);
    }

    @Override
    public boolean canMove(Board board,
                           Position from,
                           Position to) {

        int direction =
                getColor() == Color.WHITE ? -1 : 1;

        int startingRow =
                getColor() == Color.WHITE ? 6 : 1;

        int rowDiff = to.getRow() - from.getRow();

        int colDiff = Math.abs(
                to.getCol() - from.getCol());

        Piece target = board.getPiece(to);

        // Case 1: Move one square forward
        if (colDiff == 0 && rowDiff == direction) {

            return target == null;
        }

        // Case 2: Move two squares forward
        if (colDiff == 0
                && from.getRow() == startingRow
                && rowDiff == 2 * direction) {

            return target == null
                    && board.isPathClear(from, to);
        }

        // Case 3: Diagonal capture
        if (attacks(board, from, to)) {

            return target != null
                    && target.getColor() != getColor();
        }

        return false;
    }

    @Override
    public boolean attacks(Board board,
                           Position from,
                           Position to) {

        int direction =
                getColor() == Color.WHITE ? -1 : 1;

        int rowDiff = to.getRow() - from.getRow();

        int colDiff = Math.abs(
                to.getCol() - from.getCol());

        return rowDiff == direction && colDiff == 1;
    }
}
