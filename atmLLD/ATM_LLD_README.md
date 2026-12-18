# ATM Low-Level Design (Java)

An interview-oriented, step-by-step design of an ATM. We begin with a minimal object-oriented solution, identify its limitations, and refactor it only when the requirements justify the change.

**Final design:** State Pattern for session behaviour, dependency injection for banking and dispensing, and a denomination-based Chain of Responsibility with backtracking for exact cash withdrawal.

## 1. Requirements and scope

### Functional requirements

- Insert a debit card and authenticate with a four-digit PIN.
- Check the authenticated account balance.
- Withdraw a positive amount, subject to sufficient account funds and ATM cash.
- Change the PIN after verifying the existing PIN.
- Eject the card and clear the active session.
- Support limited inventory of ₹500, ₹200 and ₹100 notes, prefer larger denominations, and dispense exactly the requested amount.
- Reject invalid operations and unsuccessful cash plans without modifying the account or cash inventory in the normal in-memory validation path.

### Assumptions

- One ATM, one active session, one account per card.
- Single-threaded Java implementation; all data in memory.
- Amounts are whole rupees represented by `long`, not floating-point values.
- Bank integration and physical hardware are simulated.
- Card credentials are simplified for the interview: real PIN verification belongs in secure banking infrastructure.

Out of scope: cash deposits, transfer, network failures, concurrent sessions/ATMs, persistent transaction history, PIN retry limits, and hardware failure recovery.

## 2. Where we started: the basic OOP model

We extracted important nouns from the requirements and assigned each entity a responsibility.

| Entity | Responsibility |
|---|---|
| User | Represents a bank customer |
| Card | Stores card identity, associated account and simulated PIN behaviour |
| BankAccount | Owns the balance and validates debit operations |
| ATM | Holds current card, session state and initially total cash |
| ATMService | Orchestrates authentication, balance inquiry, withdrawal, PIN change and ejection |
| ATMState (enum) | IDLE, CARD_INSERTED, AUTHENTICATED |

### Initial class diagram

```mermaid
classDiagram
    class User {
        -String userId
        -String name
    }
    class Card {
        -String cardNumber
        -String pin
        +validatePin(pin) boolean
        +changePin(oldPin, newPin)
    }
    class BankAccount {
        -String accountNumber
        -long balance
        +getBalance() long
        +debit(amount)
    }
    class ATM {
        -String atmId
        -long availableCash
        -ATMState state
        +insertCard(card)
        +authenticate(pin) boolean
        +dispenseCash(amount)
        +ejectCard()
    }
    class ATMService {
        +withdraw(amount)
        +checkBalance() long
        +changePin(oldPin, newPin)
    }
    class ATMState {
        <<enumeration>>
        IDLE
        CARD_INSERTED
        AUTHENTICATED
    }
    User --> BankAccount : associated account
    Card --> BankAccount : linked account
    ATM --> Card : active card
    ATM --> ATMState : current state
    ATMService --> ATM : orchestrates
```

### Why start like this?

- Start with domain concepts and responsibilities, not patterns.
- Use private fields and domain methods instead of unrestricted setters.
- `BankAccount.debit(amount)` protects its own balance. `Card.changePin()` protects its own credentials.
- An enum adequately describes a small finite set of states.
- We do not need inheritance between User, Card, Account and ATM: none has an IS-A relationship with another.
- User is useful for modelling ownership but optional in the ATM transaction flow because the Card already identifies the account.

Initial flow: insert card → validate PIN → check funds and ATM cash → debit → dispense → eject.

## 3. Identify SOLID and extensibility concerns

| Principle | Initial assessment | Reason to change |
|---|---|---|
| SRP | Mixed responsibilities in ATM | Cash inventory, authentication and session behaviour can evolve independently. |
| SRP | Presentation mixed with orchestration | Console messages should be emitted by Main/UI, not the banking logic. |
| OCP | Extensibility concern | More states and dispensing implementations lead to more conditionals or changes in existing classes. Merely adding a new service method is not automatically an OCP violation. |
| LSP | No demonstrated violation | Initially there are no relevant subtype contracts. |
| ISP | No demonstrated violation | No large interface forces clients to depend on irrelevant functionality. |
| DIP | Potential issue at replaceable boundaries | Direct coupling to concrete cash/banking implementations makes testing and replacement harder. |

