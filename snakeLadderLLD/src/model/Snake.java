package model;

public class Snake extends Jump{
    public Snake(int start, int end) {
        super(start, end);
        if(start<=end) {
            throw new IllegalArgumentException("Snake head must be at a higher position than its tail");
        }
    }

    @Override
    public String getDescription() {
        return "was bitten by a snake!";
    }
}
