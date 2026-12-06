# Snake and Ladder — Low-Level Design

> Java | Object-oriented design | Mid-level backend engineering interview
>
> Final version: V2 — configurable board, polymorphic jump logging, chained jumps and fail-fast cycle detection.

This document records how we built the solution incrementally, starting from functional requirements and evolving the design class by class. It is intended for interview revision, not just as a description of the final implementation.

## Contents

1. [Requirements and assumptions](#1-requirements-and-assumptions)
2. [Entity identification](#2-entity-identification)
3. [Initial class diagram and relationships](#3-initial-class-diagram-and-relationships)
4. [Step-by-step class design](#4-step-by-step-class-design)
5. [Evolution of Board and jump logging](#5-evolution-of-board-and-jump-logging)
6. [Chained jumps and cycle detection](#6-chained-jumps-and-cycle-detection)
7. [Final UML class diagram](#7-final-uml-class-diagram)
8. [End-to-end gameplay](#8-end-to-end-gameplay)
9. [Main class and project structure](#9-main-class-and-project-structure)
10. [Complexity analysis](#10-complexity-analysis)
11. [Test scenarios](#11-test-scenarios)
12. [OOP, SOLID and design trade-offs](#12-oop-solid-and-design-trade-offs)
13. [Interview walkthrough and future extensions](#13-interview-walkthrough-and-future-extensions)

## 1. Requirements and assumptions

### Functional requirements

| Requirement | Design decision |
|---|---|
| Configurable game board | Default 10 × 10, represented by 100 playable positions; custom total size supported |
| Configurable snakes and ladders | Supply a collection of jumps at board construction |
| Players | Exactly two in the current version |
| Dice | Simulate a random integer between 1 and 6 |
| Player turns | Alternate players, except when an extra roll is earned |
| Consecutive sixes | First two sixes are applied; third consecutive six is discarded |
| Snake | Move from a higher position to a lower position |
| Ladder | Move from a lower position to a higher position |
| Winning | Reach the last playable position exactly, including through a ladder |
| Game lifecycle | NOT_STARTED → IN_PROGRESS → COMPLETED |
| Logging | Print each dice roll, jump, movement and winner |
| Chained jumps (V2) | Keep resolving snakes/ladders until a normal cell is reached |
| Cyclic configuration (V2) | Reject at board construction time |

### Clarifications and assumptions

- Players start at position `0`, outside the board, and can enter on any dice value.
- The playable positions are `1..size`, inclusive. `size` is the total number of cells, not the side length.
- If a roll exceeds `size`, the player stays at the current position. A six still earns an extra roll, subject to the three-sixes rule.
- The third consecutive six is discarded; the first two movements are **not** rolled back.
- The winning position cannot be a jump start. It may be a ladder destination.
- A cell can be the start of at most one jump. Multiple jumps may share a destination.
- Board configuration is fixed once constructed. Game execution is single-threaded and in memory.
- We assume non-null Board/Dice and distinct, freshly initialized players; stronger validation is a possible improvement.
- We deliberately excluded persistence, networking, UI, concurrency, multiple dice and configurable game-rule policies from this interview scope.

## 2. Entity identification

We initially identified `Game`, `Player`, `Snake`, `Ladder` and `Dice`. We added `Board` because the configurable playing area and its jump configuration deserve an independent responsibility.

| Entity | Responsibility | What it should NOT do |
|---|---|---|
| Game | Orchestrate gameplay, turns, state and winner | Generate randomness itself or implement snake direction validation |
| Player | Maintain name and position | Know board size or decide game completion |
| Board | Store board configuration and validate jumps/cycles | Manage turns or roll dice |
| Dice | Generate a random roll | Track players or consecutive sixes |
| Snake | Represent a downward jump | Manage the board |
| Ladder | Represent an upward jump | Manage the board |
| Jump (introduced later) | Common contract and immutable endpoints | Control gameplay |
| GameStatus (introduced later) | Represent lifecycle states | Execute state transitions |
| Main | Construct objects and drive simulation | Own the gameplay rules |

**Interview approach:** identify domain entities from requirements, assign responsibilities, establish relationships, then implement independent models before orchestration.

## 3. Initial class diagram and relationships

```mermaid
classDiagram
    direction TB
    Game "1" o-- "2" Player : players
    Game "1" *-- "1" Board : owns (initial assumption)
    Game --> "1" Dice : uses
    Board "1" *-- "0..*" Snake : contains (initial assumption)
    Board "1" *-- "0..*" Ladder : contains (initial assumption)
```

Initially we described Game–Board and Board–Snake/Ladder as composition because we assumed exclusive ownership. That was a conceptual design, not a guarantee imposed by Java fields. In the final implementation, these objects are constructed externally and injected, so a plain association or aggregation is more faithful unless exclusive ownership is explicitly guaranteed.

| Relationship | Initial reasoning |
|---|---|
| Game → Player (1:2) | Aggregation: Game has two Player objects, which can exist independently |
| Game → Board (1:1) | Initially composition: one board per game, assuming exclusive ownership |
| Game → Dice (1:1 from Game) | Association: a reusable dice is used by Game |
| Board → Snake/Ladder (1:many) | Initially composition, assuming the board owns its configuration objects |

### Relationship vocabulary

- **Association (solid line/arrow):** objects know or use one another.
- **Aggregation (hollow diamond):** a whole–part relationship in which parts can exist independently.
- **Composition (filled diamond):** stronger ownership; a part belongs exclusively to its composite at a time and is generally lifecycle-managed by it.
- **Inheritance (hollow triangle pointing to parent):** an IS-A relationship.
- **Dependency (dashed arrow):** a class uses another type temporarily, for example as a method parameter.

Constructor injection and `final` references do not by themselves prove composition. Revisit UML relationships when the actual implementation changes.

## 4. Step-by-step class design

Implementation order: `Player → Jump → Snake/Ladder → Dice → Board → GameStatus → Game → Main`.

### Step 1 — Player.java

We began with a name, position, getters, setter and `hasWon()`.

```java
private final String name;
private int position;
```

The original `hasWon()` compared the position to `100`. This violated the configurable board requirement, and winning is a game rule rather than player state. We moved winner detection to `Game`, which obtains the final position from `Board`.

We also replaced `setPosition()` with the behavior-oriented `moveTo()`.

```java
public Player(String name) {
    this.name = name;
    this.position = 0;
}

public void moveTo(int position) {
    if (position < 0) {
        throw new IllegalArgumentException("Invalid position");
    }
    this.position = position;
}
```

**Why:** the name is fixed for this game; position must change; private fields provide encapsulation. Player enforces its lower boundary, while Game enforces the board-specific upper boundary. A separate player ID was unnecessary for two in-memory players. Name validation can be added if desired.

### Step 2 — Snake and Ladder: identify the common abstraction

Both objects need a start and an end. Our first attempt called their abstract parent `Board`. We corrected that by applying the IS-A test:

- Snake **is not a** Board; a Ladder **is not a** Board.
- Board **has** snakes and ladders.
- Snake and Ladder **are** types of Jump.

```mermaid
classDiagram
    class Jump {
        <<abstract>>
        -int start
        -int end
        #Jump(int start, int end)
        +getStart() int
        +getEnd() int
    }
    Jump <|-- Snake
    Jump <|-- Ladder
```

### Step 3 — Jump.java

```java
public abstract class Jump {
    private final int start;
    private final int end;

    protected Jump(int start, int end) {
        if (start <= 0 || end <= 0) {
            throw new IllegalArgumentException("Positions must be positive");
        }
        this.start = start;
        this.end = end;
    }

    public int getStart() { return start; }
    public int getEnd() { return end; }

    // Added later for polymorphic logging:
    public abstract String getDescription();
}
```

**Why abstract?** Share state, constructor validation and a common contract without representing an unspecified jump as a directly instantiable object.

**Why protected constructor?** Communicates that initialization is intended through subclass constructors. An abstract class cannot be instantiated directly even with a public constructor. In Java, protected access also includes the same package.

**Why final endpoints?** Jump configuration must remain stable during gameplay, especially after validating the board for cycles.

### Step 4 — Snake.java and Ladder.java

```java
public class Snake extends Jump {
    public Snake(int start, int end) {
        super(start, end);
        if (start <= end) {
            throw new IllegalArgumentException("Snake head must be above its tail");
        }
    }

    @Override
    public String getDescription() {
        return "was bitten by a snake!";
    }
}
```

```java
public class Ladder extends Jump {
    public Ladder(int start, int end) {
        super(start, end);
        if (start >= end) {
            throw new IllegalArgumentException("Ladder end must be above its start");
        }
    }

    @Override
    public String getDescription() {
        return "climbed a ladder!";
    }
}
```

**Why subclasses?** Each enforces a different invariant. `super(start, end)` reuses common positive-position validation. The subclasses do not need to know board size; Board checks that later.

The descriptions were added after we introduced jump logging, not in the first version.

### Step 5 — Dice.java

```java
public class Dice {
    private final Random random = new Random();

    public int roll() {
        return random.nextInt(6) + 1;
    }
}
```

`nextInt(6)` produces `0..5`; adding one gives `1..6`. A fixed six-faced die is sufficient for current requirements. `final` prevents reassigning the Random reference, not mutation of the Random object's internal state.

**Why not track consecutive sixes here?** That rule depends on which player is taking a turn. Dice is a generic random-number provider; Game owns turn rules.

### Step 6 — Board.java: choose a representation

Unlike Chess, we do not need row/column movement, cell occupancy or piece coordinates. A player only moves through numbered positions, so a linear representation is sufficient.

| Representation | Jump lookup | Storage |
|---|---:|---:|
| Separate lists of snakes/ladders | O(J) | O(J) |
| List of Jump objects | O(J) | O(J) |
| Array of board cells | O(1) | O(B) |
| HashMap indexed by jump start | O(1) average | O(J) |

`B` = number of board positions; `J` = number of jumps.

We chose HashMap because only cells with jumps need storage. We initially stored `Map<Integer, Integer>` (start → end), and later retained `Map<Integer, Jump>` to support domain behavior and logging. See [Section 5](#5-evolution-of-board-and-jump-logging).

Board's constructor performs these validations:

1. Board size must be positive.
2. Jump endpoints must be within `1..size`.
3. No jump may start at `size`.
4. No two jumps may have the same start.
5. In V2, the complete jump graph must contain no directed cycles.

Constructor overloading supports the default size:

```java
private static final int DEFAULT_SIZE = 100;

public Board(List<Jump> entities) {
    this(DEFAULT_SIZE, entities);
}
```

### Step 7 — GameStatus.java

```java
public enum GameStatus {
    NOT_STARTED, IN_PROGRESS, COMPLETED
}
```

```mermaid
stateDiagram-v2
    [*] --> NOT_STARTED
    NOT_STARTED --> IN_PROGRESS : startGame()
    IN_PROGRESS --> IN_PROGRESS : playTurn() / no winner
    IN_PROGRESS --> COMPLETED : winning move
    COMPLETED --> [*]
```

**Why an enum?** A clear lifecycle prevents invalid operations (playing before start, restarting, or playing after completion). An enum is sufficient; a State design pattern would add unnecessary complexity for these three simple states.

### Step 8 — Game.java: orchestration

We first identified its configuration fields and then added mutable gameplay state.

```java
private final String gameId;
private final List<Player> players;
private final Board board;
private final Dice dice;

private int currentPlayerIndex;
private GameStatus gameStatus;
private Player winner;
private int consecutiveSixes;
```

**Construction decisions:** UUID for identity; validate exactly two players; `List.copyOf(players)` prevents list structural modification, but the Player objects are still mutable and shared. Board and Dice are supplied via constructor injection, not created internally.

**Turn management:** we considered a queue but retained the list and an index because the player order is fixed. Both are O(1) for rotation with suitable implementations.

```java
private void switchTurn() {
    consecutiveSixes = 0;
    currentPlayerIndex = (currentPlayerIndex + 1) % players.size();
}
```

**Consecutive sixes:** `playTurn()` handles one dice roll per invocation, so the count must survive across calls. The first two sixes leave the same player active; the third is discarded before any movement. We fixed an early bug where unconditional `switchTurn()` reset the counter after every roll.

```java
if (diceValue == 6) {
    consecutiveSixes++;
    if (consecutiveSixes == 3) {
        switchTurn();
        return;
    }
} else {
    consecutiveSixes = 0;
}
```

After a non-winning movement, switch only if `diceValue != 6`. A winning move returns immediately without rotating players.

**Boundary handling:** do not throw an exception when an otherwise valid roll overshoots the board. That is an expected business outcome. Skip the movement and apply the normal turn rule. For invalid lifecycle operations use `IllegalStateException`; for invalid construction arguments use `IllegalArgumentException`.

**Winner detection:** use `player.getPosition() == board.getSize()` after movement and all jumps. Never use the unresolved landing position or hardcode `100`.

## 5. Evolution of Board and jump logging

### V1: start-to-end mapping

```java
private final Map<Integer, Integer> snakeLadders = new HashMap<>();
// During construction:
snakeLadders.put(entity.getStart(), entity.getEnd());
// During movement:
return snakeLadders.getOrDefault(position, position);
```

This was sufficient for resolving one jump. It accepted polymorphic `List<Jump>` input but discarded the original domain objects after extracting their coordinates. Thus Board had a dependency on Jump rather than a stored whole–part relationship with it.

When logging was requested, we initially compared the landing and resolved positions. A smaller destination meant Snake; a larger one meant Ladder. We encountered a bug where we logged `finalPosition` but moved to `newPosition`. This taught us to distinguish calculated landing, resolved destination and actual player state.

### V2: retain domain objects

```java
private final Map<Integer, Jump> jumps;
// During construction:
jumps.put(start, entity);

public Jump getJump(int position) {
    return jumps.get(position);
}
```

| Key | Value |
|---:|---|
| 98 | Snake(98, 28) |
| 28 | Ladder(28, 55) |
| 55 | Snake(55, 15) |

Both map types provide average O(1) lookup. The new map retains domain type, behavior and future metadata. A plain integer map would remain preferable if only the destination were ever needed.

### From instanceof to runtime polymorphism

We could use `jump instanceof Snake` and `jump instanceof Ladder`, but that makes Game depend on concrete jump types for logging. Instead, we added the abstract `getDescription()` method to Jump and overrode it in both subclasses.

```java
Jump jump = board.getJump(newPosition);
if (jump != null) {
    System.out.println(player.getName() + " " + jump.getDescription()
            + " " + jump.getStart() + " -> " + jump.getEnd());
    newPosition = jump.getEnd();
}
```

Java dispatches the overridden method based on the runtime object. Game needs only the Jump contract, and adding a new compatible jump type does not require changing this logging logic.

## 6. Chained jumps and cycle detection

### Step 1 — Recognize the limitation

The `if (jump != null)` statement resolves exactly one jump. If a snake's tail contains a ladder, we need to continue resolving jumps.

```mermaid
flowchart LR
    A[98] -->|Snake| B[28]
    B -->|Ladder| C[55]
    C -->|Snake| D[15: stop]
```

We replaced the `if` with a `while`, retrieving the next jump after each transition.

### Step 2 — Recognize the infinite-loop problem

```mermaid
flowchart LR
    A[98] -->|Snake| B[28]
    B -->|Ladder| A
```

`Snake(98, 28)` and `Ladder(28, 98)` are individually valid but together form a directed cycle. Repeated traversal never reaches a normal position.

### Step 3 — Decide where validation belongs

A HashSet inside Game could detect a cycle while playing. However, the board is fixed at construction, so the cycle is an invalid configuration rather than a player error. We moved validation to the Board constructor, after every jump has been inserted. This is fail-fast validation: no game begins with a cyclic jump graph.

Each start has at most one outgoing edge because duplicate starts are forbidden. Therefore iterative traversal is sufficient; recursive DFS is not necessary.

### Step 4 — Baseline algorithm (the last submitted implementation)

```java
private void validateNoCycles() {
    for (int start : jumps.keySet()) {
        Set<Integer> visited = new HashSet<>();
        int current = start;

        while (jumps.containsKey(current)) {
            if (!visited.add(current)) {
                throw new IllegalArgumentException(
                        "Cycle detected at position: " + current);
            }
            current = jumps.get(current).getEnd();
        }
    }
}
```

`HashSet.add()` returns false when the element is already present. A fresh set for each traversal distinguishes a cycle from two independent paths converging on a shared destination.

| Iteration | Current position | Visited before insertion | Action |
|---|---:|---|---|
| 1 | 98 | empty | Add 98; follow to 28 |
| 2 | 28 | 98 | Add 28; follow to 98 |
| 3 | 98 | 98, 28 | Duplicate in same path; reject board |

For a long chain, repeated validation of suffixes takes O(J²) time in the worst case, assuming average constant-time hash operations. Auxiliary space is O(J).

### Step 5 — Optional optimized algorithm (recommended follow-up)

Avoid repeated work by tracking positions whose entire downstream path has been proven cycle-free.

```java
private void validateNoCycles() {
    Set<Integer> processed = new HashSet<>();

    for (int start : jumps.keySet()) {
        if (processed.contains(start)) {
            continue;
        }

        Set<Integer> currentPath = new HashSet<>();
        int current = start;

        while (jumps.containsKey(current)) {
            if (processed.contains(current)) {
                break;
            }
            if (!currentPath.add(current)) {
                throw new IllegalArgumentException(
                        "Cycle detected at position: " + current);
            }
            current = jumps.get(current).getEnd();
        }
        processed.addAll(currentPath);
    }
}
```

`currentPath` means active traversal; `processed` means already verified safe. A node is marked processed only after the traversal ends safely. Each jump start is fully processed at most once, giving O(J) expected time and O(J) auxiliary space.

This optimization is an optional replacement for the baseline method, not a change already made in the last submitted code.

### Step 6 — Traverse chained jumps in Game

```java
Jump jump = board.getJump(newPosition);
while (jump != null) {
    System.out.println(player.getName() + " " + jump.getDescription()
            + " " + jump.getStart() + " -> " + jump.getEnd());
    newPosition = jump.getEnd();
    jump = board.getJump(newPosition);
}
player.moveTo(newPosition);
```

Because Board guarantees an acyclic configuration, Game does not need a per-turn visited set. With immutable jump endpoints and an unchanging map, the loop terminates after at most J transitions.

The last submitted Board also has `getFinalPosition()` that traverses the same chain without logging. Game does not call it. It is valid but redundant; the recommended minimal design removes it unless another caller needs it. A later improvement could move all traversal into Board and return a `MoveResult` containing the final position and list of encountered jumps. Game would then log the result without duplicating traversal.

## 7. Final UML class diagram

The following diagram reflects the final object references and methods. It uses aggregation for injected domain parts and association for Board/Dice because exclusive lifecycle ownership is not enforced. The optional redundant `getFinalPosition()` is shown because it exists in the last submitted Board.

```mermaid
classDiagram
    direction TB
    class Main {
        +main(String[] args)$ void
    }
    class Game {
        -String gameId
        -List~Player~ players
        -Board board
        -Dice dice
        -int currentPlayerIndex
        -GameStatus gameStatus
        -Player winner
        -int consecutiveSixes
        +Game(List~Player~ players, Board board, Dice dice)
        +startGame() void
        +playTurn() void
        -switchTurn() void
        +getGameStatus() GameStatus
        +getWinner() Player
        +getGameId() String
    }
    class Player {
        -String name
        -int position
        +Player(String name)
        +getName() String
        +getPosition() int
        +moveTo(int position) void
    }
    class Board {
        -int DEFAULT_SIZE$
        -int size
        -Map~Integer,Jump~ jumps
        +Board(List~Jump~ entities)
        +Board(int size, List~Jump~ entities)
        +getSize() int
        +getJump(int position) Jump
        +getFinalPosition(int position) int
        -validateNoCycles() void
    }
    class Dice {
        -Random random
        +Dice()
        +roll() int
    }
    class Jump {
        <<abstract>>
        -int start
        -int end
        #Jump(int start, int end)
        +getStart() int
        +getEnd() int
        +getDescription()* String
    }
    class Snake {
        +Snake(int start, int end)
        +getDescription() String
    }
    class Ladder {
        +Ladder(int start, int end)
        +getDescription() String
    }
    class GameStatus {
        <<enumeration>>
        NOT_STARTED
        IN_PROGRESS
        COMPLETED
    }
    Main ..> Game : creates and drives
    Game o-- "2" Player : players
    Game --> "1" Board : uses
    Game --> "1" Dice : uses
    Game --> "0..1" Player : winner
    Game --> GameStatus : state
    Board o-- "0..*" Jump : stores
    Jump <|-- Snake
    Jump <|-- Ladder
```

### Final relationships and rationale

| Relationship | Multiplicity at target | Type | Why |
|---|---|---|---|
| Game → Player | 2 | Aggregation | The game references existing players in an unmodifiable list |
| Game → winner (Player) | 0..1 | Association | Winner is null initially and eventually refers to one of the same players |
| Game → Board | 1 | Association | Injected Board is retained; code does not prevent sharing it across games |
| Game → Dice | 1 | Association | Injected reusable Dice is retained |
| Board → Jump | 0..* | Aggregation | Board holds references to externally created, immutable-endpoint jumps |
| Snake → Jump | — | Inheritance | Snake is a specialized Jump |
| Ladder → Jump | — | Inheritance | Ladder is a specialized Jump |
| Game → GameStatus | 1 | Typed attribute / association | Game maintains the current enum value |
| Main → Game | — | Dependency | Main constructs and drives Game; it does not retain a field |

If the interview explicitly assumes exclusive ownership of Board by Game, Game–Board can be drawn as composition instead. The current Java implementation does not enforce that ownership. UML multiplicities above describe the number of target objects for a single source; they do not imply that a given Board or Jump cannot be shared.

## 8. End-to-end gameplay

```mermaid
flowchart TD
    A[playTurn] --> B{Game IN_PROGRESS?}
    B -->|No| X[Throw IllegalStateException]
    B -->|Yes| C[Get current player and roll]
    C --> D[Update consecutive sixes count]
    D --> E{Third consecutive six?}
    E -->|Yes| F[Discard roll and switch turn]
    E -->|No| G[Calculate landing position]
    G --> H{Exceeds board size?}
    H -->|Yes| N{Dice equals six?}
    H -->|No| I[Resolve and log all jumps]
    I --> J[Update player position]
    J --> K{Reached winning position?}
    K -->|Yes| L[Store winner and set COMPLETED]
    K -->|No| N
    N -->|Yes| O[Keep same player]
    N -->|No| F
```

### Example A: three consecutive sixes

Assume no jumps on the positions involved.

| Roll | Player | Dice | Count before switch | P1 position | P2 position | Next player |
|---:|---|---:|---:|---:|---:|---|
| 1 | P1 | 6 | 1 | 6 | 0 | P1 |
| 2 | P1 | 6 | 2 | 12 | 0 | P1 |
| 3 | P1 | 6 | 3 | 12 | 0 | P2 |
| 4 | P2 | 4 | 0 | 12 | 4 | P1 |

The third six is discarded before calculating movement, and the count resets when switching turns.

### Example B: chained movement

Player 1 at 92 rolls a six (first or second consecutive six). Landing position is 98. Board configuration: Snake(98, 28), Ladder(28, 55), Snake(55, 15).

| Iteration | Lookup | Result |
|---:|---:|---|
| 1 | 98 | Snake → 28 |
| 2 | 28 | Ladder → 55 |
| 3 | 55 | Snake → 15 |
| 4 | 15 | null; terminate traversal |

```text
Player 1's turn:
Rolled: 6
Player 1 was bitten by a snake! 98 -> 28
Player 1 climbed a ladder! 28 -> 55
Player 1 was bitten by a snake! 55 -> 15
Player 1 moved to: 15
Player 1 gets another roll!
```

The actual position is updated once, after resolving the entire chain. Winner detection happens after this update.

## 9. Main class and project structure

```text
SnakeAndLadder/
├── README.md
└── src/
    ├── Main.java
    └── model/
        ├── Player.java
        ├── Jump.java
        ├── Snake.java
        ├── Ladder.java
        ├── Dice.java
        ├── Board.java
        ├── GameStatus.java
        └── Game.java
```

All model classes use `package model;`. Main is in the default package for the simple demo.

```java
import model.*;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        List<Player> players = List.of(
                new Player("Player 1"), new Player("Player 2"));

        List<Jump> jumps = List.of(
                new Snake(98, 28),
                new Ladder(28, 55),
                new Snake(55, 15),
                new Snake(95, 56),
                new Ladder(3, 22),
                new Ladder(8, 30),
                new Ladder(71, 92));

        Board board = new Board(jumps); // default 100 cells
        Game game = new Game(players, board, new Dice());
        System.out.println("Game ID: " + game.getGameId());
        game.startGame();

        while (game.getGameStatus() == GameStatus.IN_PROGRESS) {
            game.playTurn();
            System.out.println("--------------------");
        }

        System.out.println("Winner: " + game.getWinner().getName());
    }
}
```

**Why is the simulation loop in Main?** It separates the caller from the business rules. An API or UI could drive Game one roll at a time without rewriting turn management.

With the model files in the structure above and a JDK such as Java 21, run from the project root:

```bash
javac -d out src/model/*.java src/Main.java
java -cp out Main
```

In IntelliJ, mark `src` as the sources root and run `Main.main()`.

The output is random. There is no fixed bound on the number of rolls required to win, and some custom boards may never permit a win even when their jump graph is cycle-free. Use a turn limit or reachability validation if guaranteed termination is a requirement.

## 10. Complexity analysis

Let `P` be the number of players, `B` the total board size, `J` the total jumps and `K` the jumps encountered in a single roll (`K ≤ J` for a cycle-free board).

| Operation | Time | Auxiliary space |
|---|---|---|
| Player movement | O(1) | O(1) |
| Dice roll | O(1) expected | O(1) |
| Build jump map | O(J) expected | O(J) stored map |
| Baseline cycle validation | O(J²) worst-case traversals | O(J) |
| Optimized cycle validation | O(J) expected | O(J) |
| Complete Board construction (baseline) | O(J² + 1) expected worst-case in chain shape | O(J) |
| Complete Board construction (optimized) | O(J + 1) expected | O(J) |
| Jump lookup | O(1) average | O(1) |
| Game construction | O(P) | O(P) stored player references |
| startGame / switchTurn | O(1) | O(1) |
| playTurn with chained jumps | O(K + 1) expected | O(1) |

HashMap and HashSet operations are assumed average constant time; console output cost is not modeled. Total persistent model storage is O(P + J + 1), independent of B except for the configuration itself. A full simulation depends on the random number of rolls and the jumps taken.

## 11. Test scenarios

These are proposed acceptance tests and expected outcomes, not claims of executed unit tests.

| Scenario | Expected outcome |
|---|---|
| Default Board constructor | Size = 100 |
| Custom board size 25 | Final cell is 25, not 100 |
| Board size 0 or negative | Reject |
| Snake(20, 90) | Reject in Snake constructor |
| Ladder(90, 20) | Reject in Ladder constructor |
| Jump endpoints <= 0 | Reject in Jump constructor |
| Endpoint exceeds board size | Reject in Board constructor |
| Snake(100, 20) on 100-cell board | Reject; winning cell cannot start a jump |
| Two jumps starting at the same cell | Reject |
| Two jumps ending at the same cell | Accept if no cycle |
| Snake(98, 28), Ladder(28, 55), Snake(55, 15) | Accept; landing on 98 resolves to 15 |
| Snake(98, 28), Ladder(28, 98) | Reject cyclic configuration |
| Ladder(5, 25), Ladder(25, 50), Snake(50, 5) | Reject longer cycle |
| No jump at landing cell | Normal movement |
| First and second consecutive six | Apply movement and retain current player |
| Third consecutive six | Discard roll and switch player |
| Non-six roll | Move if valid, then switch player |
| Roll overshoots final position | Stay; six still grants extra roll |
| Ladder or chain reaches final cell | Declare winner and complete game |
| Play before start or after completion | IllegalStateException |
| Start twice | IllegalStateException |
| Player count other than two | IllegalArgumentException |

For deterministic Game tests, inject a Dice test double that overrides `roll()` to return a known sequence, e.g. `6, 6, 6, 4`. This is possible because Dice is constructor-injected. Alternatively, introduce a `DiceRoller` interface when more dice implementations are actually needed.

## 12. OOP, SOLID and design trade-offs

| Concept | Application |
|---|---|
| Encapsulation | Private fields; player position changes via `moveTo()` |
| Abstraction | Jump represents a general position transition |
| Inheritance | Snake and Ladder extend Jump |
| Runtime polymorphism | `jump.getDescription()` resolves to the actual subclass implementation |
| Single Responsibility Principle | Separate random generation, configuration validation, player state and gameplay |
| Open/Closed Principle | Game's jump logging can support compatible new Jump subtypes without type-specific branches |
| Liskov Substitution Principle | Snake and Ladder can be used wherever a valid Jump is expected, respecting its endpoint contract |
| Constructor chaining | `super(start, end)` reuses shared validation |
| Constructor overloading | Default and custom board size |
| Defensive copying | `List.copyOf(players)` protects collection structure |
| Constructor dependency injection | Game receives Players, Board and Dice |
| Fail-fast validation | Reject invalid board graphs before gameplay |
| Graph algorithms | Detect directed cycles in a functional graph (at most one outgoing edge per node) |

We did not force every SOLID principle or GoF pattern into the solution. For example, concrete Dice injection improves construction and testability but is not by itself a full implementation of the Dependency Inversion Principle. An abstract Jump class is not automatically a Strategy pattern. The GameStatus enum is not the State pattern.

### Validation ownership recap

| Class | Invariant or rule |
|---|---|
| Player | Position is non-negative |
| Jump | Both endpoints are positive and fixed |
| Snake | start > end |
| Ladder | start < end |
| Board | Valid size, endpoints, unique starts, no winning-cell start, no cycles |
| Game | Two players, valid lifecycle, boundary-safe movement, turn and winning rules |

## 13. Interview walkthrough and future extensions

### Suggested 45-minute interview approach

This is a flexible practice timebox, not a universal interviewer requirement.

| Time | Focus |
|---|---|
| 0–5 min | Clarify requirements, winning and sixes rules, scope |
| 5–10 min | Identify entities and responsibilities; draw initial relationships |
| 10–20 min | Implement Player, Jump, Snake/Ladder, Dice |
| 20–30 min | Choose board representation; implement Board and Game state |
| 30–38 min | Implement gameplay, turns, winning, and Main |
| 38–45 min | Discuss edge cases, chained jumps, cycles, tests and complexity |

### How to explain our evolution in an interview

> I started by identifying Game, Player, Snake, Ladder and Dice, and introduced Board to own the board configuration. Since movement depends only on numbered positions, I used a sparse HashMap instead of a two-dimensional array. Snake and Ladder share immutable endpoints, so I introduced the abstract Jump class and enforced direction-specific validation in each subclass. Game orchestrates the dice, player positions and lifecycle using a current-player index and a consecutive-sixes counter. Initially the board mapped starts directly to destinations; for domain-specific logging I retained Jump objects and used runtime polymorphism. To support chained jumps, I replaced a single lookup with iterative traversal. Because that introduced potential infinite cycles, I validated the fixed board graph at construction time. The baseline validation uses a path-local set, and a processed set reduces repeated work to expected linear time.

### Optional future extensions (not required for the baseline)

| Requirement | Possible change |
|---|---|
| More than two players | Relax constructor count validation; modulo rotation already supports it |
| Different sixes rules | Extract a turn-rule policy/Strategy when multiple policies are required |
| Different dice implementations | Introduce DiceRoller interface or deterministic injection |
| Separate logging from domain logic | Return gameplay events or a TurnResult to the caller |
| Centralize chain resolution | Board returns MoveResult with destination and encountered Jump list |
| Dynamic board configuration | Revalidate all affected paths atomically on configuration updates |
| Stronger input validation | Validate non-null board/dice/list entries, distinct players, initial positions; consider final/sealed jump types to prevent altered endpoint behavior |
| Guarantee a reachable finish | Analyze reachable gameplay states (including dice and sixes rules); jump-cycle validation alone is insufficient |
| Very large board size | Avoid integer addition overflow by using long or checking remaining distance before addition |
| Persistence / multiple concurrent games | Add service/repository layers only when required |

### Final revision checklist

- Explain why Board is separate from Game and why a 2D array is unnecessary.
- Explain why Snake and Ladder inherit Jump, not Board.
- Explain how a protected abstract constructor and subclass validation work.
- Explain why the map evolved from Integer destinations to Jump objects.
- Explain why consecutive sixes belong to Game and how switchTurn resets the count.
- Explain why winner detection uses the resolved player position.
- Explain why chained jumps require a loop and why cycles are rejected before play.
- Explain baseline versus optimized cycle detection and the difference between aggregation and composition.

**Implementation status:** The last submitted Java classes were logically reviewed in our discussion, not compiled or unit-tested as part of this README. The baseline cycle validator and the redundant `getFinalPosition()` are present in that submitted code; the linear-time validator and removal of the redundant method are documented recommendations. The final UML intentionally distinguishes implemented references from the original exclusive-ownership assumptions.
