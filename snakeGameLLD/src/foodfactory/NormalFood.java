package foodfactory;

import model.Cell;

public class NormalFood implements FoodItem {

    private final Cell position;

    public NormalFood(Cell position) {
        this.position = position;
    }

    @Override
    public Cell getPosition() {
        return position;
    }

    @Override
    public int getPoints() {
        return 1;
    }

    @Override
    public int getGrowth() {
        return 1;
    }
}
