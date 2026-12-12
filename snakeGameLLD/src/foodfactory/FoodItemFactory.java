package foodfactory;

import enums.FoodType;
import model.Cell;

public class FoodItemFactory {

    public static FoodItem createFood(FoodType type, Cell position){
        return switch (type){
            case NORMAL -> new NormalFood(position);
            case BONUS -> new BonusFood(position);
            case GOLDEN -> new GoldenFood(position);
        };
    }
}
