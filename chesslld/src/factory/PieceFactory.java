package factory;

import enums.Color;
import enums.PieceType;
import models.*;

public class PieceFactory {

    public static Piece createPiece(
            PieceType type, Color color) {

        switch (type) {

            case ROOK:
                return new Rook(color);

            case BISHOP:
                return new Bishop(color);

            case QUEEN:
                return new Queen(color);

            case KING:
                return new King(color);

            case KNIGHT:
                return new Knight(color);

            case PAWN:
                return new Pawn(color);

            default:
                throw new IllegalArgumentException(
                        "Invalid piece type");
        }
    }
}