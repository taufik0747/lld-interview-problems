package model;

public class Player {
    private final String name;
    private int position;

    public Player(String name){
        this.name=name;
        this.position=0;
    }

    public String getName() {
        return name;
    }

    public int getPosition(){
        return position;
    }

    public void moveTo(int position) {
        if (position < 0) {
            throw new IllegalArgumentException("Invalid position");
        }

        this.position = position;
    }
}
