package movecommand;

import models.Move;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

public class MoveHistory {

    private final Deque<Command> undoStack =
            new ArrayDeque<>();

    private final Deque<Command> redoStack =
            new ArrayDeque<>();

    public void execute(Command command) {

        command.execute();

        undoStack.push(command);

        redoStack.clear();
    }

    public boolean undo() {

        if (undoStack.isEmpty()) {
            return false;
        }

        Command command = undoStack.peek();

        command.undo();

        undoStack.pop();

        redoStack.push(command);

        return true;
    }

    public boolean redo() {

        if (redoStack.isEmpty()) {
            return false;
        }

        Command command = redoStack.peek();

        command.execute();

        redoStack.pop();

        undoStack.push(command);

        return true;
    }

    public List<Move> getMoves() {

        List<Move> moves = new ArrayList<>();

        Iterator<Command> iterator =
                undoStack.descendingIterator();

        while (iterator.hasNext()) {

            moves.add(iterator.next().getMove());
        }

        return Collections.unmodifiableList(moves);
    }
}
