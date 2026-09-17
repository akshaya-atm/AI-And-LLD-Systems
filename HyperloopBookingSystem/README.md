# Hyperloop Booking System

A console-based Java application that sells and operates journeys across a weighted transit network. A passenger asks for a destination, the system finds the shortest track route, prices the trip, and issues a ticket. Tickets queue by boarding priority; pods are then dispatched to carry compatible groups, and return to the fleet after the journey completes.

---

## Features

- **Shortest-path routing** — Dijkstra over a weighted, bidirectional station graph, so a multi-hop path wins whenever it beats the direct track.
- **Priced at purchase** — the route is found and the fare calculated when the ticket is sold, not when the pod leaves. A journey with no route is refused at the counter.
- **Age-priority boarding** — a max-heap orders sold tickets oldest passenger first.
- **Destination-based grouping** — the highest-priority booking fixes the pod's destination; remaining seats go to others heading there, up to the pod capacity set at `INIT`. Everyone else keeps their place.
- **Finite fleet with automatic release** — pods are a limited resource, marked dispatched on departure and returned to the pool by a background thread once the journey completes.
- **Staged initialization** — operational commands are refused until a network and fleet exist, and the command menu reflects what is currently available.
- **Validation at the point of entry** — malformed routes and passenger details are re-prompted rather than aborting the command.

---

## The design problem

Four rules interact in ways that decide where responsibilities have to sit:

1. Boarding priority is by **age descending**, but pods are grouped by **shared destination**. These conflict, so the resolution has to be defined: the highest-priority booking claims the pod and fixes its destination; the remaining seats are filled by anyone else heading there, still in priority order.
2. Passengers passed over for a pod **must keep their original priority**, not go to the back of the line.
3. Pods are a **finite, reusable resource**. A pod is unavailable while travelling and rejoins the pool afterwards, so inventory changes over time and from a different thread.
4. A destination can be **unreachable even though it is a real station** — the network can hold disconnected pieces, and the hub itself must be joined to the rest of it. Selling a ticket for a journey that can never happen is the failure worth preventing.

---

## Architecture

### Four workers and a router

`HyperloopController` is the system's entry point. It parses a command and hands it to exactly one feature — it holds no logic of its own.

| Feature | Owns | Commands |
|---|---|---|
| `route` | the network graph and pathfinding | `INIT`, `ADD_ROUTES` |
| `pod` | the fleet, its statuses, and the release timer | `INIT` |
| `booking` | selling journeys and the queue of sold tickets | `ADD_PASSENGER`, `PRINT_Q` |
| `dispatch` | assigning pods to groups and sending them | `START_POD` |

`INIT` is the only command touching two features, because it provisions both the network and the fleet.

`passenger` is deliberately **not** in that table. A passenger performs no action and is never spoken to, so there is no command to handle and no one to render for. It is a single immutable data class with no Repo, Model, Controller, or View — carried inside a `Ticket`.

### Layering

Each feature is built from the same layers:

| Layer | Responsibility | Constraint |
|---|---|---|
| **Repo** | Owns the raw data structure (adjacency list, ticket queue, inventory map) | No business rules; storage and retrieval only |
| **Model** | Business logic and validation | The only layer permitted to touch its Repo |
| **Controller** | Sequences Model calls, hands results to the View, converts exceptions to messages | No business logic of its own |
| **View** | Console I/O — prompts, formatting, error output | Passive; holds no reference to any Model |

Two consequences are worth calling out, because they are what the layering buys:

**No View can reach a Model.** Every Controller pulls data out of its Model and pushes it into its View by hand:

```java
public void printBookings() {
    List<Ticket> bookings = bookingModel.getBookings();
    bookingView.printBookings(bookings);
}
```

This is **MVP (Model-View-Presenter)**: the Presenter mediates every exchange between Model and View, and the View stays passive — no Model reference, no state, no logic beyond rendering what it is handed and reading raw input. (In MVC the View observes the Model directly; here it has no way to.)

