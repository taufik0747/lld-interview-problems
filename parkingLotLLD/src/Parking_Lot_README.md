# Parking Lot — Low-Level Design (Java)

A step-by-step interview learning guide for designing a multi-level parking lot, building the core domain model, completing the entry and checkout workflows, and then extending pricing with the Strategy pattern.

**Target:** Mid-level backend engineer / SDE-II LLD interview (45–60 minutes)  
**Language:** Java 21 (plain Java; no Spring or external dependencies)  
**Current milestone:** Core system + pricing Strategy pattern + interactive command-line interface (CLI).

> This README records the sequence in which we actually approached the problem, including the alternatives we considered and the reasons we simplified the design. It is a reference for interview revision, not a claim that every future extension is implemented.

## Contents

1. [Interview approach and requirements](#1-interview-approach-and-requirements)
2. [Core entities and enums](#2-core-entities-and-enums)
3. [Class diagram and relationships](#3-class-diagram-and-relationships)
4. [Step-by-step implementation](#4-step-by-step-implementation)
5. [Entry and checkout workflows](#5-entry-and-checkout-workflows)
6. [Refactoring with the Strategy pattern](#6-refactoring-with-the-strategy-pattern)
7. [Final architecture and project structure](#7-final-architecture-and-project-structure)
8. [Testing and dry run](#8-testing-and-dry-run)
9. [Command-line interface](#9-command-line-interface)
10. [OOD, SOLID and design decisions](#10-ood-solid-and-design-decisions)
11. [Complexity](#11-complexity)
12. [Limitations and future extensions](#12-limitations-and-future-extensions)
13. [45–60 minute interview playbook](#13-4560-minute-interview-playbook)
14. [Revision checklist](#14-revision-checklist)

---

## 1. Interview approach and requirements

### 1.1 Start with questions, not classes or patterns

When the interviewer says “Design a parking lot,” the problem is underspecified. We first asked:

| Clarification | Answer / scope chosen |
|---|---|
| Which vehicles are supported? | Bike, Car and Truck initially. |
| Single-level or multi-level? | Multiple parking floors. |
| How many gates? | One entry and one exit gate; no dedicated gate classes initially. |
| Dedicated floors for each vehicle type? | No; each floor may contain mixed spot sizes. |
| How is a spot allocated? | Automatically select the first available compatible spot in configured list order. |
| What if parking is full? | Reject the request when no compatible spot exists, even if other sizes are available. |
| Is a ticket required? | Yes, after successful parking. |
| How is the fee calculated? | Initially hourly, rounded up for a partial hour. Pricing is based on the allocated spot size. |
| When is payment collected? | At checkout; release the spot only after successful payment. |

### 1.2 Final functional requirements

- Support Bike, Car and Truck; support SMALL, MEDIUM and LARGE parking spots.
- Support multiple floors with mixed spot sizes.
- Accept a vehicle at entry and automatically find an available, compatible parking spot.
- Generate a unique ticket containing vehicle, spot, floor ID, entry time and status.
- Track spot occupancy and active parking sessions.
- Calculate the parking fee based on the selected pricing policy.
- Accept a ticket ID at exit, simulate payment, release the spot, close the ticket and remove it from active sessions.
- Reject invalid/closed tickets and requests for which there is no compatible spot.
- As a later extension, support interchangeable hourly and flat-rate pricing algorithms.

### 1.3 Explicit assumptions and scope

| Implemented now | Deferred / out of scope |
|---|---|
| In-memory collections | Database persistence and historical records |
| Sequential requests | Concurrent entries/exits and atomic reservations |
| One entry and one exit workflow | Dedicated gate classes and multiple gates |
| Strict size equality | Smaller vehicles using larger spots, accessible/EV/reserved spots |
| Simulated successful payment | Actual payment gateway, failed-payment retry orchestration |
| First compatible available spot | Nearest spot, floor preference, indexed allocation |
| Pricing policy fixed for a lot at construction | Dynamic tariffs and per-session price snapshots |
| CLI for interaction | REST APIs / GUI |

### 1.4 Important requirement we revised during the discussion

We initially considered charging by **vehicle type**, which would require both `VehicleType` and `ParkingSize`. We questioned why a mini truck and a car should pay differently if they occupy the same size of spot. We therefore changed the business requirement to **charge by allocated spot size**.

| Vehicle | Required size | Hourly price | Flat price (example) |
|---|---|---:|---:|
| Bike | SMALL | ₹20 | ₹50 |
| Car | MEDIUM | ₹40 | ₹100 |
| Truck | LARGE | ₹80 | ₹200 |
| MiniTruck (future) | MEDIUM | ₹40 | ₹100 |

We renamed the shared size enum to `VehicleSize` and removed the unnecessary `VehicleType` enum. The flat-rate example above uses the later suggested rates; the first flat-rate implementation used ₹20/₹40/₹80, which is equally valid if that is the chosen tariff. The algorithm and structure do not change.

**Interview rationale:** clarify the business rule rather than adding abstractions for speculative requirements. A vehicle-type tariff is not inherently wrong, but it is unnecessary for this chosen scope.

## 2. Core entities and enums

We extracted the nouns and responsibilities directly from the requirements, rather than beginning with design patterns.

| Entity | Responsibility |
|---|---|
| `Vehicle` | Common immutable vehicle information and required size. |
| `Bike`, `Car`, `Truck` | Concrete vehicles that fix their required size. |
| `ParkingSpot` | Owns its compatibility and occupancy rules. |
| `ParkingFloor` | Holds a collection of spots and searches for an available compatible spot. |
| `ParkingTicket` | Represents a parking session and its lifecycle. |
| `Payment` | Represents one payment attempt, its amount and outcome. |
| `ParkingLot` | Coordinates entry, allocation, ticket creation, pricing and checkout. |
| `PricingStrategy` | Common fee calculation contract (introduced after the core worked). |
| `Main` | Application assembly, console interaction and test driver. |

```java
public enum VehicleSize { SMALL, MEDIUM, LARGE }
public enum TicketStatus { ACTIVE, CLOSED }
public enum PaymentStatus { PENDING, SUCCESS, FAILED }
```

Each public enum belongs in its own file under `enums/`.

We deliberately did not introduce `VehicleType`, `ParkingSpotStatus`, `PaymentType`, `EntryGate`, `ExitGate` or a Singleton. None was necessary for the initial use cases.

## 3. Class diagram and relationships

### 3.1 Initial core design (before introducing Strategy)

```mermaid
classDiagram
    direction TB
    class Vehicle {
        <<abstract>>
        -String vehicleNumber
        -VehicleSize vehicleSize
        +getVehicleNumber() String
        +getVehicleSize() VehicleSize
    }
    class Bike
    class Car
    class Truck
    Vehicle <|-- Bike
    Vehicle <|-- Car
    Vehicle <|-- Truck
    class ParkingLot {
        -List~ParkingFloor~ parkingFloors
        -Map activeTickets
        +parkVehicle(Vehicle) ParkingTicket
        +checkout(String) Payment
        -calculateParkingFee(ParkingTicket) int
    }
    class ParkingFloor {
        -String floorId
        -List~ParkingSpot~ parkingSpots
        +getFloorId() String
        +findAvailableSpot(Vehicle) ParkingSpot
    }
    class ParkingSpot {
        -String spotId
        -VehicleSize spotSize
        -Vehicle parkedVehicle
        +isAvailable() boolean
        +canFitVehicle(Vehicle) boolean
        +parkVehicle(Vehicle) void
        +removeVehicle() void
        +getSpotId() String
        +getSpotSize() VehicleSize
    }
    class ParkingTicket {
        -String ticketId
        -Vehicle vehicle
        -ParkingSpot parkingSpot
        -String floorId
        -LocalDateTime entryTime
        -LocalDateTime exitTime
        -TicketStatus ticketStatus
        +isActive() boolean
        +closeTicket() void
    }
    class Payment {
        -String paymentId
        -String ticketId
        -int amount
        -PaymentStatus paymentStatus
        +markSuccess() void
        +markFailure() void
        +isSuccessful() boolean
    }
    ParkingLot "1" *-- "0..*" ParkingFloor : owns
    ParkingFloor "1" *-- "0..*" ParkingSpot : owns
    ParkingSpot "0..1" --> "0..1" Vehicle : current occupant
    ParkingLot "1" --> "0..*" ParkingTicket : active sessions
    ParkingTicket "0..*" --> "1" Vehicle : identifies
    ParkingTicket "0..*" --> "1" ParkingSpot : allocated spot
    Payment ..> ParkingTicket : ticketId only
    ParkingLot ..> Payment : creates on checkout
```

### 3.2 Final class diagram (after pricing Strategy refactor)

```mermaid
classDiagram
    direction TB
    class Main {
        +main(String[] args) void
    }
    class ParkingLot {
        -List~ParkingFloor~ parkingFloors
        -Map activeTickets
        -PricingStrategy pricingStrategy
        +parkVehicle(Vehicle) ParkingTicket
        +checkout(String) Payment
    }
    class ParkingFloor {
        -String floorId
        -List~ParkingSpot~ parkingSpots
        +findAvailableSpot(Vehicle) ParkingSpot
    }
    class ParkingSpot {
        -String spotId
        -VehicleSize spotSize
        -Vehicle parkedVehicle
        +isAvailable() boolean
        +canFitVehicle(Vehicle) boolean
        +parkVehicle(Vehicle) void
        +removeVehicle() void
    }
    class Vehicle {
        <<abstract>>
        -String vehicleNumber
        -VehicleSize vehicleSize
        +getVehicleNumber() String
        +getVehicleSize() VehicleSize
    }
    class Bike
    class Car
    class Truck
    class ParkingTicket {
        -String ticketId
        -String floorId
        -LocalDateTime entryTime
        -LocalDateTime exitTime
        -TicketStatus ticketStatus
        +isActive() boolean
        +closeTicket() void
    }
    class Payment {
        -String paymentId
        -String ticketId
        -int amount
        -PaymentStatus paymentStatus
        +markSuccess() void
        +markFailure() void
        +isSuccessful() boolean
    }
    class PricingStrategy {
        <<interface>>
        +calculateFee(ParkingTicket) int
    }
    class HourlyPricingStrategy {
        +calculateFee(ParkingTicket) int
    }
    class FlatRatePricingStrategy {
        +calculateFee(ParkingTicket) int
    }
    class VehicleSize {
        <<enumeration>>
        SMALL
        MEDIUM
        LARGE
    }
    class TicketStatus {
        <<enumeration>>
        ACTIVE
        CLOSED
    }
    class PaymentStatus {
        <<enumeration>>
        PENDING
        SUCCESS
        FAILED
    }
    Main ..> ParkingLot : constructs and invokes
    Main ..> HourlyPricingStrategy : selects
    Main ..> FlatRatePricingStrategy : selects
    ParkingLot "1" *-- "0..*" ParkingFloor
    ParkingFloor "1" *-- "0..*" ParkingSpot
    ParkingSpot "0..1" --> "0..1" Vehicle : occupant
    Vehicle <|-- Bike
    Vehicle <|-- Car
    Vehicle <|-- Truck
    ParkingLot "1" --> "0..*" ParkingTicket : active tickets
    ParkingTicket "0..*" --> "1" Vehicle
    ParkingTicket "0..*" --> "1" ParkingSpot
    ParkingLot ..> Payment : creates
    Payment ..> ParkingTicket : ticketId
    ParkingLot --> "1" PricingStrategy : delegates
    PricingStrategy <|.. HourlyPricingStrategy
    PricingStrategy <|.. FlatRatePricingStrategy
    PricingStrategy ..> ParkingTicket : reads
    Vehicle --> VehicleSize
    ParkingSpot --> VehicleSize
    ParkingTicket --> TicketStatus
    Payment --> PaymentStatus
```

Mermaid diagrams render in GitHub's README viewer. In plain text editors, the diagrams remain readable as source. Getters and constructors are selectively omitted from the diagrams to keep them readable.

### 3.3 Why each relationship was chosen

| Relationship | OOD concept | Rationale |
|---|---|---|
| Bike/Car/Truck → Vehicle | Inheritance (IS-A) | Reuse common vehicle state and fix the size in each subtype. |
| ParkingLot → ParkingFloor | Conceptual composition | Floors are intended to be owned by one lot. |
| ParkingFloor → ParkingSpot | Conceptual composition | Spots belong to one floor. |
| ParkingSpot → Vehicle | Association | Vehicle and spot have independent lifecycles. |
| ParkingTicket → Vehicle and ParkingSpot | Association | Ticket needs the actual vehicle and spot references. |
| Payment → ticketId | Identifier-based association | Payment needs ticket identity, not ticket behaviour. |
| ParkingLot → PricingStrategy | HAS-A / association, delegation | A strategy is externally supplied and can be shared; no lifetime ownership required. |
| Strategy implementation → interface | Realization | Implements the common pricing contract. |

**UML nuance:** A list field alone does not prove composition. Our floor/spot composition assumes exclusive ownership; defensive list copying does not enforce ownership of the elements. The one-spot-per-vehicle multiplicity is a domain assumption, not yet enforced across the lot. Ticket history multiplicities describe possible ticket objects over time, while the map contains only active tickets.

## 4. Step-by-step implementation

### Step 1 — Build `VehicleSize` and the Vehicle hierarchy

Start with the smallest independent entity, because both the spot and ticket depend on it.

```java
package model;

import enums.VehicleSize;

public abstract class Vehicle {
    private final String vehicleNumber;
    private final VehicleSize vehicleSize;

    protected Vehicle(String vehicleNumber, VehicleSize vehicleSize) {
        this.vehicleNumber = vehicleNumber;
        this.vehicleSize = vehicleSize;
    }

    public String getVehicleNumber() { return vehicleNumber; }
    public VehicleSize getVehicleSize() { return vehicleSize; }
}
```

Each subclass has a public constructor that calls `super()` with its fixed size. For example, in `Car.java`:

```java
package model;
import enums.VehicleSize;

public class Car extends Vehicle {
    public Car(String vehicleNumber) {
        super(vehicleNumber, VehicleSize.MEDIUM);
    }
}
```

`Bike` uses `SMALL`; `Truck` uses `LARGE`.

**Why these decisions?**

- `private`: protect internal state, even from direct access by subclasses.
- `final`: vehicle number and required size do not change in our domain model; no setters needed.
- `protected` base constructor: communicates that subclasses initialize the base state. Same-package access is also allowed; `protected` is not subclass-only. A public constructor would also be valid for an abstract class, since abstract classes cannot be directly instantiated.
- `public` subclass constructors: callers in other packages, such as the CLI, need to create concrete vehicles.
- `abstract`: supports a shared state model and explicit vehicle subclasses. It is not strictly necessary when subclasses only differ in their size. A concrete `Vehicle` with a size parameter or named factory methods would also be defensible and simpler.
- No ticket generation in Vehicle: the vehicle is data for the parking session, not the orchestrator.

**Extension example:** `MiniTruck extends Vehicle` can call `super(number, VehicleSize.MEDIUM)` without modifying allocation or size-based pricing. If using the CLI's explicit vehicle menu, that menu would still need an additional choice.

### Step 2 — Build `ParkingSpot`

We considered two reference designs:

| Reference design | Strength | Limitation for our scope |
|---|---|---|
| Concrete spot with `spotId` and `isFree` | Very small | Cannot determine compatibility or current occupant on its own. |
| Abstract spot with Compact/Large/Accessible/Motorcycle subclasses | Useful for different eligibility behaviour | Unnecessary subclasses if the only varying property is size; base class must still protect shared occupancy invariants. |

We chose **one concrete ParkingSpot class plus an enum**. All ordinary spots currently behave the same; only their capacity differs.

```java
package model;
import enums.VehicleSize;

public class ParkingSpot {
    private final String spotId;
    private final VehicleSize spotSize;
    private Vehicle parkedVehicle;

    public ParkingSpot(String spotId, VehicleSize spotSize) {
        this.spotId = spotId;
        this.spotSize = spotSize;
    }

    public String getSpotId() { return spotId; }
    public VehicleSize getSpotSize() { return spotSize; }
    public Vehicle getParkedVehicle() { return parkedVehicle; }

    public boolean isAvailable() {
        return parkedVehicle == null;
    }

    public boolean canFitVehicle(Vehicle vehicle) {
        return vehicle != null && this.spotSize == vehicle.getVehicleSize();
    }

    public void parkVehicle(Vehicle vehicle) {
        if (!isAvailable()) {
            throw new IllegalStateException("Parking spot is already occupied");
        }
        if (!canFitVehicle(vehicle)) {
            throw new IllegalArgumentException("Vehicle is not compatible");
        }
        this.parkedVehicle = vehicle;
    }

    public void removeVehicle() {
        if (isAvailable()) {
            throw new IllegalStateException("Parking spot is already empty");
        }
        this.parkedVehicle = null;
    }
}
```

**Rationale behind the details:**

- `spotId` and `spotSize` are immutable; the current occupant is mutable.
- We removed the redundant `isFree` boolean. Availability is derived from `parkedVehicle == null`, avoiding contradictory states.
- `Vehicle.vehicleSize` represents required space; `ParkingSpot.spotSize` represents supplied space. They use the same enum but belong to different objects. We renamed the spot getter to `getSpotSize()` to make that distinction clear.
- Inside ParkingSpot, `this.spotSize` is accessible because it is our own private field. Calling `this.getSpotSize()` would also be valid. Another class's private field is accessed through its getter.
- `vehicle != null && ...` short-circuits and avoids a null dereference. Enum constants can be compared using `==`.
- Compatibility and availability are separate questions. An occupied medium spot is still compatible with a car but cannot accept it now.
- `parkVehicle()` and `removeVehicle()` protect state transitions; callers do not directly set the occupant.
- `IllegalArgumentException` represents incompatible input; `IllegalStateException` represents an operation that is invalid for the current state.

If future spots have different eligibility rules (EV, reserved, accessible), consider a policy/Strategy or a well-designed abstract class. Do not create a subclass merely because its data differs.

### Step 3 — Build `ParkingFloor`

```java
package model;
import java.util.ArrayList;
import java.util.List;

public class ParkingFloor {
    private final String floorId;
    private final List<ParkingSpot> parkingSpots;

    public ParkingFloor(String floorId, List<ParkingSpot> parkingSpots) {
        this.floorId = floorId;
        this.parkingSpots = new ArrayList<>(parkingSpots);
    }

    public String getFloorId() { return floorId; }

    public ParkingSpot findAvailableSpot(Vehicle vehicle) {
        for (ParkingSpot spot : parkingSpots) {
            if (spot.isAvailable() && spot.canFitVehicle(vehicle)) {
                return spot;
            }
        }
        return null;
    }
}
```

**Why List?** A floor contains multiple spots; an ordered list gives deterministic first-available selection and is easy to iterate. We did not need a map because we were not looking up spots by ID.

**Why defensive copying?** `new ArrayList<>(parkingSpots)` protects the internal list structure from external additions/removals. It is a shallow copy; spot objects themselves remain shared references. `final` prevents list-reference reassignment, not element mutation.

**Why return ParkingSpot instead of boolean?** Ticket creation requires the actual allocated spot. A boolean says whether an operation succeeded but loses the spot identity.

**Why find only, rather than find and park?** Both are valid designs. We selected a read-only search so allocation policy can change independently of occupancy updates and ticket orchestration. `ParkingLot` calls `spot.parkVehicle()` after selection. This is also why the method is named `findAvailableSpot`, not `doParking`.

**Why return null?** Not finding a spot on a single floor is normal; the caller can search the next floor. `Optional<ParkingSpot>` is another valid API choice. An exception at this stage would prematurely stop a multi-floor search.

### Step 4 — Build `ParkingTicket` and `TicketStatus`

```java
package model;
import enums.TicketStatus;
import java.time.LocalDateTime;

public class ParkingTicket {
    private final String ticketId;
    private final Vehicle vehicle;
    private final ParkingSpot parkingSpot;
    private final String floorId;
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;
    private TicketStatus ticketStatus;

    public ParkingTicket(String ticketId, Vehicle vehicle,
                         ParkingSpot parkingSpot, String floorId) {
        this.ticketId = ticketId;
        this.vehicle = vehicle;
        this.parkingSpot = parkingSpot;
        this.floorId = floorId;
        this.entryTime = LocalDateTime.now();
        this.ticketStatus = TicketStatus.ACTIVE;
    }

    public String getTicketId() { return ticketId; }
    public Vehicle getVehicle() { return vehicle; }
    public ParkingSpot getParkingSpot() { return parkingSpot; }
    public String getFloorId() { return floorId; }
    public LocalDateTime getEntryTime() { return entryTime; }
    public LocalDateTime getExitTime() { return exitTime; }
    public TicketStatus getTicketStatus() { return ticketStatus; }
    public boolean isActive() { return ticketStatus == TicketStatus.ACTIVE; }

    public void closeTicket() {
        if (!isActive()) {
            throw new IllegalStateException("Ticket is already closed");
        }
        this.exitTime = LocalDateTime.now();
        this.ticketStatus = TicketStatus.CLOSED;
    }
}
```

**Design decisions:**

- Keep a `ParkingSpot` object because checkout must release that very object and pricing must know its size. Do not search floors again.
- Keep only `floorId`, not `ParkingFloor`. The lot already knows the floor when searching, and the ticket only needs the floor identifier for display. Pass `floor.getFloorId()` into the constructor.
- No status parameter in the constructor: every new session starts `ACTIVE`.
- Use `ACTIVE/CLOSED`, not `ACTIVE/PAID`: parking lifecycle and payment outcome are separate concepts.
- Remove `setExitTime()` and `setTicketStatus()`. `closeTicket()` changes both fields together, preventing a closed ticket with no exit time or an active ticket with an exit time under sequential execution.
- `isActive()` communicates a business condition and keeps callers from repeatedly comparing enum values.
- `LocalDateTime.now()` is simple for the exercise; production systems should consider `Instant` and an injected `Clock`.

```mermaid
stateDiagram-v2
    [*] --> ACTIVE : ticket created
    ACTIVE --> CLOSED : closeTicket after successful payment
    CLOSED --> [*]
```

The ticket does not independently verify payment; the lot is responsible for invoking `closeTicket()` only after successful payment. A second close is rejected.

### Step 5 — Build `Payment` and `PaymentStatus`

```java
package model;
import enums.PaymentStatus;

public class Payment {
    private final String paymentId;
    private final String ticketId;
    private final int amount;
    private PaymentStatus paymentStatus;

    public Payment(String paymentId, String ticketId, int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Payment amount cannot be negative");
        }
        this.paymentId = paymentId;
        this.ticketId = ticketId;
        this.amount = amount;
        this.paymentStatus = PaymentStatus.PENDING;
    }

    public String getPaymentId() { return paymentId; }
    public String getTicketId() { return ticketId; }
    public int getAmount() { return amount; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }

    public void markSuccess() {
        if (paymentStatus != PaymentStatus.PENDING) {
            throw new IllegalStateException("Payment is already finalized");
        }
        paymentStatus = PaymentStatus.SUCCESS;
    }

    public void markFailure() {
        if (paymentStatus != PaymentStatus.PENDING) {
            throw new IllegalStateException("Payment is already finalized");
        }
        paymentStatus = PaymentStatus.FAILED;
    }

    public boolean isSuccessful() {
        return paymentStatus == PaymentStatus.SUCCESS;
    }
}
```

**Why just ticketId?** Payment only needs the association to the parking session. It should not access the entire ticket to unpark a vehicle; releasing a spot is part of checkout orchestration.

**Why immutable amount?** The fee is calculated before creating the payment attempt. Payment records the amount rather than calculating it or silently changing it. `int` whole rupees are sufficient for this bounded exercise; use a suitable minor-unit representation or `BigDecimal` for real currency.

**Why `!= PENDING` in both methods?** PENDING is the only valid source state for either transition. If the status is PENDING, the condition is false and execution continues. SUCCESS and FAILED are terminal for that payment attempt.

| Current state | markSuccess() | markFailure() |
|---|---|---|
| PENDING | SUCCESS | FAILED |
| SUCCESS | Exception | Exception |
| FAILED | Exception | Exception |

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> SUCCESS : markSuccess()
    PENDING --> FAILED : markFailure()
    SUCCESS --> [*]
    FAILED --> [*]
```

A retry would create a new payment attempt. The current CLI does not actually simulate a failure; `markSuccess()` updates state only and transfers no money.

**Interview takeaway:** meaningful business methods with validation are often better than unrestricted setters. A validated setter can also work. An enum and two transitions are sufficient; a formal State pattern would be overkill here.

### Step 6 — Build `ParkingLot` attributes and constructor (original version)

```java
private final List<ParkingFloor> parkingFloors;
private final Map<String, ParkingTicket> activeTickets;

public ParkingLot(List<ParkingFloor> parkingFloors) {
    this.parkingFloors = new ArrayList<>(parkingFloors);
    this.activeTickets = new HashMap<>();
}
```

**Why HashMap?** The exit workflow receives a ticket ID. A hash map makes retrieval by ID expected O(1), compared with scanning a list. It also makes removal on checkout straightforward.

**Why keep both `TicketStatus` and `activeTickets`?** The map is an index of ongoing sessions; the ticket state describes the object itself. A caller can still hold a closed ticket after its entry is removed from the map.

**Why UUID?** Use `UUID.randomUUID().toString()` for ticket and payment IDs to avoid a shared sequential counter and make collisions extremely unlikely. The current implementation assumes collisions do not occur.

**Why no Singleton?** One lot in a scenario does not imply one global instance. Multiple independent parking lots and tests are easier when ordinary constructors are available.

### Step 7 — Implement parking (entry)

```java
public ParkingTicket parkVehicle(Vehicle vehicle) {
    for (ParkingFloor floor : parkingFloors) {
        ParkingSpot spot = floor.findAvailableSpot(vehicle);
        if (spot != null) {
            spot.parkVehicle(vehicle);
            String ticketId = UUID.randomUUID().toString();
            ParkingTicket ticket = new ParkingTicket(
                    ticketId, vehicle, spot, floor.getFloorId());
            activeTickets.put(ticketId, ticket);
            return ticket;
        }
    }
    throw new IllegalStateException("No compatible parking spot available");
}
```

We corrected an early mistake that threw when `spot != null` and attempted to access a null spot in the other branch. The correct behaviour is to park when a non-null spot is found; skip a floor that returns null; reject only after all floors have been searched.

There is no need to duplicate compatibility and availability checks in the lot. The floor checks them during selection, and the spot enforces them again before changing its own state. This does not yet make the operation thread-safe.

The method returns `ParkingTicket`, not boolean, because the caller needs the ticket ID, location and other session information.

### Step 8 — Implement hourly pricing before using any pattern

Originally this was a private method inside ParkingLot:

```java
private int calculateParkingFee(ParkingTicket ticket) {
    LocalDateTime entryTime = ticket.getEntryTime();
    LocalDateTime currentTime = LocalDateTime.now();
    Duration duration = Duration.between(entryTime, currentTime);
    long hours = duration.toHours();
    if (duration.compareTo(Duration.ofHours(hours)) > 0) {
        hours++;
    }
    VehicleSize spotSize = ticket.getParkingSpot().getSpotSize();
    int hourlyRate = switch (spotSize) {
        case SMALL -> 20;
        case MEDIUM -> 40;
        case LARGE -> 80;
    };
    return Math.toIntExact(hours * hourlyRate);
}
```

`Duration.toHours()` returns completed hours, so the remainder check rounds a positive partial hour up. For 2h 30m, `toHours()` is 2 and the final billable hours are 3. Exactly 2h stays 2. A duration of exactly zero produces zero charge in this implementation; a minimum one-hour charge was discussed but not finalized. For negative elapsed time, production code should validate the duration before billing. `Math.toIntExact()` detects overflow during conversion to `int`.

The method already receives the ticket object, so it does not perform another map lookup. It reads the allocated spot size through `ticket.getParkingSpot().getSpotSize()`.

### Step 9 — Implement checkout (original workflow)

```java
public Payment checkout(String ticketId) {
    ParkingTicket ticket = activeTickets.get(ticketId);
    if (ticket == null || !ticket.isActive()) {
        throw new IllegalArgumentException("Invalid or inactive ticket");
    }
    int amount = calculateParkingFee(ticket);
    Payment payment = new Payment(UUID.randomUUID().toString(), ticketId, amount);
    payment.markSuccess(); // simulation, not actual payment processing
    if (payment.isSuccessful()) {
        ticket.getParkingSpot().removeVehicle();
        ticket.closeTicket();
        activeTickets.remove(ticketId);
    }
    return payment;
}
```

**Why accept ticket ID?** The customer supplies an identifier. The system resolves the authoritative active ticket from its map rather than trusting an externally supplied object.

**Why payment before releasing the spot?** If the payment fails, the session must remain active and the spot occupied. We create the payment object after calculating the fee, not during entry. The current simulation always marks it successful.

**Why close and remove?** Closing updates the session state and exit time; removing ensures that subsequent checkout with the same ID is rejected. They are separate responsibilities.

### Step 10 — Build a simple `Main.java` and test the core

Before adding any formal pattern, we created two floors with three spot sizes each, parked several vehicles, checked out a car and reused its released spot. This validates object collaboration and exposes design bugs before introducing new abstractions. See [Section 8](#8-testing-and-dry-run).

## 5. Entry and checkout workflows

### 5.1 Entry sequence diagram

```mermaid
sequenceDiagram
    actor User
    participant Lot as ParkingLot
    participant Floor as ParkingFloor
    participant Spot as ParkingSpot
    participant Ticket as ParkingTicket
    participant Map as activeTickets
    User->>Lot: parkVehicle(vehicle)
    loop floors in configured order until a match
        Lot->>Floor: findAvailableSpot(vehicle)
        loop spots until a match
            Floor->>Spot: isAvailable()
            Floor->>Spot: canFitVehicle(vehicle) if available
        end
        Floor-->>Lot: matching spot or null
    end
    alt compatible spot found
        Lot->>Spot: parkVehicle(vehicle)
        Lot->>Ticket: create(UUID, vehicle, spot, floorId)
        Lot->>Map: put(ticketId, ticket)
        Lot-->>User: ParkingTicket (ACTIVE)
    else no compatible spot
        Lot-->>User: IllegalStateException
    end
```

### 5.2 Final checkout sequence diagram (with pricing Strategy)

```mermaid
sequenceDiagram
    actor User
    participant Lot as ParkingLot
    participant Map as activeTickets
    participant Price as PricingStrategy
    participant Payment as Payment
    participant Spot as ParkingSpot
    participant Ticket as ParkingTicket
    User->>Lot: checkout(ticketId)
    Lot->>Map: get(ticketId)
    Map-->>Lot: ticket or null
    alt invalid or inactive ticket
        Lot-->>User: IllegalArgumentException
    else valid active ticket
        Lot->>Price: calculateFee(ticket)
        Price-->>Lot: amount
        Lot->>Payment: create(UUID, ticketId, amount)
        Lot->>Payment: markSuccess() - simulated
        alt payment successful
            Lot->>Spot: removeVehicle()
            Lot->>Ticket: closeTicket()
            Lot->>Map: remove(ticketId)
            Lot-->>User: Payment (SUCCESS)
        else unsuccessful (future processor)
            Note over Lot,Ticket: Keep ticket active and spot occupied
            Lot-->>User: Payment (FAILED)
        end
    end
```

The unsuccessful branch documents the intended business rule. It is not reachable through the current always-successful simulated checkout.

## 6. Refactoring with the Strategy pattern

### 6.1 Why introduce Strategy only now?

After the core system worked conceptually, we introduced a new requirement: different parking lots should support different pricing policies.

A switch on a new `PricingType` inside ParkingLot would work, but each new pricing algorithm would require modifying the orchestration class. Pricing is now an independently varying behaviour, which makes Strategy a useful abstraction.

We did **not** introduce a pattern just because this is a design interview. The new requirement justified it.

### 6.2 Define the contract

`strategy/PricingStrategy.java`:

```java
package strategy;
import model.ParkingTicket;

public interface PricingStrategy {
    int calculateFee(ParkingTicket ticket);
}
```

The method is implicitly public and abstract. We chose an interface because the strategies need a common contract, not common instance state or constructors. Different algorithms can read different portions of the ticket. Strategies should not mutate the ticket.

### 6.3 Extract the hourly algorithm

`strategy/HourlyPricingStrategy.java`:

```java
package strategy;
import enums.VehicleSize;
import model.ParkingTicket;
import java.time.Duration;
import java.time.LocalDateTime;

public class HourlyPricingStrategy implements PricingStrategy {
    @Override
    public int calculateFee(ParkingTicket ticket) {
        Duration duration = Duration.between(ticket.getEntryTime(), LocalDateTime.now());
        long hours = duration.toHours();
        if (duration.compareTo(Duration.ofHours(hours)) > 0) {
            hours++;
        }
        VehicleSize spotSize = ticket.getParkingSpot().getSpotSize();
        int hourlyRate = switch (spotSize) {
            case SMALL -> 20;
            case MEDIUM -> 40;
            case LARGE -> 80;
        };
        return Math.toIntExact(hours * hourlyRate);
    }
}
```

The pricing algorithm remains essentially identical. Only its owner changes.

### 6.4 Introduce a second concrete strategy

`strategy/FlatRatePricingStrategy.java`:

```java
package strategy;
import enums.VehicleSize;
import model.ParkingTicket;

public class FlatRatePricingStrategy implements PricingStrategy {
    @Override
    public int calculateFee(ParkingTicket ticket) {
        VehicleSize spotSize = ticket.getParkingSpot().getSpotSize();
        return switch (spotSize) {
            case SMALL -> 50;
            case MEDIUM -> 100;
            case LARGE -> 200;
        };
    }
}
```

The flat rate ignores time. The two switch expressions look similar but represent independent pricing rules. Extracting a shared abstract superclass just to remove similar-looking code would couple independent tariffs unnecessarily. If rates later come from configuration, a shared rate provider may be appropriate.

### 6.5 Inject the strategy into ParkingLot

Three options we discussed:

| Approach | Trade-off |
|---|---|
| `new HourlyPricingStrategy()` inside ParkingLot | Extracts pricing but still couples the lot to one concrete implementation. |
| Constructor injection | Caller selects the strategy; required dependency is available during construction; supports a final reference. |
| Setter injection | Allows changes after creation, but introduces policy-change questions for already parked vehicles and potential uninitialized state. |

We chose **constructor injection** and a fixed policy per parking lot. The caller (Main) configures the policy. `Objects.requireNonNull` is a recommended fail-fast addition.

### 6.6 Final ParkingLot.java

```java
package model;

import strategy.PricingStrategy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class ParkingLot {
    private final List<ParkingFloor> parkingFloors;
    private final Map<String, ParkingTicket> activeTickets;
    private final PricingStrategy pricingStrategy;

    public ParkingLot(List<ParkingFloor> parkingFloors, PricingStrategy pricingStrategy) {
        this.parkingFloors = new ArrayList<>(parkingFloors);
        this.activeTickets = new HashMap<>();
        this.pricingStrategy = Objects.requireNonNull(pricingStrategy,
                "Pricing strategy cannot be null");
    }

    public ParkingTicket parkVehicle(Vehicle vehicle) {
        for (ParkingFloor floor : parkingFloors) {
            ParkingSpot spot = floor.findAvailableSpot(vehicle);
            if (spot != null) {
                spot.parkVehicle(vehicle);
                String ticketId = UUID.randomUUID().toString();
                ParkingTicket ticket = new ParkingTicket(
                        ticketId, vehicle, spot, floor.getFloorId());
                activeTickets.put(ticketId, ticket);
                return ticket;
            }
        }
        throw new IllegalStateException("No compatible parking spot available");
    }

    public Payment checkout(String ticketId) {
        ParkingTicket ticket = activeTickets.get(ticketId);
        if (ticket == null || !ticket.isActive()) {
            throw new IllegalArgumentException("Invalid or inactive ticket");
        }
        int amount = pricingStrategy.calculateFee(ticket);
        Payment payment = new Payment(UUID.randomUUID().toString(), ticketId, amount);
        payment.markSuccess();
        if (payment.isSuccessful()) {
            ticket.getParkingSpot().removeVehicle();
            ticket.closeTicket();
            activeTickets.remove(ticketId);
        }
        return payment;
    }
}
```

The old `calculateParkingFee()` method and unused time/size imports are removed from ParkingLot. The entry method is unchanged. The checkout method delegates through the interface.

```java
ParkingLot hourlyLot = new ParkingLot(floors, new HourlyPricingStrategy());
// A separate lot must have its own distinct floor and spot objects.
ParkingLot flatLot = new ParkingLot(otherFloors, new FlatRatePricingStrategy());
```

| Pattern role | Class |
|---|---|
| Context | ParkingLot |
| Strategy | PricingStrategy |
| Concrete strategy | HourlyPricingStrategy / FlatRatePricingStrategy |
| Client / composition root | Main |

At runtime, `pricingStrategy.calculateFee(ticket)` invokes the implementation belonging to the injected object. This is polymorphism through composition. To add a festival tariff, implement the interface and configure the new strategy; the existing lot workflow need not change. Configuration/UI may still need to know about the new option.

## 7. Final architecture and project structure

```mermaid
flowchart TD
    User[Console user] --> Main[Main.java: input, menu, output]
    Main --> Lot[ParkingLot: orchestration]
    Lot --> Floor[ParkingFloor: selection]
    Floor --> Spot[ParkingSpot: occupancy and compatibility]
    Spot --> Vehicle[Vehicle: identity and required size]
    Lot --> Ticket[ParkingTicket: session lifecycle]
    Lot --> Payment[Payment: attempt lifecycle]
    Lot --> Pricing[PricingStrategy interface]
    Pricing --> Hourly[HourlyPricingStrategy]
    Pricing --> Flat[FlatRatePricingStrategy]
```

```text
src/
├── Main.java
├── enums/
│   ├── VehicleSize.java
│   ├── TicketStatus.java
│   └── PaymentStatus.java
├── model/
│   ├── Vehicle.java
│   ├── Bike.java
│   ├── Car.java
│   ├── Truck.java
│   ├── ParkingSpot.java
│   ├── ParkingFloor.java
│   ├── ParkingTicket.java
│   ├── Payment.java
│   └── ParkingLot.java
└── strategy/
    ├── PricingStrategy.java
    ├── HourlyPricingStrategy.java
    └── FlatRatePricingStrategy.java
```

`Main.java` is the presentation layer and composition root. Domain classes do not depend on `Scanner` or console output. The same core could be reused behind REST controllers later.

## 8. Testing and dry run

### 8.1 Test data

| Floor | Small | Medium | Large |
|---|---|---|---|
| F1 | S1 | S2 | S3 |
| F2 | S4 | S5 | S6 |

Each spot begins empty. We use first-available allocation in configured list order and strict size compatibility.

| Operation | Expected result | Active sessions |
|---|---|---:|
| Initialize | All six spots available | 0 |
| Park BIKE-101 | F1 / S1 | 1 |
| Park CAR-101 | F1 / S2 | 2 |
| Park TRUCK-101 | F1 / S3 | 3 |
| Park CAR-102 | F2 / S5 | 4 |
| Park CAR-103 | Reject: both medium spots occupied | 4 |
| Checkout CAR-101 using its ticket ID | Payment SUCCESS, ticket CLOSED, S2 released | 3 |
| Park CAR-103 again | F1 / S2 reused | 4 |
| Checkout old CAR-101 ticket again | Reject invalid/inactive ticket | 4 |
| Checkout unknown ticket | Reject invalid/inactive ticket | 4 |

The rejection of CAR-103 does not mean the entire parking lot is full. Small and large spots may still be free; there is no **compatible** spot.

### 8.2 Compact end-to-end test driver

This can be used instead of the interactive `Main.java` for interview demonstrations. It uses explicit checks rather than Java's disabled-by-default `assert` statements.

```java
import enums.VehicleSize;
import enums.TicketStatus;
import model.*;
import strategy.*;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        testParkingLot(new HourlyPricingStrategy());
        testParkingLot(new FlatRatePricingStrategy());
    }

    private static void testParkingLot(PricingStrategy pricingStrategy) {
        ParkingSpot s1 = new ParkingSpot("S1", VehicleSize.SMALL);
        ParkingSpot s2 = new ParkingSpot("S2", VehicleSize.MEDIUM);
        ParkingSpot s3 = new ParkingSpot("S3", VehicleSize.LARGE);
        ParkingSpot s4 = new ParkingSpot("S4", VehicleSize.SMALL);
        ParkingSpot s5 = new ParkingSpot("S5", VehicleSize.MEDIUM);
        ParkingSpot s6 = new ParkingSpot("S6", VehicleSize.LARGE);
        ParkingFloor f1 = new ParkingFloor("F1", List.of(s1, s2, s3));
        ParkingFloor f2 = new ParkingFloor("F2", List.of(s4, s5, s6));
        ParkingLot lot = new ParkingLot(List.of(f1, f2), pricingStrategy);

        ParkingTicket bike = lot.parkVehicle(new Bike("BIKE-101"));
        ParkingTicket car1 = lot.parkVehicle(new Car("CAR-101"));
        ParkingTicket truck = lot.parkVehicle(new Truck("TRUCK-101"));
        ParkingTicket car2 = lot.parkVehicle(new Car("CAR-102"));
        check(bike.getParkingSpot() == s1, "Bike must occupy S1");
        check(car1.getParkingSpot() == s2, "Car 1 must occupy S2");
        check(truck.getParkingSpot() == s3, "Truck must occupy S3");
        check(car2.getParkingSpot() == s5, "Car 2 must occupy S5");
        check(car2.getFloorId().equals("F2"), "Search must reach floor F2");
        check(!s2.isAvailable(), "S2 should be occupied");

        Vehicle car3 = new Car("CAR-103");
        try {
            lot.parkVehicle(car3);
            throw new AssertionError("Third car should be rejected");
        } catch (IllegalStateException expected) {
            System.out.println("PASS: no compatible spot");
        }

        Payment payment = lot.checkout(car1.getTicketId());
        check(payment.isSuccessful(), "Payment must succeed");
        check(car1.getTicketStatus() == TicketStatus.CLOSED, "Ticket must close");
        check(car1.getExitTime() != null, "Exit time must be set");
        check(s2.isAvailable(), "Spot S2 must be released");
        check(lot.parkVehicle(car3).getParkingSpot() == s2, "S2 must be reused");
        expectInvalidTicket(lot, car1.getTicketId());
        check(!s2.isAvailable(), "Duplicate checkout must not release car 3");
        expectInvalidTicket(lot, "INVALID-TICKET");
        System.out.println(pricingStrategy.getClass().getSimpleName()
                + " | Amount: Rs. " + payment.getAmount() + " | PASS");
    }

    private static void expectInvalidTicket(ParkingLot lot, String ticketId) {
        try {
            lot.checkout(ticketId);
            throw new AssertionError("Invalid/closed ticket must be rejected");
        } catch (IllegalArgumentException expected) {
            System.out.println("PASS: invalid or closed ticket rejected");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
```

Each run builds its own floors and spots; otherwise two lots would share the same mutable occupancy objects. The driver checks integration behaviour but does not assert exact time-dependent hourly fees because the current model uses the real clock.

### 8.3 Pricing examples

| Duration (MEDIUM spot) | Billable hours | Hourly | Flat-rate |
|---|---:|---:|---:|
| 30 minutes | 1 | ₹40 | ₹100 |
| 1 hour | 1 | ₹40 | ₹100 |
| 1 hour 20 minutes | 2 | ₹80 | ₹100 |
| 2 hours | 2 | ₹80 | ₹100 |
| 2 hours 30 minutes | 3 | ₹120 | ₹100 |

For an immediate checkout the hourly fee is normally ₹40 if a positive interval has elapsed, but can be ₹0 if both clock readings are identical. The flat fee is always ₹100 for a medium spot with the chosen example rates.

### 8.4 Additional test cases to practice

| Unit | Test cases |
|---|---|
| Vehicle | Bike/Car/Truck have correct fixed sizes; required fields validated if hardening constructors. |
| ParkingSpot | Null/incompatible vehicle rejected; occupied spot cannot be parked in again; empty spot cannot be removed; occupancy derived correctly. |
| ParkingFloor | First compatible available spot; no matching spot returns null; search has no side effects; constructor list copy protects list structure. |
| ParkingTicket | Starts ACTIVE; close sets exit time and CLOSED; repeated close rejected. |
| Payment | Starts PENDING; negative amount rejected; success/failure transitions; second terminal transition rejected. |
| ParkingLot | Multi-floor fallback; full compatible capacity; active ticket lookup; checkout release; duplicate and invalid checkout; no change on rejection. |
| PricingStrategy | Exact hour, partial hour, zero duration, all three sizes, flat price independent of duration. Deterministic time tests require an injectable clock or timestamp. |
| Future payment integration | Failed payment keeps the spot occupied and ticket ACTIVE; retry creates a distinct attempt. Not reachable via the current success-only checkout. |
| CLI | Invalid menu choice, blank vehicle number, invalid ticket, repeated operations, choosing both pricing policies on separate runs. |

## 9. Command-line interface

The CLI is an optional presentation layer built after the domain logic and pricing refactor. It accepts input using `Scanner`, constructs the selected strategy, and calls the same `ParkingLot` methods. It does not duplicate business logic.

### 9.1 Interaction flow

```text
===== SELECT PRICING STRATEGY =====
1. Hourly Pricing
2. Flat Rate Pricing
Enter choice: 1

========== PARKING MENU ==========
1. Park Vehicle
2. Checkout Vehicle
3. Display Parking Availability
4. Exit Application
Enter choice: 1

===== SELECT VEHICLE =====
1. Bike
2. Car
3. Truck
Enter vehicle type: 2
Enter vehicle number: CAR-101

Vehicle parked successfully!
Ticket ID: <generated UUID>
Floor: F1
Parking Spot: S2
Ticket Status: ACTIVE
```

To check out, select `2` and enter the generated ticket ID. To see occupancy, select `3`. The application retains state while running and loses it when the process exits.

### 9.2 CLI implementation (`Main.java`)

This is an alternative to the test driver's `Main.java` above. Use one at a time, or rename the test driver to `ParkingLotDemo` and save it as `ParkingLotDemo.java`.

```java
import enums.VehicleSize;
import model.*;
import strategy.*;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            List<ParkingSpot> f1Spots = List.of(
                    new ParkingSpot("S1", VehicleSize.SMALL),
                    new ParkingSpot("S2", VehicleSize.MEDIUM),
                    new ParkingSpot("S3", VehicleSize.LARGE));
            List<ParkingSpot> f2Spots = List.of(
                    new ParkingSpot("S4", VehicleSize.SMALL),
                    new ParkingSpot("S5", VehicleSize.MEDIUM),
                    new ParkingSpot("S6", VehicleSize.LARGE));
            ParkingFloor f1 = new ParkingFloor("F1", f1Spots);
            ParkingFloor f2 = new ParkingFloor("F2", f2Spots);
            ParkingLot lot = new ParkingLot(List.of(f1, f2), selectPricing(scanner));

            while (true) {
                System.out.println("\n========== PARKING MENU ==========");
                System.out.println("1. Park Vehicle\n2. Checkout Vehicle\n"
                        + "3. Display Parking Availability\n4. Exit Application");
                System.out.print("Enter choice: ");
                if (!scanner.hasNextLine()) return;
                String choice = scanner.nextLine().trim();
                try {
                    switch (choice) {
                        case "1" -> park(scanner, lot);
                        case "2" -> checkout(scanner, lot);
                        case "3" -> {
                            displayAvailability("F1", f1Spots);
                            displayAvailability("F2", f2Spots);
                        }
                        case "4" -> { return; }
                        default -> System.out.println("Invalid choice");
                    }
                } catch (IllegalArgumentException | IllegalStateException e) {
                    System.out.println("Error: " + e.getMessage());
                }
            }
        } catch (java.util.NoSuchElementException e) {
            // End of input, including while reading a submenu.
            System.out.println("Input closed. Exiting.");
        }
    }

    private static PricingStrategy selectPricing(Scanner scanner) {
        while (true) {
            System.out.println("1. Hourly Pricing\n2. Flat Rate Pricing");
            System.out.print("Select pricing strategy: ");
            switch (scanner.nextLine().trim()) {
                case "1": return new HourlyPricingStrategy();
                case "2": return new FlatRatePricingStrategy();
                default: System.out.println("Invalid pricing strategy");
            }
        }
    }

    private static void park(Scanner scanner, ParkingLot lot) {
        System.out.println("1. Bike\n2. Car\n3. Truck");
        System.out.print("Select vehicle: ");
        String type = scanner.nextLine().trim();
        System.out.print("Enter vehicle number: ");
        String number = scanner.nextLine().trim();
        if (number.isBlank()) {
            throw new IllegalArgumentException("Vehicle number cannot be empty");
        }
        Vehicle vehicle = switch (type) {
            case "1" -> new Bike(number);
            case "2" -> new Car(number);
            case "3" -> new Truck(number);
            default -> throw new IllegalArgumentException("Invalid vehicle type");
        };
        ParkingTicket ticket = lot.parkVehicle(vehicle);
        System.out.println("Vehicle parked successfully!");
        System.out.println("Ticket ID: " + ticket.getTicketId());
        System.out.println("Vehicle: " + ticket.getVehicle().getVehicleNumber());
        System.out.println("Floor: " + ticket.getFloorId());
        System.out.println("Parking Spot: " + ticket.getParkingSpot().getSpotId());
        System.out.println("Spot Size: " + ticket.getParkingSpot().getSpotSize());
        System.out.println("Entry Time: " + ticket.getEntryTime());
        System.out.println("Ticket Status: " + ticket.getTicketStatus());
    }

    private static void checkout(Scanner scanner, ParkingLot lot) {
        System.out.print("Enter ticket ID: ");
        Payment payment = lot.checkout(scanner.nextLine().trim());
        System.out.println("Payment ID: " + payment.getPaymentId());
        System.out.println("Ticket ID: " + payment.getTicketId());
        System.out.println("Amount: Rs. " + payment.getAmount());
        System.out.println("Payment Status: " + payment.getPaymentStatus());
        System.out.println(payment.isSuccessful()
                ? "Checkout successful" : "Payment failed. Please try again.");
    }

    private static void displayAvailability(String floorId, List<ParkingSpot> spots) {
        System.out.println("===== FLOOR " + floorId + " =====");
        for (ParkingSpot spot : spots) {
            System.out.println(spot.getSpotId() + " | " + spot.getSpotSize()
                    + " | " + (spot.isAvailable() ? "AVAILABLE" : "OCCUPIED"));
        }
    }
}
```

We use `nextLine()` consistently to avoid the common leftover newline issue with `nextInt()`. The CLI retains references to the same spot objects that the floors contain, so availability reflects updates even though the lists were defensively copied. This display approach is convenient for the exercise; a production-style API could expose an availability snapshot rather than raw mutable domain objects.

### 9.3 Running the application

**IntelliJ:** use Java 21 as the project SDK, mark `src` as a Sources Root if needed, then run `Main.main()`. Enter input in the Run console.

**Terminal (from the project root, with the structure in Section 7):**

```bash
javac -d out -sourcepath src src/Main.java
java -cp out Main
```

The commands work with the shown package layout and assume `Main` is in the default package. If your project uses a different root or fully qualified package name, update the source path and main class accordingly. No external dependencies are needed.

## 10. OOD, SOLID and design decisions

### 10.1 OOP / OOD principles

| Concept | Example from this project |
|---|---|
| Encapsulation | Private state, public business operations and validation in Spot, Ticket and Payment. |
| Abstraction | Vehicle's common contract; PricingStrategy's fee calculation contract. |
| Inheritance | Bike, Car and Truck extend Vehicle. |
| Polymorphism | Any Vehicle subtype accepted by ParkingLot; runtime dispatch between pricing strategies. |
| Association | Spot holds an occupant; Ticket references Spot and Vehicle. |
| Composition | Conceptual ownership of floors and spots; object composition for injecting pricing behaviour. |
| Delegation | Lot delegates searching, occupancy, ticket transitions and fee calculation. |
| Immutability | Stable IDs, size, entry time and payment amount; final references do not imply deep immutability. |
| Single source of truth | Spot availability derived from occupant rather than a separate boolean. |

### 10.2 SOLID in the final milestone

| Principle | Application and qualification |
|---|---|
| S — Single Responsibility | Spot handles occupancy, Ticket session state, Payment attempt state, Strategy pricing, Lot workflow. |
| O — Open/Closed | New pricing algorithms can be introduced without editing the checkout workflow. Not a promise that every future requirement can be handled without changes. |
| L — Liskov Substitution | Any Vehicle subtype and any valid PricingStrategy implementation can substitute for the corresponding base type, provided the contract and invariants are honoured. |
| I — Interface Segregation | PricingStrategy exposes only fee calculation; callers are not forced to implement unrelated entry or payment methods. |
| D — Dependency Inversion | High-level checkout depends on PricingStrategy abstraction, not HourlyPricingStrategy directly. Main wires the concrete implementation. |

Constructor dependency injection is the mechanism for supplying dependencies. Dependency Inversion is the design principle of relying on abstractions. They are related, not synonyms.

### 10.3 Design decision log for interview revision

| Decision | Alternative considered | Why we chose it |
|---|---|---|
| Size-based tariff | Vehicle-type tariff | Simplifies business rules and supports same-size vehicles consistently. |
| One shared VehicleSize enum | Separate vehicle/spot enums | Both currently use the same capacity categories. |
| Abstract Vehicle | One concrete Vehicle | Explicit types fix size and share fields; concrete alternative remains reasonable. |
| Concrete ParkingSpot | Abstract spot hierarchy | Same behaviour, different data; avoid unnecessary subclasses. |
| Occupant reference only | `isFree` plus occupant | Avoid duplicate occupancy state. |
| Direct access to own private fields | Calling own getters | Simple and equivalent in current design. |
| Public concrete constructors | Package-private / protected | Allow assembly from Main in a different package. |
| List with defensive copy | Store caller list directly | Protect collection structure and maintain stable traversal order. |
| Floor searches only | Floor searches and parks | Keep selection independently reusable. |
| Return spot reference | Return boolean | Preserve allocated spot identity for ticket creation. |
| Return null for no floor match | Throw immediately | Allow search to proceed to other floors. |
| Throw after full lot search | Throw inside loop | Correct multi-floor semantics. |
| Ticket keeps spot object and floor ID | Store all objects / all IDs | Keep references only where useful to in-memory checkout. |
| Payment keeps ticket ID | Payment holds ticket and releases spot | Keep payment separate from checkout orchestration. |
| Status enums + business methods | Unrestricted setters / State pattern | Simple guarded lifecycle transitions. |
| Map of active tickets | List of tickets | Expected O(1) lookup and removal by ID. |
| UUID IDs | Shared sequential counter | Simple generation, very low collision risk. |
| LocalDateTime + Duration | Epoch math / Instant | Easy first implementation; Instant/Clock better for robust time handling. |
| Strategy interface for pricing | Switch on pricing policy in Lot | Isolate interchangeable algorithms. |
| Constructor injection | Direct construction / setter | Explicit required dependency; stable policy per lot. |
| No shared pricing superclass | Extract similar-looking switches | Rates are independent business rules. |
| CLI at the boundary | Scanner inside model | Keep presentation separate from domain logic. |

**Rule of thumb:** different data → consider an enum or configuration; different behaviour → consider polymorphism; independently varying algorithms → consider composition with Strategy. Always verify which distinction matters to the requirements.

## 11. Complexity

Let F = number of floors, N = total number of parking spots, S = maximum spots per floor, and T = number of active tickets.

| Operation | Time | Extra space |
|---|---|---|
| Spot availability / compatibility / occupy / remove | O(1) | O(1) |
| Floor search | O(S) worst case | O(1) |
| Lot entry | O(F + N) worst case; O(1) best case | O(1) per request, plus stored ticket |
| Active ticket lookup/removal | Expected O(1) | O(1) per operation |
| Hourly or flat fee calculation | O(1) | O(1) |
| Checkout | Expected O(1), with current in-memory strategy/payment | O(1) per request |
| Display all availability | O(F + N) | O(1) traversal space |
| Core stored objects and collections | — | O(F + N + T) |

The common shorthand for entry is O(F × S) when each floor contains at most S spots (and S >= 1). The more precise expression O(F + N) includes empty floors. Hash map operations are expected constant time, not an unconditional worst-case guarantee.

## 12. Limitations and future extensions

The following are deliberately not implemented in this milestone. A good LLD interview ends with a clear explanation of the trade-offs rather than pretending the prototype is production-ready.

| Limitation | Next step |
|---|---|
| First-available allocation only | Extract ParkingAllocationStrategy with a result containing spot and floor ID. |
| Linear spot search | Index available spots by size; use ordered structures if nearest/preferred allocation is required. |
| Multiple gates / races | Atomic check-and-reserve operations; protect occupancy, tickets and duplicate-vehicle checks together. ConcurrentHashMap alone is insufficient. |
| Duplicate vehicle entries | Maintain an active vehicle-number index and update it with ticket creation and checkout. |
| Always-successful payment | Introduce a payment processor interface and distinct attempt outcomes; preserve active state on failure. |
| No payment history | Store attempts and closed tickets; use persistence and reconciliation for real payments. |
| Partial checkout failure | Define transaction boundaries, idempotency and recovery; do not double-charge or release a spot owned by a different session. |
| Public mutable domain references | Restrict mutation to appropriate service boundaries or return read-only DTOs/snapshots. |
| Real local clock / time ambiguity | Use Instant, Clock, a consistent billing timestamp and explicit time-zone rules for calendar tariffs. |
| Fee overflow / invalid time | Validate duration and money ranges; define minimum charge and rounding policies. |
| Limited constructor validation | Validate null IDs, null sizes, duplicated spot IDs, shared ownership and initial empty state. |
| No persistence | Add repositories/database with unique and transactional constraints. |
| Fixed pricing per lot | If policies can change, clarify tariff effective dates and how existing tickets are charged. |

### 12.1 Next planned extension — Parking Allocation Strategy

This is the next learning step, not part of the final implemented code above.

We want `ParkingLot` to support first available, nearest to entry gate, and floor preference without embedding all selection algorithms in its entry method.

A key issue: if the strategy returns only a `ParkingSpot`, the lot loses the `floor` variable used during ticket creation. Return a small selection result containing both values.

Possible contract (Java record):

```java
// Proposed only; not part of the implemented milestone.
public record ParkingAllocation(String floorId, ParkingSpot spot) {}

public interface ParkingAllocationStrategy {
    ParkingAllocation findSpot(List<ParkingFloor> floors, Vehicle vehicle);
}
```

Contract: return null when no compatible spot is found (or use Optional consistently); do not modify occupancy. The lot still parks the selected vehicle and creates the ticket. First-available can reuse `floor.findAvailableSpot()`. A truly nearest strategy will need access to all eligible candidate spots and distance metadata; the current floor method only returns its first match. That is a future model/API change, not something we can implement correctly using the current information alone.

### 12.2 Other pattern candidates

| Pattern | Appropriate trigger |
|---|---|
| Strategy | Different allocation algorithms, payment methods or tariffs. |
| Factory | Vehicle construction becomes complex or clients should not know concrete construction rules. The simple CLI switch is sufficient now. |
| Observer | Availability displays need notifications when occupancy changes. |
| State | Ticket/payment lifecycle grows substantially in behaviour and transitions. Simple enums are enough now. |
| Singleton | No current need. A single configured parking lot is not a justification for global mutable state. |

## 13. 45–60 minute interview playbook

These are suggested time budgets, not rigid rules; follow the interviewer and prioritize a working core.

| Phase | 45 min | 60 min | What to demonstrate |
|---|---:|---:|---|
| Requirements and scope | 5 min | 5 min | Clarifying questions, functional scope and assumptions. |
| Entities, relationships and key methods | 7 min | 10 min | Small class diagram; responsibility boundaries and enums. |
| Core domain classes | 12 min | 15 min | Vehicle, Spot, Floor, Ticket, Payment; protect invariants. |
| Entry, pricing and checkout | 12 min | 15 min | Complete the two main workflows. |
| Test driver / edge cases | 4 min | 5 min | Show successful entry and exit, full spot and invalid ticket. |
| Extension / trade-offs | 5 min | 10 min | Strategy, concurrency, optimization and production concerns. |

If the interviewer requires multiple pricing policies from the beginning, introduce PricingStrategy earlier rather than first writing a hardcoded algorithm. If they only require the original scope, the concrete hourly implementation is sufficient; explain the extension verbally if time is limited.

### 13.1 Interview-ready opening

> I would first clarify supported vehicles, floor layout, gate count, spot compatibility, ticket lifecycle and pricing. I will initially assume a multi-floor lot, strict size compatibility, one entry and exit workflow, sequential operations and in-memory state. I will then identify domain responsibilities and implement the entry and checkout workflows before introducing optional extensions.

### 13.2 Interview-ready design explanation

> I am using VehicleSize as the common size classification for vehicles and spots because both allocation and pricing depend on space, not vehicle type. ParkingSpot encapsulates occupancy and compatibility; ParkingFloor searches for a compatible available spot; ParkingLot coordinates the transaction-like workflow. Tickets retain the allocated spot reference, while payments only need the ticket ID. I use business methods rather than unrestricted setters to guard lifecycle transitions.

### 13.3 Interview-ready Strategy explanation

> Multiple pricing algorithms can vary independently of parking and checkout. I extract a PricingStrategy interface, implement hourly and flat-rate policies and inject the selected implementation through the ParkingLot constructor. The checkout flow calls the abstraction without knowing the actual pricing algorithm. New strategies can be added without changing that workflow.

### 13.4 Common follow-up questions

| Question | Short answer |
|---|---|
| Why not VehicleType? | No vehicle-specific business rule remains; size determines allocation and price. |
| Why abstract Vehicle but concrete ParkingSpot? | Vehicle subclasses fix domain size and share state; ordinary spots differ only by capacity. A concrete Vehicle is also a valid simpler option. |
| Why not a separate isFree? | Occupant is the single source of truth. |
| Why `!= PENDING` in Payment? | PENDING is the only valid source state for terminal transitions. |
| Why is the exception outside the floor loop? | A full floor does not imply the whole lot has no compatible spot. |
| Why HashMap for tickets? | Efficient lookup by customer-provided ticket ID. |
| Why does Payment not unpark? | Payment records outcome; the lot orchestrates checkout after success. |
| Why interface for Strategy? | A shared contract is sufficient; no common instance state is needed. |
| Why no Singleton or State pattern? | No actual requirement justifies the additional complexity. |
| Can two gates select the same spot? | Yes in current code; selection and reservation must be atomic in a concurrent extension. |
| Can the CLI become a REST API? | Yes; replace the presentation adapter while reusing the domain workflow, with concurrency/persistence changes as needed. |

## 14. Revision checklist

- [x] Clarify functional requirements and explicitly state scope.
- [x] Reconsider vehicle-type pricing and choose size-based pricing.
- [x] Identify core entities, enums, class responsibilities and relationships.
- [x] Implement VehicleSize and the Vehicle hierarchy.
- [x] Implement concrete ParkingSpot with guarded occupancy.
- [x] Implement ParkingFloor with read-only spot selection.
- [x] Implement ParkingTicket and its lifecycle.
- [x] Implement Payment and its lifecycle.
- [x] Design ParkingLot with active ticket index and UUIDs.
- [x] Implement entry, hourly fee and checkout.
- [x] Prepare end-to-end test driver.
- [x] Extract PricingStrategy and implement hourly / flat-rate policies.
- [x] Inject PricingStrategy and delegate pricing from checkout.
- [x] Prepare interactive CLI.
- [ ] Introduce allocation Strategy and result object.
- [ ] Introduce real/simulated-failure payment processor abstraction.
- [ ] Handle duplicate vehicles, concurrent entries and exits.
- [ ] Optimize allocation and add deterministic unit tests.
- [ ] Add persistence, transactional recovery and production validation.

**Final takeaway:** Start with the smallest correct design that satisfies the agreed requirements. Establish class responsibilities and invariants, complete the end-to-end workflow, and introduce abstractions when actual variation appears. Knowing why a pattern is unnecessary is as valuable as knowing how to implement it.

---

### Reference scope and verification note

This README reconstructs the implementation from our discussion. It is not a snapshot of the local IntelliJ repository. The reference code incorporates the recommended null-strategy and active-ticket checks, uses the suggested ₹50/₹100/₹200 flat rates, and keeps LocalDateTime, strict size equality and simulated successful payment. The CLI and test-driver variants are separate entry points. Future allocation/payment strategies are proposals only. Verification: the reconstructed Java classes and both Main variants were compiled using javac 21.0.12.1; the end-to-end test driver passed for both pricing strategies. A scripted CLI smoke test passed for policy selection, car entry, occupancy display, invalid ticket rejection and exit. This verifies the reconstructed code, not the user’s local repository. Exact clock-dependent fees, real payments and concurrent requests were not tested.
