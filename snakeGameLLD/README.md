# Snake Game — Low-Level Design (Java)

A command-line implementation of the classic Snake Game (not Snake and Ladder), designed incrementally using object-oriented principles, the Simple Factory pattern and the Strategy pattern.

The objective is to keep the core game simple while making food creation and movement rules independently extensible.

## 1. Functional requirements

### Initial requirements

- A single player controls a snake on a default 8 × 8 grid.
- The snake moves one cell per command: UP, DOWN, LEFT or RIGHT.
- Predefined food items appear one at a time, in sequence.
- Eating food increases the player's score and the snake's length.
- Hitting a wall (in normal mode) or the snake's own body ends the game.
- Consuming all predefined food items completes the game.

### Extensions introduced during design

| Feature | Behaviour |
|---|---|
| Configurable board | Positive row and column dimensions; default 8 × 8 |
| Multiple food types | Normal, Bonus and Golden food with different points and growth |
| Normal movement | Crossing a boundary causes GAME_OVER |
| Wrap-around movement | Crossing a boundary re-enters from the opposite side |
| Runtime strategy switching | Movement rules can be replaced without recreating the game |

**Scope and assumptions:** This is a single-threaded, turn-based CLI, not a real-time graphical game. Reverse commands are not explicitly prohibited; they are evaluated using the usual collision rules. Food positions are predefined, not randomly generated. A food item whose position is occupied is temporarily hidden until the cell becomes free. Completion occurs immediately after the last food is eaten, even if growth remains pending. Quitting via Q exits the CLI without introducing a separate game status.

## 2. How the design evolved

| Step | Initial thought / problem | Final decision and rationale |
|---|---|---|
| 1. Identify entities | Game, GameBoard, Cell, Snake, Food, Movement, Wall, Player | Keep essential domain objects. No separate Wall object because walls are board boundaries. |
| 2. Model coordinates | Mutable row and column values | Immutable Cell with value-based equals/hashCode, safe for HashSet lookup. |
| 3. Represent directions | Strings or repeated conditionals | Direction enum with row/column offsets: type safety and reusable coordinate arithmetic. |
| 4. Represent game states | Boolean flags | GameStatus enum expresses mutually exclusive states clearly. |
| 5. Represent the board | Cell[][] storing all board cells | Store only rows and columns; snake and food already own their positions. Build a temporary grid only for rendering. |
| 6. Represent food | One concrete Food class | Introduce FoodItem interface, concrete food types and FoodItemFactory after extending requirements to multiple food types. |
| 7. Manage score | incrementScore() | addScore(points) supports variable points while keeping score encapsulated. |
| 8. Store snake body | List or Deque alone | ArrayDeque + HashSet: efficient ordered movement and average constant-time collision checks. |
| 9. Handle growth | Skip tail removal once | pendingGrowth supports growth over several turns without teleporting or adding multiple heads. |
| 10. Coordinate gameplay | Put everything inside Snake or Main | Game orchestrates; entities implement their own responsibilities. Main handles input/output. |
| 11. Extend movement | Snake.getNextHead(direction) and fixed wall rules | Extract MovementStrategy, inject it into Game and remove getNextHead from Snake. |

## 3. Final class design

| Component | Key fields / methods | Responsibility |
|---|---|---|
| Main | main(), printBoard(), getDirection(), getFoodSymbol() | CLI input/output and object assembly |
| Game | board, snake, player, foods, foodIndex, status, movementStrategy; startGame(), move(), getCurrentFood(), setMovementStrategy() | Orchestrate the lifecycle, validations, scoring and food progression |
| GameBoard | rows, cols; isValidCell() | Board dimensions and boundary validation |
| Cell | row, col; equals(), hashCode() | Immutable coordinate value object |
| Snake | body, occupiedCells, pendingGrowth; getHead(), getTail(), isSelfCollision(), grow(), move(), occupies(), getBody() | Maintain body state, growth and self-collision rules |
| Player | name, score; addScore() | Encapsulate player information and score |
| FoodItem | getPosition(), getPoints(), getGrowth() | Common food contract |
| NormalFood / BonusFood / GoldenFood | position; implement FoodItem methods | Supply food-specific points and growth |
| FoodItemFactory | static createFood(type, position) | Centralize food construction |
| MovementStrategy | getNextHead(currentHead, direction, board) | Calculate the next position without mutating the snake |
| NormalMovementStrategy | getNextHead() | Calculate an adjacent cell, possibly outside the board |
| WrapAroundMovementStrategy | getNextHead() | Calculate the wrapped destination using Math.floorMod() |
| Direction | UP, DOWN, LEFT, RIGHT; rowDelta, colDelta | Define allowed directions and coordinate offsets |
| FoodType | NORMAL, BONUS, GOLDEN | Select a concrete food type in the factory |
| GameStatus | NOT_STARTED, IN_PROGRESS, GAME_OVER, COMPLETED | Represent game lifecycle |