The goal is not to create an interface for every entity. Interfaces are useful where an independent implementation or policy can change.

## 4. Refactoring stage 1: extract banking and cash management

### Separate the responsibilities

| Responsibility | Before | After |
|---|---|---|
| Session and state | ATM | ATM |
| PIN verification / account operations | ATM and ATMService | BankService |
| Cash inventory and dispensing | ATM | CashDispenser |
| Coordinating withdrawal | ATMService | ATMService |
| UI and printing | ATMService | Main/UI |

Introduce these contracts:

```java
public interface BankService {
    boolean authenticate(Card card, String pin);
    long getBalance(Card card);
    void debit(Card card, long amount);
    void changePin(Card card, String oldPin, String newPin);
}

public interface CashDispenser {
    boolean canDispense(long amount);
    void dispense(long amount);
    long getAvailableCash();
}
```

`InMemoryBankService` delegates to Card and BankAccount. `SimpleCashDispenser` manages only total cash.

Inject these dependencies through the constructor:

```java
ATMService service = new ATMService(bankService, cashDispenser);
```

**Why:** A hardware dispenser, denomination-aware dispenser, mock bank or remote bank implementation can be substituted behind the same interface. High-level policy no longer depends on concrete integration details. This is dependency inversion, enabled by constructor dependency injection.

The domain entities remain concrete: there is no immediate reason to turn BankAccount or Card into an interface.

## 5. Refactoring stage 2: State Design Pattern

### Problem with enum-based management

The original ATM/ATMService checked the enum in operations such as withdraw and authenticate. This was appropriate for three states. But adding blocked, out-of-service or processing states may scatter more conditionals throughout the code.

**Insight:** The same operation has different behaviour depending on the current state; encapsulate that behaviour in state objects.

### Behavioural contract

| Operation | IdleState | CardInsertedState | AuthenticatedState |
|---|---|---|---|
| insertCard | Allowed | Rejected | Rejected |
| authenticate | Rejected | Allowed | Rejected |
| checkBalance | Rejected | Rejected | Allowed |
| withdraw | Rejected | Rejected | Allowed |
| changePin | Rejected | Rejected | Allowed |
| ejectCard | Rejected | Allowed | Allowed |

Invalid PIN returns false and keeps the card-inserted state. Other unsupported operations throw IllegalStateException.

```mermaid
stateDiagram-v2
    [*] --> IdleState
    IdleState --> CardInsertedState : insertCard
    CardInsertedState --> AuthenticatedState : valid PIN
    CardInsertedState --> CardInsertedState : incorrect PIN
    CardInsertedState --> IdleState : ejectCard
    AuthenticatedState --> AuthenticatedState : balance / withdraw / change PIN
    AuthenticatedState --> IdleState : ejectCard
```

### State participants

| Pattern role | Class |
|---|---|
| Context | ATM |
| State abstraction | ATMState (interface; replaces the enum) |
| Concrete states | IdleState, CardInsertedState, AuthenticatedState |

The interface provides default rejection of every operation. Concrete states override only allowed operations.

```java
interface ATMState {
    default void withdraw(ATM atm, long amount) {
        throw new IllegalStateException("Operation not allowed");
    }
    // The other five operations have the same default-rejection contract.
}

// One example of a permitted operation:
final class AuthenticatedState implements ATMState {
    @Override
    public void withdraw(ATM atm, long amount) {
        atm.getService().withdraw(atm.getCurrentCard(), amount);
    }
}
```

The Context delegates instead of inspecting the state:

```java
public void withdraw(long amount) {
    state.withdraw(this, amount);
}
```

The JVM selects the correct implementation at runtime (polymorphism). The `this` reference allows the state to access the active session, service and transition operations.

### Design choice: ATM is now the public entry point

Earlier, callers interacted with ATMService. In the final design, callers interact with ATM. ATMService is an internal transaction coordinator, and does not repeat state validation.

