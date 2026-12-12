package movementstrategy;


import enums.Direction;
import model.Cell;
import model.GameBoard;

public class WrapAroundMovementStrategy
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

        newRow = Math.floorMod(newRow, board.getRows());

        newCol = Math.floorMod(newCol, board.getCols());

        return new Cell(newRow, newCol);
    }
}