Passive views suit a command-driven console application. There is no persistent screen to keep in sync and no event loop, so output is inherently imperative — something happens, then something prints. A View subscribing to Model changes would be machinery with nothing to react to. What the arrangement buys instead is that a command's entire interaction is legible in one place, with nothing happening implicitly through a subscription. It also means replacing the console with a GUI or a test double is a matter of implementing render methods, without touching Model wiring.

The classes are named `Controller` rather than `Presenter`, following the more common convention.

**Dependencies only ever point downward.** Cross-feature composition happens Model to Model:

```
BookingModel   -> BookingRepo, RouteModel, PricingStrategy
DispatchModel  -> PodModel, BookingModel
```

A Model never calls a Controller. Controllers exist to serve commands and drive views; nothing beneath them should need one. The single exception is `DispatchController -> PodController`, which hands the release thread something that can report a failure through a View.

### Composition root

`App.java` is the only place the object graph is assembled. Every Repo, Model, View, and Controller is constructed there and injected through constructors:

```java
BookingRepo bookingRepo = BookingRepo.getInstance();
BookingModel bookingModel = new BookingModel(bookingRepo, routeModel, pricingStrategy);
BookingView bookingView = new BookingView();
BookingController bookingController = new BookingController(bookingModel, bookingView);
```

`BookingModel` receives its Repo rather than fetching it. The singleton lookup is confined to this one file, so no other class is hard-wired to a global.

### Class diagram

```mermaid
classDiagram
    class HyperloopController {
        +start()
    }
    HyperloopController --> RouteController
    HyperloopController --> PodController
    HyperloopController --> BookingController
    HyperloopController --> DispatchController

    class RoutesRepo {
        <<Singleton>>
        -Map~String, List~ adjacencyList
        -String startLocation
        +addEdge(from, to, distance)
        +isValidStation(station) boolean
    }
    class RouteEdge {
        -String destination
        -double distance
    }
    class RouteModel {
        -RoutesRepo routesRepo
        +setStartLocation(location)
        +addRoutes(rawRoutes)
        +findShortestRoute(destination) RouteResult
    }
    class RouteController
    class RouteView
    RouteController --> RouteModel
    RouteController --> RouteView
    RouteModel --> RoutesRepo
    RoutesRepo --> RouteEdge : adjacency list holds

    class PodRepo {
        <<Singleton>>
        -Map~String, PodStatus~ podInventory
        -int podCapacity
        +findFirstAvailablePodId() String
        +setStatus(podId, status)
    }
    class PodModel {
        -PodRepo podRepo
        +initPods(limit, capacity)
        +findAvailablePodId() String
        +markDispatched(podId)
        +releasePod(podId)
    }
    class PodController
    class PodView
    class PodReleaseTask {
        <<Runnable>>
        +run()
    }
    PodController --> PodModel
    PodController --> PodView
    PodModel --> PodRepo
    PodReleaseTask --> PodController

    class PricingStrategy {
        <<interface>>
        +calculateFare(distanceKm, age) FareBreakdown
    }
    class AgeDiscountPricingStrategy
    AgeDiscountPricingStrategy ..|> PricingStrategy

    class Passenger {
        -String name
        -int age
        -String destination
    }
    class Ticket {
        -Passenger passenger
        -RouteResult route
        -FareBreakdown fare
    }
    class BoardingPass {
        -Pod pod
        -Ticket ticket
    }
    Ticket --> Passenger
    BoardingPass --> Ticket
    BoardingPass --> Pod

    class BookingRepo {
        <<Singleton>>
        -PriorityQueue~Ticket~ bookings
        +add(ticket)
        +peek() Ticket
        +poll() Ticket
    }
    class BookingModel {
        -BookingRepo bookingRepo
        -RouteModel routeModel
        -PricingStrategy pricingStrategy
        +book(name, age, destination) Ticket
        +nextDestination() String
        +takeBookingsFor(destination, limit) List~Ticket~
        +getBookings() List~Ticket~
    }
    class BookingController
    class BookingView
    BookingController --> BookingModel
    BookingController --> BookingView
    BookingModel --> BookingRepo
    BookingModel --> RouteModel
    BookingModel --> PricingStrategy
    BookingModel --> Ticket : issues
    BookingRepo --> Ticket : queues

    class DispatchModel {
        -PodModel podModel
        -BookingModel bookingModel
        +dispatchNextPod() List~BoardingPass~
    }
    class DispatchController
    class DispatchView {
        +printBoardingPass(pass)
    }
    DispatchController --> DispatchModel
    DispatchController --> DispatchView
    DispatchController --> PodController : spawns PodReleaseTask
    DispatchModel --> PodModel
    DispatchModel --> BookingModel
    DispatchModel --> BoardingPass : issues
```