Internal methods such as `beginSession(card)`, `markAuthenticated()`, `endSession()`, `getCurrentCard()` and `getService()` are package-private; state implementations and the service live in the same package. There is no public setState method. The package is trusted internal code, not a security boundary against untrusted callers.

**Why:** The context and states enforce operation permissions; the banking service enforces financial rules. This reduces duplicated checks. New states can be added without rewriting the ATM's delegation methods, although new transitions can require edits to existing states.

## 6. Refactoring stage 3: Chain of Responsibility for denominations

### Why the original total-cash check is insufficient

An ATM containing ten ₹500 notes has ₹5,000 but cannot dispense ₹600. A denomination-aware implementation must validate both total amount and exact change.

The chain processes notes in descending order:

```mermaid
flowchart LR
    A[Withdrawal request] --> B[500 handler]
    B -->|remaining| C[200 handler]
    C -->|remaining| D[100 handler]
    D --> E{Exact amount possible?}
    E -->|Yes| F[Complete plan]
    E -->|No| G[Backtrack or reject]
```

### Why a generic DenominationHandler?

Every denomination has the same algorithm; only note value and inventory differ. Rather than create three nearly identical subclasses, instantiate the same class with different data.

Each handler owns:

- `denomination: int`
- `availableNotes: int`
- `next: DenominationHandler`

This is a recursive HAS-A relationship. DenominationCashDispenser constructs the chain from a map, sorting ascending and prepending each node so the final chain is descending.

```java
TreeMap<Integer, Integer> sortedInventory = new TreeMap<>(inventory);
DenominationHandler current = null;
for (var entry : sortedInventory.entrySet()) {
    current = new DenominationHandler(
            entry.getKey(), entry.getValue(), current);
}
this.head = current;
```

### Why not use purely greedy selection?

Limited inventory can invalidate a greedy choice.

| Note | Available count |
|---|---:|
| ₹500 | 1 |
| ₹200 | 3 |
| ₹100 | 0 |

For a withdrawal of ₹600:

1. Try one ₹500 note. Remaining ₹100 cannot be completed.
2. Backtrack and try zero ₹500 notes.
3. Three ₹200 notes complete the request.
4. Return plan `{200=3}` without touching inventory during the search.

The algorithm tries counts from `min(amount / denomination, availableNotes)` down to zero and recursively asks the next handler to complete the remainder. Only successful choices are recorded while recursion unwinds.

This is a Chain of Responsibility variation: multiple handlers contribute to the same request, and backtracking can revisit earlier choices. It prioritizes larger denominations lexicographically, rather than claiming to globally minimize the number of notes.

### Why split planning and applying?

| Phase | Operation | Changes inventory? |
|---|---|---|
| Planning | findDispensePlan(amount, plan) | No |
| Applying | applyPlan(plan) | Yes, after a full exact plan exists |

If a handler deducts notes and then a later handler fails, inventory is partially modified. Planning first avoids that issue.

`canDispense(amount)` computes feasibility; `dispense(amount)` computes a plan and applies it only on success. `getInventory()` returns an unmodifiable snapshot.

This recomputes the plan twice for a successful withdrawal. Acceptable for a small single-threaded model; a future implementation could use a once-created reservation/plan.

### Complexity

For D denominations and amount A, let C_i = min(available notes of denomination i, floor(A / denomination_i)). Worst-case planning explores a bounded combinational search, with O(D × product(C_i + 1)) as a conservative upper bound and O(D) auxiliary stack/plan space. Inventory traversal and applying a successful plan take O(D). Building the chain takes O(D log D) for sorting.

For arbitrary or numerous denominations, a bounded-knapsack approach or memoized search may be more appropriate.

## 7. Final class design (current completed scope)

