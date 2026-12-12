package foodfactory;

import model.Cell;

import java.util.Objects;

public class GoldenFood implements FoodItem {

    private final Cell position;

    public GoldenFood(Cell position) {
        this.position = Objects.requireNonNull(position);
    }

    @Override
    public Cell getPosition() {
        return position;
    }

    @Override
    public int getPoints() {
        return 10;
    }

    @Override
    public int getGrowth() {
        return 3;
    }
}