### UML class diagram

```mermaid
classDiagram
    direction TB
    class Main {
        +main(String[] args) void
    }
    class Game {
        -GameBoard board
        -Snake snake
        -Player player
        -List~FoodItem~ foods
        -int foodIndex
        -GameStatus status
        -MovementStrategy movementStrategy
        +startGame() void
        +move(Direction direction) void
        +getCurrentFood() FoodItem
        +setMovementStrategy(MovementStrategy strategy) void
        +isGameOver() boolean
    }
    class GameBoard {
        -int rows
        -int cols
        +isValidCell(Cell cell) boolean
        +getRows() int
        +getCols() int
    }
    class Cell {
        -int row
        -int col
        +getRow() int
        +getCol() int
        +equals(Object obj) boolean
        +hashCode() int
    }
    class Snake {
        -Deque~Cell~ body
        -Set~Cell~ occupiedCells
        -int pendingGrowth
        +getHead() Cell
        +getTail() Cell
        +getLength() int
        +getPendingGrowth() int
        +isSelfCollision(Cell newHead, int growth) boolean
        +grow(int growth) void
        +move(Cell newHead) void
        +occupies(Cell cell) boolean
        +getBody() List~Cell~
    }
    class Player {
        -String name
        -int score
        +addScore(int points) void
        +getScore() int
    }
    class FoodItem {
        <<interface>>
        +getPosition() Cell
        +getPoints() int
        +getGrowth() int
    }
    class NormalFood
    class BonusFood
    class GoldenFood
    class FoodItemFactory {
        +createFood(FoodType type, Cell position) FoodItem$
    }
    class MovementStrategy {
        <<interface>>
        +getNextHead(Cell head, Direction direction, GameBoard board) Cell
    }
    class NormalMovementStrategy
    class WrapAroundMovementStrategy
    class Direction {
        <<enumeration>>
        UP
        DOWN
        LEFT
        RIGHT
    }
    class FoodType {
        <<enumeration>>
        NORMAL
        BONUS
        GOLDEN
    }
    class GameStatus {
        <<enumeration>>
        NOT_STARTED
        IN_PROGRESS
        GAME_OVER
        COMPLETED
    }
    Main ..> Game : initializes and runs
    Main ..> FoodItemFactory : creates food
    Game --> "1" GameBoard : uses
    Game --> "1" Snake : controls
    Game --> "1" Player : scores
    Game --> "1..*" FoodItem : sequence
    Game --> "1" MovementStrategy : delegates
    Game --> GameStatus : state
    Game ..> Direction : command
    Snake --> "1..*" Cell : body positions
    FoodItem ..> Cell : position contract
    FoodItem <|.. NormalFood
    FoodItem <|.. BonusFood
    FoodItem <|.. GoldenFood
    FoodItemFactory ..> FoodType : selects
    FoodItemFactory ..> NormalFood : creates
    FoodItemFactory ..> BonusFood : creates
    FoodItemFactory ..> GoldenFood : creates
    MovementStrategy <|.. NormalMovementStrategy
    MovementStrategy <|.. WrapAroundMovementStrategy
    MovementStrategy ..> Cell
    MovementStrategy ..> GameBoard
    MovementStrategy ..> Direction
```

### Relationships and rationale

| Relationship | UML relationship | Why |
|---|---|---|
| Game → Board, Snake, Player, FoodItem | Association (has-a) | Game receives these objects through constructor injection and coordinates them. Their exclusive lifetime ownership is not enforced. |
| Game → MovementStrategy | Association | Game holds a replaceable strategy; it can be shared or swapped independently. |
| Snake → Deque / HashSet | Composition | Snake creates and owns its internal collections; callers cannot mutate them directly. |
| Snake → Cell | Association to immutable values | Both collections reference the same coordinate values. Cell objects can exist independently. |
| Concrete food → FoodItem | Realization | Each food implements the shared interface. |
| Concrete strategy → MovementStrategy | Realization | Each algorithm implements the common strategy contract. |
| FoodItemFactory → concrete food classes | Dependency | Factory constructs the appropriate implementation. |
| Main → Game / Factory | Dependency | Main assembles and invokes them. |