---

## Command pipelines

**`INIT [start_location] [pod_limit] [pod_capacity]`** — provisions the fleet, sets the hub, forces first-time route entry.

```mermaid
sequenceDiagram
    actor User
    User->>HyperloopController: INIT A 2 4
    HyperloopController->>PodController: initPods(2, 4)
    Note over HyperloopController,PodController: fleet first — non-interactive<br/>and able to fail
    PodController->>PodModel: initPods(2, 4)
    PodModel->>PodRepo: clear, setPodCapacity(4), addPod xN
    HyperloopController->>RouteController: init("A")
    RouteController->>RouteModel: setStartLocation("A")
    RouteModel->>RoutesRepo: clear, setStartLocation("A")
    alt no routes yet
        RouteController->>RouteView: getRouteCount / getRoutesInput
        RouteController->>RouteModel: addRoutes(rawRoutes)
        Note over RouteModel: rejects a first batch that<br/>leaves the hub unconnected
        RouteModel->>RoutesRepo: addEdge xN
    end
```

**`ADD_ROUTES [count]`**

```mermaid
sequenceDiagram
    actor User
    User->>HyperloopController: ADD_ROUTES 3
    HyperloopController->>RouteController: addRoutes(3)
    RouteController->>RouteView: getRoutesInput(3)
    Note over RouteView: validates format inline,<br/>re-prompts on bad input
    RouteController->>RouteModel: addRoutes(rawRoutes)
    RouteModel->>RoutesRepo: addEdge xN
```

**`ADD_PASSENGER [count]`** — the route is found and the fare fixed before a ticket exists.

```mermaid
sequenceDiagram
    actor User
    User->>HyperloopController: ADD_PASSENGER 2
    HyperloopController->>BookingController: bookPassengers(2)
    loop each passenger
        BookingController->>BookingView: getPassengerInput()
        BookingController->>BookingModel: book(name, age, destination)
        BookingModel->>RouteModel: findShortestRoute(destination)
        alt no route, or destination is the hub
            RouteModel-->>BookingController: IllegalArgumentException
            BookingController->>BookingView: showError(...)
            Note over BookingController: re-prompts, no ticket issued
        else route found
            RouteModel-->>BookingModel: RouteResult
            BookingModel->>PricingStrategy: calculateFare(distance, age)
            BookingModel->>BookingRepo: add(ticket)
            BookingController->>BookingView: showMessage("Ticket issued...")
        end
    end
```

**`PRINT_Q`** — sorted output requires draining the queue and restoring it; see *Design decisions* below.

```mermaid
sequenceDiagram
    actor User
    User->>HyperloopController: PRINT_Q
    HyperloopController->>BookingController: printBookings()
    BookingController->>BookingModel: getBookings()
    loop until empty
        BookingModel->>BookingRepo: poll()
    end
    loop restore every booking
        BookingModel->>BookingRepo: add(ticket)
    end
    BookingModel-->>BookingController: List~Ticket~ in priority order
    BookingController->>BookingView: printBookings(list)
```

