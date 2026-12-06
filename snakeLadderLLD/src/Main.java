import model.*;

import java.util.List;

public class Main {

    public static void main(String[] args) {

        // 1. Create players
        Player player1 = new Player("Player 1");
        Player player2 = new Player("Player 2");

        List<Player> players = List.of(player1, player2);

        // 2. Configure snakes and ladders
        List<Jump> jumps = List.of(
                new Snake(98, 28),
                new Snake(95, 56),
                new Snake(62, 19),
                new Snake(48, 10),

                new Ladder(3, 22),
                new Ladder(8, 30),
                new Ladder(28, 55),
                new Ladder(71, 92)
        );

        // 3. Create board
        Board board = new Board(100, jumps);

        // 4. Create dice
        Dice dice = new Dice();

        // 5. Initialize game
        Game game = new Game(players, board, dice);

        System.out.println("Game ID: " + game.getGameId());

        // 6. Start game
        game.startGame();

        // 7. Simulate gameplay
        while (game.getGameStatus() == GameStatus.IN_PROGRESS) {
            game.playTurn();
            System.out.println("--------------------");
        }

        // 8. Display winner
        System.out.println("Game Completed!");
        System.out.println(
                "Winner: " + game.getWinner().getName()
        );
    }
}