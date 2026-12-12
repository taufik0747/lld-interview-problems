package model;

import enums.Direction;
import enums.GameStatus;
import foodfactory.FoodItem;
import movementstrategy.MovementStrategy;
import movementstrategy.NormalMovementStrategy;

import java.util.List;
import java.util.Objects;

public class Game {
    private final GameBoard board;
    private final Snake snake;
    private final Player player;
    private final List<FoodItem> foods;
    private MovementStrategy movementStrategy;

    private int foodIndex;
    private GameStatus status;

    public Game(GameBoard board,
                Snake snake,
                Player player,
                List<FoodItem> foods,
                MovementStrategy movementStrategy) {

        this.board = Objects.requireNonNull(board);
        this.snake = Objects.requireNonNull(snake);
        this.player = Objects.requireNonNull(player);
        this.foods = List.copyOf(foods);

        this.movementStrategy =
                Objects.requireNonNull(movementStrategy);

        this.foodIndex = 0;
        this.status = GameStatus.NOT_STARTED;


    }

    public Game(GameBoard board,
                Snake snake,
                Player player,
                List<FoodItem> foods) {

        this(board, snake, player, foods,
                new NormalMovementStrategy());
    }

    public void setMovementStrategy(
            MovementStrategy movementStrategy) {

        this.movementStrategy =
                Objects.requireNonNull(movementStrategy);
    }

    public void startGame() {

        if (status != GameStatus.NOT_STARTED) {
            throw new IllegalStateException(
                    "Game has already started"
            );
        }

        status = GameStatus.IN_PROGRESS;
    }

    public FoodItem getCurrentFood() {

        if (foodIndex >= foods.size()) {
            return null;
        }

        FoodItem food = foods.get(foodIndex);

        if (snake.occupies(food.getPosition())) {
            return null;
        }

        return food;
    }

    public void move(Direction direction) {

        if (status != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException(
                    "Game is not in progress"
            );
        }

        Objects.requireNonNull(direction);

        // 1. Delegate movement calculation to strategy
        Cell newHead = movementStrategy.getNextHead(
                snake.getHead(),
                direction,
                board
        );

        // 2. Validate board boundaries
        if (!board.isValidCell(newHead)) {
            status = GameStatus.GAME_OVER;
            return;
        }

        // 3. Identify food consumption
        FoodItem currentFood = getCurrentFood();

        boolean isEatingFood = currentFood != null
                && newHead.equals(currentFood.getPosition());

        int growth = isEatingFood
                ? currentFood.getGrowth()
                : 0;

        // 4. Check self-collision
        if (snake.isSelfCollision(newHead, growth)) {
            status = GameStatus.GAME_OVER;
            return;
        }

        // 5. Apply growth
        if (isEatingFood) {
            snake.grow(growth);
        }

        // 6. Move the snake
        snake.move(newHead);

        // 7. Update player score and food index
        if (isEatingFood) {

            player.addScore(currentFood.getPoints());

            foodIndex++;

            if (foodIndex == foods.size()) {
                status = GameStatus.COMPLETED;
            }
        }
    }

    public GameStatus getStatus() {
        return status;
    }

    public int getScore() {
        return player.getScore();
    }

    public int getSnakeLength() {
        return snake.getLength();
    }

    public List<Cell> getSnakeBody() {
        return snake.getBody();
    }

    public GameBoard getBoard() {
        return board;
    }

    public boolean isGameOver() {
        return status == GameStatus.GAME_OVER
                || status == GameStatus.COMPLETED;
    }
}
