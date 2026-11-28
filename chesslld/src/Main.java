import enums.Color;
import enums.PieceType;
import factory.PieceFactory;
import models.Board;
import models.Move;
import models.Piece;
import models.Position;
import movecommand.Command;
import movecommand.MoveCommand;
import movecommand.MoveHistory;

public class Main {

    public static void main(String[] args) {

        Board board = new Board();

        MoveHistory history = new MoveHistory();

        Piece rook = PieceFactory.createPiece(
                PieceType.ROOK, Color.WHITE);

        Piece pawn = PieceFactory.createPiece(
                PieceType.PAWN, Color.BLACK);

        Position from = new Position(4, 1);
        Position to = new Position(4, 6);

        board.setPiece(from, rook);
        board.setPiece(to, pawn);

        // Validate piece-specific movement
        if (!rook.canMove(board, from, to)) {
            throw new IllegalArgumentException(
                    "Invalid movement");
        }

        // Capture the current state
        Move move = board.snapshotMove(from, to);

        // Create the command
        Command command = new MoveCommand(board, move);

        // Execute the capture
        history.execute(command);

        System.out.println("After execution:");

        System.out.println(board.getPiece(from) == null);
        System.out.println(board.getPiece(to) == rook);
        System.out.println(history.getMoves().size());

        // Undo
        history.undo();

        System.out.println("After undo:");

        System.out.println(board.getPiece(from) == rook);
        System.out.println(board.getPiece(to) == pawn);
        System.out.println(history.getMoves().size());

        // Redo
        history.redo();

        System.out.println("After redo:");

        System.out.println(board.getPiece(from) == null);
        System.out.println(board.getPiece(to) == rook);
        System.out.println(history.getMoves().size());
    }
}