```mermaid
classDiagram
    direction TB
    class User {
        -String userId
        -String name
        +getAccount() BankAccount
    }
    class BankAccount {
        -String accountNumber
        -long balance
        +getBalance() long
        +debit(amount)
    }
    class Card {
        -String cardNumber
        -String pin
        +getAccount() BankAccount
        +validatePin(pin) boolean
        +changePin(oldPin, newPin)
    }
    class ATM {
        -String atmId
        -Card currentCard
        -ATMState state
        -ATMService service
        +insertCard(card)
        +authenticate(pin) boolean
        +withdraw(amount)
        +checkBalance() long
        +changePin(oldPin, newPin)
        +ejectCard()
        +getStateName() String
        ~beginSession(card)
        ~markAuthenticated()
        ~endSession()
    }
    class ATMState {
        <<interface>>
        +insertCard(atm, card)
        +authenticate(atm, pin) boolean
        +withdraw(atm, amount)
        +checkBalance(atm) long
        +changePin(atm, oldPin, newPin)
        +ejectCard(atm)
    }
    class IdleState {
        +insertCard(atm, card)
    }
    class CardInsertedState {
        +authenticate(atm, pin) boolean
        +ejectCard(atm)
    }
    class AuthenticatedState {
        +withdraw(atm, amount)
        +checkBalance(atm) long
        +changePin(atm, oldPin, newPin)
        +ejectCard(atm)
    }
    class ATMService {
        -BankService bankService
        -CashDispenser cashDispenser
        ~authenticate(card, pin) boolean
        ~checkBalance(card) long
        ~withdraw(card, amount)
        ~changePin(card, oldPin, newPin)
    }
    class BankService {
        <<interface>>
        +authenticate(card, pin) boolean
        +getBalance(card) long
        +debit(card, amount)
        +changePin(card, oldPin, newPin)
    }
    class InMemoryBankService
    class CashDispenser {
        <<interface>>
        +canDispense(amount) boolean
        +dispense(amount)
        +getAvailableCash() long
    }
    class SimpleCashDispenser {
        -long availableCash
    }
    class DenominationCashDispenser {
        -DenominationHandler head
        +canDispense(amount) boolean
        +dispense(amount)
        +getAvailableCash() long
        +getInventory() Map
    }
    class DenominationHandler {
        -int denomination
        -int availableNotes
        -DenominationHandler next
        ~findDispensePlan(amount, plan) boolean
        ~applyPlan(plan)
        ~getAvailableCash() long
        ~collectInventory(inventory)
    }
    User --> BankAccount : associated account
    Card --> BankAccount : linked account
    ATM --> "0..1" Card : active card
    ATM --> ATMState : current state
    ATM --> ATMService : uses
    IdleState ..|> ATMState
    CardInsertedState ..|> ATMState
    AuthenticatedState ..|> ATMState
    ATMState ..> ATM : context argument
    ATMService --> BankService
    ATMService --> CashDispenser
    InMemoryBankService ..|> BankService
    InMemoryBankService ..> Card
    InMemoryBankService ..> BankAccount
    SimpleCashDispenser ..|> CashDispenser
    DenominationCashDispenser ..|> CashDispenser
    DenominationCashDispenser *-- DenominationHandler : owns chain
    DenominationHandler --> "0..1" DenominationHandler : next
```

Legend: `+` public, `-` private, `~` package-private. The diagram displays the key fields and operations, not every constructor/getter.

### Final class responsibility checklist

| Class | Responsibility | Key invariant / rule |
|---|---|---|
| User | Customer domain model | Associated with account; optional in transaction execution |
| Card | Card identity and simulated credentials | PIN is four digits; PIN change validates old PIN |
| BankAccount | Account balance | Balance never negative |
| ATM | Session context and operation delegation | One active card; idle means no card |
| ATMState | Shared state contract | Unsupported operations are rejected |
| IdleState | Start session | Only card insertion is allowed |
| CardInsertedState | Verify PIN / eject | Failed PIN does not authenticate |
| AuthenticatedState | Permit banking operations / eject | Transactions only through authenticated state |
| ATMService | Banking and dispensing orchestration | Validate amount, funds and exact cash before debit |
| BankService | Bank operation abstraction | Implementations preserve operation semantics |
| InMemoryBankService | Simulated bank adapter | Delegate to card/account domain rules |
| CashDispenser | Cash operation abstraction | Dispense only valid, feasible amounts |
| SimpleCashDispenser | Total-cash implementation | Total cash never negative |
| DenominationCashDispenser | Build chain and coordinate exact-note plans | Failed plan does not mutate inventory |
| DenominationHandler | Manage one note value and delegate remainder | Never plan more notes than available |

### Relationships and why

