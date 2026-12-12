package model;


import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class Snake {

    private final Deque<Cell> body;
    private final Set<Cell> occupiedCells;
    private int pendingGrowth;

    public Snake(Cell startPosition) {

        Objects.requireNonNull(startPosition);

        this.body = new ArrayDeque<>();
        this.occupiedCells = new HashSet<>();
        this.pendingGrowth = 0;

        body.offerFirst(startPosition);
        occupiedCells.add(startPosition);
    }

    public Cell getHead() {
        return body.peekFirst();
    }

    public Cell getTail() {
        return body.peekLast();
    }

    public int getLength() {
        return body.size();
    }

    public int getPendingGrowth() {
        return pendingGrowth;
    }

    public boolean isSelfCollision(Cell newHead, int growth) {

        boolean willGrow = pendingGrowth > 0 || growth > 0;

        if (!willGrow && newHead.equals(getTail())) {
            return false;
        }

        return occupiedCells.contains(newHead);
    }

    public void grow(int growth) {

        if (growth <= 0) {
            throw new IllegalArgumentException(
                    "Growth must be positive"
            );
        }

        pendingGrowth += growth;
    }

    public void move(Cell newHead) {

        Objects.requireNonNull(newHead);

        if (isSelfCollision(newHead, 0)) {
            throw new IllegalStateException(
                    "Snake collided with its own body"
            );
        }

        if (pendingGrowth > 0) {
            pendingGrowth--;
        } else {
            Cell tail = body.pollLast();
            occupiedCells.remove(tail);
        }

        body.offerFirst(newHead);
        occupiedCells.add(newHead);
    }

    public boolean occupies(Cell cell) {
        return occupiedCells.contains(cell);
    }

    public List<Cell> getBody() {
        return List.copyOf(body);
    }
}