> A has-a relationship does not automatically imply UML composition. We use associations for injected dependencies because their lifetimes are not controlled exclusively by Game.

## 4. Important design decisions

### 4.1 Cell: immutable value object

A cell is identified by `(row, col)`, not by Java object identity. Both `equals()` and `hashCode()` use these coordinates, so `new Cell(2, 3)` can find an equivalent cell in a HashSet. The coordinates are final to prevent hash-based lookup from breaking after insertion.

### 4.2 GameBoard: no persistent matrix

`GameBoard` stores only `rows` and `cols`. A candidate cell is valid when:

```java
row >= 0 && row < rows && col >= 0 && col < cols
```

A permanent matrix would duplicate positions already maintained by Snake and FoodItem. Boundary checks require O(1) time and the board model requires O(1) space. The CLI may build a temporary `char[][]` for display.

### 4.3 Snake: ArrayDeque + HashSet

```java
private final Deque<Cell> body;
private final Set<Cell> occupiedCells;
private int pendingGrowth;
```

The deque is ordered from head to tail. The set contains precisely the same logical cells, without requiring ordering.

```text
Before: head -> (0,2) -> (0,1) -> (0,0) <- tail
Move RIGHT without growth:
After:  head -> (0,3) -> (0,2) -> (0,1) <- tail
```

For normal movement, remove the tail from both structures, then insert the new head into both. For growth, retain the tail and insert the new head. Removing the tail first is important when the new head is the current tail.

| Operation | Deque only | Deque + HashSet |
|---|---:|---:|
| Add head / remove tail | O(1) amortized | O(1) amortized average |
| Check body membership | O(N) | O(1) average |
| Space | O(N) | O(N) |

`getBody()` returns `List.copyOf(body)` so callers cannot corrupt the deque/set invariant.

### 4.4 Variable growth and the tail edge case

Food can request several units of growth, but the snake only moves one cell per turn. `grow(int)` adds to `pendingGrowth`. Each successful move consumes one pending unit by retaining the tail; otherwise it removes the tail.

| Event (starting length 3) | Length | Pending growth |
|---|---:|---:|
| Before eating GoldenFood | 3 | 0 |
| Eat GoldenFood | 4 | 2 |
| Next successful move | 5 | 1 |
| Next successful move | 6 | 0 |
| Next normal move | 6 | 0 |

Self-collision must account for whether the tail will vacate on the current move:

```java
public boolean isSelfCollision(Cell newHead, int growth) {
    boolean willGrow = pendingGrowth > 0 || growth > 0;

    if (!willGrow && newHead.equals(getTail())) {
        return false;
    }

    return occupiedCells.contains(newHead);
}
```

Validate before modifying the snake. A collision must not increase the score or pending growth.

### 4.5 Simple Factory pattern — food creation

Initially a plain Food class was enough. Multiple food types motivated a common interface and a centralized creator.

```java
public interface FoodItem {
    Cell getPosition();
    int getPoints();
    int getGrowth();
}
```

| Food type | Score | Growth |
|---|---:|---:|
| NORMAL | +1 | +1 |
| BONUS | +5 | +2 |
| GOLDEN | +10 | +3 |

```java
public static FoodItem createFood(FoodType type, Cell position) {
    return switch (type) {
        case NORMAL -> new NormalFood(position);
        case BONUS -> new BonusFood(position);
        case GOLDEN -> new GoldenFood(position);
    };
}
```

The game uses `food.getPoints()` and `food.getGrowth()` through the interface. It does not need `instanceof` checks to score or grow the snake. This is a Simple Factory, not the GoF Factory Method pattern. Adding a new type requires changes to FoodType and the factory (and possibly the CLI symbol mapping), but not the core move algorithm. If types differ only in data, a single parameterized food class is also a reasonable simpler alternative.

### 4.6 Strategy pattern — movement calculation

Originally `Snake.getNextHead(Direction)` calculated the next cell. Introducing wrap-around would have required branching on movement mode. We extracted the varying algorithm into:

