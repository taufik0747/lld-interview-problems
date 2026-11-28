package models;

import enums.*;



public class Rook extends Piece {

    public Rook(Color color) {
        super(color, PieceType.ROOK);
    }

    @Override
    public boolean canMove(
            Board board,
            Position from,
            Position to) {

        boolean sameRow =
                from.getRow() == to.getRow();

        boolean sameCol =
                from.getCol() == to.getCol();

        // Cannot move to the same position
        if (sameRow && sameCol) {
            return false;
        }

        return (sameRow || sameCol)
                && board.isPathClear(from, to);
    }
}
