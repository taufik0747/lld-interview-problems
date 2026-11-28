# Chess Game — Low-Level Design (Java)

> Interview preparation and design decision journal | Bottom-up implementation | Standard chess, simplified rules

This README records **how we derived and extended the design**, not just the final class structure. It follows our learning sequence up to the move execution, Command Pattern, and undo/redo module. `GameRules` and `ChessGame` are designed at a high level but remain the next implementation stage. Code examples use ordinary Java classes (no records, reflection, frameworks or advanced syntax). Package declarations are omitted so the examples can be placed in the existing IntelliJ project.

## Contents

1. [Requirements and scope](#1-requirements-and-scope)
2. [How we approached the interview](#2-how-we-approached-the-interview)
3. [Class-by-class implementation journal](#3-class-by-class-implementation-journal)
4. [Current class diagram and relationships](#4-current-class-diagram-and-relationships)
5. [End-to-end execution and testing](#5-end-to-end-execution-and-testing)
6. [Design patterns and SOLID](#6-design-patterns-and-solid)
7. [Complexity](#7-complexity)
8. [Remaining work](#8-remaining-work)
9. [Interview revision and reusable approach](#9-interview-revision-and-reusable-approach)

## 1. Requirements and scope

### Functional requirements

- Two players, one white and one black, play on an 8 x 8 board; white starts and turns alternate.
- Each of the six piece types follows its ordinary movement and capture rules.
- Reject invalid moves, friendly captures and moves that leave the player's own king in check.
- Detect check, checkmate and stalemate automatically.
- Maintain chronological move history, and support undo and redo (including captures).
- Either registered player may resign, immediately ending the game.

### Non-functional requirements / design goals

Readable, modular, extensible, testable, in-memory Java design; clear ownership of state; minimal abstractions; no unnecessary casts or duplicate state. Invalid moves must not corrupt board or history. These are design goals, not claims that the unfinished game already satisfies them.

### Scope decisions

- Standard chess only; no configurable movement strategies or variants.
- Exclude castling, en passant, pawn promotion, advanced draw conditions (e.g., repetition and insufficient material), clocks, AI, persistence, networking and concurrency.
- Pawn movement to the last rank is simplified: no promotion is performed. This is not a complete chess engine.
- Undo/redo maintains the active line of play, not a permanent audit log. A new move discards the redo branch.
- Keep only `Color`, `GameStatus` and `PieceType` enums. No `FORFEIT` or `EndReason` for now.
- Whether undo is permitted after a terminal result is not finalized. With only GameStatus, a resignation win cannot be distinguished from a checkmate win. Simplest option: disallow undo/redo after all terminal results. If only resignation must be irreversible, introduce a separate resignation flag or end reason later.

## 2. How we approached the interview

1. Gather functional requirements, clarify scope and non-functional goals.
2. Identify enums, entities, value objects and behavior/service classes.
3. Assign responsibilities before selecting patterns. Draw a preliminary class diagram (including relationships and multiplicities).
4. Select patterns only when a requirement justifies them. Revise the diagram when the design changes.
5. Implement bottom-up, starting with small models and abstractions; integrate and test each module independently.
6. Add orchestration last. Demonstrate a complete workflow and explain trade-offs, SOLID and extensions.

### Our actual implementation sequence

| Stage | Classes / extension | Why at this stage? |
| --- | --- | --- |
| 1 | Color, GameStatus, PieceType | Establish type-safe domain vocabulary. |
| 2 | Player | Identify the participants and their fixed assigned colors. |
| 3 | Position, Cell | Separate coordinates from mutable occupancy. |
| 4 | Abstract Piece, Rook, Bishop | Establish shared state and polymorphic movement validation with representative pieces. |
| 5 | Partial PieceFactory | Centralize creation of the two initial subclasses. |
| 6 | Board: constructor, getPiece, setPiece, isPathClear | Build an empty board and reusable path checking; test Rook and Bishop together. |
| 7 | Queen, King, Knight, Pawn | Extend the piece hierarchy without changing the base abstraction. |
| 8 | Complete PieceFactory; Board.standard() | Create all six types and initialize 32 pieces. |
| 9 | Move | Capture enough state to reverse a move. |
| 10 | Board.snapshotMove, apply, restore | Add low-level reversible state changes. |
| 11 | Command, MoveCommand | Encapsulate a reversible move as an executable object. |
| 12 | MoveHistory | Execute, undo, redo and retrieve chronological history. |
| 13 | GameRules (next) | Validate complete moves and detect end conditions. |
| 14 | ChessGame (next) | Manage players, turns, status and resignation. |
| 15 | Main / integration tests (next) | Demonstrate complete game-level behavior. |

Status: stages 1–12 have been covered in our learning implementation; the latest local source has not been reviewed. Stages 13–15 are not yet implemented in our incremental walkthrough. Java may require skeleton classes for mutually referenced types (e.g., Piece and Board) before the first compilation.

## 3. Class-by-class implementation journal

### 3.1 Color — represent sides and simplify turn switching

```java
enum Color {
    WHITE, BLACK;

    public Color opposite() {
        return this == WHITE ? BLACK : WHITE;
    }
}
```

**Why:** Both Player and Piece belong to a side; ChessGame will track whose turn it is. Enums are type-safe and avoid invalid strings and ambiguous booleans. `opposite()` encapsulates turn switching and will also identify the opposing side in GameRules.

**Alternative:** `boolean isWhite` works but communicates less clearly and scatters conversion logic.

### 3.2 GameStatus — represent the result, not the reason

```java
enum GameStatus {
    IN_PROGRESS, WHITE_WINS, BLACK_WINS, DRAW;

    public static GameStatus winFor(Color color) {
        return color == Color.WHITE ? WHITE_WINS : BLACK_WINS;
    }
}
```

**Why:** ChessGame can gate play on `IN_PROGRESS`. `winFor()` centralizes the mapping from winning side to result. We deliberately removed FORFEIT and EndReason because they are not currently needed to represent the winner. Checkmate and resignation can produce the same winning status; see the terminal-undo policy caveat in scope.

### 3.3 PieceType — identity is different from behavior

```java
enum PieceType {
    KING, QUEEN, ROOK, BISHOP, KNIGHT, PAWN
}
```

**Why retain this even with inheritance?** The factory accepts a type, Board can find a king and GameRules can reject king captures without depending on concrete subclasses. `piece.getType() == PieceType.KING` is explicit. `instanceof King` is also valid (and does not itself require a cast), but it couples the caller to that concrete class. Movement should use polymorphism, not a switch on PieceType.

### 3.4 Player — participant, not board owner

```java
class Player {
    private final String name;
    private final Color color;

    public Player(String name, Color color) {
        this.name = name;
        this.color = color;
    }

    public String getName() { return name; }
    public Color getColor() { return color; }
}
```

**Why:** The assigned color cannot change during this game. A mutable name with a setter is also fine if required; this version keeps it immutable for simplicity. Do not maintain `List<Piece>` in Player because Board should be the source of truth for piece placement. Capture, undo and redo would otherwise need to synchronize redundant state.

**Relationship:** ChessGame references two externally created players (association; aggregation is defensible when modeled as independent participants). A player ID would be useful for API/persistence identity but is optional for our in-memory design.

### 3.5 Position — introduce an immutable coordinate value

Initially, we considered keeping `int row, col` directly inside Cell. That works, but every movement method would need four primitive parameters. A move-history entry also needs two coordinates. We therefore extracted a reusable value object.

```java
final class Position {
    private final int row;
    private final int col;

    public Position(int row, int col) {
        if (row < 0 || row >= 8 || col < 0 || col >= 8) {
            throw new IllegalArgumentException("Invalid board position");
        }
        this.row = row;
        this.col = col;
    }

    public int getRow() { return row; }
    public int getCol() { return col; }
}
```

**Why:** `canMove(board, from, to)` is clearer than four integers. Bounds are validated once at creation. Immutable coordinates are safe to retain in history. The cost is an additional class and coordinate objects; this is worthwhile for the number of coordinate-based methods we need.

**Important:** We have not overridden `equals()` or `hashCode()` because array indexing is sufficient. Compare rows/columns for coordinate equality; `==` compares Position references. Add value-based equality if using positions as keys or comparing them directly later.

### 3.6 Cell — fixed square, changing occupant

```java
class Cell {
    private final Position position;
    private Piece piece;

    public Cell(Position position) {
        this.position = position;
    }

    public Position getPosition() { return position; }
    public Piece getPiece() { return piece; }
    public void setPiece(Piece piece) { this.piece = piece; }
}
```

**Why:** Position answers *where?* Cell answers *what occupies this square now?* Piece answers *what is the occupant and how does it behave?* A Cell stays in place when its occupant moves.

**Important correction during implementation:** Our actual constructor takes only Position. `new Cell(position, null)` fails because a two-argument constructor does not exist. `new Cell(position)` is sufficient: Java initializes the Piece reference to null by default. Remove a redundant label field; if chess notation is needed, derive it from row and column.

**Relationship:** Board owns Cells (composition). Cell references a Position (immutable value/association) and zero or one Piece (association, not composition, because a piece can move to another cell or be retained by history after capture).

### 3.7 Piece — the major design revision: inheritance instead of Strategy

Our original idea was one concrete Piece containing a MoveStrategy, with six strategy implementations. We reconsidered after discussing the requirements: standard chess pieces have fixed movement behavior, and we do not need interchangeable algorithms or configurable chess variants.

**Final decision:** use an abstract Piece and six subclasses. This naturally expresses `Rook IS-A Piece`, provides shared state and runtime polymorphism with fewer abstractions. Strategy remains a valid alternative when independent behavior composition or replacement is useful; it is not required here.

```java
abstract class Piece {
    private final Color color;
    private final PieceType type;

    protected Piece(Color color, PieceType type) {
        this.color = color;
        this.type = type;
    }

    public Color getColor() { return color; }
    public PieceType getType() { return type; }

    public abstract boolean canMove(Board board, Position from, Position to);

    public boolean attacks(Board board, Position from, Position to) {
        return canMove(board, from, to);
    }
}
```

**Why abstract class rather than interface?** All pieces share instance state (color/type), constructor initialization, getters and a common default attack implementation. Subclasses must provide their specific movement rules. The protected constructor makes subclass initialization explicit; private final fields preserve identity. Each subclass hardcodes its own PieceType via `super` rather than asking its caller to supply it.

**Contract:** `canMove()` is a read-only, piece-specific geometry/path validation method. It does not move the piece, verify turns, or check king safety. General destination ownership and king-capture restrictions belong to GameRules. Pawn additionally checks occupancy because its movement geometry differs for captures. The caller must supply the position of the piece being validated.

**Why attacks()?** A pawn moves forward to an empty square but attacks diagonally even if those squares are empty. The other five pieces can use the inherited default because their geometry/path rules also describe their attack squares. The default assumes their `canMove()` does not reject a friendly occupied target, so it can also represent defended squares. Only Pawn overrides attacks(). GameRules can call `piece.attacks(...)` without a pawn-specific conditional. Never use full legal-move validation to compute attacks; doing so can recurse and wrongly exclude pinned attackers.

### 3.8 Rook — first representative concrete piece

```java
class Rook extends Piece {
    public Rook(Color color) { super(color, PieceType.ROOK); }

    @Override
    public boolean canMove(Board board, Position from, Position to) {
        boolean sameRow = from.getRow() == to.getRow();
        boolean sameCol = from.getCol() == to.getCol();
        if (sameRow && sameCol) return false;
        return (sameRow || sameCol) && board.isPathClear(from, to);
    }
}
```

**Derivation:** From (3,3) to (3,6) is horizontal; to (6,3) is vertical. Exactly one of sameRow and sameCol must be true. If both are true, source and destination are identical: no move. If both false, it is not straight. A valid geometry still needs an unobstructed path. Rook delegates that to Board.

### 3.9 Bishop — second representative piece

```java
class Bishop extends Piece {
    public Bishop(Color color) { super(color, PieceType.BISHOP); }

    @Override
    public boolean canMove(Board board, Position from, Position to) {
        int rowDiff = Math.abs(from.getRow() - to.getRow());
        int colDiff = Math.abs(from.getCol() - to.getCol());
        return rowDiff > 0 && rowDiff == colDiff
                && board.isPathClear(from, to);
    }
}
```

**Derivation:** Diagonal movement changes row and column by equal absolute distances. `(3,3) -> (0,6)` has differences 3 and 3. `rowDiff > 0` excludes a no-op. Absolute differences support all four diagonals. Path checking is reused instead of duplicated.

### 3.10 PieceFactory — start small, extend as pieces are implemented

Initially the switch supported only ROOK and BISHOP. We did not add fake implementations for the remaining four pieces. The factory returns the abstract Piece reference, so callers do not need casts or concrete constructor knowledge.

```java
// Initial version; replaced by the full factory in section 3.16.
class PieceFactory {
    public static Piece createPiece(PieceType type, Color color) {
        switch (type) {
            case ROOK: return new Rook(color);
            case BISHOP: return new Bishop(color);
            default: throw new IllegalArgumentException("Unsupported piece type");
        }
    }
}
```

**Why:** Centralized creation is useful for standard board setup. This is a Simple Factory, not the GoF Factory Method pattern. It is optional because direct constructors are also simple. The switch is acceptable at a construction boundary; new types require modifying it, so do not claim perfect OCP there.

### 3.11 Board — build an empty board and expose reusable operations

At this point Rook/Bishop needed an actual board. We first created the 64 cells, then accessors, then reusable path traversal. We deliberately did not put all pieces into the constructor because we wanted to test each component on an empty board.

```java
class Board {
    private final Cell[][] cells;

    public Board() {
        cells = new Cell[8][8];
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                cells[row][col] = new Cell(new Position(row, col));
            }
        }
    }

    public Piece getPiece(Position position) {
        return cells[position.getRow()][position.getCol()].getPiece();
    }

    public void setPiece(Position position, Piece piece) {
        cells[position.getRow()][position.getCol()].setPiece(piece);
    }

    public boolean isPathClear(Position from, Position to) {
        int rowDiff = to.getRow() - from.getRow();
        int colDiff = to.getCol() - from.getCol();
        if (rowDiff == 0 && colDiff == 0) return false;
        if (rowDiff != 0 && colDiff != 0
                && Math.abs(rowDiff) != Math.abs(colDiff)) return false;

        int rowStep = Integer.compare(rowDiff, 0);
        int colStep = Integer.compare(colDiff, 0);
        int row = from.getRow() + rowStep;
        int col = from.getCol() + colStep;

        while (row != to.getRow() || col != to.getCol()) {
            if (cells[row][col].getPiece() != null) return false;
            row += rowStep;
            col += colStep;
        }
        return true;
    }

    // Add standard setup (3.17) and reversible mutations (3.19) here.
}
```

**Array initialization lesson:** `new Cell[8][8]` creates arrays with 64 null element references, not 64 Cell instances. The nested loops create each actual Cell and Position. The occupants remain null until setPiece().

**Why both Board.getPiece and Cell.getPiece?** Board finds the cell by coordinate; Cell returns its occupant. This is delegation, and the caller does not need to know about the array representation. `setPiece(position, null)` clears a square.

**Path traversal derivation:** The signs of differences give rowStep/colStep in {-1,0,1}. A bishop from (5,1) to (1,5) uses (-1,+1) and checks (4,2), (3,3), (2,4). The source is skipped because it holds the moving piece. The destination is skipped because it may contain a capturable piece. `while (row != targetRow || col != targetCol)` continues until both coordinates match; using AND would skip horizontal and vertical paths. The straight/diagonal guard prevents walking off the board on an unsupported path.

**Why Board?** Rook, Bishop, Queen and Pawn can reuse the traversal. Board does not manage turns, legal capture policy, checkmate, resignation or history. Its low-level mutation API is public for cross-package learning tests; the final game should not expose its mutable Board to arbitrary clients.

**First module test:** Place a white rook at (4,1) and a black bishop at (4,4). Rook to (4,3): true; rook to (4,6): false (blocked); rook to (2,3): false (diagonal); bishop to (2,6): true; bishop to (4,6): false. The rook remains at (4,1) after all validation calls.

### 3.12 Queen — extend using the same abstraction

```java
class Queen extends Piece {
    public Queen(Color color) { super(color, PieceType.QUEEN); }

    @Override
    public boolean canMove(Board board, Position from, Position to) {
        int rowDiff = Math.abs(from.getRow() - to.getRow());
        int colDiff = Math.abs(from.getCol() - to.getCol());
        if (rowDiff == 0 && colDiff == 0) return false;
        boolean straight = rowDiff == 0 || colDiff == 0;
        boolean diagonal = rowDiff == colDiff;
        return (straight || diagonal) && board.isPathClear(from, to);
    }
}
```

**Why not extend Rook or Bishop?** A queen is neither a rook nor a bishop; shared movement geometry does not imply IS-A. Java also does not support multiple class inheritance. Two simple conditions plus the existing path helper are sufficient.

### 3.13 King — only local movement rules here

```java
class King extends Piece {
    public King(Color color) { super(color, PieceType.KING); }

    @Override
    public boolean canMove(Board board, Position from, Position to) {
        int rowDiff = Math.abs(from.getRow() - to.getRow());
        int colDiff = Math.abs(from.getCol() - to.getCol());
        return Math.max(rowDiff, colDiff) == 1;
    }
}
```

**Derivation:** The king moves one square in any direction; max of the two differences must be one. No intermediate cells, so no path check. Do not check whether the destination is attacked in this class: GameRules handles the full board context and king safety.

### 3.14 Knight — no path restriction

```java
class Knight extends Piece {
    public Knight(Color color) { super(color, PieceType.KNIGHT); }

    @Override
    public boolean canMove(Board board, Position from, Position to) {
        int rowDiff = Math.abs(from.getRow() - to.getRow());
        int colDiff = Math.abs(from.getCol() - to.getCol());
        return (rowDiff == 2 && colDiff == 1)
                || (rowDiff == 1 && colDiff == 2);
    }
}
```

**Why:** Knight moves in an L and can jump over pieces. The explicit conditions communicate the rule better than the equivalent `rowDiff * colDiff == 2`. No isPathClear call.

### 3.15 Pawn — movement and attacks differ

```java
class Pawn extends Piece {
    public Pawn(Color color) { super(color, PieceType.PAWN); }

    @Override
    public boolean canMove(Board board, Position from, Position to) {
        int direction = getColor() == Color.WHITE ? -1 : 1;
        int startingRow = getColor() == Color.WHITE ? 6 : 1;
        int rowDiff = to.getRow() - from.getRow();
        int colDiff = Math.abs(to.getCol() - from.getCol());
        Piece target = board.getPiece(to);

        if (colDiff == 0 && rowDiff == direction) {
            return target == null;
        }
        if (colDiff == 0 && from.getRow() == startingRow
                && rowDiff == 2 * direction) {
            return target == null && board.isPathClear(from, to);
        }
        if (attacks(board, from, to)) {
            return target != null && target.getColor() != getColor();
        }
        return false;
    }

    @Override
    public boolean attacks(Board board, Position from, Position to) {
        int direction = getColor() == Color.WHITE ? -1 : 1;
        int rowDiff = to.getRow() - from.getRow();
        int colDiff = Math.abs(to.getCol() - from.getCol());
        return rowDiff == direction && colDiff == 1;
    }
}
```

**Derivation:** White starts at row 6 and moves up (-1); black starts at row 1 and moves down (+1). Row difference must retain its sign; using abs would allow backward moves. A pawn moves one square into an empty cell, or two squares from its initial row if both are empty. Diagonal capture requires an enemy occupant. `attacks()` describes threatened squares irrespective of occupancy. Reuse it inside canMove rather than duplicate diagonal geometry. General game-rule validation will still reject king capture.

### 3.16 Complete PieceFactory — extend only the creation module

Replace the initial two-case factory with this version:

```java
class PieceFactory {
    public static Piece createPiece(PieceType type, Color color) {
        switch (type) {
            case ROOK: return new Rook(color);
            case BISHOP: return new Bishop(color);
            case QUEEN: return new Queen(color);
            case KING: return new King(color);
            case KNIGHT: return new Knight(color);
            case PAWN: return new Pawn(color);
            default: throw new IllegalArgumentException("Invalid piece type");
        }
    }
}
```

**Why static?** Factory holds no per-instance state. `Piece p = PieceFactory.createPiece(PieceType.KNIGHT, Color.WHITE);` returns a Piece reference to a Knight object; Java dispatches `p.canMove(...)` to Knight without casting. No movement switch is needed elsewhere.

### 3.17 Extend Board — standard initialization

Keep the empty-board constructor. Add the following methods **inside the existing Board class**, not in a new class.

```java
public static Board standard() {
    Board board = new Board();
    board.initializePieces();
    return board;
}

private void initializePieces() {
    PieceType[] backRow = {
        PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP,
        PieceType.QUEEN, PieceType.KING, PieceType.BISHOP,
        PieceType.KNIGHT, PieceType.ROOK
    };
    for (int col = 0; col < 8; col++) {
        setPiece(new Position(0, col), PieceFactory.createPiece(backRow[col], Color.BLACK));
        setPiece(new Position(1, col), PieceFactory.createPiece(PieceType.PAWN, Color.BLACK));
        setPiece(new Position(6, col), PieceFactory.createPiece(PieceType.PAWN, Color.WHITE));
        setPiece(new Position(7, col), PieceFactory.createPiece(backRow[col], Color.WHITE));
    }
}
```

**Why:** `new Board()` supports isolated testing, while `Board.standard()` creates the 32-piece starting arrangement. Initialization is private to prevent callers from resetting pieces during a game. The back-row ordering is shared across colors; queen is column 3 and king is column 4. Each factory call returns a distinct object.

**Second module test:** On a standard board, white pawn (6,4) to (4,4) is valid; white rook (7,0) to (4,0) is blocked; knight (7,1) to (5,2) is valid. No validation call moves a piece.

### 3.18 Move — capture action data before changing state

New requirement: actually execute moves and undo captures. Storing only from/to would lose the captured piece when its cell is overwritten. Store the relevant before-state, not a complete board copy.

```java
class Move {
    private final Position from;
    private final Position to;
    private final Piece movedPiece;
    private final Piece capturedPiece;

    public Move(Position from, Position to, Piece movedPiece, Piece capturedPiece) {
        this.from = from;
        this.to = to;
        this.movedPiece = movedPiece;
        this.capturedPiece = capturedPiece;
    }

    public Position getFrom() { return from; }
    public Position getTo() { return to; }
    public Piece getMovedPiece() { return movedPiece; }
    public Piece getCapturedPiece() { return capturedPiece; }
}
```

**Why immutable?** Undo requires the original coordinates and affected piece references. We do not store mutable Cells as historical coordinates. CapturedPiece is null for ordinary non-capture moves. The current pieces have immutable attributes; if mutable piece state is introduced later, a reference alone may no longer be a sufficient snapshot.

### 3.19 Extend Board again — snapshot, apply, restore

Add these methods to the same Board class:

```java
public Move snapshotMove(Position from, Position to) {
    return new Move(from, to, getPiece(from), getPiece(to));
}

public void apply(Move move) {
    setPiece(move.getFrom(), null);
    setPiece(move.getTo(), move.getMovedPiece());
}

public void restore(Move move) {
    setPiece(move.getFrom(), move.getMovedPiece());
    setPiece(move.getTo(), move.getCapturedPiece());
}
```

**Why three methods?** Snapshot is read-only. Apply performs actual placement; restore reverses it. This logic is reusable for commands AND temporary move simulation in GameRules. A captured pawn is not destroyed: the Move object still references it. A null capturedPiece automatically restores an empty destination.

**Preconditions:** These are low-level operations, not legal-move validators. The caller must supply a nonempty source, distinct valid positions, a valid move for the current board state and correctly ordered execution/undo. A stale snapshot or direct out-of-band board mutation can corrupt history. Final ChessGame should own the board and coordinate this access.

### 3.20 Command — abstraction for reversible actions

```java
interface Command {
    void execute();
    void undo();
    Move getMove();
}
```

**Why Command instead of two stacks of Move?** Two stacks of Move would work for this scope and require fewer classes. Command is justified here because we explicitly want executable, reversible actions and independent history management. It provides an extension point for future special moves without requiring history to understand Board mutations.

**Why getMove()?** We want to expose chronological move data without casting Command to MoveCommand. This is intentionally a chess-specific command interface, not a generic reusable command framework. `ChessMoveCommand` or `ReversibleMove` would also be suitable names. Redo reuses execute(), so no separate method is required.

### 3.21 MoveCommand — executable behavior, separate from data

```java
class MoveCommand implements Command {
    private final Board board;
    private final Move move;

    public MoveCommand(Board board, Move move) {
        this.board = board;
        this.move = move;
    }

    @Override
    public void execute() { board.apply(move); }

    @Override
    public void undo() { board.restore(move); }

    @Override
    public Move getMove() { return move; }
}
```

**Why both Move and MoveCommand?** Move represents what happened (data); MoveCommand represents how to execute/reverse it against a particular board (behavior). We can display history without exposing executable objects. The command holds the receiver and parameters so an invoker does not need to know either. This class assumes execution and undo are coordinated by MoveHistory, not called arbitrarily or repeatedly out of order.

### 3.22 MoveHistory — invoker and two-stack history

```java
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

class MoveHistory {
    private final Deque<Command> undoStack = new ArrayDeque<>();
    private final Deque<Command> redoStack = new ArrayDeque<>();

    public void execute(Command command) {
        command.execute();
        undoStack.push(command);
        redoStack.clear();
    }

    public boolean undo() {
        if (undoStack.isEmpty()) return false;
        Command command = undoStack.peek();
        command.undo();
        undoStack.pop();
        redoStack.push(command);
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) return false;
        Command command = redoStack.peek();
        command.execute();
        redoStack.pop();
        undoStack.push(command);
        return true;
    }

    public List<Move> getMoves() {
        List<Move> moves = new ArrayList<>();
        Iterator<Command> iterator = undoStack.descendingIterator();
        while (iterator.hasNext()) {
            moves.add(iterator.next().getMove());
        }
        return Collections.unmodifiableList(moves);
    }
}
```

**Why two stacks?** Undo reverses the most recently executed action first; redo repeats the most recently undone action first. Both follow LIFO. ArrayDeque is preferable to legacy Stack for this single-threaded implementation. Store Command references rather than concrete MoveCommand so history depends on the abstraction, not Board.

**Why clear redo?** A new move after undo creates a different line of play, invalidating the old future. Redo must not call MoveHistory.execute(), because that method would clear the remaining redo stack. Reexecute the command directly.

**Why peek before pop?** If the operation throws, we have not lost its history entry. This does not guarantee transactional rollback for a partially executed command; the ordinary two-cell implementation assumes valid snapshots and successful low-level mutations.

**Why descendingIterator?** push places the latest command at the front; descendingIterator reads oldest to newest. No duplicate list is maintained. Return an unmodifiable snapshot of the active line of play, not a mutable view of the stacks.

## 4. Current class diagram and relationships

The following Mermaid diagram reflects the inheritance-based design, not the original Strategy proposal. GitHub renders Mermaid in Markdown; in editors without Mermaid support, use the relationship table below.

```mermaid
classDiagram
    class Piece {
        <<abstract>>
        -Color color
        -PieceType type
        +getColor() Color
        +getType() PieceType
        +canMove(Board, Position, Position) boolean
        +attacks(Board, Position, Position) boolean
    }
    class Player {
        -String name
        -Color color
    }
    class Position {
        -int row
        -int col
    }
    class Cell {
        -Position position
        -Piece piece
        +getPiece() Piece
        +setPiece(Piece)
    }
    class Board {
        -Cell[][] cells
        +standard() Board
        +getPiece(Position) Piece
        +setPiece(Position, Piece)
        +isPathClear(Position, Position) boolean
        +snapshotMove(Position, Position) Move
        +apply(Move)
        +restore(Move)
    }
    class PieceFactory {
        +createPiece(PieceType, Color) Piece
    }
    class Move {
        -Position from
        -Position to
        -Piece movedPiece
        -Piece capturedPiece
    }
    class Command {
        <<interface>>
        +execute()
        +undo()
        +getMove() Move
    }
    class MoveCommand {
        -Board board
        -Move move
    }
    class MoveHistory {
        -Deque~Command~ undoStack
        -Deque~Command~ redoStack
        +execute(Command)
        +undo() boolean
        +redo() boolean
        +getMoves() List~Move~
    }
    class Color {
        <<enumeration>>
        WHITE
        BLACK
    }
    class PieceType {
        <<enumeration>>
        KING
        QUEEN
        ROOK
        BISHOP
        KNIGHT
        PAWN
    }
    class GameStatus {
        <<enumeration>>
        IN_PROGRESS
        WHITE_WINS
        BLACK_WINS
        DRAW
    }
    Piece <|-- Rook
    Piece <|-- Bishop
    Piece <|-- Queen
    Piece <|-- King
    Piece <|-- Knight
    Piece <|-- Pawn
    Board "1" *-- "64" Cell
    Cell --> "1" Position
    Cell --> "0..1" Piece
    Board ..> PieceFactory : initializes via
    PieceFactory ..> Piece : creates subclasses
    Piece ..> Board : validates geometry/path
    Piece --> Color
    Piece --> PieceType
    Player --> Color
    Board ..> Move : creates and applies
    Move --> "2" Position : from and to
    Move --> Piece : moved and captured
    Command <|.. MoveCommand
    MoveCommand --> Board : receiver
    MoveCommand --> Move : data
    MoveHistory --> "0..*" Command : stores
```

| Relationship | UML type | Rationale |
| --- | --- | --- |
| Board → Cell | Composition, 1:64 | Board owns squares. |
| Cell → Position | Association / value attribute, 1 | Immutable coordinate may be shared. |
| Cell → Piece | Association, 0..1 occupant | Piece changes cells and may outlive occupancy. |
| Rook, Bishop, Queen, King, Knight, Pawn → Piece | Generalization | Each concrete piece IS-A Piece. |
| Piece → Board | Dependency | Board is a method argument for movement validation. |
| Board → PieceFactory | Dependency | Uses factory when creating standard layout. |
| PieceFactory → Concrete pieces | Dependency | Creates each subclass. |
| Board → Move | Dependency | Creates snapshots and applies/restores them. |
| Move → Position and Piece | Association | Retains coordinates and piece references. |
| MoveCommand → Command | Realization | Implements the interface. |
| MoveCommand → Board and Move | Association | Stores receiver and action data. |
| MoveHistory → Command | Association, 0..* | Retains commands in two stacks. |
| ChessGame → Player (planned) | Association / aggregation, 1:2 | Independently created participants. |
| ChessGame → Board / MoveHistory (planned) | Composition | Each game owns board and history. |
| ChessGame → GameRules (planned) | Association | Delegates legality and status evaluation. |
| GameRules → Board / Piece (planned) | Dependency | Uses them during validation. |

**UML reminder:** Composition describes exclusive logical ownership and lifecycle, not merely the presence of `new`. Aggregation is optional where a normal association already communicates the design. Avoid claiming strong ownership of a shared object.

## 5. End-to-end execution and testing

### Move execution flow at the current stage

```mermaid
sequenceDiagram
    participant C as Test client
    participant P as Piece
    participant B as Board
    participant H as MoveHistory
    participant M as MoveCommand
    C->>P: canMove(board, from, to)
    P-->>C: true (piece-specific only)
    C->>B: snapshotMove(from, to)
    B-->>C: Move
    Note over C,M: Create MoveCommand(board, move)
    C->>H: execute(command)
    H->>M: execute()
    M->>B: apply(move)
    Note over H: push onto undoStack; clear redoStack
    C->>H: undo()
    H->>M: undo()
    M->>B: restore(move)
    Note over H: transfer command to redoStack
    C->>H: redo()
    H->>M: execute()
    M->>B: apply(move)
    Note over H: transfer command to undoStack
```

Later, ChessGame will replace the test client and call GameRules.isLegalMove before creating a real command. The current test bypasses complete legal-move checks on purpose.

### Capture / undo / redo: dry run

Initial: White rook at (4,1), Black pawn at (4,6), intervening squares empty.

| Operation | Source (4,1) | Destination (4,6) | Undo stack | Redo stack |
| --- | --- | --- | --- | --- |
| Initial | White rook | Black pawn | empty | empty |
| snapshotMove | White rook | Black pawn | empty | empty |
| execute | null | White rook | M1 | empty |
| undo | White rook | Black pawn | empty | M1 |
| redo | null | White rook | M1 | empty |

The same MoveCommand and Piece objects are reused. No new piece is created on undo.

### Executable module-level test

Use this Main class with the assembled classes above. Add imports according to your package layout. The test verifies the current module, not full chess rules.

```java
public class Main {
    public static void main(String[] args) {
        Board board = new Board();
        MoveHistory history = new MoveHistory();
        Piece rook = PieceFactory.createPiece(PieceType.ROOK, Color.WHITE);
        Piece pawn = PieceFactory.createPiece(PieceType.PAWN, Color.BLACK);
        Position from = new Position(4, 1);
        Position to = new Position(4, 6);
        board.setPiece(from, rook);
        board.setPiece(to, pawn);

        if (!rook.canMove(board, from, to)) {
            throw new IllegalArgumentException("Invalid movement");
        }
        Move move = board.snapshotMove(from, to);
        Command command = new MoveCommand(board, move);
        history.execute(command);
        verify(board.getPiece(from) == null, "Source cleared");
        verify(board.getPiece(to) == rook, "Rook captured pawn");
        verify(history.getMoves().size() == 1, "History records move");

        verify(history.undo(), "Undo succeeds");
        verify(board.getPiece(from) == rook, "Rook restored");
        verify(board.getPiece(to) == pawn, "Captured pawn restored");
        verify(history.getMoves().isEmpty(), "History after undo");

        verify(history.redo(), "Redo succeeds");
        verify(board.getPiece(from) == null, "Source cleared again");
        verify(board.getPiece(to) == rook, "Capture repeated");
        verify(history.getMoves().size() == 1, "History after redo");
        verify(!history.redo(), "Empty redo stack");

        verify(history.undo(), "Undo again");
        Position newTarget = new Position(4, 3);
        history.execute(new MoveCommand(board, board.snapshotMove(from, newTarget)));
        verify(!history.redo(), "New move clears redo branch");
        verify(history.getMoves().size() == 1, "Only active branch retained");
        verify(history.undo(), "Undo new move");
        verify(!history.undo(), "Empty undo stack");
        System.out.println("All module checks passed.");
    }

    private static void verify(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
```

### Regression checklist

- [ ] Position rejects negative and out-of-range coordinates.
- [ ] Board initializes 64 empty cells; standard board contains 32 correctly placed pieces.
- [ ] Rook: horizontal/vertical allowed when clear; diagonal and no-op rejected.
- [ ] Bishop: all diagonals allowed when clear; straight and no-op rejected.
- [ ] Queen: straight/diagonal allowed when clear; blocked movement rejected.
- [ ] King: one-square movement; no-op and two-square move rejected by geometry.
- [ ] Knight: jumps over pieces but rejects non-L geometry.
- [ ] Pawn: forward direction, initial double move, intermediate blocker and diagonal capture; empty diagonal is attacked but cannot be moved to.
- [ ] canMove never changes the board.
- [ ] Ordinary move and capture both undo/redo correctly.
- [ ] Empty undo and redo are safe; repeated undo/redo maintains correct order.
- [ ] New move after undo clears redo; history is oldest to newest and not externally mutable.
- [ ] Next stage: friendly capture, wrong turn, king capture, self-check, checkmate, stalemate, resignation and terminal-state policy.

## 6. Design patterns and SOLID

### Patterns we consciously selected or rejected

| Pattern | Decision | Why? |
| --- | --- | --- |
| Strategy | Removed | Fixed piece behavior; inheritance is simpler and natural. Strategy could be useful for configurable variants, but not required. |
| Simple Factory | Retained | Centralizes piece creation and returns abstract Piece references. |
| Command | Retained | Real undo/redo requirement; separates action execution from history management. |
| State | Not needed | Four GameStatus values and simple guards are sufficient for now. |
| Observer | Not needed | No subscription or notification requirement. |
| Singleton | Not needed | Independent boards and games must be possible. |

Command participants: **Client** = ChessGame (future) or test Main; **Command** = interface; **Concrete command** = MoveCommand; **Receiver** = Board; **Invoker** = MoveHistory.

### Four OOP principles

| Principle | Example |
| --- | --- |
| Encapsulation | Board hides Cell[][]; Piece hides color/type; history hides stacks. |
| Abstraction | Piece defines movement contract; Command defines reversible-action contract. |
| Inheritance | Six concrete subclasses inherit Piece state and common behavior. |
| Polymorphism | Piece references invoke concrete canMove(); Command references invoke execute()/undo() without casts. |

### SOLID principles, with trade-offs

- **S — Single Responsibility:** Piece subclasses handle local movement; Board handles placement and traversal; Move stores data; MoveCommand executes/reverses; MoveHistory manages ordering; GameRules will handle full legal rules; ChessGame will orchestrate. Avoid dumping all chess rules into Board.
- **O — Open/Closed:** New movement subclasses can implement the existing contract; history can accept other reversible chess commands. The enum and simple factory still need updates to register a new type. Special chess moves may also require extending snapshots and rules. OCP is not a claim of zero modifications everywhere.
- **L — Liskov Substitution:** Each Piece subtype honors the same read-only movement/attack contract; each Command must support correct ordered execute/undo. Subtypes have different legal geometries, but honor the shared contract.
- **I — Interface Segregation:** Command has a small chess-specific contract. A generic command interface would omit getMove(); this one includes it to support typed history without casting. Pieces do not implement unrelated gameplay methods.
- **D — Dependency Inversion:** MoveHistory depends on Command rather than MoveCommand/Board; callers use abstract Piece instead of concrete movement classes. We do not introduce interfaces for every concrete helper just to claim strict DIP everywhere.

Other useful concepts: immutability, delegation (Board → Cell; MoveCommand → Board), composition vs association, single source of truth, DRY path traversal, and separating validation from mutation.

## 7. Complexity

Let `N` be board width (8 here), `d` be squares along a valid path, `m` be executed moves, and `r` be undone moves.

| Operation | Time | Auxiliary space |
| --- | --- | --- |
| Empty/standard board construction | O(N²) | O(N²) stored board |
| Get/set a piece | O(1) | O(1) |
| Path check / sliding piece movement | O(d), worst O(N) | O(1) |
| King / knight / ordinary pawn movement | O(1) | O(1) |
| Move snapshot / apply / restore | O(1) | O(1) |
| New history command | O(1) amortized push + O(r) redo clearing | O(1) per stored move, excluding deque resizing |
| Undo / redo (history only) | O(1) amortized | O(1) per transfer, excluding deque resizing |
| Get move history | O(m) | O(m) snapshot |

Persistent history space: O(m+r) logical entries; ArrayDeque may retain previously allocated capacity. All board-size costs are bounded by a constant for fixed 8x8 chess, but parameterized complexity communicates the underlying work. Future full-game undo/redo may also recalculate status, adding rule-validation cost.

## 8. Remaining work

These are **planned next steps**, not part of the current completed module. Do not confuse `canMove()` with full chess legality.

### 8.1 Extend Board: findKing(Color)

Add `Position findKing(Color color)`: scan the cells and return the coordinate of the piece with the requested color and `PieceType.KING`. This is a board lookup, not a rule decision. Decide what to do if a king is absent; a valid game board should contain both kings, so throwing an exception is reasonable. The empty-board module tests intentionally do not require kings.

### 8.2 GameRules: global legality and end conditions

Proposed API:

```java
// Signatures only: implement in the next module.
// boolean isLegalMove(Board board, Color turn, Position from, Position to)
// boolean isInCheck(Board board, Color color)
// boolean hasLegalMove(Board board, Color color)
// boolean isCheckmate(Board board, Color color)
// boolean isStalemate(Board board, Color color)
```

Implementation sequence:

1. `isInCheck`: find the king and iterate over opposing pieces; call `piece.attacks(board, from, kingPosition)`.
2. `isLegalMove`: reject empty source, wrong color, same-square movement, friendly target and capture of the opponent king. Call `piece.canMove` for piece-specific checks. Temporarily snapshot/apply; check own king safety; restore in a `finally` block. Do not write simulated moves into history.
3. `hasLegalMove`: iterate over all pieces of the given color and all 64 destinations; return true on the first legal move. This simple brute-force approach is sufficient for the LLD scope.
4. `isCheckmate`: in check AND no legal move exists.
5. `isStalemate`: not in check AND no legal move exists.

| In check? | Any legal move? | Result |
| --- | --- | --- |
| No | Yes | In progress |
| Yes | Yes | In progress (check) |
| Yes | No | Opponent wins (checkmate) |
| No | No | Draw (stalemate) |

Keep turn validation at the game level as well: GameRules validates a side's move, while ChessGame authenticates which registered player is requesting it. Use attack detection independent of legal-move generation so the methods do not recursively depend on each other.

### 8.3 ChessGame: orchestration last

Suggested fields: `whitePlayer`, `blackPlayer`, `board`, `currentTurn`, `status`, `gameRules`, `moveHistory`. Optionally `gameId` if managing multiple games. No list of pieces in Player and no need for a list of exactly two players. Use Color.opposite for switching turns.

Suggested operations and flow:

| Operation | Responsibilities |
| --- | --- |
| makeMove(Player, Position, Position) | Guard active game and registered current player; validate rules; snapshot and create command; execute through history; switch turn; reevaluate status. |
| undo() | Apply agreed terminal policy; delegate to history; on success switch turn back and reevaluate status if allowed. |
| redo() | Apply agreed terminal policy; delegate to history; on success switch turn and reevaluate status. |
| resign(Player) | Verify registered player and active game; declare opposite side winner immediately. |
| getMoveHistory() | Return typed read-only snapshot from history. |
| getCurrentPlayer()/getStatus() | Expose game-level information without exposing mutable Board. |

If using `Player` reference equality, callers must provide the same registered objects. A backend API would compare immutable player IDs instead. Decide terminal undo behavior before coding. If terminal results cannot be undone, GameStatus alone suffices for the guard. If checkmate/stalemate can be undone but resignation cannot, preserve additional state to distinguish the reason. This is the main unresolved design decision from dropping EndReason.

### 8.4 Integration tests

Use a standard board and test pawn movement, alternation, capture/undo/redo, illegal friendly capture, moving into check and resignation. For checkmate, use Fool's Mate: f2-f3, e7-e5, g2-g4, d8-h4; expect BLACK_WINS. For stalemate, use a controlled test board (black king a8, white king c6, white queen b6, black to move). GameRules should identify draw, not checkmate. Test the chosen terminal undo/redo policy.

## 9. Interview revision and reusable approach

### What to say when explaining the design

> I first clarify the rules and scope, then identify the domain models and separate their responsibilities. I use immutable Position objects and a Board that owns cells and is the single source of truth for placement. An abstract Piece with six subclasses naturally represents fixed movement behavior. I distinguish local movement from complete legal-move validation. A simple factory handles initialization. For undo and redo, I store the affected pieces in an immutable Move and use reversible commands managed by two stacks. GameRules handles global legality and ChessGame coordinates players, turns, status and history.

### Frequently asked design questions

| Question | Short answer |
| --- | --- |
| Why not Strategy? | Movement does not need to be independently replaceable; inheritance is simpler for fixed standard chess rules. |
| Why abstract Piece? | Shared per-instance state, common attacks behavior, and mandatory canMove overrides. |
| Why PieceType when using inheritance? | Identify king and factory input without coupling to concrete movement subclasses. |
| Why Position rather than four ints? | A reusable immutable coordinate concept with centralized bounds checks. |
| Why Cell? | Separates fixed square from changing occupant. Piece[][] would also be acceptable for a smaller solution. |
| Why not store pieces in Player? | Duplicate state would complicate capture and undo. |
| Why does canMove not move the piece? | Allows read-only validation and independent testing. |
| Why attacks? | Pawn attacks empty diagonal squares but cannot move there without a capture. |
| Why isPathClear in Board? | Shared board traversal and obstacle detection, rather than duplicate rules. |
| Why Move contains capturedPiece? | Undo needs to restore the overwritten occupant. |
| Why both Move and MoveCommand? | Separate historical data from executable action and receiver. |
| Why two stacks? | LIFO undo/redo and clear future history after a new branch. |
| Why no separate history list? | The executed stack already contains active history. |
| Why GameRules separate from Board? | Board storage should not own king safety and game outcomes. |
| Why ChessGame last? | All collaborators can be implemented and tested independently first. |

### Suggested 50-minute interview allocation

| Time | Focus |
| --- | --- |
| 0–5 min | Functional requirements and exclusions. |
| 5–10 min | Entities, enums and responsibilities. |
| 10–18 min | Class diagram, relationships, abstraction choice. |
| 18–23 min | Patterns and execution flow; agree on coding scope. |
| 23–45 min | Implement core workflow and representative pieces/rules as agreed. |
| 45–50 min | Demonstrate a runnable case and discuss limitations/extensions. |

A complete six-piece rules engine plus robust undo/redo can exceed the coding time of an interview. Agree on representative functionality if necessary, and be explicit about omissions. Our detailed learning implementation is intended to build confidence, not to be memorized or typed verbatim in a timed round.

### Reusable LLD approach

```text
Requirements → Scope → Entities → Responsibilities → Relationships/UML
→ Evaluate patterns → Design execution flow → Implement bottom-up
→ Test each module → Add orchestration → Review SOLID and trade-offs
```

The central learning is to let requirements drive the design. We introduced Position because coordinate reuse was real; removed Strategy because the flexibility was unnecessary; extended the Board only when new features required it; introduced Command because undo/redo demanded reversible actions; and postponed orchestration until its dependencies were available.

---

**Current milestone:** piece hierarchy + board + reversible move/history module covered. Next: GameRules, ChessGame, and complete game integration. This README supersedes the earlier Strategy-based design notes. It is a reference implementation, not a verification of your local source files.