| Relationship | Type | Explanation |
|---|---|---|
| User → BankAccount | Association | Account is linked to customer; not necessarily destroyed with a User object. |
| Card → BankAccount | Association | Account can exist independently of card. |
| ATM → Card | Temporary association | Card exists before and after session. |
| ATM → ATMState | HAS-A association | Context holds one current state object; runtime behaviour is delegated to it. |
| Concrete states → ATMState | Realization | Concrete implementations share a common interface. |
| ATM → ATMService | Association / dependency | ATM uses an injected coordinator. |
| ATMService → BankService / CashDispenser | Association via abstractions | Injected objects can be replaced. |
| Dispenser → DenominationHandler | Composition | Dispenser constructs and owns its handler chain and inventory. |
| DenominationHandler → next | Recursive association | Forms the ordered chain. |

## 8. Suggested Java project structure

Use one package for this interview version to preserve the package-private collaboration methods from our implementation. Split packages later with deliberate visibility contracts.

```text
ATM-LLD/
├── README.md
└── src/
    └── atm/
        ├── Main.java
        ├── User.java
        ├── Card.java
        ├── BankAccount.java
        ├── ATM.java
        ├── ATMState.java
        ├── IdleState.java
        ├── CardInsertedState.java
        ├── AuthenticatedState.java
        ├── ATMService.java
        ├── BankService.java
        ├── InMemoryBankService.java
        ├── CashDispenser.java
        ├── SimpleCashDispenser.java
        ├── DenominationCashDispenser.java
        └── DenominationHandler.java
```

All Java files use package atm; or omit all package declarations if keeping them in a single default package.

## 9. Withdrawal sequence and example

```mermaid
sequenceDiagram
    actor Customer
    participant ATM
    participant AuthenticatedState
    participant ATMService
    participant BankService
    participant CashDispenser
    Customer->>ATM: withdraw(1800)
    ATM->>AuthenticatedState: withdraw(this, 1800)
    AuthenticatedState->>ATMService: withdraw(card, 1800)
    ATMService->>ATMService: validate positive amount
    ATMService->>BankService: getBalance(card)
    BankService-->>ATMService: 50000
    ATMService->>CashDispenser: canDispense(1800)
    CashDispenser-->>ATMService: true
    ATMService->>BankService: debit(card, 1800)
    ATMService->>CashDispenser: dispense(1800)
    CashDispenser->>CashDispenser: find plan then apply
    ATMService-->>Customer: operation returns successfully
```

Any failed validation rejects the operation before debit or dispensing. The sequence represents the successful path only.

### Final wiring

```java
BankAccount account = new BankAccount("ACC101", 50_000);
Card card = new Card("CARD101", "1234", account);

BankService bankService = new InMemoryBankService();
DenominationCashDispenser cashDispenser =
        new DenominationCashDispenser(
                Map.of(500, 10, 200, 5, 100, 10));

ATMService service = new ATMService(bankService, cashDispenser);
ATM atm = new ATM("ATM101", service);

atm.insertCard(card);
if (atm.authenticate("1234")) {
    atm.withdraw(1800);
    System.out.println(atm.checkBalance());
}
atm.ejectCard();
System.out.println(cashDispenser.getInventory());
```

Expected results:

| Value | Before | After withdrawing ₹1,800 |
|---|---:|---:|
| Account balance | ₹50,000 | ₹48,200 |
| ₹500 notes | 10 | 7 |
| ₹200 notes | 5 | 4 |
| ₹100 notes | 10 | 9 |
| Total ATM cash | ₹7,000 | ₹5,200 |
| Session | IdleState (initially) | IdleState (after eject) |

## 10. Invariants to protect

1. ATM is idle if and only if its current card is null in the three-state model.
2. Only the authenticated state permits banking transactions through ATM's public API.
3. A failed PIN attempt never transitions to the authenticated state.
4. Account balance and denomination note counts remain nonnegative.
5. Every successful cash plan sums exactly to the requested amount.
6. Searching for a plan never changes inventory.
7. A validation failure leaves both account balance and inventory unchanged.
8. Ejection clears the active session and returns to IdleState.