**`START_POD [count]`** — the only pipeline that crosses a thread boundary.

```mermaid
sequenceDiagram
    actor User
    User->>HyperloopController: START_POD 1
    HyperloopController->>DispatchController: startPods(1)
    DispatchController->>DispatchModel: isReady() / isQueueEmpty()
    DispatchController->>DispatchModel: dispatchNextPod()
    DispatchModel->>BookingModel: nextDestination()
    Note over DispatchModel: highest-priority booking<br/>fixes the destination
    DispatchModel->>PodModel: findAvailablePodId()
    DispatchModel->>BookingModel: takeBookingsFor(destination, capacity)
    BookingModel->>BookingRepo: poll matches, re-add the rest
    DispatchModel->>PodModel: markDispatched(podId)
    Note over DispatchModel: pod committed only after<br/>the group has boarded
    DispatchModel-->>DispatchController: List~BoardingPass~
    DispatchController->>DispatchView: printBoardingPass xN
    DispatchController->>PodReleaseTask: new Thread(...).start()
    Note over PodReleaseTask: main loop returns to<br/>accepting commands immediately
    PodReleaseTask->>PodController: releasePod(podId) after 3s
    PodController->>PodModel: releasePod(podId)
    PodModel->>PodRepo: setStatus(podId, AVAILABLE)
```

---

## Demo

A full session — four routes, four passengers, one dispatch:

```
Enter command: INIT A 2 4
Pod inventory initialized with 2 pods, seating 4 passengers each.
Start location set to: A
First-time setup: Adding routes is mandatory.
Enter number of routes to add: 4
Enter Route 1 (e.g., A B 120): A B 100
Enter Route 2 (e.g., A B 120): B C 50
Enter Route 3 (e.g., A B 120): A C 200
Enter Route 4 (e.g., A B 120): A D 80
4 routes added successfully.

Enter command: ADD_PASSENGER 4
Enter passenger 1 details (NAME AGE DESTINATION): Tom 8 C
  Ticket issued: Tom to C, 150.0 km, $37.50
Enter passenger 2 details (NAME AGE DESTINATION): Raj 65 C
  Ticket issued: Raj to C, 150.0 km, $52.50
Enter passenger 3 details (NAME AGE DESTINATION): Ann 30 C
  Ticket issued: Ann to C, 150.0 km, $75.00
Enter passenger 4 details (NAME AGE DESTINATION): Sam 45 D
  Ticket issued: Sam to D, 80.0 km, $40.00
4 tickets booked.

Enter command: PRINT_Q
Current Bookings (ordered by boarding priority):
  - Raj (Age: 65) -> C | 150.0 km | $52.50
  - Sam (Age: 45) -> D | 80.0 km | $40.00
  - Ann (Age: 30) -> C | 150.0 km | $75.00
  - Tom (Age: 8) -> C | 150.0 km | $37.50

Enter command: START_POD 1
Starting Pod POD-001 with 3 passenger(s) to C
=============================================================
                HYPERLOOP BOARDING PASS                      
=============================================================
  POD ID          : POD-001
  DESTINATION     : C
  PASSENGER       : Raj (Age: 65)
  ROUTE PATH      : A -> B -> C
  TOTAL DISTANCE  : 150.0 km
-------------------------------------------------------------
  FARE DETAIL:
    Base Fare       : $75.00   
    Discount applied : Senior Citizen Discount (30%)
    Savings         : -$22.50   
    Total Paid      : $52.50   
=============================================================

=============================================================
                HYPERLOOP BOARDING PASS                      
=============================================================
  POD ID          : POD-001
  DESTINATION     : C
  PASSENGER       : Ann (Age: 30)
  ROUTE PATH      : A -> B -> C
  TOTAL DISTANCE  : 150.0 km
-------------------------------------------------------------
  FARE DETAIL:
    Base Fare       : $75.00   
    Discount applied : Standard Fare (0%)
    Savings         : -$0.00    
    Total Paid      : $75.00   
=============================================================

=============================================================
                HYPERLOOP BOARDING PASS                      
=============================================================
  POD ID          : POD-001
  DESTINATION     : C
  PASSENGER       : Tom (Age: 8)
  ROUTE PATH      : A -> B -> C
  TOTAL DISTANCE  : 150.0 km
-------------------------------------------------------------
  FARE DETAIL:
    Base Fare       : $75.00   
    Discount applied : Child Discount (50%)
    Savings         : -$37.50   
    Total Paid      : $37.50   
=============================================================

Successfully dispatched 1 pods.

Enter command: PRINT_Q
Current Bookings (ordered by boarding priority):
  - Sam (Age: 45) -> D | 80.0 km | $40.00
```

