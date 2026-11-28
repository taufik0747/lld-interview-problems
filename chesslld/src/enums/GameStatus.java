package enums;

enum GameStatus {
    IN_PROGRESS,
    WHITE_WINS,
    BLACK_WINS,
    DRAW;

    public static GameStatus winFor(Color color) {
        return color == Color.WHITE ? WHITE_WINS : BLACK_WINS;
    }
}
