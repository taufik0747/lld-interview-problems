package model;

public class Ladder extends Jump{
    public Ladder(int start, int end) {
        super(start, end);
        if(start>=end){
            throw new IllegalArgumentException("Ladder end should always be greater than its start");
        }
    }

    @Override
    public String getDescription() {
        return "climbed a ladder!";
    }
}