Four things in that session are worth pointing out:

- **The route is not the direct one.** A direct `A -> C` track exists at 200 km, but Dijkstra selects `A -> B -> C` at 150 km.
- **The fare is settled at the counter.** Each ticket is priced the moment it is sold, which is why `PRINT_Q` can show what everyone paid before any pod has moved.
- **The pod is filled by destination, not by queue order.** Raj (65) is the highest-priority booking, so his destination `C` becomes the pod's. Ann and Tom also want `C`, so they board. Sam is second in the queue but heading to `D`, so he is passed over despite outranking both of them.
- **Being passed over costs nothing.** The closing `PRINT_Q` shows Sam still queued at his original priority, with the fare he originally paid.

---

## Running it

```bash
javac -d bin -sourcepath src src/App.java
java -cp bin App
```

Requires JDK 8 or later. No external dependencies.

---

## Design decisions

### Two artifacts: the ticket and the boarding pass

A **ticket** is what a passenger buys: destination, the route as priced at purchase, and the fare. A **boarding pass** is a ticket plus the pod carrying it — and can only exist once a pod has been assigned.

Separating them is what lets booking and dispatch be genuinely different jobs rather than one class doing both. Booking needs the route and the pricing strategy; it never touches the fleet. Dispatch needs the fleet and the queue; it never looks at a route or a fare, because both were settled before it ran. `DispatchModel` ends up depending on exactly two things.

The trade-off is that the fare is fixed at purchase. Adding routes later could create a shorter path, and an existing ticket will not be re-priced — the passenger paid what the journey cost when they bought it.

### Rejecting impossible journeys at the counter

A station existing in the network is not the same as being able to reach it: the graph can hold disconnected pieces. So `findShortestRoute` is the single gate — booking calls it, and a ticket only exists if it returns. One traversal answers both *"is there a path?"* and *"how far?"*, and the fare falls out of the distance.

This makes a whole class of failure impossible rather than survivable. A booked passenger always has a route, so dispatch has no unreachable-destination case to handle, no cleanup path for stranded passengers, and no need to tell two different dispatch failures apart.

A second rule backs the guarantee: the first batch of routes must connect the hub to the network, and edges are only ever added, never removed. So a destination reachable when the ticket was sold is still reachable when the pod departs.

### Packaging by feature, not by layer

The alternative — `repos/`, `models/`, `controllers/`, `views/` — groups together classes that rarely change together and separates classes that always do. Adding a discount tier here touches only `booking/pricing/`; changing how pods are chosen touches only `pod/`. Feature packaging also makes the dependency rule visible: a cross-feature import is obvious in the import list.

### Singletons injected, not looked up

`RoutesRepo`, `PodRepo`, `BookingRepo`, and `ConsoleScanner` are singletons because each represents something genuinely single-instance per session: one network graph, one physical fleet, one queue of sold tickets, one `System.in` reader. (`ConsoleScanner` in particular exists because multiple `Scanner` instances wrapping `System.in` steal buffered input from each other — a real bug this avoids.)

