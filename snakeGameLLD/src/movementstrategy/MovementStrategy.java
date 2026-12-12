package movementstrategy;


import model.Cell;
import enums.Direction;
import model.GameBoard;

public interface MovementStrategy {

    Cell getNextHead(
            Cell currentHead,
            Direction direction,
            GameBoard board
    );
}