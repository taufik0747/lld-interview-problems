package foodfactory;

import model.Cell;

public interface FoodItem {
    Cell getPosition();

    int getPoints();

    int getGrowth();
}