The important part is that `getInstance()` is called **only in `App.java`**. Consumers declare their dependency as a constructor parameter, so they are coupled to the Repo's *type* rather than to its global accessor. This keeps the dependency direction correct, though it stops short of full testability — see *Limitations*.

### Strategy for pricing

Fare rules are the part of a booking system most likely to change: promotional rates, off-peak pricing, group discounts. `PricingStrategy` is an interface with a single method, and `BookingModel` holds only the interface type. A flat-rate or distance-tiered implementation can be substituted in `App.java` without booking logic changing at all.

Its signature — `calculateFare(distanceKm, age)` — deliberately covers per-passenger rules only. Group-level rules such as "four travelling together get 10% off" would need the interface to take the whole group, and are out of scope by design: fares here are quoted one passenger at a time.

### Committing the pod last

Inside `dispatchNextPod`, the pod is located first but **marked `DISPATCHED` only after** the group has boarded:

```java
String podId = podModel.findAvailablePodId();                              // locate
List<Ticket> boarding = bookingModel.takeBookingsFor(destination, capacity); // fill
podModel.markDispatched(podId);                                            // commit
```

If a pod were marked dispatched at the moment it was found and any later step threw, it would sit in `DISPATCHED` forever with no `PodReleaseTask` scheduled to free it — a fleet that silently shrinks. Splitting "find" from "commit" removes that failure mode without needing rollback logic.

### Sorted reads without corrupting the queue

`PriorityQueue` guarantees only that `peek()` returns the smallest element — **its iterator returns heap order, not sorted order**. So `PRINT_Q` cannot simply iterate. `BookingModel.getBookings()` drains the queue into a list and then re-adds every element.

The alternative is copying the heap and draining the copy, which avoids mutating live state. That version was rejected because building the copy requires knowing the queue is a heap and how it is ordered — knowledge that belongs to the Model, not the Repo, whose job is storage. The same drain-and-restore technique appears in `takeBookingsFor`, so both sorted operations use one approach at one layer. The cost is real and accepted: `2n log n` instead of `n log n`, and temporary mutation of shared state.

### Exceptions for business rules, handled centrally

Models throw `IllegalArgumentException` for invalid input and `IllegalStateException` for impossible operations, rather than returning null or sentinel values. `HyperloopController` catches everything in one place so no command can crash the loop, and `BookingController` catches `IllegalArgumentException` inside its prompt loop so a bad destination is re-asked rather than aborting the command.

---

## Concurrency model

Concurrency here is narrow and deliberate: **exactly one background thread per dispatched pod**, doing exactly one thing.

`DispatchController` hands a `PodReleaseTask` to a new `Thread` after printing boarding passes. The task sleeps 3 seconds — standing in for travel time — then calls `PodController.releasePod(podId)`. The command loop returns to accepting input immediately, so pods return to the fleet while the user is doing something else.

Three specific things make this safe:

- **`PodRepo`'s inventory is a `Collections.synchronizedMap`**, and its availability scan holds an explicit `synchronized (podInventory)` block, since iterating a synchronized map is not atomic under the wrapper alone.
- **Only the main thread ever dispatches.** `findAvailablePodId()` followed by `markDispatched()` is a check-then-act sequence and is *not* atomic. It is safe today because the background thread only ever moves pods `DISPATCHED -> AVAILABLE`, never the reverse. If dispatch itself were ever parallelised, this pair would need to become a single atomic reserve operation — this is the first thing that would break under concurrent booking.
- **Lazy `getInstance()` is unsynchronized**, which would normally be a double-checked-locking bug. It is safe here only because every singleton is instantiated in `App.main` during wiring, before any thread is spawned.

`BookingRepo`'s `PriorityQueue` has no synchronization at all, which is correct given it is touched exclusively from the main thread — but it is the reason booking operations must stay off background threads.

---

## Limitations and next steps