```java
public interface MovementStrategy {
    Cell getNextHead(Cell currentHead, Direction direction,
                     GameBoard board);
}
```

- `NormalMovementStrategy`: adds the direction offsets. Game rejects an out-of-bounds result.
- `WrapAroundMovementStrategy`: adds the offsets and applies `Math.floorMod(row, rows)` and `Math.floorMod(col, cols)`. Java's `%` alone can produce negative results.

| Start on 8 × 8 board | Command | Normal | Wrap-around |
|---|---|---|---|
| (0, 3) | UP | (-1, 3), collision | (7, 3) |
| (7, 3) | DOWN | (8, 3), collision | (0, 3) |
| (3, 0) | LEFT | (3, -1), collision | (3, 7) |
| (3, 7) | RIGHT | (3, 8), collision | (3, 0) |

Game is the strategy context. It owns the current rule because movement mode is a game-level policy. Snake no longer imports Direction or exposes getNextHead(); it simply mutates its body when given a validated destination. The strategy does not move the snake or update score.

```java
Cell newHead = movementStrategy.getNextHead(
        snake.getHead(), direction, board);
```

A four-argument Game constructor defaults to normal movement; a five-argument constructor accepts a strategy. `setMovementStrategy()` supports runtime replacement.

**Factory selects what object to create. Strategy selects what algorithm to execute.**

## 5. Game lifecycle

```mermaid
stateDiagram-v2
    [*] --> NOT_STARTED
    NOT_STARTED --> IN_PROGRESS : startGame()
    IN_PROGRESS --> GAME_OVER : wall or self collision
    IN_PROGRESS --> COMPLETED : final food consumed
    GAME_OVER --> [*]
    COMPLETED --> [*]
```

Game rejects movement outside IN_PROGRESS. A dedicated State pattern is unnecessary for this simple lifecycle; an enum and guarded methods are enough.

## 6. Movement execution flow

```mermaid
flowchart TD
    A[Main accepts direction] --> B[Game validates status and direction]
    B --> C[MovementStrategy calculates next head]
    C --> D{Board boundary valid?}
    D -- No --> X[GAME_OVER]
    D -- Yes --> E[Determine active food and additional growth]
    E --> F{Self collision?}
    F -- Yes --> X
    F -- No --> G[Apply growth if eating]
    G --> H[Snake moves and synchronizes collections]
    H --> I{Food consumed?}
    I -- No --> J[End turn]
    I -- Yes --> K[Update score and foodIndex]
    K --> L{All food consumed?}
    L -- Yes --> M[COMPLETED]
    L -- No --> J
```

The core orchestration, after checking game status and non-null direction, is:

```java
Cell newHead = movementStrategy.getNextHead(
        snake.getHead(), direction, board);

if (!board.isValidCell(newHead)) {
    status = GameStatus.GAME_OVER;
    return;
}

FoodItem food = getCurrentFood();
boolean eating = food != null && newHead.equals(food.getPosition());
int growth = eating ? food.getGrowth() : 0;

if (snake.isSelfCollision(newHead, growth)) {
    status = GameStatus.GAME_OVER;
    return;
}

if (eating) snake.grow(growth);
snake.move(newHead);

if (eating) {
    player.addScore(food.getPoints());
    foodIndex++;
    if (foodIndex == foods.size()) {
        status = GameStatus.COMPLETED;
    }
}
```

Food is checked before self-collision so the game knows whether growth prevents the tail from vacating. Scoring and food progression happen only after a successful move.

## 7. SOLID and other principles

| Principle | Application |
|---|---|
| SRP | Board validates boundaries, Snake owns body state, Strategy computes destination, Player owns score, Game orchestrates, Main renders. |
| OCP | Core Game.move() does not change for a new food type or a compatible movement strategy; factory selection may need updating. |
| LSP | Food and movement implementations must honor their respective contracts (valid positive food rewards, non-null destination, no mutation during calculation). |
| ISP | FoodItem and MovementStrategy expose small, focused interfaces. |
| DIP | Game depends on FoodItem and MovementStrategy abstractions; concrete implementations are selected outside the core game. |
| Encapsulation | Private fields, behavioural methods and defensive snapshots protect state. |
| KISS / YAGNI | No dedicated Wall, Movement entity, FoodManager, State pattern, game thread or persistent matrix until requirements justify them. |

## 8. Project structure