The ATM session invariant is maintained through controlled methods and trusted state classes; Java package visibility alone is not a security guarantee. The consistency properties assume the single-threaded, in-memory model and no unexpected failure after debit.

## 11. Test scenarios to discuss in an interview

| Test case | Expected |
|---|---|
| Withdraw while idle | IllegalStateException |
| Insert a second card | IllegalStateException; original session retained |
| Authenticate using wrong PIN | false; CardInsertedState |
| Check balance before PIN validation | IllegalStateException |
| Correct PIN, check balance | Actual account balance |
| Withdraw ₹0 or negative amount while authenticated | IllegalArgumentException |
| Withdraw more than account balance | Rejected; account/inventory unchanged |
| ATM has enough total cash but no exact notes | Rejected before debit |
| ₹600 with one ₹500, three ₹200, zero ₹100 | Uses three ₹200 notes |
| Withdraw exact available cash | Success; inventory becomes zero |
| Failed PIN change | Old PIN remains valid |
| Change PIN successfully, eject and reinsert | New PIN authenticates |
| Eject before authentication | Returns to IdleState |
| Eject after withdrawal | IdleState; no active card |

These are proposed tests, not a report of executed Java unit tests.

## 12. Final SOLID assessment

- **S (Single Responsibility):** State classes own permission behaviour, ATM owns session/context, ATMService coordinates banking, bank adapter handles bank operations, dispenser owns cash inventory.
- **O (Open/Closed):** New cash implementations and note values fit existing interfaces/classes; new state types can be added without changing context delegation. New operations or modified state transitions may still require changes.
- **L (Liskov Substitution):** Both cash implementations adhere to the same positive-amount and successful-dispense contract. They differ in feasible amounts because their inventories differ. The state contract explicitly permits rejection based on state.
- **I (Interface Segregation):** Banking and cash contracts are distinct. ATMState uses a common operation contract with default rejection; if clients need narrower capabilities later, consider segregating interfaces where useful.
- **D (Dependency Inversion):** ATMService depends on BankService and CashDispenser abstractions; ATM delegates through ATMState. Concrete construction occurs at the composition root, Main.

## 13. Trade-offs and future extensions

| Requirement | Potential extension |
|---|---|
| Independently extensible transaction requests / logging | Command Pattern; typed results for balance enquiries |
| Transaction audit | Transaction record with ID, type, amount (when applicable), status and timestamp; never log PIN |
| Three failed PIN attempts | Attempt counter and blocked/ejection transition |
| Cash deposit / transfer | Add corresponding bank operations; update state contract as needed |
| Physical cash failure after debit | Reservation, durable transaction status, reconciliation and controlled reversal |
| Multiple sessions/ATMs | Account-level atomic debit, synchronization/reservation for inventory, idempotency |
| Secure verification / real bank | Remote BankService and secure PIN handling |
| Many denominations or large inventory | Optimized bounded-change planning |

**Important limitation:** Validating balance and cash before debit is not a distributed transaction. If the physical dispenser fails after the account is debited, a real ATM needs durable recovery. Never assume unconditional rollback is safe if cash was partially dispensed; reconcile with hardware and bank transaction state.

The Command Pattern and transaction history were proposed in our roadmap but are not implemented in the current final design. We deliberately stop at the features completed in our discussion.

## 14. How to present this in an LLD interview

1. Clarify scope and assumptions.
2. Identify entities from requirements.
3. Define fields, operations, relationships and invariants.
4. Implement a minimal enum-based ATM.
5. Identify separate reasons to change: banking, dispensing, state behaviour.
6. Extract BankService and CashDispenser, inject them through ATMService.
7. Introduce State Pattern only when state-dependent behaviour warrants it.
8. Extend the dispenser with a configurable handler chain for denominations.
9. Explain the bounded-inventory greedy counterexample and plan-before-apply approach.
10. Walk through successful and rejected withdrawals, then discuss limitations.

### The main learning

**Requirements → entities → responsibilities → invariants → simple working design → refactor at genuine change points.**

State Pattern answers "what is allowed now?" Chain of Responsibility answers "which handlers can fulfil this request?" Dependency inversion answers "how can we change implementations without changing high-level orchestration?"

Do not force design patterns into the solution. Let them arise from an identifiable design problem.
