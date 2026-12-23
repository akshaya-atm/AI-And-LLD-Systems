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

### Command routing

`HyperloopController` parses console commands and delegates to four feature controllers. The network, booking queue and fleet stay in memory for the duration of the session.

| Feature | Owns | Commands |
|---|---|---|
| `route` | the network graph and pathfinding | `INIT`, `ADD_ROUTES` |
| `pod` | the fleet, its statuses, and the release timer | `INIT` |
| `booking` | selling journeys and the queue of sold tickets | `ADD_PASSENGER`, `PRINT_Q` |
| `dispatch` | assigning pods to groups and sending them | `START_POD` |

`INIT` is the only command touching two features, because it provisions both the network and the fleet.

`Passenger` is an immutable value object carried by a ticket.

### Layering

The route, pod and booking features each own a repository. Dispatch coordinates the booking and pod models.

| Layer | Responsibility | Constraint |
|---|---|---|
| **Repo** | Owns the raw data structure (adjacency list, ticket queue, inventory map) | No business rules; storage and retrieval only |
| **Model** | Business logic and validation | The only layer permitted to touch its Repo |
| **Controller** | Sequences Model calls, hands results to the View, converts exceptions to messages | No business logic of its own |
| **View** | Console I/O — prompts, formatting, error output | Passive; holds no reference to any Model |

Controllers coordinate the models and console views. For example, `BookingController` retrieves tickets in priority order and passes them to the view for display.

```java
public void printBookings() {
    List<Ticket> bookings = bookingModel.getBookings();
    bookingView.printBookings(bookings);
}
```

The model dependencies show how booking and dispatch divide the work.

```
BookingModel   -> BookingRepo, RouteModel, PricingStrategy
DispatchModel  -> PodModel, BookingModel
```

### Composition root

`App.java` assembles the feature controllers and passes the shared repositories to the models through their constructors.

```java
BookingRepo bookingRepo = BookingRepo.getInstance();
BookingModel bookingModel = new BookingModel(bookingRepo, routeModel, pricingStrategy);
BookingView bookingView = new BookingView();
BookingController bookingController = new BookingController(bookingModel, bookingView);
```

The console views and command loop share a single input reader through `ConsoleScanner.getInstance()`.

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

### Route and fare at purchase

`BookingModel` calls `RouteModel.findShortestRoute()` before issuing a ticket. Dijkstra’s algorithm finds the shortest path from the hub. If the destination is unreachable, the passenger can choose another station.

The ticket keeps the route and fare quoted at purchase, even when new tracks shorten a later journey. `PricingStrategy` separates fare calculation from booking. The default rate is $0.50 per kilometre, with a 50% discount for children under 12 and a 30% discount for passengers aged 60 or older.

### Boarding by age and destination

The oldest passenger in the queue determines the next pod’s destination. `BookingModel.takeBookingsFor()` fills seats in descending age order and returns tickets for other destinations to the priority queue. Equal ages have no guaranteed boarding order.

In the demo, Raj (65) has the highest priority, so the pod heads to C. Ann (30) and Tom (8) board with him. Sam (45) keeps his ticket for D, even though the pod has a spare seat.

`PRINT_Q` polls the queue into a list and reinserts the tickets. This displays boarding priority because a Java `PriorityQueue` iterator visits elements in heap order.

### Dispatch and pod release

`DispatchModel` finds an available pod, selects the boarding group and marks the pod as dispatched. Each boarding pass pairs a ticket with the assigned pod.

## Concurrency model

The **main thread** processes bookings and dispatches sequentially. It owns the ticket queue and performs both pod selection and assignment.

Each dispatched pod has a **background release thread**. After three seconds of simulated travel, `PodReleaseTask` returns the pod to the fleet while the console remains available for new commands.

`PodRepo` shares fleet status through a synchronized map. It holds the map lock while scanning for an available pod. Only the main thread assigns pods, so two dispatch commands cannot select the same pod concurrently.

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