```text
SnakeGame/
├── README.md
└── src/
    ├── Main.java
    ├── enums/
    │   ├── Direction.java
    │   ├── FoodType.java
    │   └── GameStatus.java
    ├── factory/
    │   └── FoodItemFactory.java
    ├── strategy/
    │   ├── MovementStrategy.java
    │   ├── NormalMovementStrategy.java
    │   └── WrapAroundMovementStrategy.java
    └── model/
        ├── Cell.java
        ├── GameBoard.java
        ├── Snake.java
        ├── Player.java
        ├── FoodItem.java
        ├── NormalFood.java
        ├── BonusFood.java
        ├── GoldenFood.java
        └── Game.java
```

## 9. Running the game

Requires Java 17 or later (Java 21 recommended). In IntelliJ, mark `src` as Sources Root and run `Main.main()` after adding the source files from the implementation. From a shell with the JDK available, an alternative is:

```bash
javac -d out -sourcepath src src/Main.java
java -cp out Main
```

| Command | Action |
|---|---|
| W | UP |
| S | DOWN |
| A | LEFT |
| D | RIGHT |
| Q | Quit |

To configure movement, construct Game with `new NormalMovementStrategy()` or `new WrapAroundMovementStrategy()`.

### Example walkthrough

Starting head `(0,0)`. Food sequence: Normal `(0,2)`, Bonus `(2,4)`, Golden `(5,6)`.

```text
H . N . . . . .
. . . . . . . .
. . . . . . . .
. . . . . . . .
. . . . . . . .
. . . . . . . .
. . . . . . . .
. . . . . . . .
```

Enter these commands one per line: `D D D D S S D D S S S`.

Expected result (derived from the specified rules): score 16, length 5, pending growth 2, status COMPLETED. The game stops immediately after the final GoldenFood is consumed.

## 10. Complexity analysis

Let N be the current snake length, F the number of predefined foods, R the rows and C the columns.

| Operation | Time | Auxiliary space |
|---|---|---|
| Calculate next head (either strategy) | O(1) | O(1) |
| Boundary check | O(1) | O(1) |
| Self-collision check | O(1) average | O(1) |
| Snake move / growth | O(1) amortized average | O(1) amortized per move |
| Game.move() | O(1) amortized average | O(1) amortized per move |
| getBody() snapshot | O(N) | O(N) |
| Game configuration validation | O(N + F) | O(N) temporary snapshot |
| CLI board rendering | O(R × C + N) = O(R × C) | O(R × C + N) = O(R × C) |

Core retained state: O(N + F) for the snake and food list (plus constant-sized board metadata). Rendering adds O(R × C) temporary memory. Collection resizing can occasionally cost O(N); the constant-time movement claim is amortized/average, not a strict worst-case guarantee.

## 11. Test checklist and limitations

- [ ] Normal move preserves length and updates both collections.
- [ ] Normal, Bonus and Golden food provide correct points and growth.
- [ ] Pending growth is consumed across subsequent successful turns.
- [ ] Normal mode crossing any board edge causes GAME_OVER.
- [ ] Wrap-around works across all four edges and still checks self-collision.
- [ ] Moving into a vacating tail is allowed; moving into a retained tail is rejected.
- [ ] An occupied predefined food position waits until it becomes free.
- [ ] Invalid dimensions, invalid initial positions and empty food list are rejected.
- [ ] Movement before start or after termination is rejected.
- [ ] Switching strategies preserves the existing body and score.
- [ ] Consuming the last food produces COMPLETED.
- [ ] Invalid CLI input does not move the snake.

This README documents the implementation developed incrementally in the design discussion; the complete Java project has not been compiled or test-executed here. The checklist is proposed verification, not test results.

Known simplifications: there is no explicit full-board victory rule if unconsumed food remains, no timer or pause/resume, and no random food generation. The injected Snake and Player remain externally mutable if a caller keeps their references; the intended usage is that Game alone drives their state. Main currently uses concrete food checks for display symbols; this is presentation-only and could be replaced by a renderer mapping if food types expand.

## 12. Interview takeaway

Start with requirements, model the minimum entities, choose data structures based on operation costs, and add patterns only when a concrete variation appears. The Factory was motivated by different food types; Strategy was motivated by different movement rules. The final design keeps calculation, validation, state mutation and presentation separate while achieving average amortized O(1) core movement using Deque + HashSet + pendingGrowth.
