package foodfactory;

import model.Cell;

import java.util.Objects;

public class BonusFood implements FoodItem {
    private final Cell position;

    public BonusFood(Cell position) {
        this.position = Objects.requireNonNull(position);
    }

    @Override
    public Cell getPosition() {
        return position;
    }

    @Override
    public int getPoints() {
        return 5;
    }

    @Override
    public int getGrowth() {
        return 2;
    }
}
