package model;

public class Player {
    private final String name;
    private int score;

    public Player(String name){
        this.name=name;
        this.score=0;
    }

    public void addScore(int points) {

        if (points <= 0) {
            throw new IllegalArgumentException(
                    "Points must be positive"
            );
        }

        score += points;
    }

    public String getName() {
        return name;
    }

    public int getScore() {
        return score;
    }
}
