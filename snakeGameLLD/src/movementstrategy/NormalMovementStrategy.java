package movementstrategy;


import enums.Direction;
import model.Cell;
import model.GameBoard;

public class NormalMovementStrategy
        implements MovementStrategy {

    @Override
    public Cell getNextHead(
            Cell currentHead,
            Direction direction,
            GameBoard board) {

        int newRow = currentHead.getRow()
                + direction.getRowDelta();

        int newCol = currentHead.getCol()
                + direction.getColDelta();

        return new Cell(newRow, newCol);
    }
}
