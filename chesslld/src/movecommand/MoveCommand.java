package movecommand;

import models.Board;
import models.Move;

public class MoveCommand implements Command {

    private final Board board;
    private final Move move;

    public MoveCommand(Board board, Move move) {
        this.board = board;
        this.move = move;
    }

    @Override
    public void execute() {
        board.apply(move);
    }

    @Override
    public void undo() {
        board.restore(move);
    }

    @Override
    public Move getMove() {
        return move;
    }
}
