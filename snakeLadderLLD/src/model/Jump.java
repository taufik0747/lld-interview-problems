package model;

public abstract class Jump {
    private final int start;
    private final int end;

    protected Jump(int start, int end){
        if (start <= 0 || end <= 0) {
            throw new IllegalArgumentException(
                    "Positions must be positive"
            );
        }
        this.start=start;
        this.end=end;
    }

    public int getStart(){
        return start;
    }

    public int getEnd(){
        return end;
    }

    public abstract String getDescription();
}
