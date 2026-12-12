import enums.Direction;
import enums.FoodType;
import enums.GameStatus;
import foodfactory.*;
import model.*;
import movementstrategy.NormalMovementStrategy;
import movementstrategy.WrapAroundMovementStrategy;

import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        GameBoard board = new GameBoard();
        Snake snake = new Snake(new Cell(0, 0));
        Player player = new Player("Player 1");
        List<FoodItem> foods = List.of(

                FoodItemFactory.createFood(
                        FoodType.NORMAL, new Cell(0, 2)),

                FoodItemFactory.createFood(
                        FoodType.BONUS, new Cell(2, 4)),

                FoodItemFactory.createFood(
                        FoodType.GOLDEN, new Cell(5, 6))
        );

        Game game = new Game(
                board,
                snake,
                player,
                foods,
                new NormalMovementStrategy()
        );

        Game game2 = new Game(
                board,
                snake,
                player,
                foods,
                new WrapAroundMovementStrategy()
        );

        game.startGame();

        game.move(Direction.RIGHT);

        game.setMovementStrategy(
                new WrapAroundMovementStrategy()
        );

        game.move(Direction.LEFT);
        System.out.println("===== SNAKE GAME =====");
        System.out.println("W - UP");
        System.out.println("S - DOWN");
        System.out.println("A - LEFT");
        System.out.println("D - RIGHT");
        System.out.println("Q - QUIT");

        try (Scanner scanner = new Scanner(System.in)) {

            while (!game.isGameOver()) {

                printBoard(game);

                System.out.print("Enter direction: ");

                if (!scanner.hasNextLine()) {
                    break;
                }

                String input = scanner.nextLine().trim();

                if (input.equalsIgnoreCase("Q")) {
                    break;
                }

                Direction direction = getDirection(input);

                if (direction == null) {
                    System.out.println("Invalid direction!");
                    continue;
                }

                game.move(direction);
            }
        }
        printBoard(game);
        // 8. Display final result
        if (game.getStatus() == GameStatus.COMPLETED) {

            System.out.println(
                    "Congratulations! You won!"
            );

        } else if (game.getStatus() == GameStatus.GAME_OVER) {

            System.out.println("Game Over! Collision detected.");

        } else {

            System.out.println("Game exited.");
        }

        System.out.println("Final Score: " + game.getScore());
        System.out.println("Final Length: " + game.getSnakeLength());
    }

    private static Direction getDirection(String input) {

        return switch (input.toUpperCase()) {

            case "W" -> Direction.UP;
            case "S" -> Direction.DOWN;
            case "A" -> Direction.LEFT;
            case "D" -> Direction.RIGHT;

            default -> null;
        };
    }

    private static void printBoard(Game game) {

        int rows = game.getBoard().getRows();
        int cols = game.getBoard().getCols();

        char[][] grid = new char[rows][cols];

        // Initialize empty cells
        for (char[] row : grid) {
            Arrays.fill(row, '.');
        }

        // Place current food
        FoodItem food = game.getCurrentFood();

        if (food != null) {

            Cell position = food.getPosition();

            grid[position.getRow()][position.getCol()]
                    = getFoodSymbol(food);
        }

        // Place snake
        List<Cell> body = game.getSnakeBody();

        for (int i = 0; i < body.size(); i++) {

            Cell cell = body.get(i);

            grid[cell.getRow()][cell.getCol()]
                    = i == 0 ? 'H' : 'O';
        }

        // Display game information
        System.out.println();
        System.out.println("========================");
        System.out.println("Score: " + game.getScore());
        System.out.println("Length: " + game.getSnakeLength());
        System.out.println("Status: " + game.getStatus());
        System.out.println("========================");

        // Display board
        for (char[] row : grid) {

            for (char cell : row) {
                System.out.print(cell + " ");
            }

            System.out.println();
        }

        System.out.println();
    }

    private static char getFoodSymbol(FoodItem food) {

        if (food instanceof NormalFood) {
            return 'N';
        }

        if (food instanceof BonusFood) {
            return 'B';
        }

        if (food instanceof GoldenFood) {
            return 'G';
        }

        return 'F';
    }
}