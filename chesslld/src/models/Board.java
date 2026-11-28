package models;

import enums.Color;
import enums.PieceType;
import factory.PieceFactory;

public class Board {

    private final Cell[][] cells;

    public Board() {

        cells = new Cell[8][8];

        for (int row = 0; row < 8; row++) {

            for (int col = 0; col < 8; col++) {

                Position position =
                        new Position(row, col);

                cells[row][col] =
                        new Cell(position);
            }
        }
    }

    public Piece getPiece(Position position) {

        int row = position.getRow();
        int col = position.getCol();

        return cells[row][col].getPiece();
    }

    public void setPiece(Position position, Piece piece) {

        int row = position.getRow();
        int col = position.getCol();

        cells[row][col].setPiece(piece);
    }

    public boolean isPathClear(Position from, Position to) {

        int rowDiff = to.getRow() - from.getRow();
        int colDiff = to.getCol() - from.getCol();

        // Reject the same position.
        if (rowDiff == 0 && colDiff == 0) {
            return false;
        }

        // Only horizontal, vertical or diagonal paths.
        if (rowDiff != 0 && colDiff != 0
                && Math.abs(rowDiff) != Math.abs(colDiff)) {
            return false;
        }

        int rowStep = Integer.compare(rowDiff, 0);
        int colStep = Integer.compare(colDiff, 0);

        int row = from.getRow() + rowStep;
        int col = from.getCol() + colStep;

        while (row != to.getRow()
                || col != to.getCol()) {

            if (cells[row][col].getPiece() != null) {
                return false;
            }

            row += rowStep;
            col += colStep;
        }

        return true;
    }

    public static Board standard() {

        Board board = new Board();

        board.initializePieces();

        return board;
    }

    private void initializePieces() {

        PieceType[] backRow = {
                PieceType.ROOK,
                PieceType.KNIGHT,
                PieceType.BISHOP,
                PieceType.QUEEN,
                PieceType.KING,
                PieceType.BISHOP,
                PieceType.KNIGHT,
                PieceType.ROOK
        };

        for (int col = 0; col < 8; col++) {

            // Black pieces
            setPiece(
                    new Position(0, col),
                    PieceFactory.createPiece(
                            backRow[col], Color.BLACK)
            );

            // Black pawns
            setPiece(
                    new Position(1, col),
                    PieceFactory.createPiece(
                            PieceType.PAWN, Color.BLACK)
            );

            // White pawns
            setPiece(
                    new Position(6, col),
                    PieceFactory.createPiece(
                            PieceType.PAWN, Color.WHITE)
            );

            // White pieces
            setPiece(
                    new Position(7, col),
                    PieceFactory.createPiece(
                            backRow[col], Color.WHITE)
            );
        }
    }

    public void apply(Move move) {

        setPiece(move.getFrom(), null);

        setPiece(
                move.getTo(),
                move.getMovedPiece()
        );
    }

    public void restore(Move move) {

        setPiece(
                move.getFrom(),
                move.getMovedPiece()
        );

        setPiece(
                move.getTo(),
                move.getCapturedPiece()
        );
    }

    public Move snapshotMove(Position from, Position to) {

        Piece movedPiece = getPiece(from);

        Piece capturedPiece = getPiece(to);

        return new Move(
                from,
                to,
                movedPiece,
                capturedPiece
        );
    }


}
