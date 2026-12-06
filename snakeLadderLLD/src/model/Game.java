package model;

import java.util.List;
import java.util.UUID;

public class Game {

    private final String gameId;
    private final List<Player> players;
    private final Board board;
    private final Dice dice;

    private int currentPlayerIndex;
    private GameStatus gameStatus;
    private Player winner;
    private int consecutiveSixes;

    public Game(List<Player> players, Board board, Dice dice) {

        if (players == null || players.size() != 2) {
            throw new IllegalArgumentException(
                    "Game must have exactly two players"
            );
        }

        this.gameId = UUID.randomUUID().toString();
        this.players = List.copyOf(players);
        this.board = board;
        this.dice = dice;
        this.currentPlayerIndex = 0;
        this.gameStatus = GameStatus.NOT_STARTED;
        this.winner = null;
        this.consecutiveSixes = 0;
    }

    public void startGame() {

        if (gameStatus != GameStatus.NOT_STARTED) {
            throw new IllegalStateException(
                    "Game has already been started"
            );
        }

        this.gameStatus = GameStatus.IN_PROGRESS;
    }

    public void playTurn() {

        // 1. Validate game state
        if (gameStatus != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException(
                    "Game is not in progress"
            );
        }

        // 2. Identify current player
        Player player = players.get(currentPlayerIndex);

        System.out.println(player.getName() + "'s turn:");

        // 3. Roll the dice
        int diceValue = dice.roll();

        System.out.println("Rolled: " + diceValue);

        // 4. Handle consecutive sixes
        if (diceValue == 6) {

            consecutiveSixes++;

            if (consecutiveSixes == 3) {

                System.out.println(
                        "Three consecutive sixes! Third roll discarded."
                );

                switchTurn();
                return;
            }

        } else {
            consecutiveSixes = 0;
        }

        // 5. Calculate landing position
        int newPosition = player.getPosition() + diceValue;

        // 6. Validate board boundary
        if (newPosition > board.getSize()) {

            System.out.println("Move exceeds board size.");

        } else {

            // 7. Check for snake or ladder
            Jump jump = board.getJump(newPosition);

            while  (jump != null) {

                System.out.println(
                        player.getName() + " "
                                + jump.getDescription() + " "
                                + jump.getStart() + " -> " + jump.getEnd()
                );

                newPosition = jump.getEnd();

                jump = board.getJump(newPosition);
            }

            // 8. Update player position
            player.moveTo(newPosition);

            System.out.println(
                    player.getName() + " moved to: " + newPosition
            );

            // 9. Check winning condition
            if (player.getPosition() == board.getSize()) {

                this.winner = player;
                this.gameStatus = GameStatus.COMPLETED;

                System.out.println(player.getName() + " has won!");

                return;
            }
        }

        // 10. Handle turn switching
        if (diceValue != 6) {

            switchTurn();

        } else {

            System.out.println(
                    player.getName() + " gets another roll!"
            );
        }
    }

    private void switchTurn() {

        consecutiveSixes = 0;

        currentPlayerIndex =
                (currentPlayerIndex + 1) % players.size();
    }

    public GameStatus getGameStatus() {
        return gameStatus;
    }

    public Player getWinner() {
        return winner;
    }

    public String getGameId() {
        return gameId;
    }
}