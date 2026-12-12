package model;

import enums.GameStatus;

public class GameBoard {
    private static final int DEFAULT_SIZE = 8;
    private final int rows;
    private final int cols;

    public GameBoard(){
        this(DEFAULT_SIZE,DEFAULT_SIZE);
    }
    public GameBoard(int rows, int cols){
        this.rows=rows;
        this.cols=cols;
    }

    public boolean isValidCell(Cell cell){
        int row= cell.getRow();
        int col=cell.getCol();
        return row>=0 && row<rows && col>=0 && col<cols;
    }

    public int getRows(){
        return rows;
    }

    public int getCols() {
        return cols;
    }

}
