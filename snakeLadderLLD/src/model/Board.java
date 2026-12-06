package model;

import java.util.*;

public class Board {

    private static final int DEFAULT_SIZE = 100;

    private final int size;
    private final Map<Integer, Jump> jumps;

    public Board(List<Jump> entities) {
        this(DEFAULT_SIZE, entities);
    }

    public Board(int size, List<Jump> entities) {

        if (size <= 0) {
            throw new IllegalArgumentException("Invalid Board Size");
        }

        this.size = size;
        this.jumps = new HashMap<>();

        for (Jump entity : entities) {

            int start = entity.getStart();
            int end = entity.getEnd();

            if (start < 1 || start > size ||
                    end < 1 || end > size) {

                throw new IllegalArgumentException(
                        "Entity positions must be within 1 and " + size
                );
            }

            if (start == size) {
                throw new IllegalArgumentException(
                        "Jump cannot start at the winning position"
                );
            }

            if (jumps.containsKey(start)) {
                throw new IllegalArgumentException(
                        "Two entities cannot share the same start cell: "
                                + start
                );
            }

            jumps.put(start, entity);
        }
        validateNoCycles();
    }

    public int getSize() {
        return size;
    }

    public Jump getJump(int position) {
        return jumps.get(position);
    }

    public int getFinalPosition(int position) {

        Jump jump = jumps.get(position);

        while (jump != null) {
            position = jump.getEnd();
            jump = jumps.get(position);
        }

        return position;
    }

    private void validateNoCycles() {

        for (int start : jumps.keySet()) {

            Set<Integer> visited = new HashSet<>();

            int current = start;

            while (jumps.containsKey(current)) {

                if (!visited.add(current)) {
                    throw new IllegalArgumentException(
                            "Cycle detected at position: " + current
                    );
                }

                current = jumps.get(current).getEnd();
            }
        }
    }
}