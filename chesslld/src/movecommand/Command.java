package movecommand;

import models.Move;

public interface Command {

    void execute();

    void undo();

    Move getMove();
}