1. **Repos cannot be substituted in tests.** Private constructors mean no fake or in-memory double can be passed in, so Models cannot currently be unit-tested in isolation. Extracting a repository interface per feature would fix this without disturbing the composition root.
2. **Fares are never re-priced.** A ticket keeps the route and fare it was sold with. If `ADD_ROUTES` later creates a shorter path, existing bookings do not benefit. Deliberate, but a real system would need a policy for it.
3. **No persistence.** All state lives in memory and is lost on exit.

---

## Project structure

```text
src/
├── App.java                                # Composition root — builds and wires every object
│
└── com/akshaya/hyperloopbooking/
    ├── HyperloopController.java            # Command loop, input parsing, central error handling
    │
    ├── route/                              # FEATURE: network graph & pathfinding
    │   ├── RoutesRepo.java                 # Singleton — adjacency list storage
    │   ├── RouteModel.java                 # Validation + Dijkstra
    │   ├── RouteController.java
    │   ├── RouteView.java
    │   ├── RouteNode.java                  # Search node (station, distance)
    │   ├── RouteEdge.java                  # Weighted connection
    │   └── RouteResult.java                # Ordered stops + total distance
    │
    ├── pod/                                # FEATURE: fleet inventory
    │   ├── PodRepo.java                    # Singleton — synchronized status map + capacity
    │   ├── PodModel.java                   # Provision / reserve / release rules
    │   ├── PodController.java
    │   ├── PodView.java                    # Fleet lifecycle messages
    │   ├── PodReleaseTask.java             # Runnable — returns a pod after travel time
    │   ├── Pod.java
    │   └── PodStatus.java                  # AVAILABLE | DISPATCHED
    │
    ├── booking/                            # FEATURE: selling journeys
    │   ├── BookingRepo.java                # Singleton — priority queue of sold tickets
    │   ├── BookingModel.java               # Route lookup, pricing, queue operations
    │   ├── BookingController.java          # Passenger prompts, ticket issue, listing
    │   ├── BookingView.java
    │   ├── Ticket.java                     # Passenger + route + fare, fixed at purchase
    │   ├── BoardingPass.java               # Ticket + the pod carrying it
    │   └── pricing/
    │       ├── PricingStrategy.java        # Strategy interface
    │       ├── AgeDiscountPricingStrategy.java
    │       └── FareBreakdown.java          # Base, discount, final
    │
    ├── dispatch/                           # FEATURE: sending pods out
    │   ├── DispatchModel.java              # Assigns a pod to a group of bookings
    │   ├── DispatchController.java         # Dispatch loop, spawns release threads
    │   └── DispatchView.java               # ASCII boarding passes
    │
    ├── passenger/
    │   └── Passenger.java                  # Immutable data — no Repo, Model, Controller or View
    │
    └── util/
        └── ConsoleScanner.java             # Singleton — one shared System.in reader
```

---

## Command reference

Before initialization, only `INIT` and `EXIT` are accepted; the menu adapts to reflect this.

| Command | Description |
|---|---|
| `INIT [start_location] [pod_limit] [pod_capacity]` | Provisions the fleet — how many pods, and how many seats each — then sets the hub station. First run immediately prompts for routes, since a network with no tracks is unusable. |
| `ADD_ROUTES [count]` | Adds `count` bidirectional tracks, prompted one at a time as `FROM TO DISTANCE`. Invalid entries are re-prompted, not aborted. The first batch must include at least one track touching the hub, since a stranded hub can never dispatch. |
| `ADD_PASSENGER [count]` | Sells `count` tickets, prompted as `NAME AGE DESTINATION`. The route is found and the fare fixed at purchase; a destination with no route from the hub is refused and no ticket is issued. |
| `START_POD [count]` | Dispatches up to `count` pods. Each fills to pod capacity with same-destination bookings, prints their boarding passes, and schedules the pod's return. |
| `PRINT_Q` | Prints current bookings in boarding-priority order, with distance and fare. |
| `EXIT` | Terminates the application. |
